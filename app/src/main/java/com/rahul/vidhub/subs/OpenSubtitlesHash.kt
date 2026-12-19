package com.rahul.vidhub.subs

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * OpenSubtitles "moviehash": file size + 64-bit sums of the first and last 64 KB.
 * Lets the API return subtitles that match this exact release. Local files only.
 */
object OpenSubtitlesHash {
    private const val CHUNK = 65536

    suspend fun compute(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val ch = FileInputStream(pfd.fileDescriptor).channel
                val size = ch.size()
                if (size < CHUNK * 2) return@use null
                var hash = size
                val buf = ByteBuffer.allocate(CHUNK).order(ByteOrder.LITTLE_ENDIAN)
                for (start in longArrayOf(0L, size - CHUNK)) {
                    buf.clear()
                    while (buf.hasRemaining()) {
                        if (ch.read(buf, start + buf.position()) < 0) break
                    }
                    buf.flip()
                    val longs = buf.asLongBuffer()
                    while (longs.hasRemaining()) hash += longs.get()
                }
                String.format("%016x", hash)
            }
        }.getOrNull()
    }
}
