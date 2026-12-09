package net.umnia.dualtube

import android.content.Context
import android.net.Uri
import com.google.android.exoplayer2.text.SubtitleFileDecoder
import com.google.android.exoplayer2.text.ttml.TtmlDecoder
import com.google.android.exoplayer2.upstream.DataSourceInputStream
import com.google.android.exoplayer2.upstream.DataSpec
import com.google.android.exoplayer2.util.Util
import com.liskovsoft.smartyoutubetv2.common.exoplayer.ExoMediaSourceFactory
import java.io.File
import java.io.IOException

fun decodeCaptions(data: ByteArray): List<CaptionLine> {
    // The format depends on which YouTube client answered, so trust the content.
    val start = String(data, 0, minOf(data.size, 200), Charsets.UTF_8)
        .trimStart('﻿', ' ', '\r', '\n', '\t')
    val segments = when {
        start.startsWith("WEBVTT") -> WebVtt.segments(String(data, Charsets.UTF_8))
        start.startsWith("<") -> segmentsOf(SubtitleFileDecoder.decode(TtmlDecoder(), data))
        else -> throw CaptionFormatException("Not a caption file (${data.size} bytes)")
    }
    return captionLines(segments)
}

/** An answer that arrived but holds no captions; asking again won't change it. */
class CaptionFormatException(message: String) : IOException(message)

/**
 * Each answer is kept, so a track is asked for once per video. A call makes one request;
 * retrying is the caller's choice. Callers must not be on the main thread.
 */
class CaptionDownloader(context: Context) {
    private val network = ExoMediaSourceFactory(context.applicationContext)
    private val directory = File(context.cacheDir, "dualtube")

    /** A track kept from an earlier run, or null. */
    fun cached(cacheName: String): List<CaptionLine>? =
        cacheFile(cacheName).takeIf { it.isFile }?.let { decodeCaptions(it.readBytes()) }

    fun load(url: String, cacheName: String): List<CaptionLine> {
        cached(cacheName)?.let { return it }

        val data = download(url)
        val lines = decodeCaptions(data) // decode before caching, so a bad response is never kept
        write(cacheName, data)
        return lines
    }

    /** Text lines kept from an earlier run, or null. */
    fun cachedText(cacheName: String): List<String>? =
        cacheFile(cacheName).takeIf { it.isFile }?.readLines()

    fun cacheText(cacheName: String, lines: List<String>) =
        write(cacheName, lines.joinToString("\n").toByteArray())

    fun deleteOldFiles() {
        val oldest = System.currentTimeMillis() - MAX_AGE_MS
        directory.listFiles()?.filter { it.lastModified() < oldest }?.forEach { it.delete() }
    }

    private fun cacheFile(name: String) = File(directory, name.replace(Regex("[^A-Za-z0-9._-]"), "_"))

    private fun write(cacheName: String, data: ByteArray) {
        directory.mkdirs()
        cacheFile(cacheName).writeBytes(data)
    }

    private fun download(url: String): ByteArray =
        DataSourceInputStream(network.createCaptionDataSource(), DataSpec(Uri.parse(url)))
            .use { Util.toByteArray(it) }

    private companion object {
        const val MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000
    }
}
