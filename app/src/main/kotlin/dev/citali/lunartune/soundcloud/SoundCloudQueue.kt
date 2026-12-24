/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Portions Copyright (C) 2026 alan7383 / KittyTune contributors — adapted from KittyTune
 * (github.com/alan7383/kittytune, GPL-3.0). Modified.
 */

package dev.citali.lunartune.soundcloud

import androidx.media3.common.MediaItem
import dev.citali.lunartune.extensions.toMediaItem
import dev.citali.lunartune.models.MediaMetadata
import dev.citali.lunartune.playback.queues.Queue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A queue of SoundCloud tracks, fed from search results, charts, related tracks, or a
 * playlist. Optionally paged: [nextHrefProvider] hands back the cursor of the source's
 * next page, consumed lazily as the user reaches the queue's end.
 */
class SoundCloudQueue(
    private val title: String? = null,
    initialTracks: List<MediaMetadata>,
    startIndex: Int = 0,
    private val nextHrefProvider: () -> String? = { null },
    private val pageLoader: suspend (String) -> ScPage<ScTrack> = { url -> SoundCloudClient.tracksPage(url) },
) : Queue {

    private val items: List<MediaMetadata> = initialTracks
    private var nextHref: String? = nextHrefProvider()
    private var startAt = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))

    override val preloadItem: MediaMetadata? = items.getOrNull(startAt)

    override suspend fun getInitialStatus(): Queue.Status =
        Queue.Status(
            title = title,
            items = items.map(MediaMetadata::toMediaItem),
            mediaItemIndex = startAt,
        )

    override fun hasNextPage(): Boolean = nextHref != null

    override suspend fun nextPage(): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val href = nextHref ?: return@withContext emptyList()
            nextHref = null // one consumer per page; a failure simply ends the queue
            try {
                val page = pageLoader(href)
                nextHref = page.nextHref
                page.items.map { it.toMediaMetadata().toMediaItem() }
            } catch (e: Exception) {
                emptyList()
            }
        }
}

/** A SoundCloud playlist (or album — SoundCloud models both as playlists) as a queue. */
class SoundCloudPlaylistQueue(
    private val playlistId: Long,
    private val queueTitle: String? = null,
    startIndex: Int = 0,
) : Queue {

    private var loaded: Boolean = false
    private var tracks: List<MediaMetadata> = emptyList()
    private var startAt = startIndex

    override val preloadItem: MediaMetadata? = null

    override suspend fun getInitialStatus(): Queue.Status =
        withContext(Dispatchers.IO) {
            if (!loaded) {
                val (_, page) = SoundCloudClient.playlist(playlistId)
                tracks = page.items.map { it.toMediaMetadata() }
                startAt = startAt.coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
                loaded = true
            }
            Queue.Status(
                title = queueTitle,
                items = tracks.map(MediaMetadata::toMediaItem),
                mediaItemIndex = startAt,
            )
        }

    // SoundCloud's single-playlist payload embeds its track list; deeper paging rides with
    // the likes/library work once the api-mobile playlist endpoints are wired in
    override fun shouldExpandToFullQueueWhenAutoLoadMoreDisabled(): Boolean = false

    override fun hasNextPage(): Boolean = false

    override suspend fun nextPage(): List<MediaItem> = emptyList()
}
