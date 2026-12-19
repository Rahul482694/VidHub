package com.rahul.vidhub.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rahul.vidhub.data.AppDb
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.data.SortOrder
import com.rahul.vidhub.data.VideoItem
import com.rahul.vidhub.data.VideoRepository
import com.rahul.vidhub.data.WatchProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = VideoRepository(app)
    private val dao = AppDb.get(app).progress()
    val prefs = Prefs(app)

    private val allVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    val loading = MutableStateFlow(false)
    val loaded = MutableStateFlow(false)
    val query = MutableStateFlow("")
    val folder = MutableStateFlow<String?>(null)
    val sort = MutableStateFlow(prefs.sort)
    val grid = MutableStateFlow(prefs.grid)
    val themeMode = MutableStateFlow(prefs.themeMode)
    val amoled = MutableStateFlow(prefs.amoled)
    val recentLinks = MutableStateFlow(prefs.recentLinks)

    val progress: StateFlow<Map<String, WatchProgress>> =
        dao.observeAll()
            .map { list -> list.associateBy { it.videoKey } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val totalCount: StateFlow<Int> =
        allVideos.map { it.size }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val folders: StateFlow<List<Pair<String, Int>>> =
        allVideos.map { list ->
            list.groupingBy { it.folder }.eachCount().toList().sortedBy { it.first.lowercase() }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val items: StateFlow<List<VideoItem>> =
        combine(allVideos, query, folder, sort) { list, q, f, s ->
            val filtered = list.filter { v ->
                (f == null || v.folder == f) &&
                    (q.isBlank() || v.fileName.contains(q.trim(), ignoreCase = true))
            }
            when (s) {
                SortOrder.NEWEST -> filtered.sortedByDescending { it.dateAddedSec }
                SortOrder.OLDEST -> filtered.sortedBy { it.dateAddedSec }
                SortOrder.NAME_AZ -> filtered.sortedWith(Comparator { a, b -> naturalCompare(a.fileName, b.fileName) })
                SortOrder.NAME_ZA -> filtered.sortedWith(Comparator { a, b -> naturalCompare(b.fileName, a.fileName) })
                SortOrder.LARGEST -> filtered.sortedByDescending { it.sizeBytes }
                SortOrder.LONGEST -> filtered.sortedByDescending { it.durationMs }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val continueWatching: StateFlow<List<VideoItem>> =
        combine(allVideos, progress) { list, prog ->
            list.filter { v -> prog[v.key]?.let { !it.watched && it.positionMs > 5_000 } == true }
                .sortedByDescending { prog[it.key]?.lastPlayed ?: 0L }
                .take(10)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun refresh() {
        viewModelScope.launch {
            loading.value = true
            val list = withContext(Dispatchers.IO) {
                runCatching { repo.load() }.getOrDefault(emptyList())
            }
            allVideos.value = list
            val selected = folder.value
            if (selected != null && list.none { it.folder == selected }) folder.value = null
            loading.value = false
            loaded.value = true
        }
    }

    fun setQuery(q: String) { query.value = q }
    fun setFolder(f: String?) { folder.value = f }

    fun setSort(s: SortOrder) {
        prefs.sort = s
        sort.value = s
    }

    fun toggleGrid() {
        val g = !grid.value
        prefs.grid = g
        grid.value = g
    }

    fun setThemeMode(mode: Int) {
        prefs.themeMode = mode
        themeMode.value = mode
    }

    fun setAmoled(on: Boolean) {
        prefs.amoled = on
        amoled.value = on
    }

    fun markWatched(item: VideoItem, watched: Boolean) {
        viewModelScope.launch {
            if (watched) {
                dao.upsert(WatchProgress(item.key, 0L, item.durationMs, System.currentTimeMillis(), true))
            } else {
                dao.clear(item.key)
            }
        }
    }

    fun resetProgress(item: VideoItem) {
        viewModelScope.launch { dao.clear(item.key) }
    }

    // ---- Recent links ----
    fun reloadRecents() { recentLinks.value = prefs.recentLinks }

    fun addRecent(url: String) {
        prefs.addRecentLink(url)
        recentLinks.value = prefs.recentLinks
    }

    fun removeRecent(url: String) {
        prefs.removeRecentLink(url)
        recentLinks.value = prefs.recentLinks
    }

    fun clearRecents() {
        prefs.recentLinks = emptyList()
        recentLinks.value = emptyList()
    }
}
