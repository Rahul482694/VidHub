package com.rahul.vidhub.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.Tracks
import com.rahul.vidhub.ui.AppearanceControls
import com.rahul.vidhub.ui.InfoSection
import com.rahul.vidhub.ui.InfoSectionCard
import com.rahul.vidhub.ui.LabeledSlider
import com.rahul.vidhub.ui.SectionLabel
import com.rahul.vidhub.ui.SwitchRow
import com.rahul.vidhub.ui.UiSettings
import com.rahul.vidhub.ui.formatDuration
import kotlin.math.roundToInt

/** Everything mpv puts behind its keys and menus, in one sheet: playback, picture, subtitles, decoding, look. */
@Composable
internal fun PlayerSettingsContent(
    settings: UiSettings,
    tweaks: VideoTweaks,
    speed: Float,
    onSpeed: (Float) -> Unit,
    loopA: Long?,
    loopB: Long?,
    onLoopA: () -> Unit,
    onLoopB: () -> Unit,
    onLoopClear: () -> Unit,
    resizeLabels: List<String>,
    resizeIndex: Int,
    onResize: (Int) -> Unit,
    onScreenshot: () -> Unit,
    onFullInfo: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Player settings", style = MaterialTheme.typography.headlineSmall)

        SectionLabel("Playback")
        LabeledSlider(
            label = "Speed",
            valueText = speedLabel(speed),
            value = speed,
            range = 0.25f..4f,
            onChange = { onSpeed((it * 20f).roundToInt() / 20f) }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.5f, 1f, 1.5f, 2f).forEach { s ->
                FilterChip(
                    selected = speed == s,
                    onClick = { onSpeed(s) },
                    label = { Text(speedLabel(s)) }
                )
            }
        }
        Text("A–B loop", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onLoopA) {
                Text(if (loopA != null) "A  ${formatDuration(loopA)}" else "Set A")
            }
            FilledTonalButton(onClick = onLoopB, enabled = loopA != null) {
                Text(if (loopB != null) "B  ${formatDuration(loopB)}" else "Set B")
            }
            OutlinedButton(onClick = onLoopClear, enabled = loopA != null || loopB != null) {
                Text("Clear")
            }
        }

        SectionLabel("Picture")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            resizeLabels.forEachIndexed { i, label ->
                FilterChip(
                    selected = resizeIndex == i,
                    onClick = { onResize(i) },
                    label = { Text(label) }
                )
            }
        }
        LabeledSlider(
            label = "Brightness",
            valueText = "${(tweaks.brightness * 200).roundToInt()}",
            value = tweaks.brightness,
            range = -0.5f..0.5f,
            onChange = { tweaks.brightness = it }
        )
        LabeledSlider(
            label = "Contrast",
            valueText = "${((tweaks.contrast - 1f) * 200).roundToInt()}",
            value = tweaks.contrast,
            range = 0.5f..1.5f,
            onChange = { tweaks.contrast = it }
        )
        LabeledSlider(
            label = "Saturation",
            valueText = "${((tweaks.saturation - 1f) * 100).roundToInt()}",
            value = tweaks.saturation,
            range = 0f..2f,
            onChange = { tweaks.saturation = it }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { tweaks.reset() }, enabled = !tweaks.isDefault) {
                Text("Reset picture")
            }
            FilledTonalButton(onClick = onScreenshot) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Screenshot")
            }
        }

        SectionLabel("Subtitles")
        LabeledSlider(
            label = "Subtitle size",
            valueText = "${(settings.subScale * 100).roundToInt()}%",
            value = settings.subScale,
            range = 0.5f..2f,
            onChange = { settings.subScale = (it * 20f).roundToInt() / 20f }
        )

        SectionLabel("Statistics")
        SwitchRow("Stats overlay", "Live codec, decoder, frame and bitrate numbers on the video", settings.statsOverlay) {
            settings.statsOverlay = it
        }
        Button(onClick = onFullInfo, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Info, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Full media info")
        }

        SectionLabel("Decoding")
        val modes = listOf("Hardware first", "Software first")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            modes.forEachIndexed { i, label ->
                SegmentedButton(
                    selected = settings.decoderMode == i,
                    onClick = { settings.decoderMode = i },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = modes.size)
                ) { Text(label) }
            }
        }
        Text(
            "Hardware first uses your phone's decoders and falls back to FFmpeg. " +
                "Software first prefers FFmpeg. Takes effect the next time a video opens.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        AppearanceControls(settings)
    }
}

/** Live stats plus every track in the file. */
@Composable
internal fun PlayerInfoContent(sections: List<StatSection>, tracks: Tracks) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Media info", style = MaterialTheme.typography.headlineSmall)
        sections.forEach { InfoSectionCard(InfoSection(it.title, it.rows)) }
        val trackList = trackSections(tracks)
        if (trackList.isNotEmpty()) {
            SectionLabel("All tracks")
            trackList.forEach { InfoSectionCard(InfoSection(it.title, it.rows)) }
        }
    }
}
