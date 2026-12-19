package com.rahul.vidhub.ui

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.data.VideoItem
import com.rahul.vidhub.data.WatchProgress
import com.rahul.vidhub.subs.OpenSubtitlesClient

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            label,
            modifier = Modifier.width(96.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsSheet(
    item: VideoItem,
    progress: WatchProgress?,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onToggleWatched: () -> Unit,
    onReset: () -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val watched = progress?.watched == true
    val canResume = progress != null && !watched && progress.positionMs > 5_000
    val progressText = when {
        watched -> "Watched"
        progress != null && progress.positionMs > 0 -> {
            val total = if (progress.durationMs > 0) progress.durationMs else item.durationMs
            val pct = if (total > 0) (progress.positionMs * 100 / total).toInt() else 0
            "$pct% · ${formatDuration(progress.positionMs)} of ${formatDuration(total)}"
        }
        else -> "Not started"
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onPlay)
            ) {
                Thumb(item, Modifier.matchParentSize())
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow, contentDescription = "Play",
                        modifier = Modifier.padding(16.dp).size(32.dp)
                    )
                }
                DurationBadge(
                    formatDuration(item.durationMs),
                    Modifier.align(Alignment.BottomEnd).padding(12.dp)
                )
            }
            Text(item.title, style = MaterialTheme.typography.headlineSmall)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onPlay, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (canResume) "Resume ${formatDuration(progress!!.positionMs)}" else "Play")
                }
                FilledTonalButton(onClick = onToggleWatched, modifier = Modifier.weight(1f)) {
                    Icon(
                        if (watched) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (watched) "Unwatched" else "Watched")
                }
            }
            if (progress != null && !watched) {
                OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) {
                    Text("Reset progress")
                }
            }

            Column {
                DetailRow("Progress", progressText)
                DetailRow("Duration", formatDuration(item.durationMs))
                DetailRow(
                    "Resolution",
                    if (item.width > 0) "${item.width}×${item.height} · ${resolutionLabel(item.width, item.height)}" else "—"
                )
                DetailRow("Size", formatSize(item.sizeBytes))
                DetailRow("Format", listOf(item.extension, item.mime).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "—" })
                DetailRow("Folder", item.folder)
                DetailRow("Location", item.path.ifBlank { "—" })
                DetailRow("Added", if (item.dateAddedSec > 0) formatDate(item.dateAddedSec) else "—")
            }
        }
    }
}

/** OpenSubtitles credentials. Used in Settings and inside the player's subtitle search. */
@Composable
fun OpenSubtitlesForm(prefs: Prefs, onSaved: () -> Unit) {
    val context = LocalContext.current
    var key by remember { mutableStateOf(prefs.osApiKey) }
    var user by remember { mutableStateOf(prefs.osUser) }
    var pass by remember { mutableStateOf(prefs.osPass) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = key, onValueChange = { key = it },
            label = { Text("OpenSubtitles API key") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = user, onValueChange = { user = it },
            label = { Text("Username") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pass, onValueChange = { pass = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "Create a free account at opensubtitles.com, then add an API consumer in your profile to get a key. " +
                "Downloads count against your account's daily limit.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FilledTonalButton(
            onClick = {
                prefs.osApiKey = key.trim()
                prefs.osUser = user.trim()
                prefs.osPass = pass
                OpenSubtitlesClient.resetSession()
                Toast.makeText(context, "OpenSubtitles details saved", Toast.LENGTH_SHORT).show()
                onSaved()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save") }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(vm: LibraryViewModel, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val amoled by vm.amoled.collectAsStateWithLifecycle()
    var lang by remember { mutableStateOf(vm.prefs.subLang) }
    val options = listOf("System", "Light", "Dark")

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)

            SectionLabel("Appearance")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = themeMode == i,
                        onClick = { vm.setThemeMode(i) },
                        shape = SegmentedButtonDefaults.itemShape(index = i, count = options.size)
                    ) { Text(label) }
                }
            }
            ListItem(
                headlineContent = { Text("Pure black") },
                supportingContent = { Text("True black surfaces in dark mode (AMOLED)") },
                trailingContent = { Switch(checked = amoled, onCheckedChange = { vm.setAmoled(it) }) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            Text(
                "The player uses the same theme, so changes apply there too.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionLabel("Subtitles")
            OutlinedTextField(
                value = lang,
                onValueChange = { lang = it; vm.prefs.subLang = it.trim() },
                label = { Text("Subtitle language(s)") },
                supportingText = { Text("Language codes, comma separated: en or en,hi") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OpenSubtitlesForm(prefs = vm.prefs, onSaved = {})
        }
    }
}

/** "Play from link": paste a URL and start playing straight away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayLinkSheet(
    recent: List<String>,
    onPlay: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit(raw: String) {
        val url = normalizeLink(raw)
        if (url == null) error = "Enter a valid http:// or https:// link" else onPlay(url)
    }

    fun paste() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(context)?.toString()
        if (!clip.isNullOrBlank()) {
            text = clip.trim()
            error = null
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Play from link", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Paste a direct video link (MP4, MKV, WebM) or a stream (HLS .m3u8, DASH .mpd). " +
                    "Page links from sites like YouTube won't work.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Video link") },
                placeholder = { Text("https://…") },
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { paste() }) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste")
                    }
                },
                isError = error != null,
                supportingText = { error?.let { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { submit(text) })
            )
            Button(
                onClick = { submit(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Play")
            }

            if (recent.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Recent",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearRecent) { Text("Clear") }
                }
                Column {
                    recent.forEach { url ->
                        ListItem(
                            headlineContent = {
                                Text(url, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            leadingContent = { Icon(Icons.Rounded.History, contentDescription = null) },
                            trailingContent = {
                                IconButton(onClick = { onRemoveRecent(url) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove")
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onPlay(url) }
                        )
                    }
                }
            }
        }
    }
}
