package net.umnia.dualtube

import com.google.android.exoplayer2.text.Subtitle

data class CaptionLine(val startMs: Long, val endMs: Long, val text: String)

/** What a player would show between two moments: possibly several text lines. */
data class Segment(val startMs: Long, val endMs: Long, val lines: List<String>)

fun segmentsOf(subtitle: Subtitle): List<Segment> =
    (0 until subtitle.eventTimeCount - 1).mapNotNull { index ->
        val startUs = subtitle.getEventTime(index)
        val lines = subtitle.getCues(startUs)
            .mapNotNull { it.text?.toString() }
            .flatMap { it.split('\n') }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (lines.isEmpty()) null
        else Segment(startUs / 1000, subtitle.getEventTime(index + 1) / 1000, lines)
    }

/**
 * YouTube's auto-generated captions roll: each block repeats the previous line and
 * adds one. Keeps every line once, from the moment it first appears.
 */
fun captionLines(segments: List<Segment>): List<CaptionLine> {
    val result = mutableListOf<CaptionLine>()
    var previous: Segment? = null
    for (segment in segments) {
        val before = previous
        val repeated = if (before != null && segment.startMs - before.endMs <= CONTIGUOUS_MS) {
            overlap(before.lines, segment.lines)
        } else {
            0
        }
        val added = segment.lines.drop(repeated)
        if (added.isEmpty()) {
            val last = result.removeAt(result.lastIndex)
            result += last.copy(endMs = segment.endMs)
        } else {
            result += CaptionLine(segment.startMs, segment.endMs, added.joinToString(" "))
        }
        previous = segment
    }
    return result
}

/** How many of the last lines of [before] are the first lines of [after]. */
private fun overlap(before: List<String>, after: List<String>): Int =
    (minOf(before.size, after.size) downTo 1).firstOrNull { before.takeLast(it) == after.take(it) } ?: 0

private const val CONTIGUOUS_MS = 50L
