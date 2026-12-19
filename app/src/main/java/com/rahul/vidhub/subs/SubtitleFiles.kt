package com.rahul.vidhub.subs

import android.content.Context
import androidx.media3.common.MimeTypes
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** Decodes subtitle bytes as UTF-8, falling back to Windows-1252 for old files. */
fun ByteArray.toUtf8Text(): String {
    val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    return try {
        decoder.decode(ByteBuffer.wrap(this)).toString().removePrefix("\uFEFF")
    } catch (e: CharacterCodingException) {
        String(this, Charset.forName("windows-1252"))
    }
}

fun subtitleMime(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
    "vtt" -> MimeTypes.TEXT_VTT
    "ass", "ssa" -> MimeTypes.TEXT_SSA
    "ttml", "xml", "dfxp" -> MimeTypes.APPLICATION_TTML
    else -> MimeTypes.APPLICATION_SUBRIP
}

val SUBTITLE_EXTENSIONS = listOf("srt", "vtt", "ass", "ssa", "ttml", "xml", "dfxp")

object SubtitleFiles {
    /** Saves a subtitle (re-encoded as UTF-8) in app storage and returns its path. */
    fun save(context: Context, videoKey: String, raw: ByteArray, ext: String): String {
        val dir = File(context.filesDir, "subs").apply { mkdirs() }
        val file = File(dir, "${videoKey.hashCode().toUInt()}_${System.currentTimeMillis()}.$ext")
        file.writeText(raw.toUtf8Text(), Charsets.UTF_8)
        return file.absolutePath
    }
}

/** Remembers which subtitle files belong to which video, so they reload next time. */
class SubStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("subs", Context.MODE_PRIVATE)

    fun list(videoKey: String): List<String> =
        (sp.getStringSet(videoKey, emptySet()) ?: emptySet())
            .filter { File(it).exists() }
            .sorted()

    fun add(videoKey: String, path: String) {
        val set = (sp.getStringSet(videoKey, emptySet()) ?: emptySet()).toMutableSet()
        set.add(path)
        sp.edit().putStringSet(videoKey, set).apply()
    }
}
