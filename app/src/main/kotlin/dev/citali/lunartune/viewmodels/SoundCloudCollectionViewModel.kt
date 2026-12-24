/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import dev.citali.lunartune.models.MediaMetadata
import dev.citali.lunartune.soundcloud.SoundCloudClient
import dev.citali.lunartune.soundcloud.SoundCloudLogin
import dev.citali.lunartune.soundcloud.toMediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SoundCloudCollectionUiState(
    val title: String = "",
    val tracks: List<MediaMetadata> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
)

/**
 * One SoundCloud collection's tracks — the user's likes, or a playlist/album. Tracks are
 * plain MediaMetadata with sc_ ids; the screen queues them as a SoundCloudQueue.
 */
@HiltViewModel
class SoundCloudCollectionViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        savedStateHandle: SavedStateHandle,
    ) : ViewModel() {

        /** "likes" | "playlist" | "charts" | "genre" */
        val kind: String = savedStateHandle.get<String>(KindArgument) ?: "likes"

        /** playlist/album id (playlist), chart set name (charts), genre tag (genre) */
        private val collectionIdRaw: String = savedStateHandle.get<String>(IdArgument).orEmpty()

        /** playlist/album id when kind = playlist (ignored for likes) */
        val collectionId: Long = collectionIdRaw.toLongOrNull() ?: 0L

        private val _uiState = MutableStateFlow(SoundCloudCollectionUiState())
        val uiState: StateFlow<SoundCloudCollectionUiState> = _uiState.asStateFlow()

        /** the likes cursor, for endless paging; playlists arrive as one static set */
        var nextHref: String? = null
            private set

        init {
            load()
        }

        fun load() {
            _uiState.value = SoundCloudCollectionUiState(isLoading = true)
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    when (kind) {
                        KindLikes -> {
                            val profile = SoundCloudLogin.profile(context)
                            if (profile == null) {
                                _uiState.value = SoundCloudCollectionUiState(title = "", error = "not_signed_in", isLoading = false)
                                return@launch
                            }
                            val page = SoundCloudClient.myTrackLikes(profile.id)
                            nextHref = page.nextHref
                            _uiState.value =
                                SoundCloudCollectionUiState(
                                    title = "",
                                    tracks = page.items.map { it.toMediaMetadata() },
                                    isLoading = false,
                                )
                        }

                        KindCharts -> {
                            val (playlist, page) = SoundCloudClient.charts(collectionIdRaw)
                            _uiState.value =
                                SoundCloudCollectionUiState(
                                    title = playlist.title,
                                    tracks = page.items.map { it.toMediaMetadata() },
                                    isLoading = false,
                                )
                        }

                        KindGenre -> {
                            val page = SoundCloudClient.searchByGenre(collectionIdRaw)
                            nextHref = page.nextHref
                            _uiState.value =
                                SoundCloudCollectionUiState(
                                    title = GenreTitles[collectionIdRaw] ?: collectionIdRaw.replaceFirstChar { it.uppercase() },
                                    tracks = page.items.map { it.toMediaMetadata() },
                                    isLoading = false,
                                )
                        }

                        else -> {
                            val (playlist, page) = SoundCloudClient.playlist(collectionId)
                            _uiState.value =
                                SoundCloudCollectionUiState(
                                    title = playlist.title,
                                    tracks = page.items.map { it.toMediaMetadata() },
                                    isLoading = false,
                                )
                        }
                    }
                } catch (e: Exception) {
                    _uiState.value =
                        _uiState.value.copy(isLoading = false, error = e.message ?: "SoundCloud unreachable")
                }
            }
        }

        /** loads the next likes page into [tracks]; returns false when the end is reached */
        suspend fun loadMore(): Boolean {
            val href = nextHref ?: return false
            nextHref = null
            return try {
                val page = SoundCloudClient.tracksPage(href)
                nextHref = page.nextHref
                if (page.items.isNotEmpty()) {
                    _uiState.value =
                        _uiState.value.copy(tracks = _uiState.value.tracks + page.items.map { it.toMediaMetadata() })
                }
                page.items.isNotEmpty()
            } catch (e: Exception) {
                false
            }
        }

        companion object {
            const val KindArgument = "kind"
            const val IdArgument = "collectionId"
            const val KindLikes = "likes"
            const val KindPlaylist = "playlist"
            const val KindCharts = "charts"
            const val KindGenre = "genre"

            /** display names for the genre discovery tags (all verified live on api-v2) */
            val GenreTitles =
                mapOf(
                    "pop" to "Pop",
                    "hip-hop" to "Hip Hop",
                    "electronic" to "Electronic",
                    "rock" to "Rock",
                    "jazz" to "Jazz",
                    "metal" to "Metal",
                    "r-b" to "R&B",
                    "country" to "Country",
                    "latin" to "Latin",
                    "reggae" to "Reggae",
                    "classical" to "Classical",
                    "ambient" to "Ambient",
                    "house" to "House",
                    "techno" to "Techno",
                    "trap" to "Trap",
                    "indie" to "Indie",
                    "folk" to "Folk",
                    "punk" to "Punk",
                    "blues" to "Blues",
                    "world" to "World",
                    "anime" to "Anime",
                    "soundtrack" to "Soundtrack",
                )
        }
    }
