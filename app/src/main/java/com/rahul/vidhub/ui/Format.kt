package com.rahul.vidhub.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.math.BigInteger
import java.text.DateFormat
import java.util.Date
import java.util.Locale

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return if (i <= 1) String.format(Locale.US, "%.0f %s", v, units[i])
    else String.format(Locale.US, "%.1f %s", v, units[i])
}

fun resolutionLabel(w: Int, h: Int): String {
    if (w <= 0 || h <= 0) return "—"
    val long = maxOf(w, h)
    return when {
        long >= 3800 -> "4K"
        long >= 2500 -> "1440p"
        long >= 1900 -> "1080p"
        long >= 1260 -> "720p"
        long >= 850 -> "480p"
        else -> "${minOf(w, h)}p"
    }
}

fun formatDate(epochSec: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(epochSec * 1000))

private val NOISE = Regex(
    "(?i)\\b(2160p|1080p|720p|480p|4k|uhd|x264|x265|h\\.?264|h\\.?265|hevc|av1|bluray|blu-ray|" +
        "brrip|bdrip|webrip|web-dl|webdl|web|hdrip|dvdrip|hdtv|aac|ac3|eac3|dts|atmos|10bit|hdr|" +
        "remux|proper|repack|extended|unrated|yify|yts|rarbg)\\b.*$"
)

/** "Movie.Name.2019.1080p.BluRay.x264.mkv" -> "Movie Name 2019" */
fun cleanTitleForSearch(fileName: String): String {
    val base = fileName.substringBeforeLast('.', fileName)
    var s = base.replace(Regex("\\[[^\\]]*]"), " ").replace('_', ' ')
    s = NOISE.replace(s, " ")
    s = s.replace('.', ' ').replace(Regex("[()\\-]"), " ").replace(Regex("\\s+"), " ").trim()
    return s.ifBlank { base }
}

private val CHUNKS = Regex("\\d+|\\D+")

/** Natural ordering so "Episode 2" sorts before "Episode 10". */
fun naturalCompare(a: String, b: String): Int {
    val ta = CHUNKS.findAll(a.lowercase()).map { it.value }.toList()
    val tb = CHUNKS.findAll(b.lowercase()).map { it.value }.toList()
    for (i in 0 until minOf(ta.size, tb.size)) {
        val x = ta[i]
        val y = tb[i]
        val c = if (x[0].isDigit() && y[0].isDigit()) {
            BigInteger(x).compareTo(BigInteger(y))
        } else {
            x.compareTo(y)
        }
        if (c != 0) return c
    }
    return ta.size - tb.size
}

fun isWebUrl(uri: Uri): Boolean =
    uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)

/** Turns pasted text into a clean http(s) link, or null if it isn't one. */
fun normalizeLink(input: String): String? {
    val t = input.trim()
    if (t.isEmpty() || t.any { it.isWhitespace() }) return null
    val withScheme = when {
        t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true) -> t
        !t.contains("://") && t.contains('.') -> "https://$t"
        else -> return null
    }
    return if (Uri.parse(withScheme).host.isNullOrBlank()) null else withScheme
}

fun displayNameFor(context: Context, uri: Uri): String {
    if (isWebUrl(uri)) {
        val last = uri.lastPathSegment?.takeIf { it.isNotBlank() && it != "/" }
        return last ?: uri.host ?: "Stream"
    }
    if (uri.scheme == "content") {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0)?.let { return it } }
        }
    }
    return uri.lastPathSegment ?: "Video"
}
