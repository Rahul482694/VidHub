package com.rahul.vidhub.player

/**
 * One entry of the play queue. [source] is what gets opened: a content:// or file:// Uri,
 * a direct media link, a web page that yt-dlp resolves when played, or "ytsearch15:query".
 */
data class QueueItem(val source: String, val title: String)

/** In-memory hand-over from the library to the player screen (single process, so no parceling). */
object PlaybackQueue {
    var items: List<QueueItem> = emptyList()
    var startIndex: Int = 0
    var fromStart: Boolean = false
}

private val DIRECT_EXTENSIONS = setOf(
    "mp4", "mkv", "webm", "mov", "avi", "m4v", "ts", "flv", "wmv", "3gp", "mpg", "mpeg",
    "m3u8", "mpd", "mp3", "m4a", "flac", "ogg", "opus", "wav", "aac"
)

/** True when the link points straight at media, so yt-dlp isn't needed. */
fun isDirectMediaLink(url: String): Boolean {
    val path = url.substringBefore('#').substringBefore('?').lowercase()
    return path.substringAfterLast('.', "") in DIRECT_EXTENSIONS
}
