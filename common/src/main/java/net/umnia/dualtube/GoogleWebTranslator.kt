package net.umnia.dualtube

import org.json.JSONArray
import org.json.JSONException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// Ported from the owner's TwinSub app (core/translation/GoogleWebTranslator.kt).

/**
 * Google Translate's unofficial web endpoint, used only when YouTube refuses. It
 * blocks heavy use, so lines go in large newline-joined batches.
 */
object GoogleWebTranslator {
    fun translate(texts: List<String>, from: String, to: String): List<String> =
        batches(texts, MAX_BATCH_CHARS).flatMap { batch ->
            val lines = translatedLines(post(code(from), code(to), batch.joinToString("\n")))
            if (lines.size != batch.size) throw IOException("Google: ${lines.size} lines back for ${batch.size}")
            lines
        }

    /** YouTube's language codes differ from Google's for a few languages. */
    fun code(youTubeCode: String): String = when (youTubeCode) {
        "zh-Hans" -> "zh-CN"
        "zh-Hant" -> "zh-TW"
        "fil" -> "tl"
        else -> youTubeCode.substringBefore('-')
    }

    fun batches(texts: List<String>, maxChars: Int): List<List<String>> {
        val batches = mutableListOf<MutableList<String>>()
        var length = 0
        texts.forEach { text ->
            val current = batches.lastOrNull()
            if (current == null || length + text.length + 1 > maxChars) {
                batches += mutableListOf(text)
                length = text.length
            } else {
                current += text
                length += text.length + 1
            }
        }
        return batches
    }

    /** The response is `[[["translated","original",...], ...], ...]`. */
    fun translatedLines(body: String): List<String> {
        val text = try {
            val segments = JSONArray(body).getJSONArray(0)
            (0 until segments.length()).joinToString("") { segments.getJSONArray(it).optString(0) }
        } catch (e: JSONException) {
            throw IOException("Google: unreadable response")
        }
        return text.trimEnd('\n').split('\n').map { it.trim() }
    }

    private fun post(from: String, to: String, text: String): String {
        val connection = URL("$ENDPOINT?client=gtx&sl=$from&tl=$to&dt=t").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
            connection.outputStream.use { it.write("q=${URLEncoder.encode(text, "UTF-8")}".toByteArray()) }
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("Google: HTTP $status")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private const val ENDPOINT = "https://translate.googleapis.com/translate_a/single"
    private const val MAX_BATCH_CHARS = 4_000
    private const val TIMEOUT_MS = 15_000
}
