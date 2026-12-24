/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.citali.lunartune.models.MediaMetadata
import dev.citali.lunartune.soundcloud.SoundCloudClient
import dev.citali.lunartune.soundcloud.SoundCloudConverter.toMediaMetadata
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * SoundCloud catalog search — the doorway to native SoundCloud playback (`sc_` media ids).
 * Results are LunarTune MediaMetadata items, so they queue and play like any other song.
 */
class SoundCloudSearchViewModel : ViewModel() {

    var results by mutableStateOf<List<MediaMetadata>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var hasMore by mutableStateOf(false)
        private set

    private var nextHref: String? = null
    private var searchJob: Job? = null
    private var loadMoreJob: Job? = null

    fun search(query: String) {
        searchJob?.cancel()
        loadMoreJob?.cancel()
        searchJob =
            viewModelScope.launch {
                isLoading = true
                error = null
                results = emptyList()
                nextHref = null
                hasMore = false
                try {
                    val page = SoundCloudClient.searchTracks(query, SearchLimit)
                    results = page.items.map { it.toMediaMetadata() }
                    nextHref = page.nextHref
                    hasMore = page.nextHref != null
                } catch (e: Exception) {
                    error = e.message ?: "SoundCloud unreachable"
                }
                isLoading = false
            }
    }

    fun loadMore() {
        if (loadMoreJob?.isActive == true) return
        val href = nextHref ?: return
        loadMoreJob =
            viewModelScope.launch {
                try {
                    val page = SoundCloudClient.tracksPage(href)
                    nextHref = page.nextHref
                    hasMore = page.nextHref != null
                    results = results + page.items.map { it.toMediaMetadata() }
                } catch (e: Exception) {
                    hasMore = false
                }
            }
    }

    companion object {
        private const val SearchLimit = 30
    }
}
