package com.rahul.vidhub.player

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color as AColor
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.TextureView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.rahul.vidhub.R
import com.rahul.vidhub.data.AppDb
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.data.WatchProgress
import com.rahul.vidhub.subs.SUBTITLE_EXTENSIONS
import com.rahul.vidhub.subs.SubStore
import com.rahul.vidhub.subs.SubtitleFiles
import com.rahul.vidhub.subs.subtitleMime
import com.rahul.vidhub.ui.GlassSheet
import com.rahul.vidhub.ui.UiSettings
import com.rahul.vidhub.ui.displayNameFor
import com.rahul.vidhub.ui.formatDuration
import com.rahul.vidhub.ui.glass
import com.rahul.vidhub.ui.glassSource
import com.rahul.vidhub.ui.isWebUrl
import com.rahul.vidhub.ui.rememberGlassState
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

private enum class PlayerSheet { Subtitles, SubSearch, Audio, Speed, Settings, Info }

private data class Hud(
    val text: String,
    val icon: ImageVector,
    val fraction: Float? = null,
    val id: Long = System.nanoTime()
)

private val RESIZE_MODES = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Crop",
    AspectRatioFrameLayout.RESIZE_MODE_FILL to "Stretch"
)

private fun describeError(e: PlaybackException): String = when (e.errorCode) {
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
        "Couldn't reach the server. Check your connection and try again."

    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
        "The server refused this link. It may have expired or need a login."

    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
        "The video file wasn't found."

    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
        "This link isn't a playable video or stream. Use a direct video link (MP4, MKV, WebM, HLS or DASH)."

    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
        "This device can't decode this video format."

    else -> "Playback failed (${e.errorCodeName})."
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    activity: ComponentActivity,
    settings: UiSettings,
    uri: Uri,
    fileName: String,
    fromStart: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val key = remember(uri) { uri.toString() }
    val isWeb = remember(uri) { isWebUrl(uri) }
    val dao = remember { AppDb.get(context).progress() }
    val subStore = remember { SubStore(context) }
    val prefs = remember { Prefs(context) }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val colors = MaterialTheme.colorScheme

    val glass = rememberGlassState()
    val tweaks = remember { VideoTweaks() }
    val stats = remember { StatsCollector() }

    val exo = remember {
        // Hardware decoders first; FFmpeg is the fallback (or the first choice if the user picked that).
        val mode = if (settings.decoderMode == 1) {
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        } else {
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        }
        val renderers = NextRenderersFactory(context)
            .setExtensionRendererMode(mode)
            .setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderers)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .setHandleAudioBecomingNoisy(true)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .build()
    }

    var isPlaying by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var ended by remember { mutableStateOf(false) }
    var isLive by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var speed by remember { mutableFloatStateOf(1f) }
    var resizeIndex by remember { mutableIntStateOf(0) }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }
    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var hud by remember { mutableStateOf<Hud?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    var extraSubs by remember { mutableStateOf(subStore.list(key)) }
    var loopA by remember { mutableStateOf<Long?>(null) }
    var loopB by remember { mutableStateOf<Long?>(null) }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    var statSections by remember { mutableStateOf<List<StatSection>>(emptyList()) }

    // ---- Media item (with any subtitle files saved for this video) ----
    fun buildItem(subs: List<String>): MediaItem {
        val path = key.lowercase().substringBefore('?')
        val mime = when {
            isWeb && path.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
            isWeb && path.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
            else -> null
        }
        val language = prefs.subLang.substringBefore(',').trim().ifBlank { null }
        val configs = subs.mapIndexed { i, p ->
            MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(File(p)))
                .setMimeType(subtitleMime(p))
                .setLanguage(language)
                .setLabel("Subtitle ${i + 1}")
                .setSelectionFlags(if (i == subs.lastIndex) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }
        return MediaItem.Builder()
            .setUri(uri)
            .apply { if (mime != null) setMimeType(mime) }
            .setSubtitleConfigurations(configs)
            .build()
    }

    // ---- Progress saving ----
    fun saveProgress(finished: Boolean = false) {
        if (isLive) return
        val reported = exo.duration
        val total = if (reported != C.TIME_UNSET && reported > 0) reported else duration
        if (total <= 0) return
        val pos = exo.currentPosition.coerceIn(0L, total)
        val watched = finished || pos >= total * 0.92
        val entry = WatchProgress(
            videoKey = key,
            positionMs = if (watched) 0L else pos,
            durationMs = total,
            lastPlayed = System.currentTimeMillis(),
            watched = watched
        )
        // Not tied to the composition, so it still completes while the screen is closing.
        CoroutineScope(Dispatchers.IO).launch { dao.upsert(entry) }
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

    // ---- Subtitles ----
    fun attachSubtitle(path: String) {
        subStore.add(key, path)
        extraSubs = subStore.list(key)
        val pos = exo.currentPosition
        val wasPlaying = exo.playWhenReady
        exo.setMediaItem(buildItem(extraSubs), pos)
        exo.prepare()
        exo.playWhenReady = wasPlaying
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        sheet = null
        Toast.makeText(context, "Subtitles added", Toast.LENGTH_SHORT).show()
    }

    val pickSubtitle = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(picked)!!.use { it.readBytes() }
                        val ext = displayNameFor(context, picked).substringAfterLast('.', "").lowercase()
                            .takeIf { it in SUBTITLE_EXTENSIONS } ?: "srt"
                        SubtitleFiles.save(context, key, bytes, ext)
                    }.getOrNull()
                }
                if (path != null) {
                    attachSubtitle(path)
                } else {
                    Toast.makeText(context, "Couldn't read that subtitle file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ---- Listeners first, so decoder events are not missed ----
    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }

            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                ended = state == Player.STATE_ENDED
                if (state == Player.STATE_READY) errorText = null
                if (state == Player.STATE_ENDED) {
                    controlsVisible = true
                    saveProgress(finished = true)
                }
            }

            override fun onTracksChanged(t: Tracks) { tracks = t }

            override fun onPlayerError(error: PlaybackException) {
                errorText = describeError(error)
                controlsVisible = true
            }
        }
        exo.addListener(listener)
        exo.addAnalyticsListener(stats)
        onDispose {
            exo.removeListener(listener)
            exo.removeAnalyticsListener(stats)
        }
    }

    // ---- Player setup ----
    LaunchedEffect(Unit) {
        if (isWeb) prefs.addRecentLink(key)
        val saved = if (fromStart) null else dao.get(key)
        exo.setMediaItem(buildItem(extraSubs))
        val resumeAt = saved?.takeIf {
            !it.watched && it.positionMs > 5_000 &&
                (it.durationMs <= 0 || it.positionMs < it.durationMs * 0.95)
        }?.positionMs
        if (resumeAt != null) {
            exo.seekTo(resumeAt)
            Toast.makeText(context, "Resuming from ${formatDuration(resumeAt)}", Toast.LENGTH_SHORT).show()
        }
        exo.prepare()
        exo.playWhenReady = true
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                exo.pause()
                saveProgress()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            saveProgress()
            exo.release()
        }
    }

    // Position poll (+ A-B loop). Polls faster while a loop is active so it ends close to B.
    LaunchedEffect(exo) {
        while (true) {
            position = exo.currentPosition
            val d = exo.duration
            if (d != C.TIME_UNSET && d > 0) duration = d
            isLive = exo.isCurrentMediaItemLive
            val a = loopA
            val b = loopB
            if (a != null && b != null && position >= b) exo.seekTo(a)
            delay(if (a != null && b != null) 40L else 250L)
        }
    }
    LaunchedEffect(exo) {
        while (true) {
            delay(5_000)
            if (exo.isPlaying) saveProgress()
        }
    }

    // Stats refresh (overlay or info sheet open)
    LaunchedEffect(settings.statsOverlay, sheet) {
        if (settings.statsOverlay || sheet == PlayerSheet.Info) {
            var lastRendered = 0L
            var lastTime = SystemClock.elapsedRealtime()
            var fps = 0f
            while (true) {
                val counters = exo.videoDecoderCounters
                counters?.ensureUpdated()
                val now = SystemClock.elapsedRealtime()
                val rendered = counters?.renderedOutputBufferCount?.toLong() ?: 0L
                if (now - lastTime >= 1000) {
                    fps = (rendered - lastRendered) * 1000f / (now - lastTime)
                    lastRendered = rendered
                    lastTime = now
                }
                statSections = buildStats(exo, stats, fileName, isWeb, fps)
                delay(500)
            }
        }
    }

    // Keep the glass blur in step with the playing video while the panels are on screen.
    LaunchedEffect(settings.glass, controlsVisible, isPlaying, settings.statsOverlay) {
        if (settings.glass && isPlaying && (controlsVisible || settings.statsOverlay)) {
            while (true) {
                withFrameNanos { }
                glass.bump()
            }
        }
    }

    // Auto-hide controls
    LaunchedEffect(controlsVisible, isPlaying, sheet, interaction, errorText) {
        if (controlsVisible && isPlaying && sheet == null && errorText == null) {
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

    // Explicit content color: this activity has no Surface above it, so without this the text
    // and icons on the glass panels would fall back to black.
    CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            // The video and the gesture layer are the backdrop the glass panels blur.
            Box(Modifier.fillMaxSize().glassSource(glass)) {
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null) as PlayerView).apply {
                            player = exo
                            subtitleView?.apply {
                                setStyle(
                                    CaptionStyleCompat(
                                        AColor.WHITE, AColor.TRANSPARENT, AColor.TRANSPARENT,
                                        CaptionStyleCompat.EDGE_TYPE_OUTLINE, AColor.BLACK, null
                                    )
                                )
                                setBottomPaddingFraction(0.08f)
                            }
                            playerView = this
                        }
                    },
                    update = { pv ->
                        pv.resizeMode = RESIZE_MODES[resizeIndex].first
                        pv.subtitleView?.setFractionalTextSize(
                            SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * settings.subScale
                        )
                        (pv.videoSurfaceView as? TextureView)?.setLayerPaint(tweaks.paint())
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Tap = toggle controls, double tap = seek, vertical drag = brightness / volume
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    controlsVisible = !controlsVisible
                                    interaction++
                                },
                                onDoubleTap = { offset ->
                                    if (!isLive) {
                                        if (offset.x < size.width / 2f) {
                                            exo.seekBack()
                                            hud = Hud("−10 s", Icons.Rounded.FastRewind)
                                        } else {
                                            exo.seekForward()
                                            hud = Hud("+10 s", Icons.Rounded.FastForward)
                                        }
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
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
                )
            }

            if (buffering && !controlsVisible && errorText == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }

            // mpv-style stats overlay
            if (settings.statsOverlay && statSections.isNotEmpty()) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .displayCutoutPadding()
                        .padding(top = if (controlsVisible) 96.dp else 12.dp, start = 12.dp)
                        .widthIn(max = 380.dp)
                        .glass(glass, RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = statSections.joinToString("\n\n") { it.toText() },
                        color = colors.onSurface,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
            }

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(Modifier.fillMaxSize().background(scrim).displayCutoutPadding()) {
                    // Top: back + title + tool buttons, each a glass panel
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
                                fileName,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                when {
                                    isLive -> "Live stream"
                                    isWeb -> "Streaming · ${uri.host.orEmpty()}"
                                    else -> "On this device"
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
                                Icon(Icons.Rounded.Audiotrack, contentDescription = "Audio track")
                            }
                            IconButton(onClick = { settings.statsOverlay = !settings.statsOverlay; interaction++ }) {
                                Icon(
                                    Icons.Rounded.QueryStats,
                                    contentDescription = "Stats",
                                    tint = if (settings.statsOverlay) colors.primary else colors.onSurface
                                )
                            }
                            IconButton(onClick = { sheet = PlayerSheet.Settings; interaction++ }) {
                                Icon(Icons.Rounded.Tune, contentDescription = "Player settings")
                            }
                        }
                    }

                    // Center: transport controls
                    Row(
                        Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isLive) {
                            Box(Modifier.size(60.dp).glass(glass, CircleShape), contentAlignment = Alignment.Center) {
                                IconButton(onClick = { exo.seekBack(); interaction++ }) {
                                    Icon(Icons.Rounded.Replay10, contentDescription = "Back 10 seconds", modifier = Modifier.size(28.dp))
                                }
                            }
                        }
                        FilledIconButton(
                            onClick = {
                                interaction++
                                when {
                                    ended -> { exo.seekTo(0); exo.play() }
                                    isPlaying -> exo.pause()
                                    else -> exo.play()
                                }
                            },
                            modifier = Modifier.size(80.dp)
                        ) {
                            if (buffering && errorText == null) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(36.dp),
                                    strokeWidth = 3.dp,
                                    color = colors.onPrimary
                                )
                            } else {
                                Icon(
                                    when {
                                        ended -> Icons.Rounded.Replay
                                        isPlaying -> Icons.Rounded.Pause
                                        else -> Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                        if (!isLive) {
                            Box(Modifier.size(60.dp).glass(glass, CircleShape), contentAlignment = Alignment.Center) {
                                IconButton(onClick = { exo.seekForward(); interaction++ }) {
                                    Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", modifier = Modifier.size(28.dp))
                                }
                            }
                        }
                    }

                    // Bottom: seek bar + quick tools in one glass panel
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(12.dp)
                            .glass(glass, RoundedCornerShape(28.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        val seekable = !isLive && duration > 0
                        val shown = dragging ?: position.toFloat()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                formatDuration(shown.toLong()),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurface
                            )
                            Slider(
                                value = shown.coerceIn(0f, max(duration.toFloat(), 1f)),
                                onValueChange = { dragging = it; interaction++ },
                                onValueChangeFinished = {
                                    dragging?.let { exo.seekTo(it.toLong()) }
                                    dragging = null
                                },
                                valueRange = 0f..max(duration.toFloat(), 1f),
                                enabled = seekable,
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            )
                            Text(
                                if (isLive) "LIVE" else formatDuration(duration),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurface
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = { sheet = PlayerSheet.Speed; interaction++ },
                                label = { Text(speedLabel(speed)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            )
                            AssistChip(
                                onClick = {
                                    resizeIndex = (resizeIndex + 1) % RESIZE_MODES.size
                                    hud = Hud(RESIZE_MODES[resizeIndex].second, Icons.Rounded.AspectRatio)
                                    interaction++
                                },
                                label = { Text(RESIZE_MODES[resizeIndex].second) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.AspectRatio, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            )
                            // A-B loop: tap once for A, again for B, again to clear (like mpv's `l` key)
                            AssistChip(
                                onClick = {
                                    val a = loopA
                                    val b = loopB
                                    when {
                                        a == null -> {
                                            loopA = exo.currentPosition
                                            hud = Hud("Loop A set", Icons.Rounded.Repeat)
                                        }
                                        b == null -> {
                                            if (exo.currentPosition > a + 500) {
                                                loopB = exo.currentPosition
                                                hud = Hud("Looping A–B", Icons.Rounded.Repeat)
                                            }
                                        }
                                        else -> {
                                            loopA = null
                                            loopB = null
                                            hud = Hud("Loop cleared", Icons.Rounded.Repeat)
                                        }
                                    }
                                    interaction++
                                },
                                enabled = !isLive,
                                label = {
                                    val a = loopA
                                    val b = loopB
                                    Text(
                                        when {
                                            a == null -> "A–B"
                                            b == null -> "A ${formatDuration(a)}"
                                            else -> "${formatDuration(a)}–${formatDuration(b)}"
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            )
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = {
                                val msg = saveScreenshot(context, playerView, exo.videoSize)
                                Toast.makeText(context, msg ?: "No video frame to capture yet", Toast.LENGTH_SHORT).show()
                                interaction++
                            }) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = "Screenshot")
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
                        LinearProgressIndicator(
                            progress = { it },
                            modifier = Modifier.widthIn(min = 120.dp)
                        )
                    }
                }
            }

            // Playback error card (same M3 error colors as the rest of the app)
            errorText?.let { message ->
                Surface(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 420.dp),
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
                        Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = onBack) { Text("Back") }
                            Button(onClick = {
                                errorText = null
                                exo.prepare()
                                exo.playWhenReady = true
                            }) { Text("Retry") }
                        }
                    }
                }
            }
        }
    }

    // ---- Sheets (same glass sheet as the library) ----
    sheet?.let { current ->
        GlassSheet(onDismiss = { sheet = null }) {
            when (current) {
                PlayerSheet.Subtitles -> SubtitleMenu(
                    options = trackOptions(tracks, C.TRACK_TYPE_TEXT),
                    onOff = { exo.disableTrackType(C.TRACK_TYPE_TEXT); sheet = null },
                    onSelect = { exo.selectTrack(it); sheet = null },
                    onLoadLocal = { pickSubtitle.launch(arrayOf("*/*")) },
                    onSearchOnline = { sheet = PlayerSheet.SubSearch }
                )

                PlayerSheet.SubSearch -> SubtitleSearchSheet(
                    videoKey = key,
                    fileName = fileName,
                    videoUri = uri,
                    isWeb = isWeb,
                    prefs = prefs,
                    onDownloaded = { attachSubtitle(it) }
                )

                PlayerSheet.Audio -> AudioMenu(
                    options = trackOptions(tracks, C.TRACK_TYPE_AUDIO),
                    onSelect = { exo.selectTrack(it); sheet = null }
                )

                PlayerSheet.Speed -> SpeedMenu(
                    current = speed,
                    onSelect = {
                        speed = it
                        exo.setPlaybackSpeed(it)
                        sheet = null
                    }
                )

                PlayerSheet.Settings -> PlayerSettingsContent(
                    settings = settings,
                    tweaks = tweaks,
                    speed = speed,
                    onSpeed = {
                        speed = it
                        exo.setPlaybackSpeed(it)
                    },
                    loopA = loopA,
                    loopB = loopB,
                    onLoopA = { loopA = exo.currentPosition; loopB = null },
                    onLoopB = {
                        val a = loopA
                        if (a != null && exo.currentPosition > a + 500) loopB = exo.currentPosition
                    },
                    onLoopClear = { loopA = null; loopB = null },
                    resizeLabels = RESIZE_MODES.map { it.second },
                    resizeIndex = resizeIndex,
                    onResize = { resizeIndex = it },
                    onScreenshot = {
                        val msg = saveScreenshot(context, playerView, exo.videoSize)
                        Toast.makeText(context, msg ?: "No video frame to capture yet", Toast.LENGTH_SHORT).show()
                    },
                    onFullInfo = { sheet = PlayerSheet.Info }
                )

                PlayerSheet.Info -> PlayerInfoContent(sections = statSections, tracks = tracks)
            }
        }
    }
}
