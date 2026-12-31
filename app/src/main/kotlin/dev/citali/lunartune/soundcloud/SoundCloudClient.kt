/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Portions Copyright (C) 2026 alan7383 / KittyTune contributors — adapted from KittyTune's
 * Config / SoundCloudApi / StreamResolver (github.com/alan7383/kittytune, GPL-3.0). Modified.
 */

package dev.citali.lunartune.soundcloud

import android.os.Build
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import timber.log.Timber
import java.util.concurrent.TimeUnit

/**
 * SoundCloud HTTP layer.
 *
 * Two API surfaces, exactly like the official app:
 *  - api-v2.soundcloud.com — the public web API: search, charts, resolve, related, likes of
 *    public profiles. Works logged out with only a client_id.
 *  - api-mobile.soundcloud.com — the official Android app API: the user's own library and
 *    full track hydration. Always needs the official client_id, usually an OAuth token.
 *
 * Requests carry the official app's fingerprint (UA, App-Version, UDID) — SoundCloud serves
 * unbranded clients far less generously.
 */
object SoundCloudClient {

    // The official Android app's client (2026.11.02): the one the app logs in and refreshes with.
    const val OFFICIAL_CLIENT_ID = "QOFuKCOeAXIph267vzqj3B1wb65cZVAQ"
    // A non-expiring-token client from the same app, kept as a guest fallback.
    const val LEGACY_CLIENT_ID = "SSdQ80vM8nLPhbDBylHl2JFK6ElhBr9B"

    const val BASE_URL = "https://api-v2.soundcloud.com/"
    const val MOBILE_BASE_URL = "https://api-mobile.soundcloud.com/"
    private const val APP_VERSION = "2026.12.04-beta"
    private const val APP_BUILD = "384071"

    private val http: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /** no-redirect client for the media/stream endpoints, which answer 302 with the CDN url */
    private val noFollowHttp: okhttp3.OkHttpClient by lazy {
        http.newBuilder().followRedirects(false).followSslRedirects(false).build()
    }

    fun userAgent(): String =
        "SoundCloud/$APP_VERSION (Android ${Build.VERSION.RELEASE ?: "14"}; ${Build.MODEL ?: "Pixel 8"})"

    private fun buildRequest(url: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("User-Agent", userAgent())
            .header("Accept", "application/json")
            .header("Accept-Language", "en")

    private fun apiGet(url: String, token: String? = null): Response {
        val builder = buildRequest(url)
        if (!token.isNullOrEmpty()) builder.header("Authorization", "OAuth $token")
        return http.newCall(builder.build()).execute()
    }

    // ------------------------------------------------------------------ api-v2 (guest-capable)

    /** Text search over the whole SoundCloud catalog. */
    fun searchTracks(query: String, limit: Int = 20): ScPage<ScTrack> {
        val url = "${BASE_URL}search/tracks?q=${enc(query)}&limit=$limit&linked_partitioning=1&client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("search failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            return ScPage(ScTrack.listFrom(json), json.optString("next_href", "").ifBlank { null })
        }
    }

    /** Tracks related to [trackId] — the seed of SoundCloud radio in LunarTune. */
    fun relatedTracks(trackId: Long, limit: Int = 10): ScPage<ScTrack> {
        val url = "${BASE_URL}tracks/$trackId/related?limit=$limit&linked_partitioning=1&client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("related failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            return ScPage(ScTrack.listFrom(json), json.optString("next_href", "").ifBlank { null })
        }
    }

    /** A public track by id (api-v2). */
    fun trackById(trackId: Long): ScTrack? {
        val url = "${BASE_URL}tracks/$trackId?client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url).use { response ->
            if (!response.isSuccessful) return null
            return ScTrack.from(JSONObject(response.body?.string().orEmpty()))
        }
    }

    /** A user's public liked tracks (api-v2); for the signed-in user's own likes use [myLikedTracks]. */
    fun userTrackLikes(userId: Long, limit: Int = 50): ScPage<ScTrack> {
        val url = "${BASE_URL}users/$userId/track_likes?limit=$limit&linked_partitioning=1&client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("likes failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            return ScPage(ScTrack.listFrom(json), json.optString("next_href", "").ifBlank { null })
        }
    }

    /**
     * Resolves any soundcloud.com playlist/album URL to its full payload — this is how the
     * official charts (`soundcloud.com/music-charts-us/sets/...`) are read, since the
     * legacy /charts endpoint answers 404 (verified live 2026-12-24).
     */
    fun resolvePlaylist(url: String): Pair<ScPlaylist, ScPage<ScTrack>> {
        val joined = "${BASE_URL}resolve?url=${enc(url)}&client_id=$OFFICIAL_CLIENT_ID"
        apiGet(joined).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("resolve failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            val playlist =
                ScPlaylist.from(json)
                    ?: throw SoundCloudException("resolved playlist unparsable")
            val tracks =
                json.optJSONArray("tracks")?.let { array ->
                    buildList {
                        for (i in 0 until array.length()) {
                            array.optJSONObject(i)?.let { ScTrack.from(it) }?.let(::add)
                        }
                    }
                }.orEmpty()
            return playlist to ScPage(tracks, null)
        }
    }

    /** One of SoundCloud's official weekly charts (US sets are the ones that exist). */
    fun charts(setName: String): Pair<ScPlaylist, ScPage<ScTrack>> =
        resolvePlaylist("https://soundcloud.com/music-charts-us/sets/$setName")

    /** Popular tracks in a genre tag ("pop", "hip-hop", ...), the verified discovery path. */
    fun searchByGenre(tag: String, limit: Int = 50): ScPage<ScTrack> {
        val url = "${BASE_URL}search/tracks?q=${enc("*")}&filter.genre_or_tag=${enc(tag)}&sort=popular&limit=$limit&linked_partitioning=1&client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("genre search failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            return ScPage(ScTrack.listFrom(json), json.optString("next_href", "").ifBlank { null })
        }
    }

    /** A SoundCloud playlist (or album) with its embedded track list. Private ones need the session token. */
    fun playlist(playlistId: Long, token: String? = null): Pair<ScPlaylist, ScPage<ScTrack>> {
        val activeToken = token ?: kotlinx.coroutines.runBlocking { SoundCloudAuth.freshAccessToken() }
        val url = "${BASE_URL}playlists/$playlistId?client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url, activeToken).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("playlist failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            val playlist =
                ScPlaylist.from(json)
                    ?: throw SoundCloudException("playlist $playlistId unparsable")
            // a single-playlist payload carries its tracks in a plain "tracks" array
            val tracks =
                json.optJSONArray("tracks")?.let { array ->
                    buildList {
                        for (i in 0 until array.length()) {
                            array.optJSONObject(i)?.let { ScTrack.from(it) }?.let(::add)
                        }
                    }
                }.orEmpty()
            return playlist to ScPage(tracks, json.optString("next_href", "").ifBlank { null })
        }
    }

    /** Follows an absolute next_href the API handed out (search, likes, charts paging). */
    fun tracksPage(url: String, token: String? = null): ScPage<ScTrack> {
        val joined = if (url.contains("?")) "$url&client_id=$OFFICIAL_CLIENT_ID" else "$url?client_id=$OFFICIAL_CLIENT_ID"
        apiGet(joined, token).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("page failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            return ScPage(ScTrack.listFrom(json), json.optString("next_href", "").ifBlank { null })
        }
    }

    // --------------------------------------------------------------- account (signed-in)

    private suspend fun authToken(): String? = kotlinx.coroutines.runBlocking { SoundCloudAuth.freshAccessToken() }

    /** The signed-in user (api-v2 /me with the OAuth token). */
    fun me(): ScMe? {
        val token = kotlinx.coroutines.runBlocking { SoundCloudAuth.freshAccessToken() } ?: return null
        val url = "${BASE_URL}me?client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url, token).use { response ->
            if (!response.isSuccessful) return null
            val json = JSONObject(response.body?.string().orEmpty())
            val id = json.optLong("id", 0L)
            if (id <= 0L) return null
            return ScMe(
                id = id,
                username = json.optString("username", "").ifBlank { "SoundCloud" },
                avatarUrl = json.optString("avatar_url", "").ifBlank { null },
            )
        }
    }

    /** The signed-in user's liked tracks, newest first. Token needed for private profiles. */
    suspend fun myTrackLikes(userId: Long, limit: Int = 50): ScPage<ScTrack> {
        val url = "${BASE_URL}users/$userId/track_likes?limit=$limit&linked_partitioning=1&client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url, authToken()).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("likes failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            return ScPage(ScTrack.listFrom(json), json.optString("next_href", "").ifBlank { null })
        }
    }

    /** Playlists the user posted (api-v2, public profile of self). */
    suspend fun userPlaylists(userId: Long, limit: Int = 50): ScPage<ScPlaylist> {
        val url = "${BASE_URL}users/$userId/playlists?limit=$limit&linked_partitioning=1&client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url, authToken()).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("playlists failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            return ScPage(ScPlaylist.listFrom(json), json.optString("next_href", "").ifBlank { null })
        }
    }

    /** Playlists the user liked (api-v2; items wrap the playlist in a `playlist` field). */
    suspend fun userLikedPlaylists(userId: Long, limit: Int = 50): ScPage<ScPlaylist> {
        val url = "${BASE_URL}users/$userId/playlist_likes?limit=$limit&linked_partitioning=1&client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url, authToken()).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("liked playlists failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            val items =
                json.optJSONArray("collection")?.let { collection ->
                    buildList {
                        for (i in 0 until collection.length()) {
                            val element = collection.optJSONObject(i) ?: continue
                            val playlistJson = element.optJSONObject("playlist") ?: element
                            ScPlaylist.from(playlistJson)?.let(::add)
                        }
                    }
                }.orEmpty()
            return ScPage(items, json.optString("next_href", "").ifBlank { null })
        }
    }

    // ------------------------------------------------- api-mobile (official app; token usually)

    /**
     * Full track payload with every transcoding — search results sometimes arrive without
     * media, and the mobile endpoint is what the official app hydrates with.
     */
    /**
     * The renditions LunarTune can actually stream: untrimmed progressive files of the plain
     * "stream" type. Shared by [trackByIdMobile] (to decide whether an answer is worth keeping)
     * and [resolveProgressive] (to pick one) so the two can never disagree about playability.
     */
    fun playableTranscodings(track: ScTrack): List<ScTranscoding> =
        track.transcodings.filter { !it.snipped && (it.type == null || it.type == "stream") && it.protocol == "progressive" }

    fun trackByIdMobile(trackId: Long, secretToken: String? = null): ScTrack? {
        val token = SoundCloudAuth.cachedAccessToken()
        val secretPart = secretToken?.let { "&secret_token=$it" }.orEmpty()
        // an answer that parses but cannot be streamed: kept only as the last resort, so a
        // caller still gets metadata (and a reason) rather than a bare null
        var fallbackTrack: ScTrack? = null

        if (token != null) {
            val url =
                "${MOBILE_BASE_URL}tracks/soundcloud:tracks:$trackId?client_id=$OFFICIAL_CLIENT_ID&oauth_token=$token$secretPart"
            apiGet(url, token).use { response ->
                if (response.isSuccessful) {
                    val hydrated =
                        runCatching {
                            ScTrack.from(JSONObject(response.body?.string().orEmpty()))
                        }.getOrNull()
                    if (hydrated == null) {
                        // An authenticated 200 whose payload ScTrack.from rejects must not strand
                        // the caller with null: the guest request below can still answer it.
                        Timber.tag("SoundCloud").w("mobile hydration gave an unusable payload for %d; asking as guest", trackId)
                    } else if (playableTranscodings(hydrated).isNotEmpty()) {
                        return hydrated
                    } else {
                        // ScTrack.hasProgressive existed for exactly this decision and was never
                        // wired up anywhere. A logged-in session is handed only HLS / encrypted
                        // tiers for some tracks (typically the monetised ones), while the very
                        // same track exposes a plain progressive mp3 to a *guest*. Returning the
                        // signed-in answer unconditionally is what stranded those tracks on
                        // "No stream available" while other tracks played fine.
                        Timber.tag("SoundCloud").w(
                            "mobile hydration for %d offers no progressive rendition (%s); asking as guest",
                            trackId,
                            hydrated.transcodings.map { it.protocol }.distinct().joinToString("/").ifBlank { "none" },
                        )
                        fallbackTrack = hydrated
                    }
                } else if (response.code == 401 && secretToken == null) {
                    // a stale token poisons the request (a guest call would have succeeded):
                    // refresh off the critical path and fall through to the guest attempt
                    Timber.tag("SoundCloud").w("mobile hydration 401 for %d; refreshing token, retrying as guest", trackId)
                    SoundCloudAuth.scheduleTokenRefresh()
                }
            }
        }
        val guestUrl = "${MOBILE_BASE_URL}tracks/soundcloud:tracks:$trackId?client_id=$OFFICIAL_CLIENT_ID$secretPart"
        val guestTrack =
            apiGet(guestUrl, null).use { response ->
                if (!response.isSuccessful) return fallbackTrack
                runCatching { ScTrack.from(JSONObject(response.body?.string().orEmpty())) }.getOrNull()
            }
        return guestTrack ?: fallbackTrack
    }

    /** The signed-in user's liked tracks (api-mobile). */
    fun myLikedTracks(userId: Long, limit: Int = 50): ScPage<ScTrack> {
        val token = kotlinx.coroutines.runBlocking { SoundCloudAuth.freshAccessToken() }
        val url = "${MOBILE_BASE_URL}users/soundcloud:users:$userId/likes?limit=$limit&client_id=$OFFICIAL_CLIENT_ID"
        apiGet(url, token).use { response ->
            if (!response.isSuccessful) throw SoundCloudException("my likes failed: HTTP ${response.code}")
            val json = JSONObject(response.body?.string().orEmpty())
            return ScPage(ScTrack.listFrom(json), json.optString("next_href", "").ifBlank { null })
        }
    }

    // --------------------------------------------------------------- stream resolution

    /**
     * Rewrites legacy api-v2 media urls to api-mobile, which answers with a direct 302 to the
     * CDN exactly like the official app (KittyTune's toMobileMediaUrl).
     */
    fun toMobileMediaUrl(rawUrl: String): String =
        when {
            rawUrl.startsWith("https://api-v2.soundcloud.com/media/", ignoreCase = true) ->
                "https://api-mobile.soundcloud.com/media/" + rawUrl.substring("https://api-v2.soundcloud.com/media/".length)
            rawUrl.startsWith("http://api-v2.soundcloud.com/media/", ignoreCase = true) ->
                "https://api-mobile.soundcloud.com/media/" + rawUrl.substring("http://api-v2.soundcloud.com/media/".length)
            else -> rawUrl
        }

    /**
     * Asks the media endpoint for the real stream URL.
     *
     * The media endpoint answers either a 302 straight to the CDN (api-mobile) or a JSON body
     * with a "url" field (api-v2). The request goes out on the no-redirect client, so nothing is
     * pulled from the CDN here. The 2-byte Range is sent only to api-mobile: its 302 has no body,
     * so the Range is free and keeps the call honest if a layer ever follows the grant. It must
     * NOT be sent to api-v2, which answers it with a 206 carrying two bytes of its own JSON —
     * that body then fails to parse and the stream lookup dies on a track it can actually serve.
     */
    fun resolveStreamUrl(transcodingUrl: String, token: String?): ResolvedScStream {
        val apiUrl = toMobileMediaUrl(transcodingUrl)
        val joined = if (apiUrl.contains("?")) "$apiUrl&client_id=$OFFICIAL_CLIENT_ID" else "$apiUrl?client_id=$OFFICIAL_CLIENT_ID"
        val isMobileMedia = apiUrl.contains("api-mobile.soundcloud.com")
        val builder = buildRequest(joined)
        if (isMobileMedia) {
            // Range is safe here: api-mobile answers 302 with an empty body
            builder.header("Range", "bytes=0-1")
            builder.header("App-Version", APP_BUILD).header("Accept", "*/*")
        } else {
            // api-v2 answers 200 with JSON. A Range turns that into a 2-byte 206 that cannot be
            // parsed, so this branch has to ask for the whole (small) body.
            builder.header("Origin", "https://soundcloud.com").header("Referer", "https://soundcloud.com/")
        }
        if (!token.isNullOrEmpty()) builder.header("Authorization", "OAuth $token")

        noFollowHttp.newCall(builder.build()).execute().use { response ->
            if (response.isRedirect || response.code in 300..399) {
                val location = response.header("Location")
                    ?: throw SoundCloudException("media redirect without Location (HTTP ${response.code})")
                val resolved = response.request.url.resolve(location)?.toString() ?: location
                val license = response.header("x-sc-license-auth-token")
                return ResolvedScStream(resolved, license, isHls = resolved.contains(".m3u8"))
            }
            if (!response.isSuccessful) throw SoundCloudException("media failed: HTTP ${response.code}")
            val body = response.body?.string().orEmpty().trim()
            if (body.startsWith("{")) {
                val json = JSONObject(body)
                val url = json.optString("url", "").ifBlank {
                    throw SoundCloudException("media JSON without url")
                }
                val license = json.optString("licenseAuthToken", "").ifBlank { response.header("x-sc-license-auth-token") }
                return ResolvedScStream(url, license, isHls = url.contains(".m3u8"))
            }
            // not JSON: the redirect was followed by an upstream layer, or the url IS the stream
            val license = response.header("x-sc-license-auth-token")
            return ResolvedScStream(response.request.url.toString(), license, isHls = response.request.url.toString().contains(".m3u8"))
        }
    }

    /**
     * Picks the transcoding LunarTune can play and resolves its CDN URL.
     *
     * Progressive (a direct mp3 file) only, for now — the module playback path streams through
     * a progressive data source, and plain-HLS renditions need their own MediaSource wiring
     * (planned alongside the native SoundCloud queue). DRM renditions (ctr-encrypted-hls) are
     * Go+ material and are skipped: they need a paying SoundCloud account and Widevine.
     */
    fun resolveProgressive(track: ScTrack, token: String? = null): ResolvedScStream? {
        val candidates = playableTranscodings(track)
        if (candidates.isEmpty()) return null
        // best-known presets first, then whatever else SoundCloud offers in payload order
        val preferredPresets = listOf("aac_256k", "aac_160k", "mp3_1_0", "mp3_1_0_128", "abr_sq")
        val ordered =
            preferredPresets.mapNotNull { preset -> candidates.firstOrNull { it.preset == preset } } +
                candidates.filter { candidate -> candidate.preset !in preferredPresets }
        val activeToken = token ?: SoundCloudAuth.cachedAccessToken()
        for (candidate in ordered.distinctBy { it.url }) {
            try {
                val resolved = resolveStreamUrl(candidate.url, activeToken)
                if (resolved.isHls || resolved.licenseAuthToken != null) continue // DRM/HLS: not playable here yet
                return resolved
            } catch (e: Exception) {
                Timber.tag("SoundCloud").w(e, "transcoding %s failed", candidate.preset)
            }
        }
        return null
    }

    private fun enc(text: String): String =
        java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")
}

/** A stream URL resolved out of SoundCloud's media endpoint, with its DRM marker when present. */
class ResolvedScStream(
    val url: String,
    val licenseAuthToken: String?,
    val isHls: Boolean,
) {
    val isDrmProtected: Boolean get() = !licenseAuthToken.isNullOrEmpty()
}

class SoundCloudException(message: String) : Exception(message)
