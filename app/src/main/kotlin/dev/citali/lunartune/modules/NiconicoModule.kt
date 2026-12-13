/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * The stream and metadata flow follows yt-dlp's niconico extractor
 * (unlicense, github.com/yt-dlp/yt-dlp): the watch API hands over a domand
 * access key, the access-rights endpoint hands over an HLS master playlist
 * whose audio-only renditions are fragmented MP4, and the fragments joined
 * together are a plain AAC file.
 */

package dev.citali.lunartune.modules

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File

/**
 * Niconico (nicovideo.jp) for the songs that only live there.
 *
 * Niconico is a catalogue of its own, not a mirror of another one, so this
 * module does not try to match recordings: it serves exactly the songs that
 * were added to the library from a niconico link, whose ids carry the
 * [IdPrefix]. A song from niconico plays as an AAC file the module fetches
 * and joins in its own folder — the first play downloads it, the rest come
 * from that file, and a download of the song is that file handed to the
 * download manager.
 *
 * Audio quality depends on the account: a premium session is served higher
 * bit rates than a free one, and members-only videos need one at all. The
 * cookie is pasted on the module's page in settings.
 */
class NiconicoModule : SourceModule {

    override val info = SourceModuleInfo(
        id = Id,
        name = "Niconico",
        version = "1.0",
        description = "Plays and downloads songs added from nicovideo.jp links. " +
            "Paste your user_session cookie on this page; a premium account gets higher bit rates",
    )

    private lateinit var host: ModuleHost
    private val json = Json { ignoreUnknownKeys = true }

    override fun attach(host: ModuleHost) {
        this.host = host
    }

    override val fields = listOf(
        ModuleField(
            id = FieldCookie,
            label = "user_session cookie",
            kind = FieldKind.Text,
            hint = "user_session=...",
            description = "Log in to nicovideo.jp, copy the user_session value from your browser's " +
                "cookies, and paste it here. Without it only anonymous-quality audio is served, " +
                "and members-only videos are not served at all.",
        ),
    )

    override fun fieldValue(field: ModuleField): String = when (field.id) {
        FieldCookie -> host.storage.get(FieldCookie) ?: ""
        else -> field.default
    }

    override fun setFieldValue(
        field: ModuleField,
        value: String?,
    ) {
        when (field.id) {
            FieldCookie -> host.storage.set(FieldCookie, value?.trim()?.takeIf { it.isNotEmpty() })
        }
    }

    override fun accountState(): AccountState {
        val cookie = cookie() ?: return AccountState.SignedOut
        val reason = host.storage.get(AuthBadKey) ?: return AccountState.SignedIn("Signed in with user_session cookie")
        val markedAt = host.storage.get(AuthBadAtKey)?.toLongOrNull() ?: 0L
        return if (System.currentTimeMillis() - markedAt < AuthRetryMs) {
            AccountState.Expired(reason)
        } else {
            AccountState.SignedIn("Signed in with user_session cookie")
        }
    }

    override fun signOut() {
        host.storage.set(FieldCookie, null)
        host.storage.set(AuthBadKey, null)
        host.storage.set(AuthBadAtKey, null)
        host.storage.set(LastQualityKey, null)
    }

    override suspend fun verifyAccount(): AccountState {
        val cookie = cookie() ?: return AccountState.SignedOut
        val response =
            runCatching {
                host.http(HttpRequest(watchUrl("sm9"), headers = apiHeaders(cookie)))
            }.getOrNull()
        val accepted = response?.ok == true && response.text.contains("\"domand\"")
        return if (accepted) {
            host.storage.set(AuthBadKey, null)
            AccountState.SignedIn("Signed in with user_session cookie")
        } else {
            val reason = "Niconico rejected the cookie (${response?.code ?: "offline"})"
            host.storage.set(AuthBadKey, reason)
            host.storage.set(AuthBadAtKey, System.currentTimeMillis().toString())
            AccountState.Expired(reason)
        }
    }

    override fun lastStreamLabel(): String? = host.storage.get(LastQualityKey)

    override fun clearLastStream() = host.storage.set(LastQualityKey, null)

    override suspend fun resolve(
        track: TrackQuery,
        picks: Map<String, String>,
    ): ResolveResult = diagnose(track, picks) {}

    override suspend fun diagnose(
        track: TrackQuery,
        picks: Map<String, String>,
        report: (DiagnosticStep) -> Unit,
    ): ResolveResult {
        val videoId = track.mediaId?.takeIf { it.startsWith(IdPrefix) }?.removePrefix(IdPrefix)
        if (videoId == null) {
            report(DiagnosticStep("Find the song", false, "Niconico serves songs added from nicovideo.jp links"))
            return ResolveResult.NotFound("Not a niconico song")
        }

        val cookie = cookie()
        if (cookie == null) {
            report(DiagnosticStep("Read the video", false, "No user_session cookie on the module's page"))
            return ResolveResult.Unavailable("No user_session cookie")
        }

        // The watch API carries the video's names and the key the audio
        // request has to show. A reply without the domand block is the
        // service saying the video cannot be watched right now.
        report(DiagnosticStep("Read the video", null, "Asking niconico…"))
        val watchResponse =
            runCatching {
                host.http(HttpRequest(watchUrl(videoId), headers = apiHeaders(cookie)))
            }.getOrElse {
                report(DiagnosticStep("Read the video", false, "Niconico didn't answer"))
                return ResolveResult.Unavailable("Niconico didn't answer")
            }
        if (!watchResponse.ok) {
            report(DiagnosticStep("Read the video", false, "Niconico answered ${watchResponse.code}"))
            return ResolveResult.Unavailable("Niconico answered ${watchResponse.code}")
        }
        val root = runCatching { json.parseToJsonElement(watchResponse.text) as? JsonObject }.getOrNull()
            ?: return ResolveResult.Unavailable("Niconico's answer couldn't be read")
        val status = root.int("meta", "status") ?: 0
        if (status != 200) {
            report(DiagnosticStep("Read the video", false, "Niconico answered $status"))
            return ResolveResult.Unavailable("Niconico answered $status")
        }
        val data = root.obj("data") ?: return ResolveResult.Unavailable("Niconico's answer couldn't be read")
        val video = data.obj("video") ?: return ResolveResult.Unavailable("Niconico's answer couldn't be read")
        val domand = data.obj("media")?.obj("domand")
        if (domand == null) {
            report(DiagnosticStep("Read the video", false, "No stream offered for this video"))
            return ResolveResult.Unavailable("No stream offered for this video")
        }

        val title = video.string("title") ?: track.title
        val durationMs = video.long("duration")?.times(1000) ?: track.durationMs
        val ownerName =
            data.obj("owner")?.string("nickname")
                ?: data.obj("channel")?.string("name")
                ?: track.artists.firstOrNull()
                ?: "niconico"

        report(DiagnosticStep("Read the video", true, title))

        // The audio request names one pair per rendition the master playlist
        // will carry; the product of every video with every audio mirrors
        // what the web player asks for.
        val audios =
            domand.arr("audios")
                .orEmpty()
                .filterNotNull()
                .filter { it.bool("isAvailable") != false }
                .sortedByDescending { it.long("bitRate") ?: 0L }
        val videos =
            domand.arr("videos")
                .orEmpty()
                .filterNotNull()
                .filter { it.bool("isAvailable") != false }
        if (audios.isEmpty()) {
            report(DiagnosticStep("Stream", false, "No audio stream offered"))
            return ResolveResult.Unavailable("No audio stream offered")
        }
        val accessKey = domand.string("accessRightKey")
        val watchTrackId = data.obj("client")?.string("watchTrackId")
        if (accessKey == null || watchTrackId == null) {
            report(DiagnosticStep("Stream", false, "Niconico didn't grant stream access"))
            return ResolveResult.Unavailable("Niconico didn't grant stream access")
        }

        report(DiagnosticStep("Stream", null, "Opening the stream…"))
        val outputs =
            JsonArray(
                videos.map { v ->
                    JsonArray(
                        audios.map { a ->
                            JsonArray(listOf(JsonPrimitive(v.string("id") ?: ""), JsonPrimitive(a.string("id") ?: "")))
                        },
                    )
                },
            )
        val hlsResponse =
            runCatching {
                host.http(
                    HttpRequest(
                        url = "$NvApi/v1/watch/$videoId/access-rights/hls?actionTrackId=${enc(watchTrackId)}",
                        method = "POST",
                        headers =
                            apiHeaders(cookie) +
                                mapOf(
                                    "X-Access-Right-Key" to accessKey,
                                    "X-Request-With" to BaseUrl,
                                    "Content-Type" to "application/json;charset=utf-8",
                                ),
                        body = json.encodeToString(JsonObject.serializer(), JsonObject(mapOf("outputs" to outputs))).toByteArray(),
                    ),
                )
            }.getOrElse {
                report(DiagnosticStep("Stream", false, "Niconico didn't answer"))
                return ResolveResult.Unavailable("Niconico didn't answer")
            }
        if (!hlsResponse.ok) {
            report(DiagnosticStep("Stream", false, "Niconico answered ${hlsResponse.code}"))
            return ResolveResult.Unavailable("Niconico answered ${hlsResponse.code}")
        }
        val hlsRoot = runCatching { json.parseToJsonElement(hlsResponse.text) as? JsonObject }.getOrNull()
        val contentUrl = hlsRoot?.obj("data")?.string("contentUrl")
        if (contentUrl == null) {
            report(DiagnosticStep("Stream", false, "Niconico didn't hand over a playlist"))
            return ResolveResult.Unavailable("Niconico didn't hand over a playlist")
        }

        // The master playlist lists the muxed renditions and, beside them,
        // audio-only ones — the entries whose codecs name no video format.
        // The widest audio-only rendition is the whole song, nothing else.
        val masterResponse =
            runCatching { host.http(HttpRequest(contentUrl, headers = streamHeaders)) }.getOrElse {
                report(DiagnosticStep("Stream", false, "The playlist didn't answer"))
                return ResolveResult.Unavailable("The playlist didn't answer")
            }
        if (!masterResponse.ok) {
            report(DiagnosticStep("Stream", false, "The playlist answered ${masterResponse.code}"))
            return ResolveResult.Unavailable("The playlist answered ${masterResponse.code}")
        }
        val audioVariant =
            audioVariantsIn(masterResponse.text, contentUrl)
                .maxByOrNull { it.bandwidth }
                ?: run {
                    report(DiagnosticStep("Stream", false, "No audio-only rendition"))
                    return ResolveResult.Unavailable("No audio-only rendition")
                }
        val bestAudio = audios.firstOrNull()
        val kbps = bestAudio?.long("bitRate")?.div(1000) ?: audioVariant.bandwidth.toLong() / 1000
        val sampleRate = bestAudio?.int("samplingRate") ?: 44_100
        val qualityLabel = "AAC $kbps kbps"
        host.storage.set(LastQualityKey, qualityLabel)
        report(DiagnosticStep("Stream", true, qualityLabel))

        // The song is one file: the fragments of the audio rendition joined
        // together in order. A file already joined serves again as it is.
        val file = File(host.folder, "$IdPrefix$videoId.m4a")
        if (file.isFile && file.length() > 0L) {
            return foundStream(file, videoId, title, ownerName, durationMs, kbps, sampleRate, qualityLabel)
        }

        report(DiagnosticStep("Fetch the audio", null, "Joining the fragments…"))
        val joined =
            runCatching {
                joinAudioRendition(audioVariant.uri, file)
            }.getOrElse { e ->
                file.delete()
                report(DiagnosticStep("Fetch the audio", false, "The audio couldn't be fetched (${e.message ?: "network"})"))
                return ResolveResult.Unavailable("The audio couldn't be fetched")
            }
        if (joined <= 0L) {
            file.delete()
            report(DiagnosticStep("Fetch the audio", false, "The audio came back empty"))
            return ResolveResult.Unavailable("The audio came back empty")
        }
        return foundStream(file, videoId, title, ownerName, durationMs, kbps, sampleRate, qualityLabel)
    }

    internal class AudioVariant(val uri: String, val bandwidth: Int)

    /**
     * The audio-only renditions of a master playlist: the entries whose
     * codecs name no video format. The web player applies the same rule — a
     * codec string of mp4a.40.x alone is sound only.
     */
    internal fun audioVariantsIn(
        master: String,
        masterUrl: String,
    ): List<AudioVariant> {
        val base = masterUrl.substringBeforeLast('/') + "/"
        val variants = mutableListOf<AudioVariant>()
        var bandwidth = 0
        var codecs: String? = null
        master.lines().forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("#EXT-X-STREAM-INF:") -> {
                    bandwidth = Regex("BANDWIDTH=(\\d+)").find(trimmed)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                    codecs = Regex("CODECS=\"([^\"]*)\"").find(trimmed)?.groupValues?.get(1)
                }
                trimmed.isNotEmpty() && !trimmed.startsWith("#") -> {
                    val hasVideo =
                        codecs?.contains("avc") == true ||
                            codecs?.contains("hvc") == true ||
                            codecs?.contains("vp0") == true ||
                            codecs?.contains("av0") == true
                    if (!hasVideo && bandwidth > 0) {
                        variants.add(AudioVariant(resolveUrl(base, trimmed), bandwidth))
                    }
                    bandwidth = 0
                    codecs = null
                }
            }
        }
        return variants
    }

    /**
     * Fetches the rendition playlist and every fragment in it, writing them
     * one after another into [out]. The playlist's map segment comes first —
     * it is the file's own header — and the fragments follow in order.
     */
    internal fun joinAudioRendition(
        variantUrl: String,
        out: File,
    ): Long {
        val playlistResponse = host.http(HttpRequest(variantUrl, headers = streamHeaders))
        if (!playlistResponse.ok) throw java.io.IOException("playlist ${playlistResponse.code}")
        val playlist = playlistResponse.text
        val base = variantUrl.substringBeforeLast('/') + "/"
        val mapUri = Regex("#EXT-X-MAP:URI=\"([^\"]+)\"").find(playlist)?.groupValues?.get(1)
        val segments =
            playlist.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { resolveUrl(base, it) }
        val parts = buildList {
            mapUri?.let { add(resolveUrl(base, it)) }
            addAll(segments)
        }
        if (parts.isEmpty()) throw java.io.IOException("no fragments")

        var total = 0L
        val sink = out.outputStream().buffered()
        try {
            parts.forEach { url ->
                val response = host.http(HttpRequest(url, headers = streamHeaders))
                if (!response.ok) throw java.io.IOException("fragment ${response.code}")
                sink.write(response.body)
                total += response.body.size
            }
        } finally {
            runCatching { sink.close() }
        }
        return total
    }

    private fun foundStream(
        file: File,
        videoId: String,
        title: String,
        ownerName: String,
        durationMs: Long?,
        kbps: Long,
        sampleRate: Int?,
        qualityLabel: String,
    ): ResolveResult.Found =
        ResolveResult.Found(
            SourceStream(
                url = file.toURI().toString(),
                format = StreamFormat.Progressive,
                headers = emptyMap(),
                sourceLabel = "Niconico",
                qualityLabel = qualityLabel,
                codec = "AAC",
                sampleRateHz = sampleRate,
                bitrateBps = (kbps * 1000).toInt(),
                contentLengthBytes = file.length(),
                matched =
                    MatchedTrack(
                        id = videoId,
                        title = title,
                        artist = ownerName,
                        album = null,
                        durationMs = durationMs,
                        confidence = 1f,
                    ),
            ),
        )

    /**
     * Reads a nicovideo.jp link (or a bare sm/nm id) and reports the video's
     * names, for the library's add-from-link import. The video itself is not
     * fetched here — that happens the first time the song plays.
     */
    suspend fun importFromLink(link: String): NiconicoImport {
        val videoId = videoIdFromLink(link)
            ?: return NiconicoImport.Failure("That doesn't look like a nicovideo.jp link")
        val cookie = cookie()
            ?: return NiconicoImport.Failure("Paste your user_session cookie on the module's page first")
        val watchResponse =
            runCatching {
                host.http(HttpRequest(watchUrl(videoId), headers = apiHeaders(cookie)))
            }.getOrElse {
                return NiconicoImport.Failure("Niconico didn't answer")
            }
        if (!watchResponse.ok) {
            return NiconicoImport.Failure("Niconico answered ${watchResponse.code}")
        }
        val root = runCatching { json.parseToJsonElement(watchResponse.text) as? JsonObject }.getOrNull()
            ?: return NiconicoImport.Failure("Niconico's answer couldn't be read")
        val data = (root.obj("meta")?.int("status") ?: 0).takeIf { it == 200 }
            ?.let { root.obj("data") }
            ?: return NiconicoImport.Failure("Niconico answered ${root.obj("meta")?.int("status") ?: "??"}")
        val video = data.obj("video")
            ?: return NiconicoImport.Failure("Niconico's answer couldn't be read")
        val title = video.string("title")
            ?: return NiconicoImport.Failure("Niconico's answer couldn't be read")
        val thumbnailUrl =
            video.obj("thumbnail")?.let { thumbs ->
                listOf("large", "middle", "player").firstNotNullOfOrNull { thumbs.string(it) }
                    ?: thumbs.entries.mapNotNull { (it.value as? JsonPrimitive)?.contentOrNull }.firstOrNull()
            }
        return NiconicoImport.Success(
            NiconicoVideo(
                videoId = videoId,
                title = title,
                owner =
                    data.obj("owner")?.string("nickname")
                        ?: data.obj("channel")?.string("name")
                        ?: "niconico",
                durationSeconds = video.long("duration")?.toInt(),
                thumbnailUrl = thumbnailUrl,
            ),
        )
    }

    /**
     * Searches niconico's public video API for the query, most viewed first.
     * Works without a cookie; the cookie only matters when the picked video
     * actually plays.
     */
    suspend fun search(query: String): NiconicoSearchOutcome {
        if (query.isBlank()) return NiconicoSearchOutcome.Results(emptyList())
        val url =
            "$SearchApi" +
                "?keyword=${enc(query)}" +
                "&targets=title%2Cdescription%2Ctags" +
                "&fields=contentId%2Ctitle%2Cduration%2CthumbnailUrl%2CviewCounter" +
                "&_sort=-viewCounter&_limit=30&_context=LunarTune"
        val response =
            runCatching { host.http(HttpRequest(url, headers = webHeaders)) }.getOrElse {
                return NiconicoSearchOutcome.Failure("Niconico didn't answer")
            }
        if (!response.ok) {
            return NiconicoSearchOutcome.Failure("Niconico answered ${response.code}")
        }
        val root = runCatching { json.parseToJsonElement(response.text) as? JsonObject }.getOrNull()
            ?: return NiconicoSearchOutcome.Failure("Niconico's answer couldn't be read")
        if ((root.int("meta", "status") ?: 0) != 200) {
            return NiconicoSearchOutcome.Failure("Niconico answered ${root.int("meta", "status") ?: "??"}")
        }
        val items =
            root.arr("data")
                .orEmpty()
                .filterNotNull()
                .mapNotNull { entry ->
                    val videoId = entry.string("contentId")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    NiconicoSearchItem(
                        videoId = videoId,
                        title = entry.string("title") ?: videoId,
                        durationSeconds = entry.int("duration")?.takeIf { it > 0 },
                        thumbnailUrl = entry.string("thumbnailUrl"),
                        viewCount = entry.long("viewCounter"),
                    )
                }
        return NiconicoSearchOutcome.Results(items)
    }

    private fun cookie(): String? =
        host.storage.get(FieldCookie)?.takeIf { it.isNotBlank() }?.let { value ->
            if (value.contains("=")) value else "user_session=$value"
        }

    private fun watchUrl(videoId: String): String =
        "$BaseUrl/api/watch/v3/$videoId?actionTrackId=AAAAAAAAAA_${System.currentTimeMillis()}"

    private fun apiHeaders(cookie: String): Map<String, String> =
        mapOf(
            "Cookie" to cookie,
            "X-Frontend-ID" to "6",
            "X-Frontend-Version" to "0",
            "Referer" to BaseUrl,
            "User-Agent" to UserAgent,
        )

    private val streamHeaders = mapOf("User-Agent" to UserAgent)

    private val webHeaders =
        mapOf(
            "User-Agent" to UserAgent,
            "X-Frontend-ID" to "6",
            "X-Frontend-Version" to "0",
        )

    private fun resolveUrl(
        base: String,
        target: String,
    ): String = if (target.startsWith("http")) target else base + target.removePrefix("/")

    private fun enc(text: String): String = java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    private fun JsonObject.string(vararg path: String): String? =
        (descend(*path) as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.int(vararg path: String): Int? =
        (descend(*path) as? JsonPrimitive)?.contentOrNull?.toIntOrNull()

    private fun JsonObject.long(vararg path: String): Long? =
        (descend(*path) as? JsonPrimitive)?.contentOrNull?.toLongOrNull()

    private fun JsonObject.bool(vararg path: String): Boolean? =
        (descend(*path) as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull()

    private fun JsonObject.obj(vararg path: String): JsonObject? = descend(*path) as? JsonObject

    private fun JsonObject.arr(vararg path: String): List<JsonObject?>? =
        (descend(*path) as? JsonArray)?.map { it as? JsonObject }

    private fun JsonObject.descend(vararg path: String): Any? {
        var current: Any? = this
        path.forEach { key ->
            current = (current as? JsonObject)?.get(key)
        }
        return current
    }

    companion object {
        const val Id = "niconico"
        const val IdPrefix = "nico_"
        const val FieldCookie = "cookie"
        private const val BaseUrl = "https://www.nicovideo.jp"
        private const val NvApi = "https://nvapi.nicovideo.jp"
        private const val SearchApi = "https://api.search.nicovideo.jp/api/v2/video/contents/search"
        private const val AuthRetryMs = 10L * 60 * 1000
        private const val AuthBadKey = "auth_bad"
        private const val AuthBadAtKey = "auth_bad_at"
        private const val LastQualityKey = "last_quality"
        private const val UserAgent =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

        /** The video id inside a nicovideo.jp/watch/... link, or null if it isn't one. */
        fun videoIdFromLink(link: String): String? {
            val trimmed = link.trim()
            val patterns = listOf(
                Regex("nicovideo\\.jp/watch/(sm|nm|so|n)[0-9]+", RegexOption.IGNORE_CASE),
                Regex("nico\\.ms/(sm|nm|so|n)[0-9]+", RegexOption.IGNORE_CASE),
                Regex("^(sm|nm|so|n)[0-9]+$", RegexOption.IGNORE_CASE),
            )
            return patterns.firstNotNullOfOrNull { pattern ->
                pattern.find(trimmed)?.let { match ->
                    if (match.groupValues.size > 1) {
                        match.value.substringAfterLast('/')
                    } else {
                        match.value
                    }
                }
            }
        }
    }
}

/** what one add-from-link import came back with */
sealed interface NiconicoImport {
    data class Success(val video: NiconicoVideo) : NiconicoImport
    data class Failure(val reason: String) : NiconicoImport
}

/** the names of one nicovideo video, as the watch API reports them */
class NiconicoVideo(
    val videoId: String,
    val title: String,
    val owner: String,
    val durationSeconds: Int?,
    val thumbnailUrl: String?,
)

/** one row of a niconico search answer */
data class NiconicoSearchItem(
    val videoId: String,
    val title: String,
    val durationSeconds: Int?,
    val thumbnailUrl: String?,
    val viewCount: Long?,
)

/** what one search came back with */
sealed interface NiconicoSearchOutcome {
    data class Results(val items: List<NiconicoSearchItem>) : NiconicoSearchOutcome
    data class Failure(val reason: String) : NiconicoSearchOutcome
}
