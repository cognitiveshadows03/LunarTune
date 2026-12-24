/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.soundcloud

import dev.citali.lunartune.models.MediaMetadata

/**
 * Bridges SoundCloud tracks into LunarTune's MediaMetadata world.
 *
 * SoundCloud items carry a `sc_<numericId>` media id — the same reserved-prefix idea the
 * app used for its niconico experiment. Anything the player, queue, or history sees with
 * that prefix is resolved through [SoundCloudClient] instead of YouTube Music.
 */
object SoundCloudConverter {

    const val MEDIA_ID_PREFIX = "sc_"

    fun isSoundCloudMediaId(mediaId: String): Boolean = mediaId.startsWith(MEDIA_ID_PREFIX)

    fun trackIdOf(mediaId: String): Long? = mediaId.removePrefix(MEDIA_ID_PREFIX).toLongOrNull()

    fun mediaIdFor(trackId: Long): String = "$MEDIA_ID_PREFIX$trackId"

    /** The artist id is deliberately null: SoundCloud user ids must never be mistaken for YouTube artist ids. */
    fun ScTrack.toMediaMetadata(): MediaMetadata =
        MediaMetadata(
            id = mediaIdFor(id),
            title = title,
            artists = listOf(MediaMetadata.Artist(id = null, name = artistName)),
            duration = (durationMs / 1000L).toInt(),
            thumbnailUrl = artworkUrl,
        )
}
