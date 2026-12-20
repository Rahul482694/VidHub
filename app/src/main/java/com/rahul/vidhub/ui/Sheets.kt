package com.rahul.vidhub.ui

import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.data.VideoItem
import com.rahul.vidhub.data.WatchProgress
import com.rahul.vidhub.subs.OpenSubtitlesClient
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (subtitle != null) {
            { Text(subtitle) }
        } else {
            null
        },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}

@Composable
fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    steps: Int = 0
) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range, steps = steps)
    }
}

// ---------------------------------------------------------------------------------------------
// Appearance (used in Settings and in the player's settings sheet)
// ---------------------------------------------------------------------------------------------

private val ACCENT_HUES = listOf(250f, 215f, 185f, 145f, 90f, 45f, 20f, 350f, 320f, 285f)

@Composable
fun AppearanceControls(settings: UiSettings) {
    val modes = listOf("System", "Light", "Dark")
    val dynamicAvailable = Build.VERSION.SDK_INT >= 31
    val usingDynamic = dynamicAvailable && settings.dynamicColor

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Theme")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            modes.forEachIndexed { i, label ->
                SegmentedButton(
                    selected = settings.themeMode == i,
                    onClick = { settings.themeMode = i },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = modes.size)
                ) { Text(label) }
            }
        }
        SwitchRow("Pure black", "True black surfaces in dark mode (AMOLED)", settings.amoled) {
            settings.amoled = it
        }
        if (dynamicAvailable) {
            SwitchRow("Material You colors", "Use colors from your wallpaper", settings.dynamicColor) {
                settings.dynamicColor = it
            }
        }
        if (!usingDynamic) {
            Text("Accent color", style = MaterialTheme.typography.bodyMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ACCENT_HUES) { h ->
                    val selected = abs(settings.accentHue - h) < 1f
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.hsl(h, 0.65f, 0.55f))
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.onSurface,
                                shape = CircleShape
                            )
                            .clickable { settings.accentHue = h },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White)
                        }
                    }
                }
            }
            LabeledSlider(
                label = "Custom hue",
                valueText = "${settings.accentHue.toInt()}°",
                value = settings.accentHue,
                range = 0f..360f,
                onChange = { settings.accentHue = it }
            )
        }

        SectionLabel("Glass")
        SwitchRow(
            "Glass UI",
            "Frosted panels that blur the video or library behind them",
            settings.glass
        ) { settings.glass = it }
        if (settings.glass) {
            LabeledSlider(
                label = "Glass opacity",
                valueText = "${(settings.glassOpacity * 100).toInt()}%",
                value = settings.glassOpacity,
                range = 0f..0.95f,
                onChange = { settings.glassOpacity = it }
            )
            LabeledSlider(
                label = "Glass blur",
                valueText = "${settings.glassBlur.toInt()} dp",
                value = settings.glassBlur,
                range = 0f..48f,
                onChange = { settings.glassBlur = it }
            )
            if (Build.VERSION.SDK_INT < 31) {
                Text(
                    "Blur needs Android 12 or newer. On this phone glass uses tint and edge light only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            GlassPreview()
        }
    }
}

@Composable
private fun GlassPreview() {
    val state = rememberGlassState()
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .height(124.dp)
            .clip(RoundedCornerShape(24.dp))
    ) {
        Box(
            Modifier
                .matchParentSize()
                .glassSource(state)
                .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary, scheme.secondary)))
        ) {
            Box(
                Modifier
                    .offset(24.dp, 18.dp)
                    .size(64.dp)
                    .background(Color.White.copy(alpha = 0.9f), CircleShape)
            )
            Box(
                Modifier
                    .offset(170.dp, 56.dp)
                    .size(72.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            )
            Box(
                Modifier
                    .offset(100.dp, 70.dp)
                    .size(40.dp)
                    .background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            )
        }
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.72f)
                .height(56.dp)
                .glass(state, RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("Glass preview", style = MaterialTheme.typography.titleSmall)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Video details (the three-dots menu)
// ---------------------------------------------------------------------------------------------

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

@Composable
private fun ActionRow(icon: ImageVector, text: String, destructive: Boolean = false, onClick: () -> Unit) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    ListItem(
        headlineContent = { Text(text, color = tint) },
        leadingContent = { Icon(icon, contentDescription = null, tint = tint) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
    )
}

@Composable
fun DetailsSheet(
    item: VideoItem,
    progress: WatchProgress?,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onToggleWatched: () -> Unit,
    onReset: () -> Unit,
    onShare: () -> Unit,
    onCopyPath: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit
) {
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

    GlassSheet(onDismiss = onDismiss) {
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
            if (canResume) {
                OutlinedButton(onClick = onPlayFromStart, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Replay, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Play from start")
                }
            }

            Column {
                ActionRow(Icons.Rounded.Info, "Media info (codecs, tracks)", onClick = onInfo)
                ActionRow(Icons.Rounded.Share, "Share", onClick = onShare)
                ActionRow(Icons.Rounded.DriveFileRenameOutline, "Rename", onClick = onRename)
                ActionRow(Icons.Rounded.ContentCopy, "Copy file path", onClick = onCopyPath)
                if (progress != null) {
                    ActionRow(Icons.Rounded.Replay, "Reset watch progress", onClick = onReset)
                }
                ActionRow(Icons.Rounded.Delete, "Delete", destructive = true, onClick = onDelete)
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

@Composable
fun InfoSectionCard(section: InfoSection) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                section.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            section.rows.forEach { (k, v) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(
                        k,
                        modifier = Modifier.width(104.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(v, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** Codec, size, frame rate and track details read straight from the file. */
@Composable
fun MediaInfoSheet(item: VideoItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sections by produceState<List<InfoSection>?>(initialValue = null, item.key) {
        value = withContext(Dispatchers.IO) { readMediaInfo(context, item.uri) }
    }
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Media info", style = MaterialTheme.typography.headlineSmall)
            InfoSectionCard(
                InfoSection(
                    "File",
                    listOf(
                        "Name" to item.fileName,
                        "Container" to friendlyCodec(item.mime).ifBlank { item.extension },
                        "Size" to formatSize(item.sizeBytes),
                        "Duration" to formatDuration(item.durationMs),
                        "Resolution" to if (item.width > 0) "${item.width}×${item.height}" else "—",
                        "Path" to item.path.ifBlank { "—" }
                    )
                )
            )
            when (val s = sections) {
                null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                else -> if (s.isEmpty()) {
                    Text(
                        "Couldn't read track details from this file.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    s.forEach { InfoSectionCard(it) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Settings
// ---------------------------------------------------------------------------------------------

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
fun SettingsSheet(settings: UiSettings, prefs: Prefs, onDismiss: () -> Unit) {
    var lang by remember { mutableStateOf(prefs.subLang) }

    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
            Text(
                "The player uses the same look, so changes apply there too.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AppearanceControls(settings)

            SectionLabel("Subtitles")
            OutlinedTextField(
                value = lang,
                onValueChange = { lang = it; prefs.subLang = it.trim() },
                label = { Text("Subtitle language(s)") },
                supportingText = { Text("Language codes, comma separated: en or en,hi") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OpenSubtitlesForm(prefs = prefs, onSaved = {})

            SectionLabel("Streaming (yt-dlp)")
            var maxH by remember { mutableStateOf(prefs.ytMaxHeight) }
            val heights = listOf(0, 360, 480, 720, 1080, 1440, 2160)
            Text("Default maximum resolution", style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                heights.forEach { h ->
                    FilterChip(
                        selected = maxH == h,
                        onClick = { maxH = h; prefs.ytMaxHeight = h },
                        label = { Text(if (h == 0) "Best" else "${h}p") }
                    )
                }
            }
            Text(
                "Update yt-dlp from the player's menu (Stream quality and info) when a site stops working.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** "Play from link": paste a URL and start playing straight away. */
@Composable
fun PlayLinkSheet(
    recent: List<String>,
    onPlay: (String) -> Unit,
    onSearch: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit(raw: String) {
        val url = normalizeLink(raw)
        when {
            url != null -> onPlay(url)
            raw.isNotBlank() && !raw.contains("://") -> onSearch(raw.trim())
            else -> error = "Enter an http:// or https:// link, or words to search for"
        }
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

    GlassSheet(onDismiss = onDismiss) {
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
                "Paste a video page (YouTube and about 1,000 other sites via yt-dlp), a direct file " +
                    "(MP4, MKV, WebM) or a stream (HLS, DASH). Type words instead to search YouTube.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Link or search") },
                placeholder = { Text("https://… or a search") },
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { paste() }) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste")
                    }
                },
                isError = error != null,
                supportingText = { error?.let { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { submit(text) })
            )
            Button(
                onClick = { submit(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (text.isNotBlank() && normalizeLink(text) == null && !text.contains("://")) "Search" else "Play")
            }

            if (recent.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
                            headlineContent = { Text(url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
