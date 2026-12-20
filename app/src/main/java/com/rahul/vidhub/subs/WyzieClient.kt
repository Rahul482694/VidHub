package com.rahul.vidhub.subs

import com.rahul.vidhub.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class SubtitleException(message: String) : Exception(message)

/** A movie or series found by title. Wyzie searches by IMDb id, so we look the title up first. */
data class TitleHit(
    val imdbId: String,
    val name: String,
    val year: String?,
    val isSeries: Boolean,
    val poster: String?
)

data class WyzieSub(
    val id: String,
    val url: String,
    val language: String,
    val display: String,
    val format: String,
    val release: String,
    val fileName: String,
    val downloads: Int,
    val hearingImpaired: Boolean,
    val source: String
)

/**
 * Subtitle search through Wyzie Subs (sub.wyzie.io).
 * Needs a free personal key from sub.wyzie.io/redeem (1,000 requests per day).
 * Title lookup uses Stremio's public Cinemeta catalog, because Wyzie needs an IMDb or TMDB id.
 */
class WyzieClient(private val prefs: Prefs) {

    companion object {
        private const val BASE = "https://sub.wyzie.io"
        private const val CINEMETA = "https://v3-cinemeta.strem.io/catalog"
        private val http: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private inline fun <T> network(block: () -> T): T = try {
        block()
    } catch (e: IOException) {
        throw SubtitleException("Couldn't reach the subtitle server. Check your connection.")
    }

    private fun get(url: String): String = network {
        http.newCall(Request.Builder().url(url).header("User-Agent", "VidHub/1.0").build()).execute().use { r ->
            val body = r.body?.string().orEmpty()
            if (!r.isSuccessful) {
                throw SubtitleException(
                    when (r.code) {
                        401 -> "Wyzie rejected the key. Check it in Settings."
                        402 -> "Your Wyzie balance is empty."
                        403 -> "Wyzie refused this key for this request."
                        429 -> "Daily Wyzie limit reached (1,000 requests on a free key). Try again after midnight UTC."
                        else -> "Subtitle server error ${r.code}."
                    }
                )
            }
            body
        }
    }

    /** Looks up movies and series matching [query]. */
    suspend fun searchTitles(query: String): List<TitleHit> = withContext(Dispatchers.IO) {
        val q = java.net.URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")
        if (q.isBlank()) throw SubtitleException("Type a title to search for.")
        coroutineScope {
            val movies = async { runCatching { catalog("movie", q) }.getOrDefault(emptyList()) }
            val series = async { runCatching { catalog("series", q) }.getOrDefault(emptyList()) }
            (movies.await().take(6) + series.await().take(6))
        }
    }

    private fun catalog(type: String, encodedQuery: String): List<TitleHit> {
        val metas = JSONObject(get("$CINEMETA/$type/top/search=$encodedQuery.json")).optJSONArray("metas")
            ?: return emptyList()
        return buildList {
            for (i in 0 until metas.length()) {
                val m = metas.optJSONObject(i) ?: continue
                val id = m.optString("imdb_id").ifBlank { m.optString("id") }
                if (!id.startsWith("tt")) continue
                add(
                    TitleHit(
                        imdbId = id,
                        name = m.optString("name"),
                        year = m.optString("releaseInfo").ifBlank { null },
                        isSeries = type == "series",
                        poster = m.optString("poster").ifBlank { null }
                    )
                )
            }
        }
    }

    suspend fun search(
        imdbId: String,
        season: Int?,
        episode: Int?,
        languages: String,
        fileName: String?
    ): List<WyzieSub> = withContext(Dispatchers.IO) {
        val key = prefs.wyzieKey.trim()
        if (key.isEmpty()) throw SubtitleException("Add your free Wyzie key in Settings first.")
        val url = "$BASE/search".toHttpUrl().newBuilder().apply {
            addQueryParameter("id", imdbId)
            if (season != null && episode != null) {
                addQueryParameter("season", season.toString())
                addQueryParameter("episode", episode.toString())
            }
            languages.replace(" ", "").lowercase().takeIf { it.isNotBlank() }?.let { addQueryParameter("language", it) }
            fileName?.takeIf { it.isNotBlank() }?.let { addQueryParameter("fileName", it) }
            addQueryParameter("key", key)
        }.build()

        val text = get(url.toString()).trim()
        val arr: JSONArray = if (text.startsWith("[")) {
            JSONArray(text)
        } else {
            val o = JSONObject(text)
            o.optJSONArray("results") ?: o.optJSONArray("data") ?: o.optJSONArray("subtitles") ?: JSONArray()
        }
        buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                val u = s.optString("url")
                if (u.isBlank()) continue
                add(
                    WyzieSub(
                        id = s.optString("id"),
                        url = u,
                        language = s.optString("language"),
                        display = s.optString("display").ifBlank { s.optString("language") },
                        format = s.optString("format").ifBlank { "srt" },
                        release = s.optString("release"),
                        fileName = s.optString("fileName"),
                        downloads = s.optInt("downloadCount"),
                        hearingImpaired = s.optBoolean("isHearingImpaired"),
                        source = s.optString("source")
                    )
                )
            }
        }
    }

    suspend fun download(sub: WyzieSub): ByteArray = withContext(Dispatchers.IO) {
        network {
            http.newCall(Request.Builder().url(sub.url).header("User-Agent", "VidHub/1.0").build()).execute().use { r ->
                if (!r.isSuccessful) throw SubtitleException("Subtitle download failed (${r.code}).")
                r.body?.bytes()?.takeIf { it.isNotEmpty() } ?: throw SubtitleException("Subtitle file was empty.")
            }
        }
    }
}
