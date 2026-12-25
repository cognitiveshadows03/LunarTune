/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.modules

import dev.citali.lunartune.db.entities.FormatEntity

/**
 * Shared stream-source data types, used by the player's priority chain
 * ([StreamFallbackResolver]) and the native SoundCloud path.
 */

/** The track LunarTune wants to play, as LunarTune knows it. */
data class TrackQuery(
    val title: String,
    val artists: List<String>,
    val album: String? = null,
    val durationMs: Long? = null,
    val isrc: String? = null,
)

enum class StreamFormat { Progressive, Hls, Dash }

data class MatchedTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String?,
    val durationMs: Long?,
    /** 0..1, how sure the resolver is it's the same recording */
    val confidence: Float,
)

/** Something the player can open. */
data class SourceStream(
    val url: String,
    val format: StreamFormat,
    val headers: Map<String, String> = emptyMap(),
    val sourceLabel: String,
    val qualityLabel: String,
    val matched: MatchedTrack,
    /** the audio's codec as listeners know it ("AAC", "FLAC"), for the player's format badge */
    val codec: String? = null,
    /** the audio's sample rate, when the resolver knows it */
    val sampleRateHz: Int? = null,
    /** the stream's average bitrate, when the resolver knows it */
    val bitrateBps: Int? = null,
    /** the whole file's size, when the resolver knows it */
    val contentLengthBytes: Long? = null,
)

/**
 * What a fallback source actually served, kept beside the media item it was served for
 * so the player can describe the stream that is really playing.
 */
data class ModulePlaybackFormat(
    val mediaId: String,
    val sourceLabel: String,
    /** the source's own id for the recording it matched */
    val catalogueId: String,
    val qualityLabel: String,
    val format: FormatEntity,
)
