package com.rahul.vidhub.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.TextureView
import androidx.media3.common.VideoSize
import androidx.media3.ui.PlayerView
import java.io.File

/**
 * Saves the current video frame as a PNG at the video's own resolution.
 * Returns a short message for the user, or null when there was no frame to capture.
 */
fun saveScreenshot(context: Context, view: PlayerView?, size: VideoSize): String? {
    val texture = view?.videoSurfaceView as? TextureView ?: return null
    if (!texture.isAvailable) return null
    val w = (size.width * size.pixelWidthHeightRatio).toInt()
    val h = size.height
    val bitmap: Bitmap = (if (w > 0 && h > 0) texture.getBitmap(w, h) else texture.bitmap) ?: return null
    val name = "VidHub_${System.currentTimeMillis()}.png"

    return runCatching {
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/VidHub")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching null
            resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Screenshot saved to Pictures/VidHub"
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
            val file = File(dir, name)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            "Screenshot saved to ${file.absolutePath}"
        }
    }.getOrNull()
}
