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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import dev.citali.lunartune.db.MusicDatabase
import dev.citali.lunartune.localmedia.LocalSongScanConfig
import dev.citali.lunartune.localmedia.LocalSongScanSummary
import dev.citali.lunartune.localmedia.LocalSongScanner
import dev.citali.lunartune.localmedia.NiconicoImporter
import dev.citali.lunartune.utils.reportException
import javax.inject.Inject

@HiltViewModel
class LocalSongsViewModel
    @Inject
    constructor(
        database: MusicDatabase,
        private val localSongScanner: LocalSongScanner,
        private val niconicoImporter: NiconicoImporter,
    ) : ViewModel() {
        private val _scanState = MutableStateFlow(LocalSongsScanState())
        val scanState = _scanState.asStateFlow()

        private val _importState = MutableStateFlow<NiconicoImportUiState>(NiconicoImportUiState.Idle)
        val importState = _importState.asStateFlow()

        val songs =
            database.localSongs().stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                emptyList(),
            )

        fun scanDevice(scanConfig: LocalSongScanConfig = LocalSongScanConfig()) {
            if (_scanState.value.isScanning) return
            viewModelScope.launch(Dispatchers.IO) {
                _scanState.value = _scanState.value.copy(isScanning = true, errorMessage = null)
                runCatching { localSongScanner.scanDevice(scanConfig) }
                    .onSuccess { summary ->
                        _scanState.value =
                            LocalSongsScanState(
                                isScanning = false,
                                lastSummary = summary,
                                errorMessage = null,
                            )
                    }.onFailure { error ->
                        reportException(error)
                        _scanState.value =
                            _scanState.value.copy(
                                isScanning = false,
                                errorMessage = error.message,
                            )
                    }
            }
        }

        /** adds a song from a nicovideo.jp link, shown in the add-from-link dialog */
        fun importFromLink(link: String) {
            if (_importState.value == NiconicoImportUiState.Importing) return
            if (link.isBlank()) return
            _importState.value = NiconicoImportUiState.Importing
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { niconicoImporter.import(link) }
                    .onSuccess { result ->
                        _importState.value =
                            when (result) {
                                is NiconicoImporter.ImportResult.Added -> NiconicoImportUiState.Done(result.title)
                                is NiconicoImporter.ImportResult.Failed -> NiconicoImportUiState.Error(result.reason)
                            }
                    }.onFailure { error ->
                        reportException(error)
                        _importState.value = NiconicoImportUiState.Error(error.message ?: "Import failed")
                    }
            }
        }

        fun resetImportState() {
            _importState.value = NiconicoImportUiState.Idle
        }
    }

sealed interface NiconicoImportUiState {
    data object Idle : NiconicoImportUiState
    data object Importing : NiconicoImportUiState
    data class Done(val title: String) : NiconicoImportUiState
    data class Error(val reason: String) : NiconicoImportUiState
}

data class LocalSongsScanState(
    val isScanning: Boolean = false,
    val lastSummary: LocalSongScanSummary? = null,
    val errorMessage: String? = null,
)
