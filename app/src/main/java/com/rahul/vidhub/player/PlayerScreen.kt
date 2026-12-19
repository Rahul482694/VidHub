package com.rahul.vidhub.player

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color as AColor
import android.media.AudioManager
import android.net.Uri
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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.rahul.vidhub.data.AppDb
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.data.WatchProgress
import com.rahul.vidhub.subs.SUBTITLE_EXTENSIONS
import com.rahul.vidhub.subs.SubStore
import com.rahul.vidhub.subs.SubtitleFiles
import com.rahul.vidhub.subs.subtitleMime
import com.rahul.vidhub.ui.displayNameFor
import com.rahul.vidhub.ui.formatDuration
import com.rahul.vidhub.ui.isWebUrl
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

private enum class PlayerSheet { Subtitles, SubSearch, Audio, Speed }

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

@OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)
@Composable
fun PlayerScreen(
    activity: ComponentActivity,
    uri: Uri,
    fileName: String,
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val exo = remember {
        ExoPlayer.Builder(context)
            // Software (FFmpeg) decoders come after the hardware ones, so AC3, EAC3, DTS
            // and TrueHD audio in MKV files plays instead of going silent.
            .setRenderersFactory(
                NextRenderersFactory(context)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            )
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

    // ---- Player setup ----
    LaunchedEffect(Unit) {
        if (isWeb) prefs.addRecentLink(key)
        val saved = dao.get(key)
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
        onDispose { exo.removeListener(listener) }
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

    // Position poll + periodic save
    LaunchedEffect(exo) {
        while (true) {
            position = exo.currentPosition
            val d = exo.duration
            if (d != C.TIME_UNSET && d > 0) duration = d
            isLive = exo.isCurrentMediaItemLive
            delay(250)
        }
    }
    LaunchedEffect(exo) {
        while (true) {
            delay(5_000)
            if (exo.isPlaying) saveProgress()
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
    val colors = MaterialTheme.colorScheme
    val panelColor = colors.surfaceContainer.copy(alpha = 0.92f)
    val scrim = Brush.verticalGradient(
        listOf(colors.scrim.copy(alpha = 0.55f), Color.Transparent, colors.scrim.copy(alpha = 0.65f))
    )

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exo
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    subtitleView?.apply {
                        setStyle(
                            CaptionStyleCompat(
                                AColor.WHITE, AColor.TRANSPARENT, AColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_OUTLINE, AColor.BLACK, null
                            )
                        )
                        setBottomPaddingFraction(0.08f)
                    }
                }
            },
            update = { it.resizeMode = RESIZE_MODES[resizeIndex].first },
            modifier = Modifier.fillMaxSize()
        )

        // Gesture layer: tap = toggle controls, double tap = seek, vertical drag = brightness / volume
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

        if (buffering && !controlsVisible && errorText == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(Modifier.fillMaxSize().background(scrim).displayCutoutPadding()) {
                // Top: back + title + track buttons, as floating tonal panels
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(shape = CircleShape, color = panelColor) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = panelColor,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(
                                fileName,
                                style = MaterialTheme.typography.titleMedium,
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
                    }
                    Surface(shape = RoundedCornerShape(28.dp), color = panelColor) {
                        Row {
                            IconButton(onClick = { sheet = PlayerSheet.Subtitles; interaction++ }) {
                                Icon(Icons.Rounded.Subtitles, contentDescription = "Subtitles")
                            }
                            IconButton(onClick = { sheet = PlayerSheet.Audio; interaction++ }) {
                                Icon(Icons.Rounded.Audiotrack, contentDescription = "Audio track")
                            }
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
                        FilledTonalIconButton(
                            onClick = { exo.seekBack(); interaction++ },
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Back 10 seconds", modifier = Modifier.size(28.dp))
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
                        FilledTonalIconButton(
                            onClick = { exo.seekForward(); interaction++ },
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", modifier = Modifier.size(28.dp))
                        }
                    }
                }

                // Bottom: seek bar + quick settings in one floating panel
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = panelColor
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        val seekable = !isLive && duration > 0
                        val shown = dragging ?: position.toFloat()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                formatDuration(shown.toLong()),
                                style = MaterialTheme.typography.labelLarge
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
                                style = MaterialTheme.typography.labelLarge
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
                            Spacer(Modifier.weight(1f))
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
        }

        // Gesture feedback pill
        hud?.let { h ->
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 56.dp),
                shape = RoundedCornerShape(24.dp),
                color = panelColor
            ) {
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(h.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(h.text, style = MaterialTheme.typography.labelLarge)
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

    // ---- Bottom sheets (same ModalBottomSheet styling as the library) ----
    sheet?.let { current ->
        ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = sheetState) {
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
            }
        }
    }
}
