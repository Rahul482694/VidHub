package com.rahul.vidhub.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private fun hsl(h: Float, s: Float, l: Float): Color =
    Color.hsl(((h % 360f) + 360f) % 360f, s, l)

/** A Material-style color scheme generated from one accent hue. */
fun accentScheme(hue: Float, dark: Boolean): ColorScheme {
    val h = hue
    val t = hue + 60f
    return if (dark) {
        darkColorScheme(
            primary = hsl(h, .85f, .78f),
            onPrimary = hsl(h, .70f, .16f),
            primaryContainer = hsl(h, .50f, .30f),
            onPrimaryContainer = hsl(h, .95f, .90f),
            secondary = hsl(h, .35f, .78f),
            onSecondary = hsl(h, .30f, .18f),
            secondaryContainer = hsl(h, .22f, .28f),
            onSecondaryContainer = hsl(h, .45f, .90f),
            tertiary = hsl(t, .50f, .78f),
            onTertiary = hsl(t, .40f, .18f),
            tertiaryContainer = hsl(t, .28f, .30f),
            onTertiaryContainer = hsl(t, .65f, .90f),
            background = hsl(h, .14f, .09f),
            onBackground = hsl(h, .15f, .91f),
            surface = hsl(h, .14f, .09f),
            onSurface = hsl(h, .15f, .91f),
            surfaceVariant = hsl(h, .14f, .26f),
            onSurfaceVariant = hsl(h, .18f, .80f),
            surfaceDim = hsl(h, .14f, .08f),
            surfaceBright = hsl(h, .12f, .26f),
            surfaceContainerLowest = hsl(h, .14f, .06f),
            surfaceContainerLow = hsl(h, .14f, .11f),
            surfaceContainer = hsl(h, .14f, .13f),
            surfaceContainerHigh = hsl(h, .14f, .17f),
            surfaceContainerHighest = hsl(h, .14f, .21f),
            outline = hsl(h, .10f, .60f),
            outlineVariant = hsl(h, .14f, .32f)
        )
    } else {
        lightColorScheme(
            primary = hsl(h, .55f, .40f),
            onPrimary = Color.White,
            primaryContainer = hsl(h, .95f, .90f),
            onPrimaryContainer = hsl(h, .80f, .15f),
            secondary = hsl(h, .28f, .40f),
            onSecondary = Color.White,
            secondaryContainer = hsl(h, .50f, .90f),
            onSecondaryContainer = hsl(h, .40f, .14f),
            tertiary = hsl(t, .35f, .40f),
            onTertiary = Color.White,
            tertiaryContainer = hsl(t, .60f, .90f),
            onTertiaryContainer = hsl(t, .50f, .14f),
            background = hsl(h, .40f, .98f),
            onBackground = hsl(h, .20f, .10f),
            surface = hsl(h, .40f, .98f),
            onSurface = hsl(h, .20f, .10f),
            surfaceVariant = hsl(h, .30f, .90f),
            onSurfaceVariant = hsl(h, .15f, .30f),
            surfaceDim = hsl(h, .20f, .87f),
            surfaceBright = hsl(h, .40f, .98f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = hsl(h, .40f, .96f),
            surfaceContainer = hsl(h, .30f, .94f),
            surfaceContainerHigh = hsl(h, .25f, .92f),
            surfaceContainerHighest = hsl(h, .22f, .90f),
            outline = hsl(h, .10f, .45f),
            outlineVariant = hsl(h, .20f, .80f)
        )
    }
}

/**
 * One theme for the whole app. The library AND the player both wrap their content in this,
 * so colors, shapes, typography and glass settings are identical on both screens.
 */
@Composable
fun VidHubTheme(settings: UiSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    var scheme = if (settings.dynamicColor && Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        accentScheme(settings.accentHue, dark)
    }
    if (dark && settings.amoled) {
        scheme = scheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0A0A),
            surfaceContainer = Color(0xFF101010),
            surfaceContainerHigh = Color(0xFF181818),
            surfaceContainerHighest = Color(0xFF202020)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(
        LocalGlassConfig provides GlassConfig(settings.glass, settings.glassOpacity, settings.glassBlur)
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
