package com.rahul.vidhub.data

import android.content.Context

enum class SortOrder(val label: String) {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    NAME_AZ("Name A–Z"),
    NAME_ZA("Name Z–A"),
    LARGEST("Largest first"),
    LONGEST("Longest first")
}

/** Small settings store (app-private SharedPreferences). */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("vidhub", Context.MODE_PRIVATE)

    /** 0 = follow system, 1 = light, 2 = dark */
    var themeMode: Int
        get() = sp.getInt("theme", 0)
        set(v) { sp.edit().putInt("theme", v).apply() }

    var amoled: Boolean
        get() = sp.getBoolean("amoled", false)
        set(v) { sp.edit().putBoolean("amoled", v).apply() }

    var grid: Boolean
        get() = sp.getBoolean("grid", true)
        set(v) { sp.edit().putBoolean("grid", v).apply() }

    var sort: SortOrder
        get() = runCatching { SortOrder.valueOf(sp.getString("sort", null) ?: "NEWEST") }
            .getOrDefault(SortOrder.NEWEST)
        set(v) { sp.edit().putString("sort", v.name).apply() }

    // ---- Look and feel ----
    var dynamicColor: Boolean
        get() = sp.getBoolean("dynamic", true)
        set(v) { sp.edit().putBoolean("dynamic", v).apply() }

    /** Accent hue in degrees (0..360), used when Material You colors are off. */
    var accentHue: Float
        get() = sp.getFloat("hue", 250f)
        set(v) { sp.edit().putFloat("hue", v).apply() }

    var glass: Boolean
        get() = sp.getBoolean("glass", true)
        set(v) { sp.edit().putBoolean("glass", v).apply() }

    /** Strength of the glass tint, 0 = clear glass, 1 = almost solid. */
    var glassOpacity: Float
        get() = sp.getFloat("glass_opacity", 0.45f)
        set(v) { sp.edit().putFloat("glass_opacity", v).apply() }

    /** Backdrop blur radius in dp. */
    var glassBlur: Float
        get() = sp.getFloat("glass_blur", 24f)
        set(v) { sp.edit().putFloat("glass_blur", v).apply() }

    // ---- Player ----
    var statsOverlay: Boolean
        get() = sp.getBoolean("stats", false)
        set(v) { sp.edit().putBoolean("stats", v).apply() }

    /** 0 = hardware decoding (MediaCodec) with automatic fallback. 1 = software decoding. */
    var decoderMode: Int
        get() = sp.getInt("decoder", 0)
        set(v) { sp.edit().putInt("decoder", v).apply() }

    var subScale: Float
        get() = sp.getFloat("sub_scale", 1f)
        set(v) { sp.edit().putFloat("sub_scale", v).apply() }

    /** Contents of mpv.conf (applied at player start). */
    var mpvConf: String
        get() = sp.getString("mpv_conf", DEFAULT_CONF) ?: DEFAULT_CONF
        set(v) { sp.edit().putString("mpv_conf", v).apply() }

    /** yt-dlp quality cap in pixels of height; 0 = best available. */
    var ytMaxHeight: Int
        get() = sp.getInt("yt_height", 0)
        set(v) { sp.edit().putInt("yt_height", v).apply() }

    /** Prefer H.264 streams (hardware decoders handle them best). */
    var ytPreferAvc: Boolean
        get() = sp.getBoolean("yt_avc", true)
        set(v) { sp.edit().putBoolean("yt_avc", v).apply() }

    /** Seconds skipped by the skip buttons and double tap. */
    var seekStep: Int
        get() = sp.getInt("seek_step", 10)
        set(v) { sp.edit().putInt("seek_step", v).apply() }

    var autoNext: Boolean
        get() = sp.getBoolean("auto_next", true)
        set(v) { sp.edit().putBoolean("auto_next", v).apply() }

    /** Enter picture-in-picture when leaving the player with Home. */
    var autoPip: Boolean
        get() = sp.getBoolean("auto_pip", false)
        set(v) { sp.edit().putBoolean("auto_pip", v).apply() }

    // ---- OpenSubtitles ----
    var osApiKey: String
        get() = sp.getString("os_key", "") ?: ""
        set(v) { sp.edit().putString("os_key", v).apply() }

    var osUser: String
        get() = sp.getString("os_user", "") ?: ""
        set(v) { sp.edit().putString("os_user", v).apply() }

    var osPass: String
        get() = sp.getString("os_pass", "") ?: ""
        set(v) { sp.edit().putString("os_pass", v).apply() }

    /** Comma separated ISO 639-1 codes, e.g. "en" or "en,hi". */
    var subLang: String
        get() = sp.getString("sub_lang", "en") ?: "en"
        set(v) { sp.edit().putString("sub_lang", v).apply() }

    // ---- Recently played links ----
    var recentLinks: List<String>
        get() = (sp.getString("recent_links", "") ?: "").split('\n').filter { it.isNotBlank() }
        set(v) { sp.edit().putString("recent_links", v.joinToString("\n")).apply() }

    fun addRecentLink(url: String) {
        recentLinks = (listOf(url) + recentLinks.filter { it != url }).take(8)
    }

    fun removeRecentLink(url: String) {
        recentLinks = recentLinks.filter { it != url }
    }

    companion object {
        const val DEFAULT_CONF = """# VidHub mpv.conf  (one option per line, same syntax as desktop mpv)
# Examples:
# scale=ewa_lanczossharp
# deband=yes
# video-sync=display-resample
# interpolation=yes
# tone-mapping=bt.2390
# sub-font-size=48
"""
    }
}
