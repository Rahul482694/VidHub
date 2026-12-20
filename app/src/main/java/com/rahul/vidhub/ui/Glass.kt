package com.rahul.vidhub.ui

import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

/** What the user chose in Settings: glass on/off, tint strength and blur radius. */
data class GlassConfig(
    val enabled: Boolean = true,
    val opacity: Float = 0.45f,
    val blurDp: Float = 24f
)

val LocalGlassConfig = compositionLocalOf { GlassConfig() }

/**
 * Holds a recording of the content that sits BEHIND glass panels (the video, or the library grid).
 * Panels draw a blurred copy of this recording, so the glass really shows what is behind it.
 */
@Stable
class GlassState(val layer: GraphicsLayer) {
    /** Where the recorded content sits on screen. */
    var origin by mutableStateOf(Offset.Zero)

    /** Bumped whenever the source redraws, so panels refresh their blurred copy. */
    val tick = mutableIntStateOf(0)
    private var counter = 0

    fun bump() {
        counter += 1
        tick.intValue = counter
    }
}

@Composable
fun rememberGlassState(): GlassState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassState(layer) }
}

/** Marks content as the backdrop that glass panels blur. Panels must NOT be inside this content. */
fun Modifier.glassSource(state: GlassState): Modifier =
    this
        .onGloballyPositioned { state.origin = it.positionInRoot() }
        .drawWithContent {
            state.layer.record { this@drawWithContent.drawContent() }
            drawLayer(state.layer)
            state.bump()
        }

/**
 * Real glass: a blurred, slightly over-saturated copy of whatever is behind the panel,
 * a tint (opacity is user-controlled), a soft top sheen and a bright rim light on the edge.
 * Falls back to a solid surface when glass is switched off.
 */
@Composable
fun Modifier.glass(state: GlassState, shape: Shape): Modifier {
    val cfg = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme
    val tint = scheme.surfaceContainerHigh
    val blurLayer = rememberGraphicsLayer()
    var offset by remember { mutableStateOf(Offset.Zero) }
    val blurPx = with(LocalDensity.current) { cfg.blurDp.dp.toPx() }
    val rim = remember {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.60f), Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.28f))
        )
    }
    val sheen = remember {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.18f), Color.Transparent, Color.White.copy(alpha = 0.05f))
        )
    }

    SideEffect {
        // Blur needs Android 12+. Older versions still get tint, sheen and rim.
        blurLayer.renderEffect =
            if (cfg.enabled && blurPx >= 1f && Build.VERSION.SDK_INT >= 31) {
                BlurEffect(blurPx, blurPx, TileMode.Clamp)
            } else {
                null
            }
        blurLayer.colorFilter =
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.6f) })
    }

    if (!cfg.enabled) {
        return this.clip(shape).background(scheme.surfaceContainerHigh)
    }

    val opacity = cfg.opacity.coerceIn(0f, 1f)
    return this
        .onGloballyPositioned { offset = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            @Suppress("UNUSED_EXPRESSION")
            state.tick.intValue
            val dx = offset.x - state.origin.x
            val dy = offset.y - state.origin.y
            blurLayer.record {
                translate(-dx, -dy) { drawLayer(state.layer) }
            }
            drawLayer(blurLayer)
            drawRect(tint.copy(alpha = opacity))
            drawRect(sheen)
        }
        .border(1.dp, rim, shape)
}

/** Bottom sheet that matches the glass look: translucent surface with the whole screen blurred behind it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val cfg = LocalGlassConfig.current
    val colors = MaterialTheme.colorScheme
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = if (cfg.enabled) {
            colors.surfaceContainerHigh.copy(alpha = cfg.opacity.coerceIn(0.30f, 0.96f))
        } else {
            colors.surfaceContainerLow
        },
        contentColor = colors.onSurface,
        scrimColor = Color.Black.copy(alpha = if (cfg.enabled) 0.22f else 0.32f)
    ) {
        if (cfg.enabled) WindowBlur(cfg.blurDp)
        content()
    }
}

/** Asks Android to blur everything behind this sheet's window (Android 12+, when the device allows it). */
@Composable
private fun WindowBlur(blurDp: Float) {
    val view = LocalView.current
    val px = with(LocalDensity.current) { blurDp.dp.roundToPx() }
    SideEffect {
        if (Build.VERSION.SDK_INT >= 31) {
            runCatching {
                val root = view.rootView
                val lp = root.layoutParams as? WindowManager.LayoutParams ?: return@runCatching
                if (lp.blurBehindRadius != px) {
                    lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    lp.blurBehindRadius = px
                    val wm = view.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                    wm.updateViewLayout(root, lp)
                }
            }
        }
    }
}
