/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import dev.citali.lunartune.soundcloud.ScPlaylist
import dev.citali.lunartune.soundcloud.SoundCloudAuth
import dev.citali.lunartune.soundcloud.SoundCloudClient
import dev.citali.lunartune.soundcloud.SoundCloudLogin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One row of the Library's SoundCloud page. */
sealed class SoundCloudLibraryItem {
    /** the signed-in user's liked tracks — behaves like a pinned playlist */
    data object LikedTracks : SoundCloudLibraryItem()

    data class Playlist(val playlist: ScPlaylist, val liked: Boolean) : SoundCloudLibraryItem()
}

data class SoundCloudLibraryUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val signedIn: Boolean = false,
    val items: List<SoundCloudLibraryItem> = emptyList(),
    val error: String? = null,
)

/**
 * The SoundCloud page of the Library: liked tracks + posted/liked playlists of the
 * signed-in account. Lives on SoundCloud's servers — nothing is copied into Room.
 */
@HiltViewModel
class SoundCloudLibraryViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : ViewModel() {

        private val _uiState = MutableStateFlow(SoundCloudLibraryUiState())
        val uiState: StateFlow<SoundCloudLibraryUiState> = _uiState.asStateFlow()

        init {
            refresh()
        }

        fun refresh() {
            val profile = SoundCloudLogin.profile(context)
            if (profile == null || !SoundCloudAuth.hasSession()) {
                _uiState.value = SoundCloudLibraryUiState(signedIn = false)
                return
            }
            val wasLoaded = _uiState.value.items.isNotEmpty()
            _uiState.value = _uiState.value.copy(isLoading = !wasLoaded, isRefreshing = wasLoaded, signedIn = true, error = null)

            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val posted = SoundCloudClient.userPlaylists(profile.id)
                    val liked = SoundCloudClient.userLikedPlaylists(profile.id)
                    val items =
                        buildList {
                            add(SoundCloudLibraryItem.LikedTracks)
                            // own playlists first, liked ones after, duplicates dropped
                            val seen = mutableSetOf<Long>()
                            posted.items.forEach { p -> if (seen.add(p.id)) add(SoundCloudLibraryItem.Playlist(p, liked = false)) }
                            liked.items.forEach { p -> if (seen.add(p.id)) add(SoundCloudLibraryItem.Playlist(p, liked = true)) }
                        }
                    _uiState.value =
                        SoundCloudLibraryUiState(
                            isLoading = false,
                            isRefreshing = false,
                            signedIn = true,
                            items = items,
                        )
                } catch (e: Exception) {
                    _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = e.message ?: "SoundCloud unreachable",
                        )
                }
            }
        }
    }
