package net.umnia.dualtube

/**
 * How far [other] is shifted against [reference]: the shift, within [rangeMs], that makes
 * their lines overlap the most. Positive: [other] runs late.
 */
fun bestOffsetMs(
    reference: List<CaptionLine>,
    other: List<CaptionLine>,
    rangeMs: Long = 4_000,
    stepMs: Long = 100,
): Long {
    val a = clipOverlaps(reference)
    val b = clipOverlaps(other)
    val unshifted = overlapTotal(a, b, 0)
    var best = 0L
    var bestOverlap = unshifted
    var shift = -rangeMs
    while (shift <= rangeMs) {
        val total = overlapTotal(a, b, shift)
        // Ties go to the smaller shift, so silence or sparse lines never invent one.
        if (total > bestOverlap || (total == bestOverlap && Math.abs(shift) < Math.abs(best))) {
            best = shift
            bestOverlap = total
        }
        shift += stepMs
    }
    // Lines cut in different places give small, meaningless gains: only a clear one counts.
    return if (bestOverlap > unshifted * CLEAR_GAIN) best else 0L
}

/** The best shift for each part of [windowMs]; 0 where there are too few lines to tell. */
fun offsetsByPart(reference: List<CaptionLine>, other: List<CaptionLine>, windowMs: Long = WINDOW_MS): List<Long> {
    val end = reference.lastOrNull()?.endMs ?: return emptyList()
    return (0..end / windowMs).map { part ->
        val from = part * windowMs
        val until = from + windowMs
        val ref = reference.filter { it.startMs in from until until }
        val oth = other.filter { it.startMs in from - 5_000 until until + 5_000 }
        if (ref.size < MIN_LINES || oth.size < MIN_LINES) 0L else bestOffsetMs(ref, oth)
    }
}

/** [other] moved, part by part, onto [reference]'s timing. */
fun alignedTo(reference: List<CaptionLine>, other: List<CaptionLine>, windowMs: Long = WINDOW_MS): List<CaptionLine> {
    val offsets = offsetsByPart(reference, other, windowMs)
    if (offsets.all { it == 0L }) return other
    return other.map { line ->
        val offset = offsets.getOrElse((line.startMs / windowMs).toInt()) { 0L }
        line.copy(startMs = (line.startMs - offset).coerceAtLeast(0), endMs = (line.endMs - offset).coerceAtLeast(1))
    }
}

/**
 * Splits lines that hold the end of one sentence and the start of the next, giving each
 * piece a share of the time by its length, so each piece can join its own original line.
 */
fun splitAtSentences(lines: List<CaptionLine>): List<CaptionLine> = lines.flatMap { line ->
    val pieces = line.text.split(SENTENCE_BREAK).map { it.trim() }.filter { it.isNotEmpty() }
    if (pieces.size < 2) return@flatMap listOf(line)
    val total = pieces.sumOf { it.length }.toDouble()
    val duration = line.endMs - line.startMs
    var start = line.startMs
    pieces.mapIndexed { index, piece ->
        val end = if (index == pieces.lastIndex) line.endMs else start + (duration * piece.length / total).toLong()
        CaptionLine(start, end.coerceAtLeast(start + 1), piece).also { start = end }
    }
}

/** Total time both tracks have a line, with [other] moved back by [shiftMs]. Both sorted, not overlapping. */
private fun overlapTotal(reference: List<CaptionLine>, other: List<CaptionLine>, shiftMs: Long): Long {
    var total = 0L
    var i = 0
    var j = 0
    while (i < reference.size && j < other.size) {
        val a = reference[i]
        val bStart = other[j].startMs - shiftMs
        val bEnd = other[j].endMs - shiftMs
        val overlap = minOf(a.endMs, bEnd) - maxOf(a.startMs, bStart)
        if (overlap > 0) total += overlap
        if (a.endMs < bEnd) i++ else j++
    }
    return total
}

private const val MIN_LINES = 5
private const val WINDOW_MS = 120_000L
private const val CLEAR_GAIN = 1.05
// Latin-style marks need a space after them ("3.5" is no break); CJK and Indic marks don't.
private val SENTENCE_BREAK = Regex("""(?<=[.!?…؟])\s+|(?<=[。？！।])\s*""")
