package com.rahul.vidhub.ui

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.util.Locale

data class InfoSection(val title: String, val rows: List<Pair<String, String>>)

/** MIME type -> readable codec name, used by the library info sheet and the player stats. */
fun friendlyCodec(mime: String?): String = when (mime?.lowercase()) {
    null, "" -> "Unknown"
    "video/avc" -> "H.264 / AVC"
    "video/hevc" -> "H.265 / HEVC"
    "video/x-vnd.on2.vp9" -> "VP9"
    "video/x-vnd.on2.vp8" -> "VP8"
    "video/av01" -> "AV1"
    "video/mp4v-es" -> "MPEG-4 Part 2"
    "video/mpeg2" -> "MPEG-2"
    "video/mpeg" -> "MPEG-1"
    "video/3gpp" -> "H.263"
    "video/dolby-vision" -> "Dolby Vision"
    "video/wvc1", "video/x-ms-wmv" -> "VC-1 / WMV"
    "audio/mp4a-latm" -> "AAC"
    "audio/ac3" -> "AC-3 (Dolby Digital)"
    "audio/eac3" -> "E-AC-3 (Dolby Digital Plus)"
    "audio/eac3-joc" -> "E-AC-3 JOC (Dolby Atmos)"
    "audio/true-hd" -> "Dolby TrueHD"
    "audio/vnd.dts" -> "DTS"
    "audio/vnd.dts.hd" -> "DTS-HD"
    "audio/vnd.dts.hd;profile=lbr" -> "DTS Express"
    "audio/opus" -> "Opus"
    "audio/vorbis" -> "Vorbis"
    "audio/flac" -> "FLAC"
    "audio/mpeg" -> "MP3"
    "audio/mpeg-l2" -> "MP2"
    "audio/raw" -> "PCM"
    "audio/alac" -> "ALAC"
    "audio/3gpp" -> "AMR-NB"
    "audio/amr-wb" -> "AMR-WB"
    "application/x-subrip" -> "SubRip (SRT)"
    "text/vtt" -> "WebVTT"
    "text/x-ssa" -> "ASS / SSA"
    "application/pgs" -> "PGS (Blu-ray image)"
    "application/vobsub" -> "VobSub (DVD image)"
    "application/dvbsubs" -> "DVB subtitles"
    "application/x-quicktime-tx3g" -> "tx3g"
    "application/ttml+xml" -> "TTML"
    "application/cea-608" -> "CEA-608 captions"
    "application/cea-708" -> "CEA-708 captions"
    "video/mp4" -> "MP4"
    "video/webm" -> "WebM"
    "video/x-matroska" -> "Matroska (MKV)"
    "video/mp2t" -> "MPEG-TS"
    "video/x-flv" -> "FLV"
    "video/avi", "video/x-msvideo" -> "AVI"
    "application/x-mpegurl", "application/vnd.apple.mpegurl" -> "HLS"
    "application/dash+xml" -> "DASH"
    else -> mime
}

fun formatBitrate(bps: Long): String = when {
    bps >= 1_000_000 -> String.format(Locale.US, "%.2f Mb/s", bps / 1_000_000.0)
    bps >= 1_000 -> String.format(Locale.US, "%.0f kb/s", bps / 1_000.0)
    else -> "$bps b/s"
}

private fun MediaFormat.intOrNull(key: String): Int? =
    if (containsKey(key)) runCatching { getInteger(key) }.getOrNull() else null

private fun MediaFormat.longOrNull(key: String): Long? =
    if (containsKey(key)) runCatching { getLong(key) }.getOrNull() else null

private fun MediaFormat.stringOrNull(key: String): String? =
    if (containsKey(key)) runCatching { getString(key) }.getOrNull() else null

private fun MediaFormat.frameRateOrNull(): Float? {
    if (!containsKey(MediaFormat.KEY_FRAME_RATE)) return null
    return runCatching { getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
        .recoverCatching { getFloat(MediaFormat.KEY_FRAME_RATE) }
        .getOrNull()
        ?.takeIf { it > 0f }
}

/** Reads track details of a local video without playing it (codec, size, frame rate, bitrate...). */
fun readMediaInfo(context: Context, uri: Uri): List<InfoSection> {
    val out = ArrayList<InfoSection>()
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, uri, null)
        var v = 0
        var a = 0
        var s = 0
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.stringOrNull(MediaFormat.KEY_MIME) ?: continue
            val rows = ArrayList<Pair<String, String>>()
            rows += "Codec" to friendlyCodec(mime)
            rows += "MIME type" to mime
            val title: String
            when {
                mime.startsWith("video/") -> {
                    v++
                    title = "Video track $v"
                    val w = f.intOrNull(MediaFormat.KEY_WIDTH)
                    val h = f.intOrNull(MediaFormat.KEY_HEIGHT)
                    if (w != null && h != null) rows += "Size" to "$w×$h"
                    f.frameRateOrNull()?.let { rows += "Frame rate" to String.format(Locale.US, "%.3f fps", it) }
                    f.intOrNull(MediaFormat.KEY_BIT_RATE)?.let { rows += "Bitrate" to formatBitrate(it.toLong()) }
                    f.intOrNull(MediaFormat.KEY_ROTATION)?.takeIf { it != 0 }?.let { rows += "Rotation" to "$it°" }
                    val std = f.intOrNull(MediaFormat.KEY_COLOR_STANDARD)?.let {
                        when (it) {
                            MediaFormat.COLOR_STANDARD_BT709 -> "BT.709"
                            MediaFormat.COLOR_STANDARD_BT601_PAL, MediaFormat.COLOR_STANDARD_BT601_NTSC -> "BT.601"
                            MediaFormat.COLOR_STANDARD_BT2020 -> "BT.2020"
                            else -> null
                        }
                    }
                    val transfer = f.intOrNull(MediaFormat.KEY_COLOR_TRANSFER)?.let {
                        when (it) {
                            MediaFormat.COLOR_TRANSFER_SDR_VIDEO -> "SDR"
                            MediaFormat.COLOR_TRANSFER_ST2084 -> "HDR10 (PQ)"
                            MediaFormat.COLOR_TRANSFER_HLG -> "HLG"
                            else -> null
                        }
                    }
                    val range = f.intOrNull(MediaFormat.KEY_COLOR_RANGE)?.let {
                        when (it) {
                            MediaFormat.COLOR_RANGE_FULL -> "full range"
                            MediaFormat.COLOR_RANGE_LIMITED -> "limited range"
                            else -> null
                        }
                    }
                    val color = listOfNotNull(std, transfer, range).joinToString(" · ")
                    if (color.isNotBlank()) rows += "Color" to color
                }

                mime.startsWith("audio/") -> {
                    a++
                    title = "Audio track $a"
                    f.intOrNull(MediaFormat.KEY_CHANNEL_COUNT)?.let { rows += "Channels" to channelName(it) }
                    f.intOrNull(MediaFormat.KEY_SAMPLE_RATE)?.let { rows += "Sample rate" to "$it Hz" }
                    f.intOrNull(MediaFormat.KEY_BIT_RATE)?.let { rows += "Bitrate" to formatBitrate(it.toLong()) }
                }

                else -> {
                    s++
                    title = "Other track $s"
                }
            }
            f.stringOrNull(MediaFormat.KEY_LANGUAGE)?.takeIf { it.isNotBlank() && it != "und" }
                ?.let { rows += "Language" to it }
            f.longOrNull(MediaFormat.KEY_DURATION)?.takeIf { it > 0 }
                ?.let { rows += "Duration" to formatDuration(it / 1000) }
            out += InfoSection(title, rows)
        }
    } catch (_: Exception) {
        // Unreadable file: the caller shows whatever it already knows.
    } finally {
        extractor.release()
    }
    return out
}

fun channelName(count: Int): String = when (count) {
    1 -> "Mono"
    2 -> "Stereo"
    6 -> "5.1"
    8 -> "7.1"
    else -> "$count channels"
}
