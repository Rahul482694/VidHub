package com.rahul.vidhub.player

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.subs.OpenSubtitlesClient
import com.rahul.vidhub.subs.OpenSubtitlesHash
import com.rahul.vidhub.subs.SubResult
import com.rahul.vidhub.subs.SubtitleException
import com.rahul.vidhub.subs.SubtitleFiles
import com.rahul.vidhub.ui.OpenSubtitlesForm
import com.rahul.vidhub.ui.cleanTitleForSearch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

// ---------- Track helpers ----------

internal data class TrackOpt(
    val group: Tracks.Group,
    val index: Int,
    val label: String,
    val selected: Boolean
)

internal fun trackOptions(tracks: Tracks, type: Int): List<TrackOpt> {
    val out = ArrayList<TrackOpt>()
    tracks.groups.filter { it.type == type }.forEach { g ->
        for (i in 0 until g.length) {
            if (g.isTrackSupported(i)) {
                out += TrackOpt(g, i, trackLabel(g.getTrackFormat(i), type, out.size), g.isTrackSelected(i))
            }
        }
    }
    return out
}

private fun channelText(count: Int): String = when (count) {
    1 -> "Mono"
    2 -> "Stereo"
    6 -> "5.1"
    8 -> "7.1"
    else -> "${count}ch"
}

private fun trackLabel(format: Format, type: Int, fallbackIndex: Int): String {
    val language = format.language
        ?.takeIf { it.isNotBlank() && it != "und" }
        ?.let { code -> Locale.forLanguageTag(code).displayLanguage.ifBlank { code } }
    val base = format.label?.takeIf { it.isNotBlank() } ?: language ?: "Track ${fallbackIndex + 1}"
    val extra = if (type == C.TRACK_TYPE_AUDIO && format.channelCount > 0) {
        " · ${channelText(format.channelCount)}"
    } else ""
    return base + extra
}

internal fun Player.selectTrack(option: TrackOpt) {
    trackSelectionParameters = trackSelectionParameters.buildUpon()
        .setTrackTypeDisabled(option.group.type, false)
        .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.index))
        .build()
}

internal fun Player.disableTrackType(type: Int) {
    trackSelectionParameters = trackSelectionParameters.buildUpon()
        .setTrackTypeDisabled(type, true)
        .build()
}

// ---------- Shared rows ----------

@Composable
private fun OptionRow(title: String, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp)
    )
}

// ---------- Menus ----------

@Composable
internal fun SubtitleMenu(
    options: List<TrackOpt>,
    onOff: () -> Unit,
    onSelect: (TrackOpt) -> Unit,
    onLoadLocal: () -> Unit,
    onSearchOnline: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)
    ) {
        SheetTitle("Subtitles")
        OptionRow("Off", selected = options.none { it.selected }, onClick = onOff)
        options.forEach { opt ->
            OptionRow(opt.label, selected = opt.selected, onClick = { onSelect(opt) })
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 24.dp))
        ListItem(
            headlineContent = { Text("Search online") },
            supportingContent = { Text("Download from OpenSubtitles") },
            leadingContent = { Icon(Icons.Rounded.Search, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(onClick = onSearchOnline)
        )
        ListItem(
            headlineContent = { Text("Load from device") },
            supportingContent = { Text("SRT, VTT, ASS and more") },
            leadingContent = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(onClick = onLoadLocal)
        )
    }
}

@Composable
internal fun AudioMenu(options: List<TrackOpt>, onSelect: (TrackOpt) -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)
    ) {
        SheetTitle("Audio track")
        if (options.isEmpty()) {
            Text(
                "This video has no selectable audio tracks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )
        }
        options.forEach { opt ->
            OptionRow(opt.label, selected = opt.selected, onClick = { onSelect(opt) })
        }
    }
}

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

internal fun speedLabel(speed: Float): String {
    val text = if (speed % 1f == 0f) speed.toInt().toString() else speed.toString().trimEnd('0')
    return "${text}x"
}

@Composable
internal fun SpeedMenu(current: Float, onSelect: (Float) -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)
    ) {
        SheetTitle("Playback speed")
        SPEEDS.forEach { s ->
            OptionRow(
                title = if (s == 1f) "Normal" else speedLabel(s),
                selected = current == s,
                onClick = { onSelect(s) }
            )
        }
    }
}

// ---------- Online subtitle search ----------

@Composable
internal fun SubtitleSearchSheet(
    videoKey: String,
    fileName: String,
    videoUri: Uri,
    isWeb: Boolean,
    prefs: Prefs,
    onDownloaded: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { OpenSubtitlesClient(prefs) }

    var configured by remember { mutableStateOf(prefs.osApiKey.isNotBlank()) }
    var query by remember { mutableStateOf(cleanTitleForSearch(fileName)) }
    var lang by remember { mutableStateOf(prefs.subLang) }
    var results by remember { mutableStateOf<List<SubResult>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var downloadingId by remember { mutableStateOf<Long?>(null) }

    fun search() {
        scope.launch {
            loading = true
            error = null
            try {
                // The hash finds subtitles for this exact release; only possible for local files.
                val hash = if (isWeb) null else OpenSubtitlesHash.compute(context, videoUri)
                val found = client.search(query, lang, hash)
                results = found
                if (found.isEmpty()) error = "No subtitles found. Try a shorter title or another language."
            } catch (e: CancellationException) {
                throw e
            } catch (e: SubtitleException) {
                error = e.message
            } catch (e: Exception) {
                error = "Something went wrong. Try again."
            } finally {
                loading = false
            }
        }
    }

    fun download(item: SubResult) {
        scope.launch {
            downloadingId = item.fileId
            error = null
            try {
                val bytes = client.download(item.fileId)
                val path = withContext(Dispatchers.IO) {
                    SubtitleFiles.save(context, videoKey, bytes, "srt")
                }
                onDownloaded(path)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SubtitleException) {
                error = e.message
            } catch (e: Exception) {
                error = "Download failed. Try again."
            } finally {
                downloadingId = null
            }
        }
    }

    LaunchedEffect(configured) { if (configured) search() }

    if (!configured) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Find subtitles", style = MaterialTheme.typography.titleLarge)
            Text(
                "Subtitles come from OpenSubtitles. Add your free API key and account once to get started.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OpenSubtitlesForm(prefs) { configured = prefs.osApiKey.isNotBlank() }
        }
        return
    }

    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .padding(horizontal = 24.dp)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Find subtitles", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Title") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = lang,
                onValueChange = { lang = it },
                label = { Text("Lang") },
                singleLine = true,
                modifier = Modifier.width(92.dp)
            )
        }
        Button(onClick = { search() }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
            Text("Search")
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        results?.let { list ->
            LazyColumn(Modifier.weight(1f)) {
                items(list, key = { it.fileId }) { r ->
                    ListItem(
                        headlineContent = {
                            Text(r.release, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            val language = Locale.forLanguageTag(r.language).displayLanguage
                                .ifBlank { r.language }
                            val line = buildString {
                                if (r.hashMatch) append("Best match · ")
                                append(language)
                                append(" · ${r.downloads} downloads")
                                if (r.rating > 0) append(" · ★ ${String.format(Locale.US, "%.1f", r.rating)}")
                                if (r.hearingImpaired) append(" · HI")
                            }
                            Text(line)
                        },
                        trailingContent = {
                            if (downloadingId == r.fileId) {
                                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Download, contentDescription = "Download")
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable(enabled = downloadingId == null) { download(r) }
                    )
                }
            }
        }
    }
}
