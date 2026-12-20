package com.rahul.vidhub.player

import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.rahul.vidhub.ui.channelName
import com.rahul.vidhub.ui.formatBitrate
import com.rahul.vidhub.ui.formatDuration
import com.rahul.vidhub.ui.friendlyCodec
import java.util.Locale

data class StatSection(val title: String, val rows: List<Pair<String, String>>)

/** Collects things the player only reports through events: decoder names, dropped frames, bandwidth. */
@OptIn(UnstableApi::class)
class StatsCollector : AnalyticsListener {
    @Volatile var videoDecoder: String? = null
    @Volatile var audioDecoder: String? = null
    @Volatile var dropped: Long = 0L
    @Volatile var bandwidth: Long = 0L

    override fun onVideoDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long
    ) {
        videoDecoder = decoderName
    }

    override fun onAudioDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long
    ) {
        audioDecoder = decoderName
    }

    override fun onDroppedVideoFrames(
        eventTime: AnalyticsListener.EventTime,
        droppedFrames: Int,
        elapsedMs: Long
    ) {
        dropped += droppedFrames
    }

    override fun onBandwidthEstimate(
        eventTime: AnalyticsListener.EventTime,
        totalLoadTimeMs: Int,
        totalBytesLoaded: Long,
        bitrateEstimate: Long
    ) {
        bandwidth = bitrateEstimate
    }
}

private fun isSoftwareDecoder(name: String): Boolean {
    val n = name.lowercase()
    return n.startsWith("c2.android.") || n.startsWith("omx.google.") || n.startsWith("c2.google.") ||
        n.contains("ffmpeg") || n.contains("dav1d") || n.contains("libgav1")
}

private fun describeColor(ci: ColorInfo): String {
    val space = when (ci.colorSpace) {
        C.COLOR_SPACE_BT709 -> "BT.709"
        C.COLOR_SPACE_BT601 -> "BT.601"
        C.COLOR_SPACE_BT2020 -> "BT.2020"
        else -> null
    }
    val transfer = when (ci.colorTransfer) {
        C.COLOR_TRANSFER_SDR -> "SDR"
        C.COLOR_TRANSFER_ST2084 -> "HDR10 (PQ)"
        C.COLOR_TRANSFER_HLG -> "HLG"
        else -> null
    }
    val range = when (ci.colorRange) {
        C.COLOR_RANGE_FULL -> "full range"
        C.COLOR_RANGE_LIMITED -> "limited range"
        else -> null
    }
    val depth = if (ci.lumaBitdepth > 0) "${ci.lumaBitdepth}-bit" else null
    return listOfNotNull(space, transfer, range, depth).joinToString(" · ").ifBlank { "—" }
}

private fun decoderText(name: String): String =
    "$name · ${if (isSoftwareDecoder(name)) "software" else "hardware"}"

/** Live numbers for the stats overlay and the info sheet, in the spirit of mpv's `i` key. */
@OptIn(UnstableApi::class)
fun buildStats(
    exo: ExoPlayer,
    collector: StatsCollector,
    fileName: String,
    isWeb: Boolean,
    displayFps: Float
): List<StatSection> {
    val v = exo.videoFormat
    val a = exo.audioFormat
    val duration = exo.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
    val out = ArrayList<StatSection>()

    out += StatSection(
        "File",
        buildList {
            add("Name" to fileName)
            add("Source" to if (isWeb) "Network stream" else "Local file")
            (v?.containerMimeType ?: a?.containerMimeType)?.let { add("Container" to friendlyCodec(it)) }
            add("Duration" to formatDuration(duration))
        }
    )

    if (v != null) {
        out += StatSection(
            "Video",
            buildList {
                add("Codec" to friendlyCodec(v.sampleMimeType))
                v.codecs?.takeIf { it.isNotBlank() }?.let { add("Profile" to it) }
                if (v.width > 0) add("Size" to "${v.width}×${v.height}")
                if (v.frameRate > 0f) add("Frame rate" to String.format(Locale.US, "%.3f fps", v.frameRate))
                if (v.bitrate > 0) add("Bitrate" to formatBitrate(v.bitrate.toLong()))
                if (v.pixelWidthHeightRatio != 1f) {
                    add("Pixel ratio" to String.format(Locale.US, "%.3f", v.pixelWidthHeightRatio))
                }
                if (v.rotationDegrees != 0) add("Rotation" to "${v.rotationDegrees}°")
                v.colorInfo?.let { add("Color" to describeColor(it)) }
                collector.videoDecoder?.let { add("Decoder" to decoderText(it)) }
            }
        )
    }

    if (a != null) {
        out += StatSection(
            "Audio",
            buildList {
                add("Codec" to friendlyCodec(a.sampleMimeType))
                a.codecs?.takeIf { it.isNotBlank() }?.let { add("Profile" to it) }
                if (a.channelCount > 0) add("Channels" to channelName(a.channelCount))
                if (a.sampleRate > 0) add("Sample rate" to "${a.sampleRate} Hz")
                if (a.bitrate > 0) add("Bitrate" to formatBitrate(a.bitrate.toLong()))
                collector.audioDecoder?.let { add("Decoder" to decoderText(it)) }
            }
        )
    }

    val counters = exo.videoDecoderCounters
    out += StatSection(
        "Playback",
        buildList {
            add("Position" to "${formatDuration(exo.currentPosition)} / ${formatDuration(duration)}")
            add("Speed" to "${exo.playbackParameters.speed}x")
            val ahead = (exo.bufferedPosition - exo.currentPosition).coerceAtLeast(0L)
            add("Buffered" to "+${formatDuration(ahead)}")
            if (counters != null) {
                add("Frames" to "${counters.renderedOutputBufferCount} shown · ${counters.droppedBufferCount} dropped")
                add("Display fps" to String.format(Locale.US, "%.1f", displayFps))
            }
            if (collector.bandwidth > 0) add("Bandwidth" to formatBitrate(collector.bandwidth))
        }
    )
    return out
}

fun StatSection.toText(): String = buildString {
    append(title.uppercase())
    rows.forEach { (k, v) ->
        append('\n')
        append("  ")
        append(k.padEnd(11))
        append(v)
    }
}

/** One row set per track, so the info sheet can list every audio / video / subtitle track. */
fun trackSections(tracks: Tracks): List<StatSection> {
    val out = ArrayList<StatSection>()
    var v = 0
    var a = 0
    var t = 0
    tracks.groups.forEach { g ->
        val kind = when (g.type) {
            C.TRACK_TYPE_VIDEO -> "Video"
            C.TRACK_TYPE_AUDIO -> "Audio"
            C.TRACK_TYPE_TEXT -> "Subtitle"
            else -> null
        } ?: return@forEach
        for (i in 0 until g.length) {
            val f: Format = g.getTrackFormat(i)
            val n = when (g.type) {
                C.TRACK_TYPE_VIDEO -> ++v
                C.TRACK_TYPE_AUDIO -> ++a
                else -> ++t
            }
            val state = when {
                g.isTrackSelected(i) -> " · playing"
                !g.isTrackSupported(i) -> " · not supported on this device"
                else -> ""
            }
            val rows = buildList {
                add("Codec" to friendlyCodec(f.sampleMimeType))
                f.codecs?.takeIf { it.isNotBlank() }?.let { add("Profile" to it) }
                if (f.width > 0) add("Size" to "${f.width}×${f.height}")
                if (f.frameRate > 0f) add("Frame rate" to String.format(Locale.US, "%.3f fps", f.frameRate))
                if (f.channelCount > 0) add("Channels" to channelName(f.channelCount))
                if (f.sampleRate > 0) add("Sample rate" to "${f.sampleRate} Hz")
                if (f.bitrate > 0) add("Bitrate" to formatBitrate(f.bitrate.toLong()))
                f.language?.takeIf { it.isNotBlank() && it != "und" }?.let { add("Language" to it) }
                f.label?.takeIf { it.isNotBlank() }?.let { add("Title" to it) }
            }
            out += StatSection("$kind track $n$state", rows)
        }
    }
    return out
}
