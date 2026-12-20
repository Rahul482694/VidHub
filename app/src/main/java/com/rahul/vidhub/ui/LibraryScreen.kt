package com.rahul.vidhub.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rahul.vidhub.data.SortOrder
import com.rahul.vidhub.data.VideoItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    vm: LibraryViewModel,
    settings: UiSettings,
    onPlay: (VideoItem, Boolean) -> Unit,
    onPlayLink: (String) -> Unit,
    onSearch: (String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    fun hasPermission() =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(hasPermission()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (ok) vm.refresh()
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(permission) }

    // Rescan whenever the app comes back to the foreground (e.g. after playing a video).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val ok = hasPermission()
                granted = ok
                if (ok) vm.refresh()
                vm.reloadRecents()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val items by vm.items.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val continueWatching by vm.continueWatching.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val folder by vm.folder.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val grid by vm.grid.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val total by vm.totalCount.collectAsStateWithLifecycle()
    val recent by vm.recentLinks.collectAsStateWithLifecycle()

    var sortMenu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showLink by remember { mutableStateOf(false) }
    var detailsFor by remember { mutableStateOf<VideoItem?>(null) }
    var infoFor by remember { mutableStateOf<VideoItem?>(null) }
    var renameFor by remember { mutableStateOf<VideoItem?>(null) }
    var deleteFor by remember { mutableStateOf<VideoItem?>(null) }
    var pending by remember { mutableStateOf<PendingOp?>(null) }
    var topBarPx by remember { mutableIntStateOf(0) }

    val glass = rememberGlassState()
    val gridState = rememberLazyGridState()
    val fabExpanded by remember { derivedStateOf { gridState.firstVisibleItemIndex == 0 } }

    // ---- Delete / rename (Android asks the user to confirm changes to media files) ----
    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    fun finishOp(op: PendingOp) {
        when (op) {
            is PendingOp.Delete -> {
                vm.resetProgress(op.item)
                toast("Video deleted")
            }
            is PendingOp.Rename -> toast("Renamed")
        }
        vm.refresh()
    }

    val confirmLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val op = pending
        pending = null
        if (op != null && result.resultCode == Activity.RESULT_OK) {
            when (op) {
                is PendingOp.Delete -> {
                    // Android 11+ already deleted it. Older versions need the call repeated after the grant.
                    if (Build.VERSION.SDK_INT < 30) MediaActions.delete(context, op.item)
                    finishOp(op)
                }
                is PendingOp.Rename -> {
                    val ok = runCatching { MediaActions.applyRename(context, op.item, op.newName) }.getOrDefault(false)
                    if (ok) finishOp(op) else toast("Couldn't rename this video")
                }
            }
        }
    }

    fun handle(result: OpResult, op: PendingOp) {
        when (result) {
            is OpResult.Done -> finishOp(op)
            is OpResult.NeedsConfirm -> {
                pending = op
                confirmLauncher.launch(IntentSenderRequest.Builder(result.sender).build())
            }
            is OpResult.Failed -> toast(result.message)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showLink = true },
                expanded = fabExpanded,
                icon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                text = { Text("Play link") }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            // Everything scrolling here is the backdrop the glass top bar blurs.
            Box(Modifier.fillMaxSize().glassSource(glass)) {
                when {
                    !granted -> CenterMessage(
                        icon = Icons.Rounded.VideoLibrary,
                        title = "Allow access to your videos",
                        body = "VidHub shows every video on this device in one place, so you don't have to browse folders."
                    ) {
                        Button(onClick = { launcher.launch(permission) }) { Text("Grant access") }
                        TextButton(onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.fromParts("package", context.packageName, null))
                            )
                        }) { Text("Open app settings") }
                    }

                    loaded && total == 0 -> CenterMessage(
                        icon = Icons.Rounded.VideoLibrary,
                        title = "No videos found",
                        body = "Videos saved on this device will show up here. You can also play any link with the button below."
                    ) {}

                    else -> LazyVerticalGrid(
                        state = gridState,
                        columns = if (grid) GridCells.Adaptive(170.dp) else GridCells.Fixed(1),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = with(density) { topBarPx.toDp() } + 8.dp,
                            bottom = 104.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(if (grid) 18.dp else 8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "search", span = { GridItemSpan(maxLineSpan) }) {
                            SearchField(query, vm::setQuery)
                        }

                        if (folders.size > 1) {
                            item(key = "chips", span = { GridItemSpan(maxLineSpan) }) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        FilterChip(
                                            selected = folder == null,
                                            onClick = { vm.setFolder(null) },
                                            label = { Text("All") }
                                        )
                                    }
                                    items(folders, key = { it.first }) { (name, count) ->
                                        FilterChip(
                                            selected = folder == name,
                                            onClick = { vm.setFolder(if (folder == name) null else name) },
                                            label = { Text("$name · $count") }
                                        )
                                    }
                                }
                            }
                        }

                        if (continueWatching.isNotEmpty() && query.isBlank() && folder == null) {
                            item(key = "continue_title", span = { GridItemSpan(maxLineSpan) }) {
                                SectionTitle("Continue watching")
                            }
                            item(key = "continue_row", span = { GridItemSpan(maxLineSpan) }) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(continueWatching, key = { it.key }) { v ->
                                        ContinueCard(v, progress[v.key], onClick = { onPlay(v, false) })
                                    }
                                }
                            }
                        }

                        item(key = "all_title", span = { GridItemSpan(maxLineSpan) }) {
                            SectionTitle("All videos · ${items.size}")
                        }

                        items(items, key = { it.id }) { v ->
                            if (grid) {
                                GridCard(
                                    item = v,
                                    progress = progress[v.key],
                                    onClick = { onPlay(v, false) },
                                    onMore = { detailsFor = v }
                                )
                            } else {
                                ListCard(
                                    item = v,
                                    progress = progress[v.key],
                                    onClick = { onPlay(v, false) },
                                    onMore = { detailsFor = v }
                                )
                            }
                        }
                    }
                }
            }

            // Glass top bar floating over the grid
            TopAppBar(
                title = { Text("VidHub", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = { vm.toggleGrid() }) {
                        Icon(
                            if (grid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = "Switch layout"
                        )
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortOrder.entries.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.label) },
                                    onClick = { vm.setSort(s); sortMenu = false },
                                    leadingIcon = {
                                        if (s == sort) Icon(Icons.Rounded.Check, contentDescription = null)
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                ),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .glass(glass, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .onSizeChanged { topBarPx = it.height }
            )

            if (loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
            }
        }
    }

    detailsFor?.let { v ->
        DetailsSheet(
            item = v,
            progress = progress[v.key],
            onDismiss = { detailsFor = null },
            onPlay = { detailsFor = null; onPlay(v, false) },
            onPlayFromStart = { detailsFor = null; onPlay(v, true) },
            onToggleWatched = { vm.markWatched(v, progress[v.key]?.watched != true) },
            onReset = { vm.resetProgress(v) },
            onShare = { MediaActions.share(context, v) },
            onCopyPath = {
                MediaActions.copyText(context, "Video path", v.path.ifBlank { v.uri.toString() })
                toast("Path copied")
            },
            onRename = { detailsFor = null; renameFor = v },
            onDelete = { detailsFor = null; deleteFor = v },
            onInfo = { detailsFor = null; infoFor = v }
        )
    }

    infoFor?.let { v -> MediaInfoSheet(item = v, onDismiss = { infoFor = null }) }

    renameFor?.let { v ->
        var text by remember(v.key) { mutableStateOf(v.title) }
        AlertDialog(
            onDismissRequest = { renameFor = null },
            title = { Text("Rename video") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = text.isNotBlank(),
                    onClick = {
                        val base = text.trim().replace("/", "")
                        val ext = v.fileName.substringAfterLast('.', "")
                        val newName = if (ext.isNotEmpty()) "$base.$ext" else base
                        renameFor = null
                        if (base.isNotBlank() && newName != v.fileName) {
                            handle(MediaActions.rename(context, v, newName), PendingOp.Rename(v, newName))
                        }
                    }
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameFor = null }) { Text("Cancel") } }
        )
    }

    deleteFor?.let { v ->
        AlertDialog(
            onDismissRequest = { deleteFor = null },
            title = { Text("Delete this video?") },
            text = { Text("\"${v.fileName}\" will be permanently removed from your device.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteFor = null
                    handle(MediaActions.delete(context, v), PendingOp.Delete(v))
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteFor = null }) { Text("Cancel") } }
        )
    }

    if (showSettings) {
        SettingsSheet(settings = settings, prefs = vm.prefs, onDismiss = { showSettings = false })
    }

    if (showLink) {
        PlayLinkSheet(
            recent = recent,
            onPlay = { url ->
                showLink = false
                vm.addRecent(url)
                onPlayLink(url)
            },
            onSearch = { q ->
                showLink = false
                onSearch(q)
            },
            onRemoveRecent = vm::removeRecent,
            onClearRecent = vm::clearRecents,
            onDismiss = { showLink = false }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text("Search videos") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
            }
        },
        shape = RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CenterMessage(
    icon: ImageVector,
    title: String,
    body: String,
    actions: @Composable () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        actions()
    }
}
