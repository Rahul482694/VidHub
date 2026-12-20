package com.rahul.vidhub.player

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.mpv.MpvChapter
import com.rahul.vidhub.mpv.MpvEngine
import com.rahul.vidhub.subs.TitleHit
import com.rahul.vidhub.subs.WyzieClient
import com.rahul.vidhub.subs.WyzieSub
import com.rahul.vidhub.subs.SUBTITLE_EXTENSIONS
import com.rahul.vidhub.subs.SubStore
import com.rahul.vidhub.subs.SubtitleException
import com.rahul.vidhub.subs.SubtitleFiles
import com.rahul.vidhub.ui.WyzieKeyForm
import com.rahul.vidhub.ui.SwitchRow
import com.rahul.vidhub.ui.UiSettings
import com.rahul.vidhub.ui.cleanTitleForSearch
import com.rahul.vidhub.ui.displayNameFor
import com.rahul.vidhub.ui.formatDuration
import com.rahul.vidhub.ytdlp.YtDlp
import com.rahul.vidhub.ytdlp.YtEntry
import com.rahul.vidhub.ytdlp.YtResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun PlayerSheetContent(
    current: PlayerSheet,
    engine: MpvEngine,
    settings: UiSettings,
    prefs: Prefs,
    subStore: SubStore,
    currentKey: String,
    title: String,
    yt: YtResult.Video?,
    ytHeight: Int,
    chapters: List<MpvChapter>,
    queue: List<QueueItem>,
    index: Int,
    searchTitle: String,
    searchResults: List<YtEntry>,
    statSections: List<Pair<String, List<Pair<String, String>>>>,
    aspectLabels: List<String>,
    aspectIndex: Int,
    sleepAtMs: Long?,
    sleepAtEnd: Boolean,
    onOpen: (PlayerSheet) -> Unit,
    onClose: () -> Unit,
    onAspect: (Int) -> Unit,
    onQuality: (Int) -> Unit,
    onPlayIndex: (Int) -> Unit,
    onPlayEntry: (YtEntry) -> Unit,
    onSleep: (Int?, Boolean) -> Unit,
    onScreenshot: (String) -> Unit,
    onSubAdded: (String) -> Unit,
    onPip: () -> Unit,
    onLock: () -> Unit
) {
    when (current) {
        PlayerSheet.More -> MoreSheet(
            engine = engine,
            hasYt = yt != null,
            chapterCount = chapters.size,
            queueCount = queue.size,
            onOpen = onOpen,
            onScreenshot = onScreenshot,
            onPip = { onClose(); onPip() },
            onLock = onLock
        )

        PlayerSheet.Video -> VideoSheet(engine, prefs, settings, aspectLabels, aspectIndex, onAspect, onScreenshot)
        PlayerSheet.Audio -> AudioSheet(engine, prefs)
        PlayerSheet.Subtitles -> SubtitlesSheet(engine, yt, onOpen, onSubAdded, settings)
        PlayerSheet.SubStyle -> SubStyleSheet(engine, prefs, settings)
        PlayerSheet.SubSearch -> SubtitleSearchSheet(title, currentKey, prefs, onSubAdded)
        PlayerSheet.Playback -> PlaybackSheet(engine, prefs, settings, sleepAtMs, sleepAtEnd, onSleep, onPip, onLock)
        PlayerSheet.Chapters -> ChaptersSheet(engine, chapters, onClose)
        PlayerSheet.Queue -> QueueSheet(queue, index, onPlayIndex)
        PlayerSheet.Quality -> QualitySheet(yt, ytHeight, prefs, onQuality)
        PlayerSheet.Search -> SearchResultsSheet(searchTitle, searchResults, onPlayEntry)
        PlayerSheet.Stats, PlayerSheet.Info -> StatsSheet(engine, statSections)
        PlayerSheet.Console -> ConsoleSheet(engine, prefs)
        PlayerSheet.Appearance -> AppearanceSheet(settings)
    }
}

// ---------------------------------------------------------------------- More

@Composable
private fun MoreSheet(
    engine: MpvEngine,
    hasYt: Boolean,
    chapterCount: Int,
    queueCount: Int,
    onOpen: (PlayerSheet) -> Unit,
    onScreenshot: (String) -> Unit,
    onPip: () -> Unit,
    onLock: () -> Unit
) {
    SheetColumn("Player") {
        MenuRow(Icons.Rounded.Movie, "Video", "Picture, aspect, zoom, scaling, HDR, shaders") { onOpen(PlayerSheet.Video) }
        MenuRow(Icons.Rounded.Audiotrack, "Audio", "Tracks, volume boost, delay, equalizer") { onOpen(PlayerSheet.Audio) }
        MenuRow(Icons.Rounded.Subtitles, "Subtitles", "Tracks, delay, load, search online") { onOpen(PlayerSheet.Subtitles) }
        MenuRow(Icons.Rounded.FormatSize, "Subtitle style", "Size, position, colors, ASS override") { onOpen(PlayerSheet.SubStyle) }
        MenuRow(Icons.Rounded.Speed, "Playback", "Speed, loop, seek step, sleep timer, decoder") { onOpen(PlayerSheet.Playback) }
        if (chapterCount > 0) {
            MenuRow(Icons.Rounded.Bookmarks, "Chapters", "$chapterCount chapters") { onOpen(PlayerSheet.Chapters) }
        }
        if (queueCount > 1) {
            MenuRow(Icons.Rounded.PlaylistPlay, "Queue", "$queueCount items") { onOpen(PlayerSheet.Queue) }
        }
        if (hasYt) {
            MenuRow(Icons.Rounded.HighQuality, "Stream quality and info", "yt-dlp formats, update yt-dlp") { onOpen(PlayerSheet.Quality) }
        }
        MenuRow(Icons.Rounded.QueryStats, "Media info and stats", "Codecs, decoder, frame drops, cache, tracks") { onOpen(PlayerSheet.Stats) }
        MenuRow(Icons.Rounded.Terminal, "Console and mpv.conf", "Run any mpv command, view the log, edit mpv.conf") { onOpen(PlayerSheet.Console) }
        MenuRow(Icons.Rounded.Palette, "Appearance", "Colors and glass") { onOpen(PlayerSheet.Appearance) }
        MenuRow(Icons.Rounded.CameraAlt, "Screenshot", "Video only") { onScreenshot("video") }
        MenuRow(Icons.Rounded.CameraAlt, "Screenshot with subtitles") { onScreenshot("subtitles") }
        MenuRow(Icons.Rounded.PictureInPictureAlt, "Picture in picture") { onPip() }
        MenuRow(Icons.Rounded.Lock, "Lock controls") { onLock() }
    }
}

// ---------------------------------------------------------------------- Audio

@Composable
private fun AudioSheet(engine: MpvEngine, prefs: Prefs) {
    val context = LocalContext.current
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            engine.addAudio(engine.pathFor(u))
        }
    }
    val tracks = engine.tracks.filter { it.type == "audio" }
    var eq by remember { mutableStateOf(List(5) { 0f }) }
    var preset by remember { mutableStateOf<String?>(null) }

    SheetColumn("Audio") {
        Section("Track")
        TrackRow("Off", tracks.none { it.selected }) { engine.selectAudio(null) }
        tracks.forEach { t -> TrackRow(t.label, t.selected) { engine.selectAudio(t.id) } }
        OutlinedButton(onClick = { pickAudio.launch(arrayOf("audio/*", "video/*")) }) {
            Icon(Icons.Rounded.Upload, null)
            Spacer(Modifier.width(8.dp))
            Text("Load external audio file")
        }

        Section("Volume")
        var vol by remember { mutableStateOf(engine.volume.toFloat()) }
        com.rahul.vidhub.ui.LabeledSlider(
            label = "Volume boost (mpv)",
            valueText = "${vol.toInt()}%",
            value = vol,
            range = 0f..200f,
            onChange = { vol = it; engine.setVolume(it.toDouble()) }
        )
        SwitchRow("Mute", null, engine.muted) { engine.toggleMute() }

        Section("Sync and processing")
        PropSlider(engine, "Audio delay", "audio-delay", -5f..5f, 0f, unit = " s")
        PropSwitch(engine, "Pitch correction", "audio-pitch-correction", "Keeps voices natural when the speed changes")
        PropChoices(engine, "Channel layout", "audio-channels", listOf("auto", "auto-safe", "stereo", "mono", "5.1", "7.1"))
        PropSwitch(engine, "Normalize when downmixing", "audio-normalize-downmix")

        Section("Effects")
        val presets = mapOf(
            "Off" to "",
            "Bass boost" to "lavfi=[bass=g=8]",
            "Treble boost" to "lavfi=[treble=g=6]",
            "Voice boost" to "lavfi=[equalizer=f=2000:t=q:w=1:g=6]",
            "Night mode" to "lavfi=[acompressor=threshold=0.05:ratio=6:attack=20:release=250:makeup=4]",
            "Loudness normalize" to "lavfi=[dynaudnorm=f=150:g=15]"
        )
        Choices(presets.keys.toList(), preset ?: "Off") { name ->
            preset = name
            eq = List(5) { 0f }
            engine.setString("af", presets.getValue(name))
        }

        val bands = listOf(60, 230, 910, 3600, 14000)
        Text("5-band equalizer", style = MaterialTheme.typography.bodyMedium)
        bands.forEachIndexed { i, hz ->
            com.rahul.vidhub.ui.LabeledSlider(
                label = if (hz >= 1000) "${hz / 1000.0} kHz" else "$hz Hz",
                valueText = String.format(Locale.US, "%+.0f dB", eq[i]),
                value = eq[i],
                range = -12f..12f,
                onChange = { g ->
                    eq = eq.toMutableList().also { it[i] = g }
                    preset = "Custom"
                    val graph = bands.indices.filter { eq[it] != 0f }.joinToString(",") {
                        "equalizer=f=${bands[it]}:t=o:w=1.5:g=${String.format(Locale.US, "%.1f", eq[it])}"
                    }
                    engine.setString("af", if (graph.isEmpty()) "" else "lavfi=[$graph]")
                }
            )
        }
        TextButton(onClick = {
            val n = saveDefaults(engine, prefs, listOf("audio-delay", "audio-channels", "audio-pitch-correction", "volume"))
            Toast.makeText(context, "Saved $n audio defaults to mpv.conf", Toast.LENGTH_SHORT).show()
        }) { Text("Save audio settings as defaults") }
    }
}

@Composable
internal fun TrackRow(label: String, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        leadingContent = { RadioButton(selected = selected, onClick = onClick) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

// ---------------------------------------------------------------------- Subtitles

@Composable
private fun SubtitlesSheet(
    engine: MpvEngine,
    yt: YtResult.Video?,
    onOpen: (PlayerSheet) -> Unit,
    onSubAdded: (String) -> Unit,
    settings: UiSettings
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(picked)!!.use { it.readBytes() }
                        val ext = displayNameFor(context, picked).substringAfterLast('.', "").lowercase()
                            .takeIf { it in SUBTITLE_EXTENSIONS } ?: "srt"
                        SubtitleFiles.save(context, picked.toString(), bytes, ext)
                    }.getOrNull()
                }
                if (path != null) onSubAdded(path)
                else Toast.makeText(context, "Couldn't read that subtitle file", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val tracks = engine.tracks.filter { it.type == "sub" }

    SheetColumn("Subtitles") {
        TrackRow("Off", tracks.none { it.selected }) { engine.selectSub(null) }
        tracks.forEach { t -> TrackRow(t.label, t.selected) { engine.selectSub(t.id) } }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pick.launch(arrayOf("*/*")) }) {
                Icon(Icons.Rounded.Upload, null)
                Spacer(Modifier.width(8.dp))
                Text("Load file")
            }
            OutlinedButton(onClick = { onOpen(PlayerSheet.SubSearch) }) {
                Icon(Icons.Rounded.Search, null)
                Spacer(Modifier.width(8.dp))
                Text("Search online")
            }
        }

        if (tracks.size > 1) {
            Section("Second subtitle (shown on top)")
            TrackRow("None", true) { engine.selectSecondarySub(null) }
            tracks.forEach { t -> TrackRow(t.label, false) { engine.selectSecondarySub(t.id) } }
        }

        Section("Timing")
        PropSlider(engine, "Subtitle delay", "sub-delay", -15f..15f, 0f, unit = " s")
        PropSwitch(engine, "Show subtitles", "sub-visibility")
        TextButton(onClick = { onOpen(PlayerSheet.SubStyle) }) { Text("Style: size, color, position…") }

        val site = yt?.subs.orEmpty()
        if (site.isNotEmpty()) {
            Section("Subtitles from this site (yt-dlp)")
            site.filter { !it.auto }.forEach { s ->
                TrackRow(s.name + " (" + s.lang + ")", false) { engine.addSubtitle(s.url, s.name) }
            }
            val langs = Prefs(context).subLang.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            val autos = site.filter { it.auto && langs.any { l -> it.lang.startsWith(l) } }
            if (autos.isNotEmpty()) Text("Automatic captions", style = MaterialTheme.typography.labelMedium)
            autos.forEach { s -> TrackRow(s.name + " (auto)", false) { engine.addSubtitle(s.url, s.name) } }
        }
    }
}

@Composable
private fun SubStyleSheet(engine: MpvEngine, prefs: Prefs, settings: UiSettings) {
    val context = LocalContext.current
    SheetColumn("Subtitle style") {
        var scale by remember { mutableStateOf(settings.subScale) }
        com.rahul.vidhub.ui.LabeledSlider(
            label = "Scale", valueText = String.format(Locale.US, "%.2f×", scale), value = scale,
            range = 0.3f..3f,
            onChange = { scale = it; settings.subScale = it; engine.setDouble("sub-scale", it.toDouble()) }
        )
        PropSlider(engine, "Font size", "sub-font-size", 16f..120f, 55f, isInt = true)
        PropSlider(engine, "Vertical position", "sub-pos", 0f..100f, 100f, isInt = true, unit = " %")
        PropSlider(engine, "Outline width", "sub-border-size", 0f..8f, 3f)
        PropSlider(engine, "Shadow", "sub-shadow-offset", 0f..8f, 0f)
        PropSwitch(engine, "Bold", "sub-bold")
        PropSwitch(engine, "Italic", "sub-italic")

        Text("Text color", style = MaterialTheme.typography.bodyMedium)
        val colors = mapOf("White" to "#FFFFFF", "Yellow" to "#FFE45C", "Cyan" to "#5CE1FF", "Green" to "#7CFF7C", "Pink" to "#FF8AD8")
        Choices(colors.keys.toList(), null) { engine.setString("sub-color", colors.getValue(it)) }
        Text("Outline color", style = MaterialTheme.typography.bodyMedium)
        val outlines = mapOf("Black" to "#000000", "Dark blue" to "#0A1A33", "None" to "#00000000")
        Choices(outlines.keys.toList(), null) { engine.setString("sub-border-color", outlines.getValue(it)) }

        PropChoices(engine, "Styled (ASS/SSA) subtitles", "sub-ass-override", listOf("no", "yes", "scale", "force", "strip"))
        Text(
            "no = use the file's own styling, force = use your style everywhere, strip = plain text.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = {
            val n = saveDefaults(
                engine, prefs,
                listOf("sub-font-size", "sub-pos", "sub-border-size", "sub-shadow-offset", "sub-color", "sub-border-color", "sub-bold", "sub-italic", "sub-ass-override")
            )
            Toast.makeText(context, "Saved $n subtitle defaults to mpv.conf", Toast.LENGTH_SHORT).show()
        }) { Text("Save style as defaults") }
    }
}

@Composable
private fun SubtitleSearchSheet(title: String, key: String, prefs: Prefs, onDownloaded: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { WyzieClient(prefs) }
    val guess = remember(title) {
        Regex("""[Ss](\d{1,2})[ ._-]?[Ee](\d{1,3})""").find(title)
            ?: Regex("""(\d{1,2})x(\d{2,3})""").find(title)
    }
    var query by remember { mutableStateOf(cleanTitleForSearch(title)) }
    var hits by remember { mutableStateOf<List<TitleHit>?>(null) }
    var hit by remember { mutableStateOf<TitleHit?>(null) }
    var season by remember { mutableStateOf(guess?.groupValues?.get(1)?.toIntOrNull()?.toString() ?: "1") }
    var episode by remember { mutableStateOf(guess?.groupValues?.get(2)?.toIntOrNull()?.toString() ?: "1") }
    var results by remember { mutableStateOf<List<WyzieSub>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var needsKey by remember { mutableStateOf(prefs.wyzieKey.isBlank()) }

    fun findTitles() {
        scope.launch {
            loading = true; error = null; hit = null; results = null
            try { hits = client.searchTitles(query) }
            catch (e: SubtitleException) { error = e.message }
            catch (e: Exception) { error = e.message ?: "Search failed" }
            loading = false
        }
    }

    fun findSubs(h: TitleHit) {
        scope.launch {
            loading = true; error = null
            try {
                results = client.search(
                    h.imdbId,
                    if (h.isSeries) season.toIntOrNull() else null,
                    if (h.isSeries) episode.toIntOrNull() else null,
                    prefs.subLang,
                    title
                )
            } catch (e: SubtitleException) { error = e.message }
            catch (e: Exception) { error = e.message ?: "Search failed" }
            loading = false
        }
    }

    SheetColumn("Search subtitles") {
        if (needsKey) {
            Text(
                "Subtitles come from Wyzie Subs. Get a free key at sub.wyzie.io/redeem and paste it here once.",
                style = MaterialTheme.typography.bodyMedium
            )
            WyzieKeyForm(prefs = prefs, onSaved = { needsKey = prefs.wyzieKey.isBlank() })
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Movie or series title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { findTitles() }, enabled = !loading && query.isNotBlank()) {
            if (loading && hit == null) CircularProgressIndicator(Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
            else Text("Find title")
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        val chosen = hit
        if (chosen == null) {
            hits?.let { list ->
                if (list.isEmpty()) Text("No titles found.")
                list.forEach { h ->
                    ListItem(
                        headlineContent = { Text(h.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text((if (h.isSeries) "Series" else "Movie") + (h.year?.let { " · $it" } ?: "")) },
                        leadingContent = {
                            AsyncImage(
                                model = h.poster, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.width(40.dp).height(58.dp).clip(RoundedCornerShape(6.dp))
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                        modifier = Modifier.clickable {
                            hit = h
                            if (!h.isSeries) findSubs(h)
                        }
                    )
                }
            }
        } else {
            Text("${chosen.name}${chosen.year?.let { " ($it)" } ?: ""}", style = MaterialTheme.typography.titleMedium)
            if (chosen.isSeries) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = season, onValueChange = { season = it.filter(Char::isDigit) },
                        label = { Text("Season") }, singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = episode, onValueChange = { episode = it.filter(Char::isDigit) },
                        label = { Text("Episode") }, singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                Button(onClick = { findSubs(chosen) }, enabled = !loading) { Text("Find subtitles") }
            }
            TextButton(onClick = { hit = null; results = null }) { Text("Pick another title") }
            if (loading) CircularProgressIndicator(Modifier.height(24.dp).width(24.dp), strokeWidth = 2.dp)
            results?.let { list ->
                if (list.isEmpty()) Text("No subtitles found for this language.")
                list.take(60).forEach { r ->
                    ListItem(
                        headlineContent = {
                            Text(r.release.ifBlank { r.fileName }.ifBlank { r.display }, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Text(
                                buildString {
                                    append(r.display)
                                    append(" · ${r.format.uppercase()}")
                                    if (r.hearingImpaired) append(" · HI")
                                    if (r.downloads > 0) append(" · ${r.downloads} downloads")
                                }
                            )
                        },
                        trailingContent = {
                            if (busyId == r.id) CircularProgressIndicator(Modifier.height(20.dp).width(20.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Rounded.Download, contentDescription = "Download")
                        },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                        modifier = Modifier.clickable(enabled = busyId == null) {
                            scope.launch {
                                busyId = r.id
                                try {
                                    val bytes = client.download(r)
                                    val ext = r.format.lowercase().takeIf { it in SUBTITLE_EXTENSIONS } ?: "srt"
                                    val path = withContext(Dispatchers.IO) { SubtitleFiles.save(context, key, bytes, ext) }
                                    onDownloaded(path)
                                } catch (e: Exception) {
                                    error = e.message ?: "Download failed"
                                }
                                busyId = null
                            }
                        }
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- Playback

@Composable
private fun PlaybackSheet(
    engine: MpvEngine,
    prefs: Prefs,
    settings: UiSettings,
    sleepAtMs: Long?,
    sleepAtEnd: Boolean,
    onSleep: (Int?, Boolean) -> Unit,
    onPip: () -> Unit,
    onLock: () -> Unit
) {
    var step by remember { mutableIntStateOf(prefs.seekStep) }
    var autoNext by remember { mutableStateOf(prefs.autoNext) }
    var autoPip by remember { mutableStateOf(prefs.autoPip) }
    var decoder by remember { mutableIntStateOf(settings.decoderMode) }

    SheetColumn("Playback") {
        var sp by remember { mutableStateOf(engine.speed.toFloat()) }
        com.rahul.vidhub.ui.LabeledSlider(
            label = "Speed", valueText = speedLabel(sp.toDouble()), value = sp, range = 0.1f..4f,
            onChange = { sp = (it * 20).toInt() / 20f; engine.setSpeed(sp.toDouble()) }
        )
        Choices(listOf("0.5×", "0.75×", "1×", "1.25×", "1.5×", "2×", "3×", "4×"), null) {
            sp = it.removeSuffix("×").toFloat()
            engine.setSpeed(sp.toDouble())
        }

        Section("Seeking")
        Text("Skip buttons and double tap", style = MaterialTheme.typography.bodyMedium)
        Choices(listOf("5 s", "10 s", "15 s", "30 s", "60 s"), "$step s") {
            step = it.removeSuffix(" s").toInt()
            prefs.seekStep = step
        }
        PropSwitch(engine, "Precise seeking", "hr-seek", "Slower, but lands on the exact frame")

        Section("Frame by frame")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { engine.frameBackStep() }) { Text("Previous frame") }
            OutlinedButton(onClick = { engine.frameStep() }) { Text("Next frame") }
        }

        Section("Loop and queue")
        SwitchRow("Loop this video", null, engine.loopFile) { engine.setLoopFile(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { engine.loopSetA() }) { Text("Set A") }
            OutlinedButton(onClick = { engine.loopSetB() }) { Text("Set B") }
            OutlinedButton(onClick = { engine.loopClear() }) { Text("Clear") }
        }
        SwitchRow("Play next automatically", "Moves on to the next item in the queue", autoNext) {
            autoNext = it; prefs.autoNext = it
        }

        Section("Sleep timer")
        val label = when {
            sleepAtEnd -> "End of video"
            sleepAtMs != null -> "${((sleepAtMs - System.currentTimeMillis()) / 60_000L + 1).coerceAtLeast(1)} min left"
            else -> "Off"
        }
        Choices(listOf("Off", "15 min", "30 min", "45 min", "60 min", "90 min", "End of video"), label.takeIf { it == "Off" || it == "End of video" }) {
            when (it) {
                "Off" -> onSleep(null, false)
                "End of video" -> onSleep(null, true)
                else -> onSleep(it.substringBefore(' ').toInt(), false)
            }
        }
        if (sleepAtMs != null) Text("Timer: $label", style = MaterialTheme.typography.bodySmall)

        Section("Decoder")
        val decoderNames = listOf("Hardware (copy)", "Software", "Hardware (direct)")
        Choices(decoderNames, decoderNames[decoder.coerceIn(0, 2)]) {
            decoder = decoderNames.indexOf(it)
            settings.decoderMode = decoder
            engine.setString("hwdec", engine.hwdecFor(decoder))
        }
        Text(
            "Copy is the safest. Direct is fastest but can give a black picture on some phones.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Current: ${engine.getString("hwdec-current") ?: "—"}. Reopen the video if the change doesn't show straight away.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Section("Window")
        SwitchRow("Picture in picture on Home", "Keeps playing in a small window", autoPip) {
            autoPip = it; prefs.autoPip = it; PlayerState.autoPip = it
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onPip) { Text("Enter PiP now") }
            OutlinedButton(onClick = onLock) { Text("Lock controls") }
        }
    }
}

// ---------------------------------------------------------------------- Lists

@Composable
private fun ChaptersSheet(engine: MpvEngine, chapters: List<MpvChapter>, onClose: () -> Unit) {
    SheetColumn("Chapters") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { engine.prevChapter() }) { Text("Previous") }
            OutlinedButton(onClick = { engine.nextChapter() }) { Text("Next") }
        }
        val now = engine.timePos
        val currentIdx = chapters.indexOfLast { it.timeSec <= now + 0.25 }
        chapters.forEachIndexed { i, c ->
            ListItem(
                headlineContent = { Text(c.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                trailingContent = { Text(formatDuration((c.timeSec * 1000).toLong())) },
                leadingContent = { RadioButton(selected = i == currentIdx, onClick = null) },
                colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                modifier = Modifier.clickable { engine.seekTo(c.timeSec); onClose() }
            )
        }
    }
}

@Composable
private fun QueueSheet(queue: List<QueueItem>, index: Int, onPlay: (Int) -> Unit) {
    SheetColumn("Queue") {
        queue.forEachIndexed { i, q ->
            ListItem(
                headlineContent = { Text(q.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                leadingContent = { RadioButton(selected = i == index, onClick = null) },
                colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                modifier = Modifier.clickable { onPlay(i) }
            )
        }
    }
}

@Composable
private fun SearchResultsSheet(title: String, results: List<YtEntry>, onPlay: (YtEntry) -> Unit) {
    SheetColumn(title) {
        if (results.isEmpty()) Text("Nothing found.")
        results.forEach { e ->
            Row(
                Modifier.fillMaxWidth().clickable { onPlay(e) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = e.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.width(120.dp).height(68.dp).clip(RoundedCornerShape(12.dp))
                )
                Column(Modifier.weight(1f)) {
                    Text(e.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    val meta = listOfNotNull(
                        e.uploader,
                        e.durationSec?.let { formatDuration((it * 1000).toLong()) }
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- yt-dlp quality and info

@Composable
private fun QualitySheet(yt: YtResult.Video?, selected: Int, prefs: Prefs, onQuality: (Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var avc by remember { mutableStateOf(prefs.ytPreferAvc) }
    var updating by remember { mutableStateOf(false) }

    SheetColumn("Stream quality") {
        if (yt != null) {
            Text(yt.title, style = MaterialTheme.typography.titleMedium)
            val meta = listOfNotNull(
                yt.uploader,
                yt.durationSec?.let { formatDuration((it * 1000).toLong()) },
                if (yt.isLive) "Live" else null
            ).joinToString(" · ")
            if (meta.isNotBlank()) Text(meta, color = MaterialTheme.colorScheme.onSurfaceVariant)

            val heights = YtDlp.heights(yt)
            Section("Maximum resolution")
            Choices(
                listOf("Best") + heights.map { "${it}p" },
                if (selected == 0) "Best" else "${selected}p"
            ) { onQuality(if (it == "Best") 0 else it.removeSuffix("p").toInt()) }
            SwitchRow("Prefer H.264", "Hardware decoders handle it best; turn off for VP9/AV1 at higher quality", avc) {
                avc = it; prefs.ytPreferAvc = it
            }

            Section("Available streams")
            yt.formats.filter { it.hasVideo }.sortedByDescending { it.height * 1000 + it.tbr }.take(24).forEach { f ->
                Text(
                    "${if (f.height > 0) "${f.height}p" else "?"}${if (f.fps >= 40) f.fps.toInt() else ""}  " +
                        "${f.vcodec.substringBefore('.')}  ${f.ext}  ${f.tbr.toInt()} kbps" +
                        if (f.hasAudio) "  (with audio)" else "",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (yt.webUrl.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, yt.webUrl),
                                "Share link"
                            )
                        )
                    }) { Text("Share link") }
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(yt.webUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }) { Text("Open page") }
                }
            }
            yt.description?.let {
                Section("Description")
                Text(it.take(1500), style = MaterialTheme.typography.bodySmall)
            }
        }

        Section("yt-dlp")
        Text(
            "Sites change often. If a link stops working, update yt-dlp.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = {
            scope.launch {
                updating = true
                val msg = try {
                    YtDlp.update(context)
                } catch (e: Exception) {
                    "Update failed: ${e.message?.take(100)}"
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                updating = false
            }
        }, enabled = !updating) {
            if (updating) CircularProgressIndicator(Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
            else Text("Update yt-dlp")
        }
    }
}
