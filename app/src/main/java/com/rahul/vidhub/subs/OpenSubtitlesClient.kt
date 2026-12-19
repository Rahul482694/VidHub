package com.rahul.vidhub.subs

import com.rahul.vidhub.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class SubtitleException(message: String) : Exception(message)

data class SubResult(
    val fileId: Long,
    val release: String,
    val language: String,
    val downloads: Int,
    val hearingImpaired: Boolean,
    val hashMatch: Boolean,
    val rating: Double
)

/**
 * Minimal OpenSubtitles.com REST client.
 * Needs a free API key (searching) plus an account login (downloading).
 */
class OpenSubtitlesClient(private val prefs: Prefs) {

    companion object {
        private const val UA = "VidHub v1.0"
        private const val DEFAULT_BASE = "https://api.opensubtitles.com/api/v1"
        private val JSON = "application/json".toMediaType()
        private val http: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        @Volatile private var token: String? = null
        @Volatile private var downloadBase: String = DEFAULT_BASE

        /** Call after credentials change so the next request logs in again. */
        fun resetSession() {
            token = null
            downloadBase = DEFAULT_BASE
        }
    }

    private fun request(url: HttpUrl): Request.Builder = Request.Builder()
        .url(url)
        .header("Api-Key", prefs.osApiKey.trim())
        .header("User-Agent", UA)
        .header("Accept", "application/json")

    private inline fun <T> network(block: () -> T): T = try {
        block()
    } catch (e: IOException) {
        throw SubtitleException("Couldn't reach OpenSubtitles. Check your connection.")
    }

    private fun errorMessage(code: Int, body: String): String {
        val msg = runCatching { JSONObject(body).optString("message") }.getOrDefault("")
        val text = when (code) {
            401 -> "Login failed. Check your OpenSubtitles username and password."
            403 -> "OpenSubtitles rejected the API key."
            406 -> "Daily subtitle download limit reached on your OpenSubtitles account."
            429 -> "Too many requests. Wait a few seconds and try again."
            else -> "OpenSubtitles error $code."
        }
        return if (msg.isBlank() || code == 406) text else "$text ($msg)"
    }

    private fun requireKey() {
        if (prefs.osApiKey.isBlank()) throw SubtitleException("Add your OpenSubtitles API key first.")
    }

    suspend fun search(query: String, languages: String, movieHash: String?): List<SubResult> =
        withContext(Dispatchers.IO) {
            requireKey()
            // The API asks for lowercase values and alphabetically ordered parameters.
            val params = sortedMapOf<String, String>()
            languages.replace(" ", "").lowercase().takeIf { it.isNotBlank() }?.let { params["languages"] = it }
            movieHash?.let { params["moviehash"] = it }
            query.trim().lowercase().takeIf { it.isNotBlank() }?.let { params["query"] = it }
            if (params.keys.none { it == "query" || it == "moviehash" }) {
                throw SubtitleException("Type a title to search for.")
            }
            val url = "$DEFAULT_BASE/subtitles".toHttpUrl().newBuilder().apply {
                params.forEach { (k, v) -> addQueryParameter(k, v) }
            }.build()

            network {
                http.newCall(request(url).build()).execute().use { r ->
                    val body = r.body?.string().orEmpty()
                    if (!r.isSuccessful) throw SubtitleException(errorMessage(r.code, body))
                    val data = JSONObject(body).optJSONArray("data") ?: return@use emptyList<SubResult>()
                    val out = ArrayList<SubResult>()
                    for (i in 0 until data.length()) {
                        val attrs = data.getJSONObject(i).optJSONObject("attributes") ?: continue
                        val file = attrs.optJSONArray("files")?.optJSONObject(0) ?: continue
                        out += SubResult(
                            fileId = file.optLong("file_id"),
                            release = attrs.optString("release").ifBlank { file.optString("file_name") },
                            language = attrs.optString("language"),
                            downloads = attrs.optInt("download_count"),
                            hearingImpaired = attrs.optBoolean("hearing_impaired"),
                            hashMatch = attrs.optBoolean("moviehash_match"),
                            rating = attrs.optDouble("ratings", 0.0)
                        )
                    }
                    out.sortedWith(
                        compareByDescending<SubResult> { it.hashMatch }.thenByDescending { it.downloads }
                    )
                }
            }
        }

    private fun login(): String {
        token?.let { return it }
        if (prefs.osUser.isBlank() || prefs.osPass.isBlank()) {
            throw SubtitleException("Add your OpenSubtitles username and password to download subtitles.")
        }
        val payload = JSONObject()
            .put("username", prefs.osUser.trim())
            .put("password", prefs.osPass)
            .toString()
            .toRequestBody(JSON)
        val req = request("$DEFAULT_BASE/login".toHttpUrl()).post(payload).build()
        return network {
            http.newCall(req).execute().use { r ->
                val body = r.body?.string().orEmpty()
                if (!r.isSuccessful) throw SubtitleException(errorMessage(r.code, body))
                val json = JSONObject(body)
                val t = json.optString("token")
                if (t.isBlank()) throw SubtitleException("Login failed. No token returned.")
                json.optString("base_url").takeIf { it.isNotBlank() }?.let {
                    downloadBase = "https://$it/api/v1"
                }
                token = t
                t
            }
        }
    }

    /** Downloads the subtitle as SRT and returns its raw bytes. */
    suspend fun download(fileId: Long): ByteArray = withContext(Dispatchers.IO) {
        requireKey()
        val t = login()
        val payload = JSONObject()
            .put("file_id", fileId)
            .put("sub_format", "srt")
            .toString()
            .toRequestBody(JSON)
        val req = request("$downloadBase/download".toHttpUrl())
            .header("Authorization", "Bearer $t")
            .post(payload)
            .build()
        network {
            val link = http.newCall(req).execute().use { r ->
                val body = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    if (r.code == 401) token = null
                    throw SubtitleException(errorMessage(r.code, body))
                }
                JSONObject(body).optString("link")
            }
            if (link.isBlank()) throw SubtitleException("OpenSubtitles didn't return a download link.")
            val fileReq = Request.Builder().url(link).header("User-Agent", UA).build()
            http.newCall(fileReq).execute().use { r ->
                if (!r.isSuccessful) throw SubtitleException("Subtitle download failed (${r.code}).")
                r.body?.bytes() ?: throw SubtitleException("Subtitle file was empty.")
            }
        }
    }
}
