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
