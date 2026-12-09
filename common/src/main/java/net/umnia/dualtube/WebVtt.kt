package net.umnia.dualtube

/**
 * Our own WebVTT reader: SmartTube's ExoPlayer joins a cue's lines with a space,
 * and the line breaks are what show which text auto-generated captions repeat.
 */
object WebVtt {
    private val TIMING = Regex("""^\s*([\d:.]+)\s+-->\s+([\d:.]+)""")
    private val TAG = Regex("<[^>]*>")
    private val ENTITY = Regex("&(#\\d+|[a-z]+);")
    private val NAMED = mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ")

    fun segments(content: String): List<Segment> {
        val segments = mutableListOf<Segment>()
        val rows = content.replace("\r\n", "\n").split('\n')
        var index = 0
        while (index < rows.size) {
            val timing = TIMING.find(rows[index++]) ?: continue
            val lines = mutableListOf<String>()
            // Only a truly empty row ends a cue: rolling captions use rows holding one space.
            while (index < rows.size && rows[index].isNotEmpty()) {
                val text = clean(rows[index++])
                if (text.isNotEmpty()) lines += text
            }
            if (lines.isNotEmpty()) {
                segments += Segment(milliseconds(timing.groupValues[1]), milliseconds(timing.groupValues[2]), lines)
            }
        }
        return segments
    }

    private fun clean(row: String): String =
        ENTITY.replace(TAG.replace(row, "")) { match ->
            val name = match.groupValues[1]
            if (name.startsWith("#")) name.drop(1).toIntOrNull()?.toChar()?.toString() ?: match.value
            else NAMED[name] ?: match.value
        }.replace(Regex("\\s+"), " ").trim()

    /** `hh:mm:ss.mmm`, with the hours optional. */
    private fun milliseconds(time: String): Long =
        (time.split(':').fold(0.0) { total, part -> total * 60 + (part.toDoubleOrNull() ?: 0.0) } * 1000 + 0.5).toLong()
}
