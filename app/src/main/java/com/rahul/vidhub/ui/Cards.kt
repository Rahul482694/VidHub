package com.rahul.vidhub.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.video.videoFramePercent
import com.rahul.vidhub.data.VideoItem
import com.rahul.vidhub.data.WatchProgress

/** Video thumbnail (a frame ~10% into the file) with a neutral placeholder behind it. */
@Composable
fun Thumb(item: VideoItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val request = remember(item.key) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .videoFramePercent(0.1)
            .crossfade(true)
            .build()
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Icon(
            Icons.Rounded.Movie,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.align(Alignment.Center).size(32.dp)
        )
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun DurationBadge(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f),
        contentColor = Color.White
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun WatchedBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Icon(Icons.Rounded.Check, contentDescription = "Watched", modifier = Modifier.padding(4.dp).size(16.dp))
    }
}

@Composable
private fun ProgressStrip(progress: WatchProgress?, item: VideoItem, modifier: Modifier = Modifier) {
    if (progress == null || progress.watched) return
    val total = if (progress.durationMs > 0) progress.durationMs else item.durationMs
    if (total <= 0) return
    val fraction = (progress.positionMs.toFloat() / total).coerceIn(0f, 1f)
    if (fraction <= 0f) return
    LinearProgressIndicator(
        progress = { fraction },
        modifier = modifier.fillMaxWidth().height(4.dp),
        trackColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)
    )
}

private fun meta(item: VideoItem): String =
    "${resolutionLabel(item.width, item.height)} · ${formatSize(item.sizeBytes)}"

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GridCard(
    item: VideoItem,
    progress: WatchProgress?,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(onClick = onClick, onLongClick = onMore)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp))) {
            Thumb(item, Modifier.fillMaxSize())
            DurationBadge(
                formatDuration(item.durationMs),
                Modifier.align(Alignment.BottomEnd).padding(8.dp)
            )
            if (progress?.watched == true) {
                WatchedBadge(Modifier.align(Alignment.TopStart).padding(8.dp))
            }
            ProgressStrip(progress, item, Modifier.align(Alignment.BottomCenter))
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    meta(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            IconButton(onClick = onMore, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Details")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListCard(
    item: VideoItem,
    progress: WatchProgress?,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(onClick = onClick, onLongClick = onMore)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(136.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp))) {
            Thumb(item, Modifier.fillMaxSize())
            DurationBadge(
                formatDuration(item.durationMs),
                Modifier.align(Alignment.BottomEnd).padding(6.dp)
            )
            if (progress?.watched == true) {
                WatchedBadge(Modifier.align(Alignment.TopStart).padding(6.dp))
            }
            ProgressStrip(progress, item, Modifier.align(Alignment.BottomCenter))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                meta(item),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                item.folder,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onMore) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "Details")
        }
    }
}

@Composable
fun ContinueCard(
    item: VideoItem,
    progress: WatchProgress?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val total = progress?.durationMs?.takeIf { it > 0 } ?: item.durationMs
    val left = (total - (progress?.positionMs ?: 0L)).coerceAtLeast(0L)
    Column(
        modifier
            .width(240.dp)
            .clip(RoundedCornerShape(20.dp))
            .combinedClickableCompat(onClick)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp))) {
            Thumb(item, Modifier.fillMaxSize())
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Resume",
                    modifier = Modifier.padding(10.dp).size(28.dp)
                )
            }
            ProgressStrip(progress, item, Modifier.align(Alignment.BottomCenter))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            item.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Text(
            "${formatDuration(left)} left",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onClick: () -> Unit): Modifier =
    this.combinedClickable(onClick = onClick)
