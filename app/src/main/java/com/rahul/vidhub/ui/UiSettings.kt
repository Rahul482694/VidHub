package com.rahul.vidhub.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.rahul.vidhub.data.Prefs

/**
 * Appearance and player settings as Compose state, saved to [Prefs] on every change.
 * The library and the player each create one, so both always read the same saved values.
 */
@Stable
class UiSettings(private val prefs: Prefs) {
    private val _theme = mutableIntStateOf(prefs.themeMode)
    private val _amoled = mutableStateOf(prefs.amoled)
    private val _dynamic = mutableStateOf(prefs.dynamicColor)
    private val _hue = mutableFloatStateOf(prefs.accentHue)
    private val _glass = mutableStateOf(prefs.glass)
    private val _opacity = mutableFloatStateOf(prefs.glassOpacity)
    private val _blur = mutableFloatStateOf(prefs.glassBlur)
    private val _stats = mutableStateOf(prefs.statsOverlay)
    private val _decoder = mutableIntStateOf(prefs.decoderMode)
    private val _subScale = mutableFloatStateOf(prefs.subScale)

    /** 0 = follow system, 1 = light, 2 = dark */
    var themeMode: Int
        get() = _theme.intValue
        set(v) { _theme.intValue = v; prefs.themeMode = v }

    var amoled: Boolean
        get() = _amoled.value
        set(v) { _amoled.value = v; prefs.amoled = v }

    var dynamicColor: Boolean
        get() = _dynamic.value
        set(v) { _dynamic.value = v; prefs.dynamicColor = v }

    var accentHue: Float
        get() = _hue.floatValue
        set(v) { _hue.floatValue = v; prefs.accentHue = v }

    var glass: Boolean
        get() = _glass.value
        set(v) { _glass.value = v; prefs.glass = v }

    var glassOpacity: Float
        get() = _opacity.floatValue
        set(v) { _opacity.floatValue = v; prefs.glassOpacity = v }

    var glassBlur: Float
        get() = _blur.floatValue
        set(v) { _blur.floatValue = v; prefs.glassBlur = v }

    var statsOverlay: Boolean
        get() = _stats.value
        set(v) { _stats.value = v; prefs.statsOverlay = v }

    var decoderMode: Int
        get() = _decoder.intValue
        set(v) { _decoder.intValue = v; prefs.decoderMode = v }

    var subScale: Float
        get() = _subScale.floatValue
        set(v) { _subScale.floatValue = v; prefs.subScale = v }

    /** Re-reads everything from disk (used when returning from the player). */
    fun reload() {
        _theme.intValue = prefs.themeMode
        _amoled.value = prefs.amoled
        _dynamic.value = prefs.dynamicColor
        _hue.floatValue = prefs.accentHue
        _glass.value = prefs.glass
        _opacity.floatValue = prefs.glassOpacity
        _blur.floatValue = prefs.glassBlur
        _stats.value = prefs.statsOverlay
        _decoder.intValue = prefs.decoderMode
        _subScale.floatValue = prefs.subScale
    }
}
