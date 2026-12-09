package net.umnia.dualtube

/**
 * Pairs a ready-made track in another language (the one YouTube makes for an auto-dub)
 * with the original, sentence by sentence and in order. Its timing follows the dubbed
 * voice, so it is only roughly in step: a sentence pairs with those around the same
 * time, and how long the sentences are decides between close neighbours.
 */
fun withSentenceTranslations(rows: List<Row>, original: List<CaptionLine>, other: List<CaptionLine>): List<Row> {
    val ours = sentences(original)
    val theirs = sentences(other)
    if (ours.isEmpty() || theirs.isEmpty()) return rows

    val texts = Array(rows.size) { mutableListOf<String>() }
    val pairs = matchInOrder(ours, theirs)
    val oneToOne = pairs.count { it.ours.count() == 1 && it.theirs.count() == 1 }
    DualSubReport.step(
        "Paired ${pairs.size} of ${ours.size} sentences ($oneToOne one to one, " +
            "${ours.size - pairs.sumOf { it.ours.count() }} left without a partner)",
    )
    for (pair in pairs) {
        val span = CaptionLine(ours[pair.ours.first].startMs, ours[pair.ours.last].endMs, "")
        val translation = pair.theirs.joinToString(" ") { theirs[it].text }
        val spanned = rows.indices.filter { overlap(rows[it], span) > 0 }
            .ifEmpty { listOf(rowIndexAt(rows, span.startMs).coerceAtLeast(0)) }
        shareWords(translation, spanned.map { textInside(rows[it], span) })
            .forEachIndexed { part, words -> if (words.isNotEmpty()) texts[spanned[part]] += words }
    }
    return rows.mapIndexed { index, row ->
        row.copy(translation = texts[index].joinToString(" ").takeIf { it.isNotEmpty() })
    }
}

/** Whole sentences, each from the start of its first piece to the end of its last. */
fun sentences(lines: List<CaptionLine>): List<CaptionLine> {
    val result = mutableListOf<CaptionLine>()
    var pending = mutableListOf<CaptionLine>()
    for (piece in splitAtSentences(clipOverlaps(lines))) {
        pending += piece
        if (endsWithSentence(piece.text)) {
            result += joined(pending)
            pending = mutableListOf()
        }
    }
    if (pending.isNotEmpty()) result += joined(pending)
    return result
}

/** Sentences of ours and the sentences of theirs that translate them. */
data class SentencePair(val ours: IntRange, val theirs: IntRange)

/**
 * Pairs [ours] with [theirs] in order: one to one, one to two, or two to one, only
 * between sentences whose times overlap. The dubbed voice runs a little ahead or
 * behind, so a first pass measures by how much around each sentence, and a second
 * pass pairs again with that taken away.
 */
fun matchInOrder(ours: List<CaptionLine>, theirs: List<CaptionLine>): List<SentencePair> {
    val none = LongArray(ours.size)
    val first = match(ours, theirs, none, none)
    val ones = first.filter { it.ours.count() == 1 && it.theirs.count() == 1 }
        .map { Triple(ours[it.ours.first].startMs, theirs[it.theirs.first].startMs - ours[it.ours.first].startMs, theirs[it.theirs.first].endMs - ours[it.ours.first].endMs) }
    if (ones.isEmpty()) return first
    val startLag = LongArray(ours.size)
    val endLag = LongArray(ours.size)
    ours.forEachIndexed { index, sentence ->
        val near = ones.filter { Math.abs(it.first - sentence.startMs) <= LAG_RANGE_MS }.ifEmpty { ones }
        startLag[index] = median(near.map { it.second })
        endLag[index] = median(near.map { it.third })
    }
    return match(ours, theirs, startLag, endLag)
}

private fun match(ours: List<CaptionLine>, theirs: List<CaptionLine>, startLag: LongArray, endLag: LongArray): List<SentencePair> {
    val n = ours.size
    val m = theirs.size
    val ratio = ours.sumOf { it.text.length }.toDouble() / theirs.sumOf { it.text.length }.coerceAtLeast(1)
    fun cost(i: Int, j: Int, ourCount: Int, theirCount: Int): Int {
        val ourStart = ours[i].startMs + startLag[i]
        val ourEnd = ours[i + ourCount - 1].endMs + endLag[i + ourCount - 1]
        val theirStart = theirs[j].startMs
        val theirEnd = theirs[j + theirCount - 1].endMs
        if (minOf(ourEnd, theirEnd) - maxOf(ourStart, theirStart) < -SLACK_MS) return Int.MAX_VALUE
        val startsApart = Math.abs(ourStart - theirStart)
        val endsApart = Math.abs(ourEnd - theirEnd)
        if (startsApart > MAX_APART_MS || endsApart > MAX_APART_MS) return Int.MAX_VALUE
        val ourLength = (i until i + ourCount).sumOf { ours[it].text.length }
        val theirLength = (j until j + theirCount).sumOf { theirs[it].text.length } * ratio
        val lengthCost = LENGTH_WEIGHT * Math.abs(theirLength - ourLength) / Math.sqrt(ourLength + theirLength + 1.0)
        val split = (if (ourCount + theirCount > 2) SPLIT else 0) + WIDE_PENALTY * maxOf(0, maxOf(ourCount, theirCount) - 2)
        // Past a few seconds apart, time says little: both tracks stretch lines over pauses, each its own way.
        return (minOf((startsApart + endsApart) / 2, TIME_CAP_MS) + lengthCost + split).toInt()
    }

    val cost = Array(n + 1) { IntArray(m + 1) { Int.MAX_VALUE } }
    val move = Array(n + 1) { ByteArray(m + 1) }
    cost[0][0] = 0
    for (i in 0..n) for (j in 0..m) {
        val here = cost[i][j]
        if (here == Int.MAX_VALUE) continue
        fun relax(ourCount: Int, theirCount: Int, step: Int) {
            val ni = i + ourCount
            val nj = j + theirCount
            if (ni > n || nj > m || step == Int.MAX_VALUE) return
            if (here + step < cost[ni][nj]) {
                cost[ni][nj] = here + step
                move[ni][nj] = (ourCount * 4 + theirCount).toByte()
            }
        }
        relax(1, 0, GAP)
        relax(0, 1, GAP)
        for ((a, b) in GROUPS) if (i + a <= n && j + b <= m) relax(a, b, cost(i, j, a, b))
    }

    val result = mutableListOf<SentencePair>()
    var i = n
    var j = m
    while (i > 0 || j > 0) {
        val kind = move[i][j].toInt()
        val a = kind / 4
        val b = kind % 4
        if (a == 0 && b == 0) break
        if (a > 0 && b > 0) result += SentencePair(i - a until i, j - b until j)
        i -= a
        j -= b
    }
    return result.asReversed()
}

private fun median(values: List<Long>): Long = values.sorted()[values.size / 2]

/** [text]'s words, split between parts in proportion to [weights] by characters, in order. */
private fun shareWords(text: String, weights: List<Double>): List<String> {
    val words = text.split(' ').filter { it.isNotEmpty() }
    if (weights.size <= 1) return listOf(words.joinToString(" "))
    val total = weights.sum().takeIf { it > 0 } ?: return listOf(words.joinToString(" ")) + List(weights.size - 1) { "" }
    val characters = words.sumOf { it.length + 1 }.toDouble()
    val parts = List(weights.size) { mutableListOf<String>() }
    var done = 0.0
    var part = 0
    var limit = characters * weights[0] / total
    for (word in words) {
        // a word goes to the part its middle falls in
        while (part < weights.lastIndex && done + (word.length + 1) / 2.0 > limit) {
            part += 1
            limit += characters * weights[part] / total
        }
        parts[part] += word
        done += word.length + 1
    }
    return parts.map { it.joinToString(" ") }
}

/** How much of [row]'s text falls within [span], in characters. */
private fun textInside(row: Row, span: CaptionLine): Double {
    val duration = (row.endMs - row.startMs).coerceAtLeast(1)
    return maxOf(1, row.original.length) * overlap(row, span).coerceIn(0, duration).toDouble() / duration
}

private fun overlap(row: Row, line: CaptionLine): Long =
    minOf(row.endMs, line.endMs) - maxOf(row.startMs, line.startMs)

private fun joined(pieces: List<CaptionLine>) =
    CaptionLine(pieces.first().startMs, pieces.last().endMs, pieces.joinToString(" ") { it.text })

private fun endsWithSentence(text: String): Boolean =
    text.trimEnd('"', '\'', ')', ']', '»', '“', '”').lastOrNull() in SENTENCE_END_CHARS

private val SENTENCE_END_CHARS = setOf('.', '?', '!', '…', '。', '？', '！', '؟', '।')
// Auto-generated captions hardly have sentence marks, so one of their "sentences" can be
// several of the translation's: wide groups, at a price, so close pairings still win.
private val GROUPS = listOf(1 to 1, 1 to 2, 2 to 1, 1 to 3, 1 to 4, 1 to 5, 1 to 6, 1 to 7, 1 to 8, 3 to 1, 4 to 1)
private const val SLACK_MS = 1_000L // paired sentences overlap in time, give or take this
private const val MAX_APART_MS = 20_000L
private const val LAG_RANGE_MS = 60_000L // how far around a sentence its lag is measured
private const val GAP = 6_000 // what leaving a sentence unpaired costs
private const val SPLIT = 500
private const val WIDE_PENALTY = 600
private const val LENGTH_WEIGHT = 600.0
private const val TIME_CAP_MS = 2_000L
