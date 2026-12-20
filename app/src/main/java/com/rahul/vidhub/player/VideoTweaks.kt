package com.rahul.vidhub.player

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue

/** Live picture adjustments (like mpv's brightness / contrast / saturation), applied to the video surface. */
class VideoTweaks {
    var brightness by mutableFloatStateOf(0f)   // -0.5 .. 0.5
    var contrast by mutableFloatStateOf(1f)     //  0.5 .. 1.5
    var saturation by mutableFloatStateOf(1f)   //  0   .. 2

    val isDefault: Boolean
        get() = brightness == 0f && contrast == 1f && saturation == 1f

    fun reset() {
        brightness = 0f
        contrast = 1f
        saturation = 1f
    }

    /** A paint carrying the color filter, or null when nothing is adjusted. */
    fun paint(): Paint? {
        if (isDefault) return null
        val c = contrast
        val t = (-0.5f * c + 0.5f + brightness) * 255f
        val sat = ColorMatrix().apply { setSaturation(saturation) }
        val con = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        sat.postConcat(con)
        return Paint().apply { colorFilter = ColorMatrixColorFilter(sat) }
    }
}
