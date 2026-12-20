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

    /** 0 = hardware first, FFmpeg as fallback. 1 = prefer FFmpeg software decoders. */
    var decoderMode: Int
        get() = sp.getInt("decoder", 0)
        set(v) { sp.edit().putInt("decoder", v).apply() }

    var subScale: Float
        get() = sp.getFloat("sub_scale", 1f)
        set(v) { sp.edit().putFloat("sub_scale", v).apply() }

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
}
