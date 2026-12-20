package com.rahul.vidhub.player

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NavigateBefore
import androidx.compose.material.icons.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rahul.vidhub.data.AppDb
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.data.WatchProgress
import com.rahul.vidhub.mpv.LoadRequest
import com.rahul.vidhub.mpv.MpvChapter
import com.rahul.vidhub.mpv.MpvEngine
import com.rahul.vidhub.subs.SubStore
import com.rahul.vidhub.ui.GlassSheet
import com.rahul.vidhub.ui.UiSettings
import com.rahul.vidhub.ui.formatDuration
import com.rahul.vidhub.ui.glass
import com.rahul.vidhub.ui.glassSource
import com.rahul.vidhub.ui.rememberGlassState
import com.rahul.vidhub.ytdlp.YtDlp
import com.rahul.vidhub.ytdlp.YtEntry
import com.rahul.vidhub.ytdlp.YtResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

internal enum class PlayerSheet {
    More, Video, Audio, Subtitles, SubStyle, SubSearch, Playback, Chapters, Queue,
    Stats, Console, Quality, Search, Appearance, Info
}

private data class Hud(
    val text: String,
    val icon: ImageVector,
    val fraction: Float? = null,
    val id: Long = System.nanoTime()
)

private val ASPECTS = listOf("Fit", "Crop", "Stretch", "16:9", "4:3", "21:9", "1:1")

/** Applies one of the [ASPECTS] to mpv. */
internal fun applyAspect(engine: MpvEngine, index: Int) {
    engine.setBool("keepaspect", true)
    engine.setDouble("panscan", 0.0)
    engine.setString("video-aspect-override", "no")
    when (ASPECTS[index]) {
        "Crop" -> engine.setDouble("panscan", 1.0)
        "Stretch" -> engine.setBool("keepaspect", false)
        "16:9", "4:3", "21:9", "1:1" -> engine.setString("video-aspect-override", ASPECTS[index])
    }
}

@Composable
fun PlayerScreen(
    activity: ComponentActivity,
    settings: UiSettings,
    initialQueue: List<QueueItem>,
    startIndex: Int,
    fromStart: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDb.get(context).progress() }
    val subStore = remember { SubStore(context) }
    val prefs = remember { Prefs(context) }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val colors = MaterialTheme.colorScheme
    val glass = rememberGlassState()
    val inPip by PlayerState.inPip

    // ---- Engine ----
    var engineFailure by remember { mutableStateOf<String?>(null) }
    val engine = remember {
        MpvEngine(context).also {
            runCatching { it.start(softwareDecode = settings.decoderMode == 1, mpvConf = prefs.mpvConf) }
                .onFailure { e -> engineFailure = "libmpv failed to start: ${e.message ?: e.javaClass.simpleName}" }
        }
    }

    // ---- Queue + what is playing ----
    var queue by remember { mutableStateOf(initialQueue) }
    var index by remember { mutableIntStateOf(startIndex) }
    var title by remember { mutableStateOf(initialQueue.getOrNull(startIndex)?.title.orEmpty()) }
    var currentKey by remember { mutableStateOf(initialQueue.getOrNull(startIndex)?.source.orEmpty()) }
    var yt by remember { mutableStateOf<YtResult.Video?>(null) }
    var ytLabel by remember { mutableStateOf<String?>(null) }
    var ytHeight by remember { mutableIntStateOf(prefs.ytMaxHeight) }
    var resolving by remember { mutableStateOf(false) }
    var resolveError by remember { mutableStateOf<String?>(null) }
    var searchTitle by remember { mutableStateOf("Results") }
    var searchResults by remember { mutableStateOf<List<YtEntry>>(emptyList()) }

    // ---- UI state ----
    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var hud by remember { mutableStateOf<Hud?>(null) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    var aspectIndex by remember { mutableIntStateOf(0) }
    var statSections by remember { mutableStateOf<List<Pair<String, List<Pair<String, String>>>>>(emptyList()) }
    var sleepAtMs by remember { mutableStateOf<Long?>(null) }
    var sleepAtEnd by remember { mutableStateOf(false) }
    var boosting by remember { mutableStateOf(false) }
    var extraSubs by remember { mutableStateOf(subStore.list(currentKey)) }

    val seekStep = prefs.seekStep.coerceAtLeast(1)
    val chaptersShown: List<MpvChapter> = engine.chapters.ifEmpty {
        yt?.chapters?.map { MpvChapter(it.title, it.startSec) } ?: emptyList()
    }

    // ---- Progress ----
    fun saveProgress(finished: Boolean = false) {
        if (currentKey.isBlank() || engine.isLive) return
        val totalMs = (engine.duration * 1000).toLong()
        if (totalMs <= 0 || !engine.loaded) return
        val posMs = (engine.timePos * 1000).toLong().coerceIn(0L, totalMs)
        val watched = finished || posMs >= totalMs * 0.92
        val entry = WatchProgress(
            videoKey = currentKey,
            positionMs = if (watched) 0L else posMs,
            durationMs = totalMs,
            lastPlayed = System.currentTimeMillis(),
            watched = watched
        )
        CoroutineScope(Dispatchers.IO).launch { dao.upsert(entry) }
    }

    // ---- Loading ----
    suspend fun resumeFor(key: String, ignore: Boolean): Double {
        if (ignore) return 0.0
        val saved = dao.get(key) ?: return 0.0
        val ok = !saved.watched && saved.positionMs > 5_000 &&
            (saved.durationMs <= 0 || saved.positionMs < saved.durationMs * 0.95)
        return if (ok) saved.positionMs / 1000.0 else 0.0
    }

    suspend fun loadYt(v: YtResult.Video, height: Int, startSec: Double) {
        val plan = YtDlp.plan(v, height, prefs.ytPreferAvc)
        ytLabel = plan.label
        val langs = prefs.subLang.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val autoSubs = v.subs.filter { !it.auto && langs.any { l -> it.lang.lowercase().startsWith(l) } }
            .take(2).map { (it.name) to it.url }
        engine.load(
            LoadRequest(
                url = plan.videoUrl,
                startSec = startSec,
                title = v.title,
                audioUrl = plan.audioUrl,
                subtitleFiles = subStore.list(currentKey),
                subtitleUrls = autoSubs,
                headers = plan.headers
            )
        )
    }

    fun playIndex(i: Int, ignoreResume: Boolean = false) {
        val item = queue.getOrNull(i) ?: return
        saveProgress()
        index = i
        title = item.title
        currentKey = item.source
        extraSubs = subStore.list(item.source)
        yt = null
        ytLabel = null
        resolveError = null
        engine.error = null
        scope.launch {
            val src = item.source
            when {
                src.startsWith("content:") || src.startsWith("file:") -> {
                    val path = withContext(Dispatchers.IO) { engine.pathFor(Uri.parse(src)) }
                    engine.load(
                        LoadRequest(
                            url = path,
                            startSec = resumeFor(src, ignoreResume),
                            title = item.title,
                            subtitleFiles = subStore.list(src)
                        )
                    )
                }

                src.startsWith("ytsearch") -> {
                    resolving = true
                    try {
                        val r = YtDlp.resolve(context, src)
                        if (r is YtResult.Playlist) {
                            searchTitle = "Results for “${item.title}”"
                            searchResults = r.entries
                            sheet = PlayerSheet.Search
                        }
                    } catch (e: Exception) {
                        resolveError = e.message?.lines()?.lastOrNull { it.isNotBlank() } ?: "Search failed."
                    }
                    resolving = false
                }

                isDirectMediaLink(src) -> {
                    prefs.addRecentLink(src)
                    engine.load(LoadRequest(src, resumeFor(src, ignoreResume), item.title, subtitleFiles = subStore.list(src)))
                }

                else -> {
                    prefs.addRecentLink(src)
                    resolving = true
                    try {
                        when (val r = YtDlp.resolve(context, src)) {
                            is YtResult.Video -> {
                                yt = r
                                title = r.title
                                loadYt(r, ytHeight, resumeFor(src, ignoreResume))
                            }

                            is YtResult.Playlist -> {
                                if (r.entries.isEmpty()) {
                                    resolveError = "That playlist is empty."
                                } else {
                                    queue = r.entries.map { QueueItem(it.pageUrl, it.title) }
                                    searchTitle = r.title
                                    searchResults = r.entries
                                    sheet = PlayerSheet.Search
                                }
                            }
                        }
                    } catch (e: Exception) {
                        // Not a site yt-dlp knows: let mpv try the link directly.
                        val why = e.message?.lines()?.lastOrNull { it.isNotBlank() }
                        engine.load(LoadRequest(src, resumeFor(src, ignoreResume), item.title, subtitleFiles = subStore.list(src)))
                        resolveError = null
                        if (why != null) {
                            Toast.makeText(context, "yt-dlp: ${why.take(90)} — trying the link directly", Toast.LENGTH_LONG).show()
                        }
                    }
                    resolving = false
                }
            }
        }
    }

    fun changeQuality(height: Int) {
        val v = yt ?: return
        ytHeight = height
        prefs.ytMaxHeight = height
        val at = engine.timePos
        scope.launch { loadYt(v, height, at) }
    }

    fun playEntry(entry: YtEntry) {
        val list = if (searchResults.isNotEmpty()) searchResults else listOf(entry)
        queue = list.map { QueueItem(it.pageUrl, it.title) }
        playIndex(list.indexOf(entry).coerceAtLeast(0), ignoreResume = false)
    }

    fun nextItem() { if (index < queue.lastIndex) playIndex(index + 1) }
    fun prevItem() {
        if (engine.timePos > 5.0 || index == 0) engine.seekTo(0.0) else playIndex(index - 1)
    }

    // ---- Brightness / volume ----
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember {
        mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }
    var brightness by remember {
        mutableFloatStateOf(activity.window.attributes.screenBrightness.let { if (it < 0f) 0.5f else it })
    }
    fun adjustBrightness(delta: Float) {
        brightness = (brightness + delta).coerceIn(0.02f, 1f)
        activity.window.attributes = activity.window.attributes.apply { screenBrightness = brightness }
        hud = Hud("Brightness ${(brightness * 100).roundToInt()}%", Icons.Rounded.BrightnessMedium, brightness)
    }
    fun adjustVolume(delta: Float) {
        volume = (volume + delta).coerceIn(0f, 1f)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (volume * maxVolume).roundToInt(), 0)
        hud = Hud("Volume ${(volume * 100).roundToInt()}%", Icons.AutoMirrored.Rounded.VolumeUp, volume)
    }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun screenshot(mode: String) {
        scope.launch {
            val name = withContext(Dispatchers.IO) { engine.screenshot(mode) }
            toast(if (name != null) "Saved to Pictures/VidHub" else "No video frame to capture yet")
        }
    }

    // ---- Start / stop ----
    DisposableEffect(Unit) {
        PlayerState.autoPip = prefs.autoPip
        engine.onEof = {
            activity.runOnUiThread {
                saveProgress(finished = true)
                controlsVisible = true
                if (sleepAtEnd) {
                    sleepAtEnd = false
                    engine.pause()
                } else if (prefs.autoNext && index < queue.lastIndex) {
                    playIndex(index + 1)
                }
            }
        }
        if (engineFailure == null) {
            engine.setDouble("sub-scale", settings.subScale.toDouble())
            playIndex(index, ignoreResume = fromStart)
        }
        onDispose { }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                engine.pause()
                saveProgress()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            engine.onEof = null
            saveProgress()
            engine.destroy()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            if (!engine.paused) saveProgress()
        }
    }

    // Sleep timer
    LaunchedEffect(sleepAtMs) {
        val at = sleepAtMs ?: return@LaunchedEffect
        while (System.currentTimeMillis() < at) delay(1_000)
        engine.pause()
        sleepAtMs = null
        toast("Sleep timer: paused")
    }

    // Stats overlay / sheet refresh
    LaunchedEffect(settings.statsOverlay, sheet) {
        if (settings.statsOverlay || sheet == PlayerSheet.Stats) {
            while (true) {
                statSections = withContext(Dispatchers.IO) { engine.statSections() }
                delay(1000)
            }
        }
    }

    // Auto-hide controls
    LaunchedEffect(controlsVisible, engine.paused, sheet, interaction, engine.error) {
        if (controlsVisible && !engine.paused && sheet == null && engine.error == null) {
            delay(3_500)
            controlsVisible = false
        }
    }
    LaunchedEffect(hud) {
        if (hud != null) {
            delay(900)
            hud = null
        }
    }

    // ---- UI ----
    val scrim = Brush.verticalGradient(
        listOf(colors.scrim.copy(alpha = 0.45f), Color.Transparent, colors.scrim.copy(alpha = 0.55f))
    )
    val showUi = controlsVisible && !inPip
    val errorText = engineFailure ?: engine.error ?: resolveError

    CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            MpvSurface(engine, Modifier.fillMaxSize())

            // Gesture layer (also the glass backdrop; the video lives on its own surface layer below)
            Box(
                Modifier
                    .fillMaxSize()
                    .glassSource(glass)
                    .pointerInput(locked) {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                                interaction++
                            },
                            onDoubleTap = { offset ->
                                if (!locked && !engine.isLive) {
                                    if (offset.x < size.width / 2f) {
                                        engine.seekBy(-seekStep.toDouble())
                                        hud = Hud("−$seekStep s", Icons.Rounded.FastRewind)
                                    } else {
                                        engine.seekBy(seekStep.toDouble())
                                        hud = Hud("+$seekStep s", Icons.Rounded.FastForward)
                                    }
                                }
                            },
                            onLongPress = {
                                if (!locked) {
                                    boosting = true
                                    engine.setSpeed(2.0)
                                    hud = Hud("2× speed", Icons.Rounded.Speed)
                                }
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (boosting) {
                                    boosting = false
                                    engine.setSpeed(1.0)
                                }
                            }
                        )
                    }
                    .pointerInput(locked) {
                        if (locked) return@pointerInput
                        var leftSide = true
                        detectVerticalDragGestures(
                            onDragStart = { offset -> leftSide = offset.x < size.width / 2f },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val delta = -dragAmount / size.height * 1.3f
                                if (leftSide) adjustBrightness(delta) else adjustVolume(delta)
                            }
                        )
                    }
                    .pointerInput(locked) {
                        if (locked) return@pointerInput
                        var target = 0.0
                        detectHorizontalDragGestures(
                            onDragStart = { target = engine.timePos },
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                if (!engine.isLive) {
                                    target = (target + amount / size.width * 90.0)
                                        .coerceIn(0.0, max(engine.duration, 1.0))
                                    hud = Hud(formatDuration((target * 1000).toLong()), Icons.Rounded.FastForward)
                                }
                            },
                            onDragEnd = { if (!engine.isLive) engine.seekTo(target) }
                        )
                    }
            )

            if ((engine.pausedForCache || resolving) && !showUi && errorText == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }

            // mpv-style stats overlay
            if (settings.statsOverlay && statSections.isNotEmpty() && !inPip) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .displayCutoutPadding()
                        .padding(top = if (showUi) 96.dp else 12.dp, start = 12.dp)
                        .widthIn(max = 380.dp)
                        .glass(glass, RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = statSections.joinToString("\n\n") { (name, rows) ->
                            name.uppercase() + "\n" + rows.joinToString("\n") { "${it.first}: ${it.second}" }
                        },
                        color = colors.onSurface,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    )
                }
            }

            // Locked: only a small unlock button
            if (locked && !inPip) {
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.CenterStart).displayCutoutPadding().padding(16.dp)
                ) {
                    Box(Modifier.glass(glass, CircleShape)) {
                        IconButton(onClick = { locked = false; toast("Controls unlocked") }) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Unlock controls")
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showUi && !locked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(Modifier.fillMaxSize().background(scrim).displayCutoutPadding()) {
                    // Top bar
                    Row(
                        Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.glass(glass, CircleShape)) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .glass(glass, RoundedCornerShape(24.dp))
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                engine.mediaTitle.ifBlank { title },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                buildString {
                                    when {
                                        resolving -> append("Resolving with yt-dlp…")
                                        engine.isLive -> append("Live stream")
                                        yt != null -> append("yt-dlp · ${ytLabel ?: "auto"}")
                                        currentKey.startsWith("http") -> append("Streaming")
                                        else -> append("On this device")
                                    }
                                    if (queue.size > 1) append(" · ${index + 1}/${queue.size}")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Row(Modifier.glass(glass, RoundedCornerShape(28.dp))) {
                            IconButton(onClick = { sheet = PlayerSheet.Subtitles; interaction++ }) {
                                Icon(Icons.Rounded.Subtitles, contentDescription = "Subtitles")
                            }
                            IconButton(onClick = { sheet = PlayerSheet.Audio; interaction++ }) {
                                Icon(Icons.Rounded.Audiotrack, contentDescription = "Audio")
                            }
                            IconButton(onClick = { settings.statsOverlay = !settings.statsOverlay; interaction++ }) {
                                Icon(
                                    Icons.Rounded.QueryStats,
                                    contentDescription = "Stats",
                                    tint = if (settings.statsOverlay) colors.primary else colors.onSurface
                                )
                            }
                            IconButton(onClick = { sheet = PlayerSheet.More; interaction++ }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "All settings")
                            }
                        }
                    }

                    // Transport
                    Row(
                        Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (queue.size > 1) {
                            Box(Modifier.size(52.dp).glass(glass, CircleShape), contentAlignment = Alignment.Center) {
                                IconButton(onClick = { prevItem(); interaction++ }) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous")
                                }
                            }
                        }
                        if (!engine.isLive) {
                            Box(Modifier.size(60.dp).glass(glass, CircleShape), contentAlignment = Alignment.Center) {
                                IconButton(onClick = { engine.seekBy(-seekStep.toDouble()); interaction++ }) {
                                    Icon(Icons.Rounded.Replay10, contentDescription = "Back", modifier = Modifier.size(28.dp))
                                }
                            }
                        }
                        FilledIconButton(
                            onClick = {
                                interaction++
                                if (engine.eofReached) {
                                    engine.seekTo(0.0)
                                    engine.play()
                                } else {
                                    engine.togglePause()
                                }
                            },
                            modifier = Modifier.size(80.dp)
                        ) {
                            if ((engine.pausedForCache || resolving) && errorText == null) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(36.dp),
                                    strokeWidth = 3.dp,
                                    color = colors.onPrimary
                                )
                            } else {
                                Icon(
                                    when {
                                        engine.eofReached -> Icons.Rounded.Replay
                                        !engine.paused -> Icons.Rounded.Pause
                                        else -> Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = "Play or pause",
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                        if (!engine.isLive) {
                            Box(Modifier.size(60.dp).glass(glass, CircleShape), contentAlignment = Alignment.Center) {
                                IconButton(onClick = { engine.seekBy(seekStep.toDouble()); interaction++ }) {
                                    Icon(Icons.Rounded.Forward10, contentDescription = "Forward", modifier = Modifier.size(28.dp))
                                }
                            }
                        }
                        if (queue.size > 1) {
                            Box(Modifier.size(52.dp).glass(glass, CircleShape), contentAlignment = Alignment.Center) {
                                IconButton(onClick = { nextItem(); interaction++ }) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
                                }
                            }
                        }
                    }

                    // Bottom: seek bar + tools
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(12.dp)
                            .glass(glass, RoundedCornerShape(28.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        val total = max(engine.duration, 0.0)
                        val seekable = !engine.isLive && total > 0
                        val shown = dragging ?: engine.timePos.toFloat()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                formatDuration((shown * 1000).toLong()),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurface
                            )
                            Slider(
                                value = shown.coerceIn(0f, max(total.toFloat(), 1f)),
                                onValueChange = { dragging = it; interaction++ },
                                onValueChangeFinished = {
                                    dragging?.let { engine.seekTo(it.toDouble()) }
                                    dragging = null
                                },
                                valueRange = 0f..max(total.toFloat(), 1f),
                                enabled = seekable,
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            )
                            Text(
                                if (engine.isLive) "LIVE" else formatDuration((total * 1000).toLong()),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurface
                            )
                        }
                        val currentChapter = chaptersShown.lastOrNull { it.timeSec <= engine.timePos + 0.25 }
                        if (currentChapter != null) {
                            Text(
                                currentChapter.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = { sheet = PlayerSheet.Playback; interaction++ },
                                label = { Text(speedLabel(engine.speed)) },
                                leadingIcon = { Icon(Icons.Rounded.Speed, null, Modifier.size(18.dp)) }
                            )
                            AssistChip(
                                onClick = {
                                    aspectIndex = (aspectIndex + 1) % ASPECTS.size
                                    applyAspect(engine, aspectIndex)
                                    hud = Hud(ASPECTS[aspectIndex], Icons.Rounded.AspectRatio)
                                    interaction++
                                },
                                label = { Text(ASPECTS[aspectIndex]) },
                                leadingIcon = { Icon(Icons.Rounded.AspectRatio, null, Modifier.size(18.dp)) }
                            )
                            // A-B loop, done by mpv itself: A, then B, then clear
                            AssistChip(
                                onClick = {
                                    val a = engine.loopA
                                    val b = engine.loopB
                                    when {
                                        a == null -> { engine.loopSetA(); hud = Hud("Loop A set", Icons.Rounded.Repeat) }
                                        b == null -> { engine.loopSetB(); hud = Hud("Looping A–B", Icons.Rounded.Repeat) }
                                        else -> { engine.loopClear(); hud = Hud("Loop cleared", Icons.Rounded.Repeat) }
                                    }
                                    interaction++
                                },
                                enabled = !engine.isLive,
                                label = {
                                    val a = engine.loopA
                                    val b = engine.loopB
                                    Text(
                                        when {
                                            a == null -> "A–B"
                                            b == null -> "A ${formatDuration((a * 1000).toLong())}"
                                            else -> "${formatDuration((a * 1000).toLong())}–${formatDuration((b * 1000).toLong())}"
                                        }
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Repeat, null, Modifier.size(18.dp)) }
                            )
                            IconButton(onClick = { engine.frameBackStep(); interaction++ }) {
                                Icon(Icons.Rounded.NavigateBefore, contentDescription = "Previous frame")
                            }
                            IconButton(onClick = { engine.frameStep(); interaction++ }) {
                                Icon(Icons.Rounded.NavigateNext, contentDescription = "Next frame")
                            }
                            IconButton(onClick = {
                                engine.setLoopFile(!engine.loopFile)
                                hud = Hud(if (engine.loopFile) "Loop off" else "Loop on", Icons.Rounded.RepeatOne)
                                interaction++
                            }) {
                                Icon(
                                    Icons.Rounded.RepeatOne,
                                    contentDescription = "Loop file",
                                    tint = if (engine.loopFile) colors.primary else colors.onSurface
                                )
                            }
                            IconButton(onClick = { screenshot("video"); interaction++ }) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = "Screenshot")
                            }
                            IconButton(onClick = { locked = true; controlsVisible = false }) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = "Lock controls")
                            }
                            IconButton(onClick = {
                                activity.requestedOrientation = if (isLandscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                                interaction++
                            }) {
                                Icon(Icons.Rounded.ScreenRotation, contentDescription = "Rotate screen")
                            }
                        }
                    }
                }
            }

            // Gesture feedback pill
            hud?.let { h ->
                Column(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp)
                        .glass(glass, RoundedCornerShape(24.dp))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(h.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(h.text, style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
                    }
                    h.fraction?.let {
                        Spacer(Modifier.size(6.dp))
                        LinearProgressIndicator(progress = { it }, modifier = Modifier.widthIn(min = 120.dp))
                    }
                }
            }

            // Error card
            errorText?.let { message ->
                Surface(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 460.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = colors.errorContainer,
                    contentColor = colors.onErrorContainer
                ) {
                    Column(
                        Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, modifier = Modifier.size(36.dp))
                        Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = onBack) { Text("Back") }
                            OutlinedButton(onClick = { sheet = PlayerSheet.Console }) { Text("Log") }
                            if (engineFailure == null) {
                                Button(onClick = { playIndex(index) }) { Text("Retry") }
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- Sheets ----
    sheet?.let { current ->
        GlassSheet(onDismiss = { sheet = null }) {
            PlayerSheetContent(
                current = current,
                engine = engine,
                settings = settings,
                prefs = prefs,
                subStore = subStore,
                currentKey = currentKey,
                title = title,
                yt = yt,
                ytHeight = ytHeight,
                chapters = chaptersShown,
                queue = queue,
                index = index,
                searchTitle = searchTitle,
                searchResults = searchResults,
                statSections = statSections,
                aspectLabels = ASPECTS,
                aspectIndex = aspectIndex,
                sleepAtMs = sleepAtMs,
                sleepAtEnd = sleepAtEnd,
                onOpen = { sheet = it },
                onClose = { sheet = null },
                onAspect = { aspectIndex = it; applyAspect(engine, it) },
                onQuality = { changeQuality(it) },
                onPlayIndex = { playIndex(it) },
                onPlayEntry = { sheet = null; playEntry(it) },
                onSleep = { minutes, atEnd ->
                    sleepAtMs = minutes?.let { System.currentTimeMillis() + it * 60_000L }
                    sleepAtEnd = atEnd
                },
                onScreenshot = { screenshot(it) },
                onSubAdded = { path -> subStore.add(currentKey, path); extraSubs = subStore.list(currentKey); engine.addSubtitle(path); sheet = null },
                onPip = { (activity as? PlayerActivity)?.enterPip() },
                onLock = { locked = true; controlsVisible = false; sheet = null }
            )
        }
    }
}

internal fun speedLabel(s: Double): String =
    if (s == s.toInt().toDouble()) "${s.toInt()}×" else "${"%.2f".format(s).trimEnd('0').trimEnd('.')}×"
