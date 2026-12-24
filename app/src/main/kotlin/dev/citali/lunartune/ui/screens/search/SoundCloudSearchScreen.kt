/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package dev.citali.lunartune.ui.screens.search

import android.util.Base64
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.compose.foundation.clickable
import dev.citali.lunartune.LocalPlayerAwareWindowInsets
import dev.citali.lunartune.LocalPlayerConnection
import dev.citali.lunartune.R
import dev.citali.lunartune.extensions.togglePlayPause
import dev.citali.lunartune.soundcloud.SoundCloudQueue
import dev.citali.lunartune.ui.component.IconButton
import dev.citali.lunartune.ui.component.MediaMetadataListItem
import dev.citali.lunartune.ui.utils.backToMain
import dev.citali.lunartune.viewmodels.SoundCloudSearchViewModel

// route plumbing mirrors the YouTube search routes (same base64url trick, own prefix so the
// two result kinds can never be confused)
internal const val SoundCloudSearchRoute = "soundcloud_search/{encodedQuery}"
internal const val SoundCloudSearchRoutePrefix = "soundcloud_search/"
internal const val SoundCloudSearchArgument = "encodedQuery"

private const val EmptySoundCloudSearchQuery = "~"
private val SoundCloudQueryEncodingFlags =
    Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING

internal fun soundCloudSearchRoute(query: String): String {
    val encodedQuery =
        if (query.isEmpty()) {
            EmptySoundCloudSearchQuery
        } else {
            Base64.encodeToString(
                query.toByteArray(Charsets.UTF_8),
                SoundCloudQueryEncodingFlags,
            )
        }
    return "$SoundCloudSearchRoutePrefix$encodedQuery"
}

internal fun decodeSoundCloudSearchQuery(encodedQuery: String): String =
    if (encodedQuery == EmptySoundCloudSearchQuery) {
        ""
    } else {
        runCatching {
            String(
                Base64.decode(encodedQuery, SoundCloudQueryEncodingFlags),
                Charsets.UTF_8,
            )
        }.getOrElse {
            encodedQuery
        }
    }

/**
 * SoundCloud catalog search results. Every row is a real SoundCloud track (`sc_` media id):
 * tapping starts a SoundCloud queue and plays SoundCloud's own audio directly.
 */
@Composable
fun SoundCloudSearchScreen(
    navController: NavController,
    encodedQuery: String?,
) {
    val viewModel: SoundCloudSearchViewModel = viewModel()
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val query = decodeSoundCloudSearchQuery(encodedQuery.orEmpty())

    LaunchedEffect(query) {
        if (query.isNotBlank()) viewModel.search(query)
    }

    val windowInsets = LocalPlayerAwareWindowInsets.current

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.soundcloud_search_title)) },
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
                    .windowInsetsPadding(windowInsets.only(WindowInsetsSides.Horizontal)),
        ) {
            itemsIndexed(
                items = viewModel.results,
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
                                            title = query.ifBlank { null },
                                            initialTracks = viewModel.results,
                                            startIndex = index,
                                        ),
                                    )
                                }
                            },
                )
            }

            if (viewModel.isLoading && viewModel.results.isEmpty()) {
                item(key = "soundcloud_loading") {
                    Text(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            if (viewModel.error != null && viewModel.results.isEmpty()) {
                item(key = "soundcloud_error") {
                    Text(
                        text = viewModel.error.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}
