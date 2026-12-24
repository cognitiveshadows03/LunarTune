/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Portions Copyright (C) 2026 alan7383 / KittyTune contributors — adapted from KittyTune
 * (github.com/alan7383/kittytune, GPL-3.0) for LunarTune's SoundCloud source. Modified.
 */

package dev.citali.lunartune.soundcloud

import org.json.JSONArray
import org.json.JSONObject

/**
 * SoundCloud track, as LunarTune reads it — the subset of the api-v2 / api-mobile payload
 * the source needs: identity, artwork, restriction policy, and playable transcodings.
 */
class ScTrack(
    val id: Long,
    val title: String,
    val artistName: String,
    val userId: Long,
    val artworkUrl: String?,
    val durationMs: Long,
    val fullDurationMs: Long?,
    val permalinkUrl: String?,
    val policy: String?,
    val monetizationModel: String?,
    val streamable: Boolean,
    val secretToken: String?,
    val transcodings: List<ScTranscoding>,
) {
    /** A 30-second teaser: policy SNIP, or a short duration that a much longer full one hides. */
    val isSnipped: Boolean
        get() = policy == "SNIP" ||
            (fullDurationMs != null && fullDurationMs > 0 && durationMs in 1..45000L && fullDurationMs > durationMs + 15000L)

    /** Go+ / ad-supported tier: these need Widevine and a paying account, LunarTune skips them. */
    val isGoPlus: Boolean
        get() = monetizationModel.equals("SUB_HIGH_TIER", ignoreCase = true) ||
            policy.equals("SNIP", ignoreCase = true) ||
            isSnipped

    /** Whether the track offers a progressive (direct file) transcoding, which is all LunarTune plays for now. */
    val hasProgressive: Boolean
        get() = transcodings.any { it.protocol == "progressive" && !it.snipped }

    companion object {
        fun from(json: JSONObject): ScTrack? {
            val id = json.optLong("id", 0L)
            if (id <= 0L) return null
            val title = json.optString("title", "").ifBlank { return null }
            val user = json.optJSONObject("user")
            val media = json.optJSONObject("media")
            val transcodings =
                media?.optJSONArray("transcodings")?.let(::parseTranscodings).orEmpty()
            return ScTrack(
                id = id,
                title = title,
                artistName = user?.optString("username", "").orEmpty(),
                userId = user?.optLong("id", 0L) ?: 0L,
                artworkUrl = hiResArtwork(json.optString("artwork_url", "").ifBlank { null }),
                durationMs = json.optLong("duration", 0L),
                fullDurationMs = json.optLong("full_duration", 0L).takeIf { it > 0L },
                permalinkUrl = json.optString("permalink_url", "").ifBlank { null },
                policy = json.optString("policy", "").ifBlank { null },
                monetizationModel = json.optString("monetization_model", "").ifBlank { null },
                streamable = json.optBoolean("streamable", false),
                secretToken = json.optString("secret_token", "").ifBlank { null },
                transcodings = transcodings,
            )
        }

        fun listFrom(json: JSONObject): List<ScTrack> =
            json.optJSONArray("collection")?.let { collection ->
                buildList {
                    for (i in 0 until collection.length()) {
                        // likes wrap the track in { track: {...}, created_at } — unwrap those
                        val element = collection.optJSONObject(i) ?: continue
                        val trackJson = element.optJSONObject("track") ?: element
                        from(trackJson)?.let(::add)
                    }
                }
            }.orEmpty()

        private fun parseTranscodings(array: JSONArray): List<ScTranscoding> =
            buildList {
                for (i in 0 until array.length()) {
                    val t = array.optJSONObject(i) ?: continue
                    val url = t.optString("url", "").ifBlank { continue }
                    val format = t.optJSONObject("format")
                    add(
                        ScTranscoding(
                            url = url,
                            preset = t.optString("preset", ""),
                            protocol = format?.optString("protocol", "").orEmpty(),
                            mimeType = format?.optString("mime_type", "").orEmpty(),
                            snipped = t.optBoolean("snipped", false),
                            quality = t.optString("quality", "").ifBlank { null },
                            type = t.optString("type", "").ifBlank { null },
                        ),
                    )
                }
            }
    }
}

/** One playable rendition of a track (mp3/aac/opus at some bitrate, progressive or HLS). */
class ScTranscoding(
    val url: String,
    val preset: String,
    val protocol: String,
    val mimeType: String,
    val snipped: Boolean,
    val quality: String?,
    val type: String?,
)

/** SoundCloud playlist (or album — SoundCloud models both as playlists). */
class ScPlaylist(
    val id: Long,
    val title: String,
    val artworkUrl: String?,
    val trackCount: Int,
    val permalinkUrl: String?,
    val isAlbum: Boolean,
    val creatorName: String?,
) {
    companion object {
        fun from(json: JSONObject): ScPlaylist? {
            val id = json.optLong("id", 0L)
            if (id <= 0L) return null
            val title = json.optString("title", "").ifBlank { return null }
            val user = json.optJSONObject("user")
            return ScPlaylist(
                id = id,
                title = title,
                artworkUrl = hiResArtwork(json.optString("artwork_url", "").ifBlank { null }),
                trackCount = json.optInt("track_count", 0),
                permalinkUrl = json.optString("permalink_url", "").ifBlank { null },
                isAlbum = json.optBoolean("is_album", false),
                creatorName = user?.optString("username", "").orEmpty().ifBlank { null },
            )
        }

        fun listFrom(json: JSONObject): List<ScPlaylist> =
            json.optJSONArray("collection")?.let { collection ->
                buildList {
                    for (i in 0 until collection.length()) {
                        collection.optJSONObject(i)?.let { from(it) }?.let(::add)
                    }
                }
            }.orEmpty()
    }
}

/** A paged SoundCloud answer: the items plus the cursor for the next one. */
class ScPage<T>(
    val items: List<T>,
    val nextHref: String?,
)

/** The signed-in SoundCloud user, as /me reports them. */
class ScMe(
    val id: Long,
    val username: String,
    val avatarUrl: String?,
)

/** SoundCloud artwork URLs ship as 100×100 "-large"; ask the CDN for the 500×500 rendition. */
fun hiResArtwork(raw: String?): String? {
    val url = raw?.takeIf { it.isNotBlank() } ?: return null
    if (url.contains("default_avatar", ignoreCase = true)) return url
    val sized = url.replace("{size}", "t500x500").replace("{format}", "t500x500")
    return if (sized.contains("sndcdn.com")) {
        sized.replace("-large.", "-t500x500.")
    } else {
        sized
    }
}

/** Chart entry from api-v2 /charts — a track plus the chart's own ranking metadata. */
class ScChartEntry(
    val track: ScTrack,
    val rank: Int,
) {
    companion object {
        fun listFrom(json: JSONObject): List<ScChartEntry> =
            json.optJSONArray("collection")?.let { collection ->
                buildList {
                    for (i in 0 until collection.length()) {
                        val entry = collection.optJSONObject(i) ?: continue
                        val trackJson = entry.optJSONObject("track") ?: continue
                        ScTrack.from(trackJson)?.let { add(ScChartEntry(it, entry.optInt("rank", 0))) }
                    }
                }
            }.orEmpty()
    }
}
