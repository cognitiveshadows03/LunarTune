/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.citali.lunartune.soundcloud.SoundCloudAuth
import dev.citali.lunartune.soundcloud.SoundCloudAuthFlow
import dev.citali.lunartune.soundcloud.SoundCloudLogin
import dev.citali.lunartune.soundcloud.SoundCloudProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SoundCloudAccountUiState(
    val isLoading: Boolean = false,
    val isAuthenticated: Boolean = false,
    val accountName: String = "",
    val accountAvatarUrl: String? = null,
)

/**
 * SoundCloud account state for the Integration screen: session presence, profile, and the
 * login lifecycle (browser launch → sc://auth code → token exchange → profile fetch).
 */
@HiltViewModel
class SoundCloudAccountViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : ViewModel() {

        private val _uiState = MutableStateFlow(SoundCloudAccountUiState())
        val uiState: StateFlow<SoundCloudAccountUiState> = _uiState.asStateFlow()

        /** the code already exchanged, so a replayed redirect is handled once */
        private var handledCode: String? = null

        init {
            refresh()
            // the login redirect can arrive while any screen is open; consume it here
            viewModelScope.launch {
                SoundCloudAuthFlow.authCode.collect { code ->
                    if (code != null && code != handledCode) {
                        handledCode = code
                        _uiState.value = _uiState.value.copy(isLoading = true)
                        val ok =
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                SoundCloudLogin.exchangeAuthCode(context, code)
                            }
                        SoundCloudAuthFlow.clearAuthCode()
                        _uiState.value =
                            if (ok) {
                                profileState()
                            } else {
                                SoundCloudAccountUiState()
                            }
                    }
                }
            }
        }

        private fun profileState(): SoundCloudAccountUiState {
            val profile = SoundCloudLogin.profile(context)
            return SoundCloudAccountUiState(
                isLoading = false,
                isAuthenticated = profile != null,
                accountName = profile?.username.orEmpty(),
                accountAvatarUrl = profile?.avatarUrl,
            )
        }

        fun refresh() {
            val profile = SoundCloudLogin.profile(context)
            _uiState.value =
                SoundCloudAccountUiState(
                    isLoading = false,
                    isAuthenticated = profile != null && SoundCloudAuth.hasSession(),
                    accountName = profile?.username.orEmpty(),
                    accountAvatarUrl = profile?.avatarUrl,
                )
        }

        fun connect() {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                SoundCloudLogin.launchLogin(context)
            } catch (e: Exception) {
                // no browser at all: leave the card usable instead of stuck "loading"
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }

        fun logout() {
            SoundCloudLogin.signOut(context)
            _uiState.value = SoundCloudAccountUiState()
        }

        fun currentProfile(): SoundCloudProfile? = SoundCloudLogin.profile(context)
    }
