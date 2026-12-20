package com.rahul.vidhub.ytdlp

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class YtFormat(
    val id: String,
    val url: String,
    val ext: String,
    val height: Int,
    val width: Int,
    val fps: Double,
    val vcodec: String,
    val acodec: String,
    val tbr: Double,
    val abr: Double,
    val note: String,
    val protocol: String,
    val headers: Map<String, String>
) {
    val hasVideo get() = vcodec.isNotEmpty() && vcodec != "none"
    val hasAudio get() = acodec.isNotEmpty() && acodec != "none"
}

data class YtSub(val lang: String, val name: String, val url: String, val ext: String, val auto: Boolean)
data class YtChapter(val title: String, val startSec: Double)

/** One entry of a playlist or search result. [pageUrl] is resolved again when played. */
data class YtEntry(
    val title: String,
    val pageUrl: String,
    val durationSec: Double?,
    val uploader: String?,
    val thumbnail: String?
)

sealed interface YtResult {
    data class Video(
        val title: String,
        val uploader: String?,
        val webUrl: String,
        val thumbnail: String?,
        val durationSec: Double?,
        val isLive: Boolean,
        val description: String?,
        val formats: List<YtFormat>,
        val subs: List<YtSub>,
        val chapters: List<YtChapter>,
        val headers: Map<String, String>
    ) : YtResult

    data class Playlist(val title: String, val entries: List<YtEntry>) : YtResult
}

/** What mpv should be given for a chosen quality. */
data class YtPlan(
    val videoUrl: String,
    val audioUrl: String?,
    val headers: Map<String, String>,
    val label: String
)

object YtDlp {
    private val lock = Mutex()
    @Volatile private var ready = false

    suspend fun ensureInit(context: Context) = lock.withLock {
        if (ready) return@withLock
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            YoutubeDL.getInstance().init(app)
            runCatching { FFmpeg.getInstance().init(app) }
        }
        ready = true
    }

    /** Looks up a page URL, or a search such as "ytsearch10:cats". Throws with yt-dlp's message on failure. */
    suspend fun resolve(context: Context, input: String): YtResult {
        ensureInit(context)
        return withContext(Dispatchers.IO) {
            val request = YoutubeDLRequest(input).apply {
                addOption("-J")
                addOption("--no-warnings")
                addOption("--no-playlist")
                addOption("--flat-playlist")
                addOption("--socket-timeout", "20")
            }
            val response = YoutubeDL.getInstance().execute(request)
            val text = response.out.trim()
            val json = JSONObject(text.substring(text.indexOf('{')))
            parse(json)
        }
    }

    /** Fetches a newer yt-dlp from its release channel. Run this when a site stops working. */
    suspend fun update(context: Context): String {
        ensureInit(context)
        return withContext(Dispatchers.IO) {
            YoutubeDL.getInstance().updateYoutubeDL(context.applicationContext)?.toString()
                ?: "Updated"
        }
    }

    // ------------------------------------------------------------------ parsing

    private fun parse(o: JSONObject): YtResult {
        if (o.optString("_type") == "playlist") {
            val entries = o.optJSONArray("entries") ?: JSONArray()
            val list = buildList {
                for (i in 0 until entries.length()) {
                    val e = entries.optJSONObject(i) ?: continue
                    val page = e.optString("webpage_url").ifBlank { e.optString("url") }
                    if (page.isBlank()) continue
                    add(
                        YtEntry(
                            title = e.optString("title").ifBlank { page },
                            pageUrl = if (page.startsWith("http")) page else youtubeWatch(e, page),
                            durationSec = e.optDouble("duration").takeIf { !it.isNaN() },
                            uploader = e.optString("uploader").ifBlank { e.optString("channel") }.ifBlank { null },
                            thumbnail = thumbOf(e)
                        )
                    )
                }
            }
            return YtResult.Playlist(o.optString("title").ifBlank { "Playlist" }, list)
        }

        val topHeaders = headers(o.optJSONObject("http_headers"))
        val formats = mutableListOf<YtFormat>()
        val arr = o.optJSONArray("formats")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                val url = f.optString("url")
                if (url.isBlank()) continue
                val ext = f.optString("ext")
                val protocol = f.optString("protocol")
                if (ext == "mhtml" || protocol == "mhtml" || f.optString("format_note") == "storyboard") continue
                val v = f.optString("vcodec", "")
                val a = f.optString("acodec", "")
                if ((v.isEmpty() || v == "none") && (a.isEmpty() || a == "none")) continue
                formats += YtFormat(
                    id = f.optString("format_id"),
                    url = url,
                    ext = ext,
                    height = f.optInt("height", 0),
                    width = f.optInt("width", 0),
                    fps = f.optDouble("fps", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    vcodec = v,
                    acodec = a,
                    tbr = f.optDouble("tbr", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    abr = f.optDouble("abr", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    note = f.optString("format_note"),
                    protocol = protocol,
                    headers = headers(f.optJSONObject("http_headers")).ifEmpty { topHeaders }
                )
            }
        }
        // Generic extractor: a single direct URL and no format list.
        if (formats.isEmpty()) {
            val url = o.optString("url")
            if (url.isNotBlank()) {
                formats += YtFormat(
                    "direct", url, o.optString("ext"), o.optInt("height", 0), o.optInt("width", 0),
                    0.0, o.optString("vcodec", "unknown"), o.optString("acodec", "unknown"),
                    0.0, 0.0, "", o.optString("protocol"), topHeaders
                )
            }
        }
        if (formats.isEmpty()) error("yt-dlp found no playable streams on this page.")

        return YtResult.Video(
            title = o.optString("title").ifBlank { "Video" },
            uploader = o.optString("uploader").ifBlank { o.optString("channel") }.ifBlank { null },
            webUrl = o.optString("webpage_url").ifBlank { null } ?: "",
            thumbnail = thumbOf(o),
            durationSec = o.optDouble("duration").takeIf { !it.isNaN() },
            isLive = o.optBoolean("is_live", false),
            description = o.optString("description").ifBlank { null },
            formats = formats,
            subs = subs(o),
            chapters = chapters(o),
            headers = topHeaders
        )
    }

    private fun youtubeWatch(e: JSONObject, raw: String): String {
        val id = e.optString("id").ifBlank { raw }
        return if (e.optString("ie_key").equals("Youtube", true) || id.length == 11) {
            "https://www.youtube.com/watch?v=$id"
        } else {
            raw
        }
    }

    private fun thumbOf(o: JSONObject): String? =
        o.optString("thumbnail").ifBlank { null }
            ?: o.optJSONArray("thumbnails")?.let { t ->
                if (t.length() > 0) t.optJSONObject(t.length() - 1)?.optString("url")?.ifBlank { null } else null
            }

    private fun headers(h: JSONObject?): Map<String, String> {
        if (h == null) return emptyMap()
        return buildMap { h.keys().forEach { k -> put(k, h.optString(k)) } }
    }

    private fun subs(o: JSONObject): List<YtSub> {
        val out = mutableListOf<YtSub>()
        fun read(key: String, auto: Boolean) {
            val m = o.optJSONObject(key) ?: return
            m.keys().forEach { lang ->
                val list = m.optJSONArray(lang) ?: return@forEach
                // Prefer WebVTT, then SRT, then anything else.
                var best: JSONObject? = null
                for (i in 0 until list.length()) {
                    val s = list.optJSONObject(i) ?: continue
                    val ext = s.optString("ext")
                    if (best == null || ext == "vtt" || (ext == "srt" && best.optString("ext") != "vtt")) best = s
                }
                best?.let {
                    val url = it.optString("url")
                    if (url.isNotBlank()) {
                        out += YtSub(lang, it.optString("name").ifBlank { lang }, url, it.optString("ext"), auto)
                    }
                }
            }
        }
        read("subtitles", false)
        read("automatic_captions", true)
        return out
    }

    private fun chapters(o: JSONObject): List<YtChapter> {
        val a = o.optJSONArray("chapters") ?: return emptyList()
        return buildList {
            for (i in 0 until a.length()) {
                val c = a.optJSONObject(i) ?: continue
                add(YtChapter(c.optString("title").ifBlank { "Chapter ${i + 1}" }, c.optDouble("start_time", 0.0)))
            }
        }
    }

    // ------------------------------------------------------------------ quality choice

    /** Heights offered in the quality picker, highest first. */
    fun heights(v: YtResult.Video): List<Int> =
        v.formats.filter { it.hasVideo && it.height > 0 }.map { it.height }.distinct().sortedDescending()

    /**
     * Chooses a video (+ separate audio) stream for [maxHeight] (0 = best).
     * Prefers a video-only stream paired with the best audio, since that gives the highest quality.
     */
    fun plan(v: YtResult.Video, maxHeight: Int, preferAvc: Boolean): YtPlan {
        val videos = v.formats.filter { it.hasVideo }
        val capped = videos.filter { maxHeight <= 0 || it.height <= 0 || it.height <= maxHeight }
            .ifEmpty { videos }

        fun score(f: YtFormat): Double {
            var s = f.height * 1_000_000.0 + f.fps * 1_000 + f.tbr
            if (preferAvc && f.vcodec.startsWith("avc1")) s += 500_000.0
            return s
        }

        val bestVideo = capped.maxByOrNull(::score)
        if (bestVideo == null) {
            // Audio-only page (music sites, podcasts).
            val a = v.formats.filter { it.hasAudio }.maxByOrNull { it.abr + it.tbr }
                ?: v.formats.first()
            return YtPlan(a.url, null, a.headers, "Audio")
        }
        val label = buildString {
            append(if (bestVideo.height > 0) "${bestVideo.height}p" else "Auto")
            if (bestVideo.fps >= 40) append(bestVideo.fps.toInt())
        }
        if (bestVideo.hasAudio) return YtPlan(bestVideo.url, null, bestVideo.headers, label)

        val audio = v.formats.filter { it.hasAudio && !it.hasVideo }.maxByOrNull { it.abr + it.tbr }
        return YtPlan(bestVideo.url, audio?.url, bestVideo.headers, label)
    }
}
