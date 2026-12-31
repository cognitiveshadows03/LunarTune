/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package dev.citali.lunartune.ui.screens.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import dev.citali.lunartune.LocalPlayerAwareWindowInsets
import dev.citali.lunartune.R
import dev.citali.lunartune.ui.component.ExpressivePullToRefreshBox
import dev.citali.lunartune.ui.component.ItemThumbnail
import dev.citali.lunartune.ui.component.ListItem
import dev.citali.lunartune.constants.ListThumbnailSize
import dev.citali.lunartune.viewmodels.SoundCloudLibraryItem
import dev.citali.lunartune.viewmodels.SoundCloudLibraryViewModel
import dev.citali.lunartune.viewmodels.SoundCloudCollectionViewModel

/**
 * The Library's SoundCloud page: liked tracks + posted/liked playlists of the signed-in
 * account, fetched live from SoundCloud (nothing here is stored in the local database).
 */
@Composable
fun LibrarySoundCloudScreen(
    navController: NavController,
    topContentPadding: Dp,
    viewModel: SoundCloudLibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playerAwareBottomPadding =
        LocalPlayerAwareWindowInsets.current
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues()
            .calculateBottomPadding() + 12.dp

    ExpressivePullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = Modifier.fillMaxSize(),
        indicatorOffset = topContentPadding - 24.dp,
    ) {
        LazyColumn(
            state = rememberLazyListState(),
            contentPadding =
                PaddingValues(
                    start = 24.dp,
                    top = topContentPadding,
                    end = 24.dp,
                    bottom = playerAwareBottomPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {

            if (!uiState.signedIn) {
                item(key = "soundcloud_signed_out", contentType = "soundcloud_signed_out") {
                    SoundCloudSignedOutCard(
                        onConnectClick = { navController.navigate("settings/integration") },
                    )
                }
                return@LazyColumn
            }

            if (uiState.isLoading) {
                item(key = "soundcloud_loading", contentType = "soundcloud_loading") {
                    Text(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
                return@LazyColumn
            }

            if (uiState.error != null && uiState.items.isEmpty()) {
                item(key = "soundcloud_error", contentType = "soundcloud_error") {
                    Text(
                        text = uiState.error.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
                return@LazyColumn
            }

            items(
                items = uiState.items,
                key = { item ->
                    when (item) {
                        SoundCloudLibraryItem.LikedTracks -> "soundcloud_likes"
                        is SoundCloudLibraryItem.Playlist -> "soundcloud_playlist_${item.playlist.id}"
                    }
                },
                contentType = { "soundcloud_collection" },
            ) { item ->
                when (item) {
                    SoundCloudLibraryItem.LikedTracks ->
                        LikedTracksCard(
                            onClick = {
                                navController.navigate(
                                    "soundcloud_collection/${SoundCloudCollectionViewModel.KindLikes}/0",
                                )
                            },
                        )

                    is SoundCloudLibraryItem.Playlist ->
                        SoundCloudPlaylistRow(
                            title = item.playlist.title,
                            subtitle =
                                buildString {
                                    append(item.playlist.creatorName.orEmpty())
                                    if (item.playlist.trackCount > 0) {
                                        if (isNotEmpty()) append(" · ")
                                        append(stringResource(R.string.soundcloud_track_count, item.playlist.trackCount))
                                    }
                                    if (item.liked) append(" · ♥")
                                },
                            thumbnailUrl = item.playlist.artworkUrl,
                            onClick = {
                                navController.navigate(
                                    "soundcloud_collection/${SoundCloudCollectionViewModel.KindPlaylist}/${item.playlist.id}",
                                )
                            },
                        )
                }
            }
        }
    }
}

@Composable
private fun SoundCloudSignedOutCard(
    onConnectClick: () -> Unit,
) {
    SoundCloudLibraryBox(onClick = onConnectClick) {
        ListItem(
            title = stringResource(R.string.soundcloud_connect),
            subtitle = { Text(stringResource(R.string.soundcloud_not_connected)) },
            thumbnailContent = {
                Box(
                    modifier =
                        Modifier
                            .size(ListThumbnailSize)
                            .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.soundcloud_icon),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            },
        )
    }
}

@Composable
private fun LikedTracksCard(
    onClick: () -> Unit,
) {
    SoundCloudLibraryBox(onClick = onClick) {
        ListItem(
            title = stringResource(R.string.soundcloud_liked_tracks),
            subtitle = { Text(stringResource(R.string.soundcloud_liked_tracks_desc)) },
            thumbnailContent = {
                Box(
                    modifier = Modifier.size(ListThumbnailSize),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.favorite),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            },
        )
    }
}

/**
 * The Library page's entry rows ride in a rounded card, matching the Spotify tab: its
 * playlists are [dev.citali.lunartune.ui.component.SpotifyLibraryPlaylistListItem] cards with
 * the same shape and container colour, and an unboxed row between them reads as a mistake.
 */
@Composable
private fun SoundCloudLibraryBox(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.padding(12.dp)) {
            content()
        }
    }
}

@Composable
private fun SoundCloudPlaylistRow(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    onClick: () -> Unit,
) {
    ListItem(
        title = title,
        subtitle = { Text(subtitle, maxLines = 1) },
        thumbnailContent = {
            ItemThumbnail(
                thumbnailUrl = thumbnailUrl,
                albumIndex = null,
                isSelected = false,
                isActive = false,
                isPlaying = false,
                shouldLoadImage = true,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(ListThumbnailSize),
            )
        },
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
    )
}

