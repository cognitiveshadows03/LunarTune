/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package dev.citali.lunartune.ui.screens.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import dev.citali.lunartune.LocalPlayerAwareWindowInsets
import dev.citali.lunartune.LocalPlayerConnection
import dev.citali.lunartune.R
import dev.citali.lunartune.extensions.togglePlayPause
import dev.citali.lunartune.soundcloud.SoundCloudAuth
import dev.citali.lunartune.soundcloud.SoundCloudClient
import dev.citali.lunartune.soundcloud.SoundCloudQueue
import dev.citali.lunartune.ui.component.IconButton
import dev.citali.lunartune.ui.component.MediaMetadataListItem
import dev.citali.lunartune.ui.utils.backToMain
import dev.citali.lunartune.viewmodels.SoundCloudCollectionViewModel
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * A SoundCloud collection's tracks — the signed-in user's likes, or a playlist/album.
 * Every row is a real SoundCloud track; tapping plays SoundCloud's own audio.
 */
@Composable
fun SoundCloudCollectionScreen(
    navController: NavController,
    viewModel: SoundCloudCollectionViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val lazyListState = rememberLazyListState()
    val windowInsets = LocalPlayerAwareWindowInsets.current

    // endless scroll for the likes collection: reaching the trailing loader asks for more
    LaunchedEffect(lazyListState) {
        snapshotFlow {
            lazyListState.layoutInfo.visibleItemsInfo.any { it.key == "soundcloud_loading_more" }
        }.distinctUntilChanged().collect { shouldLoadMore ->
            if (shouldLoadMore && viewModel.nextHref != null) {
                viewModel.loadMore()
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text =
                            when (viewModel.kind) {
                                SoundCloudCollectionViewModel.KindLikes -> stringResource(R.string.soundcloud_liked_tracks)
                                else -> uiState.title.ifBlank { stringResource(R.string.soundcloud_playlist_fallback_title) }
                            },
                        maxLines = 1,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = navController::navigateUp,
                        onLongClick = navController::backToMain,
                    ) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = lazyListState,
            contentPadding =
                PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom =
                        windowInsets
                            .only(WindowInsetsSides.Bottom)
                            .asPaddingValues()
                            .calculateBottomPadding(),
                ),
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
        ) {
            itemsIndexed(
                items = uiState.tracks,
                key = { _, item -> item.id },
                contentType = { _, _ -> "soundcloud_track" },
            ) { index, item ->
                MediaMetadataListItem(
                    mediaMetadata = item,
                    isActive = mediaMetadata?.id == item.id,
                    isPlaying = isPlaying && mediaMetadata?.id == item.id,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (item.id == mediaMetadata?.id) {
                                    playerConnection.player.togglePlayPause()
                                } else {
                                    playerConnection.playQueue(
                                        SoundCloudQueue(
                                            title = uiState.title.ifBlank { null },
                                            initialTracks = uiState.tracks,
                                            startIndex = index,
                                            nextHrefProvider = { viewModel.nextHref },
                                            pageLoader = { url ->
                                                val token =
                                                    kotlinx.coroutines.runBlocking {
                                                        SoundCloudAuth.freshAccessToken()
                                                    }
                                                SoundCloudClient.tracksPage(url, token)
                                            },
                                        ),
                                    )
                                }
                            },
                    )
                }

            if (uiState.isLoading && uiState.tracks.isEmpty()) {
                item(key = "soundcloud_loading") {
                    Text(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            if (viewModel.nextHref != null && uiState.tracks.isNotEmpty()) {
                item(key = "soundcloud_loading_more", contentType = "soundcloud_loading_more") {
                    Text(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            if (uiState.error != null && uiState.tracks.isEmpty()) {
                item(key = "soundcloud_error") {
                    Text(
                        text = uiState.error.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}
