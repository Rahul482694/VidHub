package com.rahul.vidhub.player

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.rahul.vidhub.mpv.MpvEngine

/** The surface libmpv renders into. */
@Composable
fun MpvSurface(engine: MpvEngine, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SurfaceView(ctx).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(h: SurfaceHolder) { engine.surfaceCreated(h.surface) }
                    override fun surfaceChanged(h: SurfaceHolder, format: Int, w: Int, hh: Int) {
                        engine.surfaceChanged(w, hh)
                    }
                    override fun surfaceDestroyed(h: SurfaceHolder) { engine.surfaceDestroyed() }
                })
            }
        }
    )
}
