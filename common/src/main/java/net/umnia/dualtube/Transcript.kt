package net.umnia.dualtube

// Ported from the owner's TwinSub app (core/captions/Transcript.kt).

/** One screenful: the original text and the translation that belongs to it. */
data class Row(val startMs: Long, val endMs: Long, val original: String, val translation: String?)

/**
 * Builds rows so a translation never spills into a neighbouring row. With
 * [joinSentences] (auto-generated captions, which cut anywhere) lines are also
 * joined until the sentence ends.
 */
fun buildRows(originals: List<CaptionLine>, translations: List<CaptionLine>, joinSentences: Boolean): List<Row> {
    val lines = clipOverlaps(originals)
    if (lines.isEmpty()) return emptyList()
    val translated = clipOverlaps(translations)

    val groups = mutableListOf(mutableListOf(lines.first()))
    for (index in 1 until lines.size) {
        val previous = lines[index - 1]
        val line = lines[index]
        val group = groups.last()
        val fits = group.size < MAX_LINES &&
            line.endMs - group.first().startMs <= MAX_DURATION_MS &&
            group.sumOf { it.text.length } + line.text.length <= MAX_CHARS
        val belongsTogether = straddled(previous, line, translated) ||
            (joinSentences && !endsSentence(previous.text) && line.startMs - previous.endMs <= PAUSE_MS)
        if (fits && belongsTogether) group += line else groups += mutableListOf(line)
    }

    val assigned = assignByMidpoint(groups.map { it.first().startMs }, translated)
    return groups.mapIndexed { index, group ->
        Row(
            startMs = group.first().startMs,
            endMs = group.last().endMs,
            original = group.joinToString(" ") { it.text },
            translation = assigned[index].takeIf { it.isNotEmpty() }?.joinToString(" ") { it.text },
        )
    }
}

/** Ends each line where the next one starts, so lines never overlap. */
fun clipOverlaps(lines: List<CaptionLine>): List<CaptionLine> {
    val sorted = lines.sortedBy { it.startMs }
    return sorted.mapIndexed { index, line ->
        val nextStart = sorted.getOrNull(index + 1)?.startMs
        val hasDuration = line.endMs > line.startMs
        val end = when {
            nextStart == null -> if (hasDuration) line.endMs else line.startMs + LAST_LINE_MS
            !hasDuration -> nextStart // a cue without a duration lasts until the next one
            else -> minOf(line.endMs, nextStart)
        }
        line.copy(endMs = end.coerceAtLeast(line.startMs + 1))
    }
}

private fun assignByMidpoint(starts: List<Long>, translations: List<CaptionLine>): List<List<CaptionLine>> {
    val assigned = List(starts.size) { mutableListOf<CaptionLine>() }
    translations.forEach { translation ->
        val middle = (translation.startMs + translation.endMs) / 2
        assigned[starts.indexOfLast { it <= middle }.coerceAtLeast(0)] += translation
    }
    return assigned
}

// A translated cue straddles two lines when it covers a real part of both.
private fun straddled(previous: CaptionLine, next: CaptionLine, translations: List<CaptionLine>): Boolean =
    translations.any { overlapMs(it, previous) > STRADDLE_MS && overlapMs(it, next) > STRADDLE_MS }

private fun overlapMs(a: CaptionLine, b: CaptionLine): Long =
    minOf(a.endMs, b.endMs) - maxOf(a.startMs, b.startMs)

private fun endsSentence(text: String): Boolean = text.trimEnd('"', '\'', ')', ']', '»', '“').lastOrNull() in SENTENCE_ENDS

/** Index of the last row that has started at [timeMs], or -1 before the first. */
fun rowIndexAt(rows: List<Row>, timeMs: Long): Int {
    var low = 0
    var high = rows.lastIndex
    var found = -1
    while (low <= high) {
        val middle = (low + high) ushr 1
        if (rows[middle].startMs <= timeMs) {
            found = middle
            low = middle + 1
        } else {
            high = middle - 1
        }
    }
    return found
}

/** The row to show at [timeMs]; short gaps keep the last row up so text doesn't flicker. */
fun visibleRow(rows: List<Row>, timeMs: Long): Row? {
    val index = rowIndexAt(rows, timeMs)
    val row = rows.getOrNull(index) ?: return null
    val next = rows.getOrNull(index + 1)
    val holds = next != null && next.startMs - row.endMs <= PAUSE_MS
    return row.takeIf { timeMs < row.endMs || holds }
}

/** Where "back" goes: the start of this line, or of the previous one when already there. */
fun replayTarget(rows: List<Row>, timeMs: Long): Long? {
    val index = rowIndexAt(rows, timeMs)
    if (index < 0) return null
    val goesBack = timeMs - rows[index].startMs < REPLAY_WINDOW_MS && index > 0
    return rows[if (goesBack) index - 1 else index].startMs
}

fun nextTarget(rows: List<Row>, timeMs: Long): Long? = rows.getOrNull(rowIndexAt(rows, timeMs) + 1)?.startMs

private const val MAX_LINES = 2
private const val MAX_CHARS = 120
private const val MAX_DURATION_MS = 10_000L
private const val PAUSE_MS = 1_500L
private const val STRADDLE_MS = 300L
private const val LAST_LINE_MS = 1_000L
private const val REPLAY_WINDOW_MS = 1_500L
private val SENTENCE_ENDS = setOf('.', '?', '!', '…', '。', '？', '！', '؟', '।')
