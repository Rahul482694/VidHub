package com.rahul.vidhub.mpv

import dev.jdtech.mpv.MPVLib
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlin.jvm.JvmName
import java.security.KeyStore
import java.security.cert.X509Certificate

/*
 * ALL libmpv calls live in this file. If the libmpv AAR you resolve has a slightly different
 * package or method signature than the ones used here (see README), this is the only file to fix.
 */

data class MpvTrack(
    val id: Int,
    val type: String, // "video" | "audio" | "sub"
    val title: String?,
    val lang: String?,
    val codec: String?,
    val selected: Boolean,
    val isDefault: Boolean,
    val external: Boolean,
    val forced: Boolean,
    val width: Int,
    val height: Int,
    val channels: Int,
    val fps: Double,
    val sampleRate: Int,
    val bitrate: Long
) {
    val label: String
        get() = buildList {
            title?.takeIf { it.isNotBlank() }?.let { add(it) }
            lang?.takeIf { it.isNotBlank() }?.let { add(it.uppercase()) }
            codec?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (type == "video" && width > 0) add("${width}×$height")
            if (type == "audio" && channels > 0) add(channelName(channels))
            if (external) add("external")
            if (forced) add("forced")
            if (isDefault) add("default")
        }.joinToString(" · ").ifBlank { "Track $id" }
}

data class MpvChapter(val title: String, val timeSec: Double)

private fun channelName(n: Int) = when (n) {
    1 -> "mono"
    2 -> "stereo"
    6 -> "5.1"
    8 -> "7.1"
    else -> "${n}ch"
}

/** One thing to play. For yt-dlp results, [audioUrl] holds the separate audio stream. */
data class LoadRequest(
    val url: String,
    val startSec: Double = 0.0,
    val title: String? = null,
    val audioUrl: String? = null,
    val subtitleFiles: List<String> = emptyList(),
    val subtitleUrls: List<Pair<String, String>> = emptyList(), // (title, url)
    val headers: Map<String, String> = emptyMap()
)

class MpvEngine(context: Context) : MPVLib.EventObserver, MPVLib.LogObserver {

    private val app = context.applicationContext

    // ---- Observable state (Compose reads these directly) ----
    var paused by mutableStateOf(true); private set
    var timePos by mutableStateOf(0.0); private set
    var duration by mutableStateOf(0.0); private set
    var speed by mutableStateOf(1.0); private set
    var volume by mutableStateOf(100.0); private set
    var muted by mutableStateOf(false); private set
    var pausedForCache by mutableStateOf(false); private set
    var eofReached by mutableStateOf(false); private set
    var seekable by mutableStateOf(true); private set
    var loaded by mutableStateOf(false); private set
    var mediaTitle by mutableStateOf(""); private set
    var loopFile by mutableStateOf(false); private set
    var loopA by mutableStateOf<Double?>(null); private set
    var loopB by mutableStateOf<Double?>(null); private set
    var tracks by mutableStateOf<List<MpvTrack>>(emptyList()); private set
    var chapters by mutableStateOf<List<MpvChapter>>(emptyList()); private set
    var error by mutableStateOf<String?>(null)
    var logLines by mutableStateOf<List<String>>(emptyList()); private set

    /** Fired on the mpv thread when a file reached EOF (keep-open pauses on the last frame). */
    var onEof: (() -> Unit)? = null

    private var created = false
    private var surfaceReady = false
    private var hadFile = false
    private var pending: LoadRequest? = null
    private var afterLoad: List<Array<String>> = emptyList()
    private var lastError: String? = null
    private val configDir = File(app.filesDir, "mpv")
    private val logFile = File(app.cacheDir, "mpv.log")
    private var starting = false

    fun hwdecFor(decoder: Int) = when (decoder) {
        1 -> "no"
        2 -> "mediacodec,mediacodec-copy"
        else -> "mediacodec-copy"
    }

    /** Last lines of mpv's own log file; shows the real reason when a file fails. */
    fun logTail(lines: Int = 40): List<String> = runCatching {
        logFile.readLines().takeLast(lines)
    }.getOrDefault(emptyList())

    /** True when mpv has a working video output for the current file. */
    fun videoOutputOk(): Boolean = getBool("vo-configured", true)
    fun hasVideoTrack(): Boolean = tracks.any { it.type == "video" && it.selected }

    val isLive: Boolean get() = loaded && duration <= 0.0

    // ------------------------------------------------------------------ lifecycle

    /** decoder: 0 = MediaCodec copy (most reliable), 1 = software, 2 = MediaCodec direct (fastest, can show black on some phones). */
    fun start(decoder: Int, mpvConf: String) {
        if (created) return
        configDir.mkdirs()
        File(configDir, "mpv.conf").writeText(mpvConf)
        val fonts = File(configDir, "fonts").apply { mkdirs() }
        copySystemFont(fonts)
        val ca = CaBundle.ensure(app)

        MPVLib.create(app)
        opt("log-file", logFile.path)
        opt("msg-level", "all=info")
        opt("config", "yes")
        opt("config-dir", configDir.path)
        opt("gpu-shader-cache-dir", File(app.cacheDir, "shaders").apply { mkdirs() }.path)
        opt("icc-cache-dir", File(app.cacheDir, "icc").apply { mkdirs() }.path)

        // Video / audio output. (Values follow upstream mpv-android; user mpv.conf can override them.)
        opt("vo", "gpu")
        opt("gpu-context", "android")
        opt("opengl-es", "yes")
        opt("hwdec", hwdecFor(decoder))
        opt("hwdec-codecs", "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1")
        opt("ao", "audiotrack,opensles")

        // Network
        opt("user-agent", DEFAULT_UA)
        if (ca != null) {
            opt("tls-verify", "yes")
            opt("tls-ca-file", ca.path)
        }
        opt("network-timeout", "30")
        opt("cache", "yes")
        opt("demuxer-max-bytes", "96MiB")
        opt("demuxer-max-back-bytes", "48MiB")
        opt("cache-secs", "90")

        // Behaviour: we draw our own UI, so no mpv OSD / OSC; keep the last frame at EOF.
        opt("osd-level", "0")
        opt("keep-open", "yes")
        opt("idle", "yes")
        opt("input-default-bindings", "no")
        opt("volume-max", "200")
        opt("sub-fonts-dir", fonts.path)
        opt("osd-fonts-dir", fonts.path)
        opt("sub-auto", "fuzzy")
        opt("screenshot-format", "png")

        MPVLib.init()
        opt("force-window", "no")

        MPVLib.addObserver(this)
        MPVLib.addLogObserver(this)
        for ((p, f) in OBSERVED) MPVLib.observeProperty(p, f)
        created = true
    }

    fun destroy() {
        if (!created) return
        created = false
        runCatching { MPVLib.removeObserver(this) }
        runCatching { MPVLib.removeLogObserver(this) }
        runCatching { MPVLib.destroy() }
    }

    // ------------------------------------------------------------------ surface

    fun surfaceCreated(surface: android.view.Surface) {
        if (!created) return
        MPVLib.attachSurface(surface)
        surfaceReady = true
        opt("force-window", "yes")
        val p = pending
        if (p != null) {
            pending = null
            doLoad(p)
        } else if (hadFile) {
            MPVLib.setPropertyString("vo", "gpu")
        }
    }

    fun surfaceChanged(width: Int, height: Int) {
        if (!created) return
        MPVLib.setPropertyString("android-surface-size", "${width}x$height")
    }

    fun surfaceDestroyed() {
        if (!created) return
        surfaceReady = false
        MPVLib.setPropertyString("vo", "null")
        opt("force-window", "no")
        MPVLib.detachSurface()
    }

    // ------------------------------------------------------------------ loading

    fun load(req: LoadRequest) {
        error = null
        lastError = null
        if (!created) return
        if (surfaceReady) doLoad(req) else pending = req
    }

    private fun doLoad(req: LoadRequest) {
        hadFile = true
        starting = false
        loaded = false
        eofReached = false
        tracks = emptyList()
        chapters = emptyList()
        MPVLib.setPropertyBoolean("pause", false)

        // HTTP headers from yt-dlp. mpv lists use "%len%value" to protect commas inside values.
        val ua = req.headers.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value
        MPVLib.setPropertyString("user-agent", ua ?: DEFAULT_UA)
        val fields = req.headers.entries
            .filter {
                !it.key.equals("User-Agent", true) &&
                    !it.key.equals("Accept-Encoding", true) &&
                    it.value.isNotBlank()
            }
            .joinToString(",") { val h = "${it.key}: ${it.value}"; "%${h.length}%$h" }
        MPVLib.setPropertyString("http-header-fields", fields)

        MPVLib.setPropertyString("force-media-title", req.title ?: "")
        MPVLib.setPropertyString("start", if (req.startSec > 1.0) "%.3f".format(req.startSec) else "none")

        val extra = mutableListOf<Array<String>>()
        req.audioUrl?.let { extra += arrayOf("audio-add", it, "select", "Audio") }
        req.subtitleFiles.forEachIndexed { i, f ->
            extra += arrayOf("sub-add", f, if (i == req.subtitleFiles.lastIndex) "select" else "auto")
        }
        req.subtitleUrls.forEach { (t, u) -> extra += arrayOf("sub-add", u, "auto", t) }
        afterLoad = extra

        cmd("loadfile", req.url, "replace")
    }

    /** Turns a content:// or file:// Uri into something mpv can open. */
    fun pathFor(uri: Uri): String = when (uri.scheme) {
        "content" -> runCatching {
            // A real file path is the most reliable for mpv; fall back to a file descriptor.
            val real = app.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            if (real != null && File(real).canRead()) return real
            val pfd = app.contentResolver.openFileDescriptor(uri, "r")!!
            "fd://${pfd.detachFd()}"
        }.getOrDefault(uri.toString())
        "file" -> uri.path ?: uri.toString()
        else -> uri.toString()
    }

    fun stop() { if (created) cmd("stop") }

    // ------------------------------------------------------------------ controls

    fun play() { setBool("pause", false) }
    fun pause() { setBool("pause", true) }
    fun togglePause() { cmd("cycle", "pause") }
    fun seekBy(sec: Double) { cmd("seek", sec.toString(), "relative+exact") }
    fun seekTo(sec: Double) { cmd("seek", sec.toString(), "absolute+exact") }
    fun seekFast(sec: Double) { cmd("seek", sec.toString(), "absolute+keyframes") }
    fun frameStep() { cmd("frame-step") }
    fun frameBackStep() { cmd("frame-back-step") }
    fun nextChapter() { cmd("add", "chapter", "1") }
    fun prevChapter() { cmd("add", "chapter", "-1") }
    // JvmName keeps the JVM method name clear of the `speed` property setter.
    @JvmName("applySpeed")
    fun setSpeed(v: Double) { MPVLib.setPropertyDouble("speed", v) }
    @JvmName("applyVolume")
    fun setVolume(v: Double) { MPVLib.setPropertyDouble("volume", v.coerceIn(0.0, 200.0)) }
    fun toggleMute() { cmd("cycle", "mute") }
    @JvmName("applyLoopFile")
    fun setLoopFile(on: Boolean) { MPVLib.setPropertyString("loop-file", if (on) "inf" else "no") }

    fun loopSetA() { cmd("set", "ab-loop-a", "%.3f".format(timePos)) }
    fun loopSetB() { cmd("set", "ab-loop-b", "%.3f".format(timePos)) }
    fun loopClear() { cmd("set", "ab-loop-a", "no"); cmd("set", "ab-loop-b", "no") }

    fun selectAudio(id: Int?) { MPVLib.setPropertyString("aid", id?.toString() ?: "no"); refreshTracks() }
    fun selectSub(id: Int?) { MPVLib.setPropertyString("sid", id?.toString() ?: "no"); refreshTracks() }
    fun selectSecondarySub(id: Int?) { MPVLib.setPropertyString("secondary-sid", id?.toString() ?: "no") }
    fun selectVideo(id: Int?) { MPVLib.setPropertyString("vid", id?.toString() ?: "no"); refreshTracks() }
    fun addSubtitle(pathOrUrl: String, title: String? = null) {
        if (title != null) cmd("sub-add", pathOrUrl, "select", title) else cmd("sub-add", pathOrUrl, "select")
        refreshTracks()
    }
    fun addAudio(pathOrUrl: String) { cmd("audio-add", pathOrUrl, "select"); refreshTracks() }
    fun removeTrack(type: String) { cmd(if (type == "sub") "sub-remove" else "audio-remove"); refreshTracks() }
    fun reloadSubs() { cmd("sub-reload") }

    // ------------------------------------------------------------------ properties for the settings UI

    fun getString(name: String): String? = runCatching { MPVLib.getPropertyString(name) }.getOrNull()
    fun getDouble(name: String, fallback: Double): Double =
        runCatching { MPVLib.getPropertyDouble(name) }.getOrNull() ?: fallback
    fun getInt(name: String, fallback: Int): Int =
        runCatching { MPVLib.getPropertyInt(name) }.getOrNull() ?: fallback
    fun getBool(name: String, fallback: Boolean): Boolean =
        runCatching { MPVLib.getPropertyBoolean(name) }.getOrNull() ?: fallback

    fun setString(name: String, value: String) { runCatching { MPVLib.setPropertyString(name, value) } }
    fun setDouble(name: String, value: Double) { runCatching { MPVLib.setPropertyDouble(name, value) } }
    fun setInt(name: String, value: Int) { runCatching { MPVLib.setPropertyInt(name, value) } }
    fun setBool(name: String, value: Boolean) { runCatching { MPVLib.setPropertyBoolean(name, value) } }

    fun cmd(vararg args: String) {
        if (!created) return
        runCatching { MPVLib.command(arrayOf(*args)) }
            .onFailure { addLog("command failed: ${args.joinToString(" ")} (${it.message})") }
    }

    /** Applies "key=value" lines from an mpv.conf live (for the editor's Save button). */
    fun applyConf(text: String) {
        text.lines().map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("[") && !it.startsWith("profile") }
            .forEach { line ->
                val k = line.substringBefore('=').trim()
                val v = if ('=' in line) line.substringAfter('=').trim() else "yes"
                if (k.isNotEmpty()) setString(k.removePrefix("--"), v)
            }
    }

    /** Console: "set brightness 20", "get video-codec", "cycle pause", or any raw mpv command. */
    fun runConsole(line: String): String {
        val t = tokenize(line.trim())
        if (t.isEmpty()) return ""
        return when (t[0]) {
            "get" -> if (t.size >= 2) "${t[1]} = ${getString(t[1]) ?: "(unavailable)"}" else "usage: get <property>"
            "set" -> {
                if (t.size >= 3) { setString(t[1], t.drop(2).joinToString(" ")); "${t[1]} = ${getString(t[1]) ?: "?"}" }
                else "usage: set <property> <value>"
            }
            else -> { cmd(*t.toTypedArray()); "ok" }
        }
    }

    private fun tokenize(s: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var quote: Char? = null
        for (c in s) {
            when {
                quote != null -> if (c == quote) quote = null else cur.append(c)
                c == '"' || c == '\'' -> quote = c
                c.isWhitespace() -> if (cur.isNotEmpty()) { out += cur.toString(); cur.clear() }
                else -> cur.append(c)
            }
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }

    // ------------------------------------------------------------------ screenshots

    /** mode: "video" (no subs or OSD), "subtitles", or "window". Saves to Pictures/VidHub. */
    fun screenshot(mode: String): String? {
        if (!created || !loaded) return null
        val tmp = File(app.cacheDir, "shot_${System.currentTimeMillis()}.png")
        return runCatching {
            MPVLib.command(arrayOf("screenshot-to-file", tmp.path, mode))
            if (!tmp.exists() || tmp.length() == 0L) return null
            val name = "VidHub_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= 29) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/VidHub")
                }
            }
            val uri = app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            app.contentResolver.openOutputStream(uri)?.use { out -> tmp.inputStream().use { it.copyTo(out) } }
            name
        }.getOrNull().also { tmp.delete() }
    }

    // ------------------------------------------------------------------ stats (like mpv's stats.lua)

    fun statSections(): List<Pair<String, List<Pair<String, String>>>> {
        fun rows(vararg pairs: Pair<String, String>): List<Pair<String, String>> =
            pairs.mapNotNull { (label, prop) ->
                val v = getString(prop)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                label to v
            }

        val video = rows(
            "Codec" to "video-codec",
            "Format" to "video-format",
            "Hardware decoder" to "hwdec-current",
            "Size" to "video-params/w",
            "Height" to "video-params/h",
            "Display size" to "dwidth",
            "Pixel format" to "video-params/pixelformat",
            "HW pixel format" to "video-params/hw-pixelformat",
            "Color matrix" to "video-params/colormatrix",
            "Color levels" to "video-params/colorlevels",
            "Primaries" to "video-params/primaries",
            "Transfer (gamma)" to "video-params/gamma",
            "Peak (nits)" to "video-params/sig-peak",
            "Aspect" to "video-params/aspect",
            "Rotation" to "video-params/rotate",
            "Container FPS" to "container-fps",
            "Estimated FPS" to "estimated-vf-fps",
            "Bitrate (bps)" to "video-bitrate",
            "Dropped (decoder)" to "decoder-frame-drop-count",
            "Dropped (output)" to "frame-drop-count",
            "Delayed frames" to "vo-delayed-frame-count",
            "A/V sync (s)" to "avsync",
            "Video output" to "current-vo",
            "GPU context" to "current-gpu-context"
        )
        val audio = rows(
            "Codec" to "audio-codec",
            "Codec name" to "audio-codec-name",
            "Format" to "audio-params/format",
            "Sample rate (Hz)" to "audio-params/samplerate",
            "Channels" to "audio-params/hr-channels",
            "Bitrate (bps)" to "audio-bitrate",
            "Audio output" to "current-ao",
            "Output device" to "audio-device"
        )
        val source = rows(
            "Title" to "media-title",
            "Path" to "path",
            "Container" to "file-format",
            "Size (bytes)" to "file-size",
            "Duration (s)" to "duration",
            "Chapters" to "chapter-list/count",
            "Seekable" to "seekable",
            "Cache ahead (s)" to "demuxer-cache-duration",
            "Cache speed (B/s)" to "cache-speed",
            "Paused for cache" to "paused-for-cache"
        )
        val about = rows(
            "mpv" to "mpv-version",
            "FFmpeg" to "ffmpeg-version"
        )
        return listOf("Video" to video, "Audio" to audio, "File and cache" to source, "Engine" to about)
            .filter { it.second.isNotEmpty() }
    }

    // ------------------------------------------------------------------ observers

    override fun eventProperty(property: String) {
        when (property) {
            "time-pos" -> timePos = 0.0
            "duration" -> duration = 0.0
            "ab-loop-a" -> loopA = null
            "ab-loop-b" -> loopB = null
            "media-title" -> mediaTitle = ""
        }
    }

    override fun eventProperty(property: String, value: Long) {
        when (property) {
            "track-list/count" -> refreshTracks()
            "chapter-list/count" -> refreshChapters()
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        when (property) {
            "pause" -> paused = value
            "mute" -> muted = value
            "paused-for-cache" -> pausedForCache = value
            "seekable" -> seekable = value
            "eof-reached" -> {
                eofReached = value
                if (value) onEof?.invoke()
            }
        }
    }

    override fun eventProperty(property: String, value: String) {
        when (property) {
            "media-title" -> mediaTitle = value
            "loop-file" -> loopFile = value != "no"
            "aid", "sid", "vid" -> refreshTracks()
        }
    }

    override fun eventProperty(property: String, value: Double) {
        when (property) {
            "time-pos" -> timePos = value
            "duration" -> duration = value
            "speed" -> speed = value
            "volume" -> volume = value
            "ab-loop-a" -> loopA = value
            "ab-loop-b" -> loopB = value
        }
    }

    override fun event(eventId: Int) {
        when (eventId) {
            EVENT_START_FILE -> { starting = true; loaded = false; lastError = null }
            EVENT_FILE_LOADED -> {
                loaded = true
                error = null
                MPVLib.setPropertyString("start", "none")
                refreshTracks()
                refreshChapters()
                afterLoad.forEach { runCatching { MPVLib.command(it) } }
                afterLoad = emptyList()
                refreshTracks()
            }
            EVENT_END_FILE -> {
                // Without FILE_LOADED first, the file never opened: that is an error.
                // END_FILE of the previous file arrives before START_FILE of the next; ignore that one.
                if (starting && !loaded) {
                    val hints = logTail(60).filter { l ->
                        l.contains("[e]") || l.contains("fail", true) || l.contains("error", true) ||
                            l.contains("cannot", true) || l.contains("can't", true)
                    }.takeLast(3)
                    error = buildString {
                        append(lastError ?: "mpv could not open this file.")
                        hints.forEach { append("\n").append(it.take(160)) }
                    }
                }
            }
        }
    }

    override fun logMessage(prefix: String, level: Int, text: String) {
        if (level <= 20) lastError = "$prefix: ${text.trim()}"
        addLog("[$prefix] ${text.trim()}")
    }

    private fun addLog(line: String) {
        logLines = (logLines + line).takeLast(300)
    }

    private fun refreshTracks() {
        if (!created) return
        val count = getInt("track-list/count", 0)
        tracks = (0 until count).mapNotNull { i ->
            val type = getString("track-list/$i/type") ?: return@mapNotNull null
            val id = getInt("track-list/$i/id", -1)
            if (id < 0) return@mapNotNull null
            MpvTrack(
                id = id,
                type = type,
                title = getString("track-list/$i/title"),
                lang = getString("track-list/$i/lang"),
                codec = getString("track-list/$i/codec"),
                selected = getBool("track-list/$i/selected", false),
                isDefault = getBool("track-list/$i/default", false),
                external = getBool("track-list/$i/external", false),
                forced = getBool("track-list/$i/forced", false),
                width = getInt("track-list/$i/demux-w", 0),
                height = getInt("track-list/$i/demux-h", 0),
                channels = getInt("track-list/$i/demux-channel-count", 0),
                fps = getDouble("track-list/$i/demux-fps", 0.0),
                sampleRate = getInt("track-list/$i/demux-samplerate", 0),
                bitrate = getDouble("track-list/$i/demux-bitrate", 0.0).toLong()
            )
        }
    }

    private fun refreshChapters() {
        if (!created) return
        val count = getInt("chapter-list/count", 0)
        chapters = (0 until count).map { i ->
            MpvChapter(
                title = getString("chapter-list/$i/title")?.takeIf { it.isNotBlank() } ?: "Chapter ${i + 1}",
                timeSec = getDouble("chapter-list/$i/time", 0.0)
            )
        }
    }

    private fun opt(name: String, value: String) {
        runCatching { MPVLib.setOptionString(name, value) }
    }

    private fun copySystemFont(dir: File) {
        val target = File(dir, "subfont.ttf")
        if (target.exists()) return
        val candidates = listOf(
            "/system/fonts/Roboto-Regular.ttf",
            "/system/fonts/RobotoStatic-Regular.ttf",
            "/system/fonts/NotoSans-Regular.ttf",
            "/system/fonts/DroidSans.ttf"
        )
        val src = candidates.map(::File).firstOrNull { it.exists() }
            ?: File("/system/fonts").listFiles { f -> f.name.endsWith(".ttf") }?.firstOrNull()
        runCatching { src?.copyTo(target, overwrite = true) }
    }

    companion object {
        const val DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/124.0 Mobile Safari/537.36"

        // mpv event ids and property formats (from mpv's client.h)
        private const val EVENT_START_FILE = 6
        private const val EVENT_END_FILE = 7
        private const val EVENT_FILE_LOADED = 8
        private const val FMT_STRING = 1
        private const val FMT_FLAG = 3
        private const val FMT_INT64 = 4
        private const val FMT_DOUBLE = 5

        private val OBSERVED = listOf(
            "time-pos" to FMT_DOUBLE,
            "duration" to FMT_DOUBLE,
            "speed" to FMT_DOUBLE,
            "volume" to FMT_DOUBLE,
            "ab-loop-a" to FMT_DOUBLE,
            "ab-loop-b" to FMT_DOUBLE,
            "pause" to FMT_FLAG,
            "mute" to FMT_FLAG,
            "paused-for-cache" to FMT_FLAG,
            "seekable" to FMT_FLAG,
            "eof-reached" to FMT_FLAG,
            "track-list/count" to FMT_INT64,
            "chapter-list/count" to FMT_INT64,
            "media-title" to FMT_STRING,
            "loop-file" to FMT_STRING,
            "aid" to FMT_STRING,
            "sid" to FMT_STRING,
            "vid" to FMT_STRING
        )
    }
}

/** Builds a PEM CA bundle from Android's own trust store, so mpv/FFmpeg can verify https. */
object CaBundle {
    fun ensure(context: Context): File? {
        val file = File(context.filesDir, "cacert.pem")
        if (file.exists() && file.length() > 1000) return file
        return runCatching {
            val ks = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
            val sb = StringBuilder()
            for (alias in ks.aliases()) {
                val cert = ks.getCertificate(alias) as? X509Certificate ?: continue
                sb.append("-----BEGIN CERTIFICATE-----\n")
                sb.append(Base64.encodeToString(cert.encoded, Base64.NO_WRAP).chunked(64).joinToString("\n"))
                sb.append("\n-----END CERTIFICATE-----\n")
            }
            file.writeText(sb.toString())
            file
        }.getOrNull()
    }
}
