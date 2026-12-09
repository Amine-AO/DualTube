package net.umnia.dualtube

import com.liskovsoft.sharedutils.mylogger.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What happened while loading the dual subtitles of the current video, for the
 * "Diagnostics" entry in the captions menu. Kept in memory only, for the latest video.
 * Holds languages, kinds of track and result codes; never cookies, tokens or addresses.
 */
object DualSubReport {
    private const val MAX_STEPS = 60

    private val lock = Any()
    private val clock = SimpleDateFormat("HH:mm:ss", Locale.US)
    private var title = ""
    private val steps = ArrayList<String>()
    private val live = LinkedHashMap<String, String>()

    /** A new video: forget the last one. */
    fun begin(videoId: String) = synchronized(lock) {
        title = videoId
        steps.clear()
        live.clear()
    }

    /** One thing that happened, with the time. */
    fun step(text: String) = synchronized(lock) {
        runCatching { Log.d("DualSub", "step: $text") } // not available in plain unit tests
        steps += "${now()}  $text"
        if (steps.size > MAX_STEPS) steps.removeAt(0)
    }

    /** A line that is rewritten, not repeated: for a request that is retried many times. */
    fun live(key: String, text: String) = synchronized(lock) {
        live[key] = "${now()}  $text"
    }

    /** Ends a [live] line, keeping its last text as a step. */
    fun endLive(key: String) = synchronized(lock) {
        live.remove(key)?.let { steps += it }
        while (steps.size > MAX_STEPS) steps.removeAt(0)
    }

    fun text(): String = synchronized(lock) {
        if (title.isEmpty()) return "Nothing loaded yet."
        buildString {
            append("Video ").append(title).append('\n')
            steps.forEach { append('\n').append(it) }
            if (live.isNotEmpty()) {
                append("\n\nOngoing:")
                live.values.forEach { append('\n').append(it) }
            }
        }
    }

    private fun now() = clock.format(Date())
}

/** "HTTP 429" for a refused request, else the kind of failure. */
fun describeFailure(e: Exception): String =
    when (e) {
        is com.google.android.exoplayer2.upstream.HttpDataSource.InvalidResponseCodeException -> "HTTP ${e.responseCode}"
        else -> e.javaClass.simpleName + (e.message?.let { ": ${it.take(80)}" } ?: "")
    }
