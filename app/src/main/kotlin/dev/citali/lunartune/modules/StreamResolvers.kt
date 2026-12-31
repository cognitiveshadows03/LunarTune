/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Portions Copyright (C) 2026 alan7383 / KittyTune contributors — the SoundCloud resolver
 * is adapted from KittyTune (github.com/alan7383/kittytune, GPL-3.0). Modified.
 */

package dev.citali.lunartune.modules

import android.os.Looper
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.citali.lunartune.utils.PreferenceStore
import dev.citali.lunartune.constants.StreamSourcePriorityKey
import dev.citali.lunartune.constants.PreferredStreamSource
import dev.citali.lunartune.constants.deserializeStreamSourcePriority
import dev.citali.lunartune.soundcloud.SoundCloudClient
import dev.citali.lunartune.soundcloud.ScTrack
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import timber.log.Timber
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * The streaming-source priority chain (replaces the old module/addon system).
 *
 * [StreamFallbackResolver.priorityOrder] is the user's order (YouTube Music first by
 * default); MusicService walks it and the first source that serves the song wins.
 * Each source below is a plain resolver: search the catalog, match the recording,
 * hand back a [SourceStream]. No hosts, no storage contracts, no addons.
 */

// ---------------------------------------------------------------- shared http

/** Minimal HTTP answer for the resolvers (shape mirrors what the old host exposed). */
class SimpleHttpResponse(
    val code: Int,
    val body: ByteArray,
    val headers: Map<String, String>,
) {
    val ok: Boolean get() = code in 200..299
    val text: String get() = body.decodeToString()

    fun header(name: String): String? = headers[name.lowercase()]
}

object StreamHttp {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /** never on the main thread: a blocking socket there is a NetworkOnMainThreadException */
    fun fetchOrNull(url: String, headers: Map<String, String> = emptyMap()): SimpleHttpResponse? =
        runCatching {
            if (Looper.myLooper() == Looper.getMainLooper()) return@runCatching null
            val builder = okhttp3.Request.Builder().url(url)
            headers.forEach { (name, value) -> builder.header(name, value) }
            client.newCall(builder.build()).execute().use { response ->
                SimpleHttpResponse(
                    code = response.code,
                    body = response.body?.bytes() ?: ByteArray(0),
                    headers =
                        response.headers.toMultimap().entries.associate {
                            it.key.lowercase() to it.value.firstOrNull().orEmpty()
                        },
                )
            }
        }.getOrNull()
}

// ------------------------------------------------- shared config and live status

/** The Monochrome host the user picked. Blank means use [MonochromeDefaultServer]. */
val MonochromeServerKey = stringPreferencesKey("module_monochrome_server")

/**
 * Shipped Monochrome host. It answers a 308 to apiv2.monochrome.st, which [StreamHttp]
 * follows, so a stale value still resolves — that redirect is the reason this is not
 * simply pointed at the new host.
 */
const val MonochromeDefaultServer = "https://tracks.monochrome.st"

/** JioSaavn's public API, shared by the resolver and the status probe so they cannot drift. */
const val JioSaavnApiHost = "https://www.jiosaavn.com/api.php"

/** The Monochrome server the player will really use right now. */
fun currentMonochromeServer(): String =
    PreferenceStore.get(MonochromeServerKey)?.trim()?.trimEnd('/')
        ?.takeIf { it.isNotBlank() } ?: MonochromeDefaultServer

/** What one status probe came back with. */
class StreamSourceCheck(
    val reachable: Boolean,
    val host: String,
    val latencyMs: Long,
    val detail: String? = null,
)

private const val ProbeUserAgent =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

/**
 * Asks a source once, cheaply, whether it is answering.
 *
 * Every URL here was picked for how little it returns, because this runs while the settings
 * screen is open: music.youtube.com's homepage is 384kB, its robots.txt is 186 bytes. The
 * search probes use limit/n=1 for the same reason. Monochrome is asked through whichever
 * server the user set, so the check doubles as a way to confirm a new endpoint.
 *
 * Blocking: call it off the main thread, like every other [StreamHttp] user.
 */
fun checkStreamSource(source: PreferredStreamSource): StreamSourceCheck {
    val (url, headers) =
        when (source) {
            PreferredStreamSource.YTM ->
                "https://music.youtube.com/robots.txt" to mapOf("User-Agent" to ProbeUserAgent)

            PreferredStreamSource.SOUNDCLOUD ->
                "${SoundCloudClient.BASE_URL}search/tracks?q=lofi&limit=1&client_id=${SoundCloudClient.OFFICIAL_CLIENT_ID}" to
                    mapOf("User-Agent" to ProbeUserAgent, "Accept" to "application/json")

            PreferredStreamSource.JIOSAAVN ->
                "$JioSaavnApiHost?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=android&p=1&n=1&q=lofi" to
                    mapOf("User-Agent" to ProbeUserAgent, "Accept" to "application/json", "Cookie" to "explicit_content=1")

            PreferredStreamSource.MONOCHROME ->
                "${currentMonochromeServer()}/search/tracks?q=lofi&limit=1" to
                    mapOf("User-Agent" to ProbeUserAgent, "Accept" to "application/json")
        }

    val host = url.substringAfter("://").substringBefore('/')
    val startedAt = System.currentTimeMillis()
    val response = StreamHttp.fetchOrNull(url, headers)
    val latency = System.currentTimeMillis() - startedAt

    return if (response == null) {
        StreamSourceCheck(reachable = false, host = host, latencyMs = latency, detail = "no answer")
    } else if (response.ok) {
        StreamSourceCheck(reachable = true, host = host, latencyMs = latency)
    } else {
        StreamSourceCheck(reachable = false, host = host, latencyMs = latency, detail = "HTTP ${response.code}")
    }
}

// ---------------------------------------------------------------- SoundCloud

class SoundCloudStreamResolver : StreamSourceResolver {

    private val matches = ConcurrentHashMap<String, ScTrack>()
    private val misses = ConcurrentHashMap<String, Long>()

    override fun resolve(track: TrackQuery): SourceStream? {
        val key = "${track.title}|${track.artists.joinToString(",")}"
        val missedAt = misses[key]
        if (missedAt != null && System.currentTimeMillis() - missedAt < MissMemoryMs) return null

        val found =
            matches[key] ?: run {
                val query = "${track.artists.firstOrNull().orEmpty()} ${TrackMatcher.core(track.title)}".trim()
                val page =
                    try {
                        SoundCloudClient.searchTracks(query, SearchLimit)
                    } catch (e: Exception) {
                        Timber.tag("StreamPriority").d("soundcloud search failed: %s", e.message)
                        return null
                    }
                val candidates =
                    page.items.map { item ->
                        CatalogTrack(
                            id = item.id.toString(),
                            title = item.title,
                            artist = item.artistName,
                            durationMs = item.durationMs,
                        )
                    }
                val best = TrackMatcher.best(track, candidates) ?: run {
                    misses[key] = System.currentTimeMillis()
                    return null
                }
                val matched = page.items.first { it.id.toString() == best.track.id }
                matches[key] = matched
                matched
            }

        // Go+ and preview tracks need a paying account plus Widevine: not servable
        if (found.isGoPlus || !found.streamable) return null

        val stream =
            try {
                SoundCloudClient.resolveProgressive(found)
            } catch (e: Exception) {
                null
            } ?: return null

        val isMp3 = stream.url.contains(".mp3")
        return SourceStream(
            url = stream.url,
            format = StreamFormat.Progressive,
            sourceLabel = "SoundCloud",
            qualityLabel = if (isMp3) "MP3 128" else "AAC",
            codec = if (isMp3) "MP3" else "AAC",
            bitrateBps = 128_000,
            matched =
                MatchedTrack(
                    id = found.id.toString(),
                    title = found.title,
                    artist = found.artistName,
                    album = null,
                    durationMs = found.durationMs,
                    confidence =
                        TrackMatcher.score(
                            track,
                            CatalogTrack(
                                id = found.id.toString(),
                                title = found.title,
                                artist = found.artistName,
                                durationMs = found.durationMs,
                            ),
                        ),
                ),
        )
    }

    companion object {
        private const val SearchLimit = 20
        private const val MissMemoryMs = 30 * 60 * 1000L
    }
}

// ---------------------------------------------------------------- JioSaavn

class JioSaavnStreamResolver : StreamSourceResolver {

    private val json = Json { ignoreUnknownKeys = true }
    private val matches = ConcurrentHashMap<String, SaavnSong>()
    private val misses = ConcurrentHashMap<String, Long>()
    private var unreachableAt: Long = 0L

    override fun resolve(track: TrackQuery): SourceStream? {
        // a server that just failed is left alone for a bit, so one bad answer
        // doesn't cost every song its own wait
        if (System.currentTimeMillis() - unreachableAt < SkipAfterFailureMs) return null
        val key = "${track.title}|${track.artists.joinToString(",")}"
        val missedAt = misses[key]
        if (missedAt != null && System.currentTimeMillis() - missedAt < MissMemoryMs) return null

        val song =
            matches[key] ?: run {
                val query = "${TrackMatcher.core(track.title)} ${track.artists.firstOrNull().orEmpty()}".trim()
                val response = StreamHttp.fetchOrNull(searchUrl(query, 10), headers) ?: run {
                    unreachableAt = System.currentTimeMillis()
                    return null
                }
                if (!response.ok) return null
                val songs = songsIn(response.text)
                val best =
                    TrackMatcher.ranked(track, songs.map { it.catalog }).firstOrNull()
                        ?.let { scored -> songs.first { it.catalog === scored.track } }
                if (best == null) {
                    misses[key] = System.currentTimeMillis()
                    return null
                }
                matches[key] = best
                best
            }

        val given = decryptMediaUrl(song.encryptedUrl) ?: return null
        val wanted =
            when (savedQualityPick()) {
                "96" -> 96
                "160" -> 160
                else -> if (song.has320) 320 else 160
            }
        val stream = streamAt(given, wanted)
        val qualityLabel = "AAC ${stream.kbps ?: "?"} kbps"
        return SourceStream(
            url = stream.url,
            format = StreamFormat.Progressive,
            headers = streamHeaders,
            sourceLabel = "JioSaavn",
            qualityLabel = qualityLabel,
            codec = "AAC",
            sampleRateHz = 44_100,
            bitrateBps = stream.kbps?.times(1000),
            contentLengthBytes = stream.totalBytes,
            matched =
                MatchedTrack(
                    id = song.catalog.id,
                    title = song.catalog.title,
                    artist = song.catalog.artist,
                    album = song.catalog.album,
                    durationMs = song.catalog.durationMs,
                    confidence = TrackMatcher.score(track, song.catalog),
                ),
        )
    }

    /** the user's old quality pick (module era), when one was stored */
    private fun savedQualityPick(): String? {
        val raw =
            PreferenceStore.get(
                androidx.datastore.preferences.core.stringPreferencesKey("module_picks_jiosaavn"),
            ) ?: return null
        val quality = raw.split(";").firstOrNull { it.startsWith("quality=") }?.substringAfter("=")
        return quality?.takeIf { it in setOf("320", "160", "96") }
    }

    internal class SaavnSong(val catalog: CatalogTrack, val encryptedUrl: String, val has320: Boolean)

    internal class SaavnStream(val url: String, val kbps: Int?, val totalBytes: Long? = null)

    internal fun songsIn(text: String): List<SaavnSong> {
        val root = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return emptyList()
        val results = root["results"] as? JsonArray ?: return emptyList()
        return results.mapNotNull { element ->
            val song = element as? JsonObject ?: return@mapNotNull null
            val more = song["more_info"] as? JsonObject ?: return@mapNotNull null
            val encrypted = more.string("encrypted_media_url")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val artists =
                ((more["artistMap"] as? JsonObject)?.get("primary_artists") as? JsonArray)
                    ?.mapNotNull { (it as? JsonObject)?.string("name")?.let(::unescape) }
                    .orEmpty()
            SaavnSong(
                catalog =
                    CatalogTrack(
                        id = song.string("id") ?: return@mapNotNull null,
                        title = song.string("title")?.let(::unescape) ?: return@mapNotNull null,
                        artist = artists.joinToString(", "),
                        album = more.string("album")?.let(::unescape),
                        durationMs = more.string("duration")?.toLongOrNull()?.times(1000),
                    ),
                encryptedUrl = encrypted,
                has320 = more.string("320kbps").equals("true", ignoreCase = true),
            )
        }
    }

    /** the link jiosaavn hides behind des, the same fixed key its apps use */
    @OptIn(ExperimentalEncodingApi::class)
    internal fun decryptMediaUrl(encrypted: String): String? =
        runCatching {
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(MediaKey.toByteArray(), "DES"))
            cipher.doFinal(Base64.Mime.decode(encrypted.trim())).decodeToString().trim()
        }.getOrNull()?.takeIf { it.startsWith("http") }

    /**
     * the link names one bitrate's file; the other renditions sit beside it under the
     * same name, query parameters after it are kept
     */
    internal fun streamAt(given: String, kbps: Int): SaavnStream {
        val rendition = RenditionPattern.find(given) ?: return SaavnStream(given, null)
        val offered = rendition.groupValues[1].toInt()
        if (offered == kbps) return SaavnStream(given, offered)
        val url = given.replaceRange(rendition.range, "_$kbps.${rendition.groupValues[2]}")
        // a file the cdn doesn't have would fail mid-queue, so it's checked with one tiny
        // request first - which also reports the file's real size
        val probe = StreamHttp.fetchOrNull(url, headers = streamHeaders + ("Range" to "bytes=0-1"))
        val totalBytes =
            probe?.header("content-range")?.substringAfterLast('/')?.trim()?.toLongOrNull()
                ?: probe?.header("content-length")?.trim()?.toLongOrNull()
        return if (probe?.ok == true) SaavnStream(url, kbps, totalBytes) else SaavnStream(given, offered)
    }

    private fun searchUrl(query: String, count: Int) =
        "$Api?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=android&p=1&n=$count&q=${enc(query)}"

    // titles come html-escaped ("Tum Hi Ho (From &quot;Aashiqui 2&quot;)")
    private fun unescape(text: String): String =
        text
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .trim()

    private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

    private fun enc(text: String) = java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    companion object {
        private const val Api = JioSaavnApiHost
        private const val MediaKey = "38346591"
        private const val MissMemoryMs = 30L * 60 * 1000
        private const val SkipAfterFailureMs = 60L * 1000
        private val RenditionPattern = Regex("_(12|48|96|160|320)\\.(mp4|m4a|aac|mp3)(?=[?#]|$)", RegexOption.IGNORE_CASE)
        private const val UserAgent =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
        // the explicit cookie lets the uncensored versions show up next to the clean ones
        private val headers = mapOf("Accept" to "application/json", "User-Agent" to UserAgent, "Cookie" to "explicit_content=1")
        private val streamHeaders = mapOf("User-Agent" to UserAgent)
    }
}

// ---------------------------------------------------------------- Monochrome

class MonochromeStreamResolver : StreamSourceResolver {

    private val json = Json { ignoreUnknownKeys = true }
    private val matches = ConcurrentHashMap<String, CatalogTrack>()
    private val misses = ConcurrentHashMap<String, Long>()
    private var downAt: Long = 0L

    /** whichever server the user settled on during the module era, else the default */
    private val server: String
        get() = currentMonochromeServer()

    override fun resolve(track: TrackQuery): SourceStream? {
        if (System.currentTimeMillis() - downAt < SkipAfterFailureMs) return null
        val key = "${track.title}|${track.artists.joinToString(",")}"
        val missedAt = misses[key]
        if (missedAt != null && System.currentTimeMillis() - missedAt < MissMemoryMs) return null

        val query = "${track.artists.firstOrNull().orEmpty()} ${TrackMatcher.core(track.title)}".trim()
        val response =
            StreamHttp.fetchOrNull("$server/search/tracks?q=${enc(query)}&limit=$SearchLimit", headers)
                ?: run {
                    downAt = System.currentTimeMillis()
                    return null
                }
        if (!response.ok) {
            downAt = System.currentTimeMillis()
            return null
        }
        val best = TrackMatcher.ranked(track, tracksIn(response.text)).firstOrNull() ?: run {
            misses[key] = System.currentTimeMillis()
            return null
        }
        val found = matches.putIfAbsent(key, best.track) ?: best.track

        // the head of the file: it should open as flac, and its streaminfo says how fine it is
        val url = "$server/track/${found.id}"
        val opened = StreamHttp.fetchOrNull(url, headers = streamHeaders + HeadRange) ?: return null
        if (!opened.ok) return null
        val totalBytes =
            opened.header("content-range")?.substringAfterLast('/')?.trim()?.toLongOrNull()
                ?: opened.header("content-length")?.trim()?.toLongOrNull()
        val info = flacInfo(opened.body, totalBytes, found.durationMs) ?: return null

        return SourceStream(
            url = url,
            format = StreamFormat.Progressive,
            headers = streamHeaders,
            sourceLabel = "Monochrome",
            qualityLabel = info.label,
            codec = "FLAC",
            sampleRateHz = info.sampleRate,
            bitrateBps = info.kbps?.times(1000),
            contentLengthBytes = totalBytes,
            matched =
                MatchedTrack(
                    id = found.id,
                    title = found.title,
                    artist = found.artist,
                    album = found.album,
                    durationMs = found.durationMs,
                    confidence = TrackMatcher.score(track, found),
                ),
        )
    }

    internal fun tracksIn(text: String): List<CatalogTrack> {
        val root = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return emptyList()
        val tracks = root["tracks"] as? JsonArray ?: return emptyList()
        return tracks.mapNotNull { element ->
            val t = element as? JsonObject ?: return@mapNotNull null
            if ((t["playable"] as? JsonPrimitive)?.booleanOrNull == false) return@mapNotNull null
            val id = t.string("trackId") ?: t.string("id") ?: return@mapNotNull null
            val artists =
                (t["artistNames"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                    .orEmpty()
            // the streamer gives milliseconds; older answers gave seconds
            val duration =
                (t["duration"] as? JsonPrimitive)?.longOrNull?.let { if (it > 10_000) it else it * 1000 }
            CatalogTrack(
                id = id,
                title = t.string("title") ?: return@mapNotNull null,
                artist = artists.joinToString(", "),
                album = t.string("albumTitle") ?: t.string("releaseTitle"),
                durationMs = duration,
                isrc = t.string("isrc"),
            )
        }
    }

    /**
     * What a FLAC file's STREAMINFO says: depth, rate, channels - plus the bitrate
     * worked out from the file's real size against its length.
     */
    internal class FlacInfo(
        val bitsPerSample: Int,
        val sampleRate: Int,
        val channels: Int = 2,
        val kbps: Int? = null,
    ) {
        val hiRes: Boolean get() = bitsPerSample > 16 || sampleRate > 48_000
        private val rate: String
            get() = if (sampleRate % 1000 == 0) "${sampleRate / 1000}" else String.format("%.1f", sampleRate / 1000.0)
        val shortLabel: String get() = if (hiRes) "Hi-Res FLAC" else "FLAC"

        /** "Hi-Res FLAC · 24-bit / 96 kHz · 2304 kbps" */
        val label: String
            get() =
                buildString {
                    append(shortLabel)
                    append(" · ").append(bitsPerSample).append("-bit / ").append(rate).append(" kHz")
                    kbps?.let { append(" · ").append(it).append(" kbps") }
                }
    }

    /**
     * "fLaC", then the STREAMINFO block: 4 bytes of header, then (after the block and
     * frame sizes, 10 bytes) 20 bits of sample rate, 3 of channels - 1, 5 of bits per
     * sample - 1, and 36 bits of total samples.
     */
    internal fun flacInfo(
        bytes: ByteArray,
        totalBytes: Long? = null,
        durationMs: Long? = null,
    ): FlacInfo? {
        if (bytes.size < 4 || bytes.copyOfRange(0, 4).decodeToString() != "fLaC") return null
        if (bytes.size < 4 + 4 + 18) return FlacInfo(16, 44_100)
        val b = bytes.copyOfRange(8, 26).map { it.toInt() and 0xff }
        val sampleRate = (b[10] shl 12) or (b[11] shl 4) or (b[12] shr 4)
        val channels = ((b[12] shr 1) and 0x07) + 1
        val bits = (((b[12] and 0x01) shl 4) or (b[13] shr 4)) + 1
        if (sampleRate !in 8_000..768_000 || bits !in 8..32) return FlacInfo(16, 44_100, channels)

        val totalSamples =
            ((b[13].toLong() and 0x0FL) shl 32) or
                (b[14].toLong() shl 24) or
                (b[15].toLong() shl 16) or
                (b[16].toLong() shl 8) or
                b[17].toLong()
        val seconds =
            when {
                totalSamples > 0L -> totalSamples.toDouble() / sampleRate
                durationMs != null && durationMs > 0L -> durationMs / 1000.0
                else -> 0.0
            }
        val kbps =
            if (totalBytes != null && totalBytes > 0L && seconds > 1.0) {
                (totalBytes * 8.0 / seconds / 1000.0).roundToInt()
            } else {
                null
            }
        return FlacInfo(bits, sampleRate, channels, kbps)
    }

    private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

    private fun enc(text: String) = java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    companion object {
        private const val SearchLimit = 8
        private const val MissMemoryMs = 30L * 60 * 1000
        private const val SkipAfterFailureMs = 60L * 1000
        private const val UserAgent =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
        private val headers = mapOf("Accept" to "application/json", "User-Agent" to UserAgent)
        private val streamHeaders = mapOf("User-Agent" to UserAgent)
        private val HeadRange = "Range" to "bytes=0-1023"
    }
}

// ---------------------------------------------------------------- dispatcher

/** one source's matching + streaming, as the priority chain calls it */
interface StreamSourceResolver {
    fun resolve(track: TrackQuery): SourceStream?
}

object StreamFallbackResolver {

    /** the user's source order, missing entries appended after the saved ones */
    fun priorityOrder(): List<PreferredStreamSource> =
        deserializeStreamSourcePriority(PreferenceStore.get(StreamSourcePriorityKey))

    private val resolvers: Map<PreferredStreamSource, StreamSourceResolver> by lazy {
        mapOf(
            PreferredStreamSource.SOUNDCLOUD to SoundCloudStreamResolver(),
            PreferredStreamSource.JIOSAAVN to JioSaavnStreamResolver(),
            PreferredStreamSource.MONOCHROME to MonochromeStreamResolver(),
        )
    }

    /** YTM is not here: it is resolved by the player's own YouTube path */
    fun resolveExternal(source: PreferredStreamSource, track: TrackQuery, mediaId: String?): SourceStream? {
        val resolver = resolvers[source] ?: return null
        val result =
            runCatching { resolver.resolve(track) }.onFailure { e ->
                Timber.tag("StreamPriority").w(e, "%s failed to resolve", source.name)
            }.getOrNull() ?: return null
        Timber.tag("StreamPriority").i(
            "%s served \"%s\" | media %s -> catalogue %s | %s | confidence %.2f",
            source.name,
            track.title,
            mediaId ?: "?",
            result.matched.id,
            result.qualityLabel,
            result.matched.confidence,
        )
        return result
    }
}
