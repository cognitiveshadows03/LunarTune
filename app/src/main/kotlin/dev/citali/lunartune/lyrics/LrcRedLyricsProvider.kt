/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.lyrics

import android.content.Context
import android.util.Log
import dev.citali.lunartune.BuildConfig
import dev.citali.lunartune.constants.EnableLrcRedKey
import dev.citali.lunartune.utils.GlobalLog
import dev.citali.lunartune.utils.dataStore
import dev.citali.lunartune.utils.get
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/**
 * lrc.red lyrics. The search endpoint returns track hits that carry an ISRC, and the
 * matching TTML document is served at /s/{ISRC}.ttml.
 *
 * The site's `q` is a word match over the indexed name, not a fuzzy one: "Suzume
 * RADWIMPS" finds the song, while "Suzume (feat. Toaka) RADWIMPS" and "Suzume RADWIMPS
 * feat. Toaka" both come back empty. So the query is built from the cleaned title and
 * the primary artist - the same cleanup the comparison uses - and hits are then matched
 * back on title, artist, version words and duration, so a loose search result never
 * becomes the lyrics.
 */
object LrcRedLyricsProvider : LyricsProvider {
    private const val LOG_TAG = "lrc.red"
    private const val BASE_URL = "https://lrc.red"
    private const val PROJECT_URL = "https://github.com/cognitiveshadows03/LunarTune"
    private const val DURATION_TOLERANCE_SECONDS = 3.0

    /** How many documents the picker is worth being offered. */
    private const val MAX_CANDIDATES = 3

    private val ISRC = Regex("""[A-Z]{2}[A-Z0-9]{3}\d{7}""")

    /** Brackets in every width the catalogues use, taking the space in front along. */
    private val BRACKETS = Regex("""\s*[(\[【][^)\]】]*[)\]】]""")
    private val FEATURING = Regex("""\s+(?:feat\.?|ft\.?|featuring)\s+.*$""", RegexOption.IGNORE_CASE)
    private val COMBINING_MARKS = Regex("""\p{Mn}+""")
    private val WHITESPACE = Regex("""\s+""")
    private val ARTIST_SEPARATORS =
        Regex(
            """\s*(?:,|&|;|/|\s+and\s+|\s+x\s+|\s+with\s+|\s+feat\.?|\s+ft\.?)\s*""",
            RegexOption.IGNORE_CASE,
        )
    private val VERSION_WORDS =
        setOf(
            "live", "remix", "remixed", "mix", "acoustic", "unplugged", "instrumental",
            "karaoke", "cappella", "acapella", "demo", "edit", "version", "cover",
            "sped", "slowed", "reverb", "nightcore", "lofi", "orchestral", "extended",
        )

    private val json =
        Json {
            isLenient = true
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

    private val client by lazy {
        HttpClient(OkHttp) {
            expectSuccess = false
            install(HttpTimeout) {
                requestTimeoutMillis = 20_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 20_000
            }
        }
    }

    /**
     * lrc.red's terms ask every client to identify itself: a User-Agent naming the app
     * with a link *and* an email address they can reach, and they warn that bulk
     * requests without one can get the caller's address blocked. The address is a build
     * input (LRC_RED_CONTACT, from local.properties or the CI secret) rather than a
     * constant, so a build can name a contact without the repository publishing one -
     * and a build without it still identifies the app by link. Both requests carry the
     * same identity.
     */
    private val contact = BuildConfig.LRC_RED_CONTACT.trim()

    private val identity = if (contact.isEmpty()) PROJECT_URL else "$PROJECT_URL; $contact"

    private val userAgent = "LunarTune/${BuildConfig.VERSION_NAME} (+$identity)"

    private fun HttpRequestBuilder.identityHeaders() {
        header(HttpHeaders.UserAgent, userAgent)
    }

    private data class Hit(
        val isrc: String?,
        val title: String?,
        val artist: String?,
        val duration: Double?,
        val byModel: Boolean,
    )

    private data class Ranked(
        val isrc: String,
        val score: Int,
        val sameVersion: Boolean,
        val durationDelta: Double,
        val byModel: Boolean,
    )

    override val name = "lrc.red"

    override fun isEnabled(context: Context): Boolean = context.dataStore[EnableLrcRedKey] ?: true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
    ): Result<String> {
        val lyrics = isrcsFor(title, artist, duration).firstOrNull()?.let { document(it) }
        return if (lyrics != null) {
            Result.success(lyrics)
        } else {
            Result.failure(IllegalStateException("No lrc.red lyrics for $title — $artist"))
        }
    }

    override suspend fun getAllLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
        callback: (String) -> Unit,
    ) {
        // Every take that fits, best first: the top hit's document can be missing while a
        // sibling's is there, and the picker is better off with the real alternatives.
        isrcsFor(title, artist, duration)
            .take(MAX_CANDIDATES)
            .forEach { isrc -> document(isrc)?.let(callback) }
    }

    /**
     * ISRCs worth a document request, ranked: exact title before a containment, the same
     * version words before a different take of the same song, the closest duration last,
     * and a machine-timed document only once the human-timed ones are used up.
     */
    private suspend fun isrcsFor(
        title: String,
        artist: String,
        duration: Int,
    ): List<String> {
        val wantedTitle = coreOf(title)
        val wantedArtists = artistsOf(artist)
        if (wantedTitle.isEmpty() || wantedArtists.isEmpty()) return emptyList()
        return search(cleanTitle(title), primaryArtist(artist))
            .mapNotNull { hit ->
                val isrc = hit.isrc?.takeIf { ISRC.matches(it) } ?: return@mapNotNull null
                val name = hit.title ?: return@mapNotNull null
                val score = titleScore(wantedTitle, coreOf(name))
                if (score == 0) return@mapNotNull null
                if (!artistMatches(wantedArtists, hit.artist.orEmpty())) return@mapNotNull null
                val hitDuration = hit.duration
                val delta =
                    if (duration > 0 && hitDuration != null) {
                        abs(hitDuration - duration)
                    } else {
                        null
                    }
                if (delta != null && delta > DURATION_TOLERANCE_SECONDS) return@mapNotNull null
                Ranked(
                    isrc = isrc,
                    score = score,
                    sameVersion = versionOf(name) == versionOf(title),
                    durationDelta = delta ?: Double.MAX_VALUE,
                    byModel = hit.byModel,
                )
            }.sortedWith(
                compareByDescending<Ranked> { it.score }
                    .thenByDescending { it.sameVersion }
                    .thenBy { it.durationDelta }
                    .thenBy { it.byModel },
            ).map { it.isrc }
            .distinct()
    }

    private suspend fun search(
        queryTitle: String,
        queryArtist: String,
    ): List<Hit> =
        try {
            val response =
                client.get("$BASE_URL/search.json") {
                    identityHeaders()
                    header(HttpHeaders.Accept, "application/json")
                    parameter("q", "$queryTitle $queryArtist".trim())
                }
            if (response.status.value !in 200..299) {
                GlobalLog.append(Log.WARN, LOG_TAG, "search for \"$queryTitle\" returned status ${response.status.value}")
                emptyList()
            } else {
                val root = json.parseToJsonElement(response.bodyAsText()) as? JsonObject
                (root?.get("hits") as? JsonArray)
                    ?.mapNotNull { element ->
                        val hit = element as? JsonObject ?: return@mapNotNull null
                        Hit(
                            isrc = hit.text("isrc")?.trim()?.uppercase(Locale.ROOT),
                            title = hit.text("title"),
                            artist = hit.text("artist"),
                            duration = hit["duration"]?.let { (it as? JsonPrimitive)?.doubleOrNull },
                            byModel = hit["byModel"]?.let { (it as? JsonPrimitive)?.booleanOrNull } ?: false,
                        )
                    }.orEmpty()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            GlobalLog.append(Log.WARN, LOG_TAG, "error searching lrc.red: ${e.message}")
            emptyList()
        }

    private suspend fun document(isrc: String): String? =
        try {
            val response =
                client.get("$BASE_URL/s/$isrc.ttml") {
                    identityHeaders()
                    header(HttpHeaders.Accept, "application/ttml+xml, application/xml, text/xml")
                }
            if (response.status.value !in 200..299) {
                GlobalLog.append(Log.INFO, LOG_TAG, "$isrc returned status ${response.status.value}")
                null
            } else {
                decode(response.bodyAsText())
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            GlobalLog.append(Log.WARN, LOG_TAG, "error fetching lyrics: ${e.message}")
            null
        }

    /** Either direction of containment counts: the catalogue's bare "Sparkle" is the library's "Sparkle (Movie Version)". */
    private fun titleScore(
        wanted: String,
        candidate: String,
    ): Int =
        when {
            candidate.isEmpty() -> 0
            candidate == wanted -> 2
            candidate.contains(wanted) || wanted.contains(candidate) -> 1
            else -> 0
        }

    /**
     * A credited list is written differently on each side - "RADWIMPS, 十明" against
     * "RADWIMPS feat. Toaka" - so any overlap between the two counts as a match.
     */
    private fun artistMatches(
        wantedArtists: Set<String>,
        candidateArtist: String,
    ): Boolean {
        val joined = normalized(candidateArtist)
        val candidates = artistsOf(candidateArtist)
        return wantedArtists.any { wanted ->
            joined.contains(wanted) ||
                candidates.any { it.contains(wanted) || wanted.contains(it) }
        }
    }

    private fun decode(body: String): String? {
        val raw = body.removePrefix("\uFEFF").trim()
        if (raw.startsWith("<")) {
            return raw.takeIf { it.contains("<tt", ignoreCase = true) || it.startsWith("<?xml") }
        }
        val root = runCatching { json.parseToJsonElement(raw) }.getOrNull() as? JsonObject ?: return null
        return root.text("ttml")?.takeIf { it.contains("<tt", ignoreCase = true) }
    }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    /** The title as the site indexes it: no bracketed suffix, no credit, no trailer. */
    private fun cleanTitle(title: String): String =
        title
            .trim()
            .replace(BRACKETS, " ")
            .replace(FEATURING, "")
            .substringBefore(" - ")
            .trim()
            .ifEmpty { title.trim() }

    /** One name only: a second credited artist in the query is enough to empty the search. */
    private fun primaryArtist(artist: String): String =
        artist
            .split(ARTIST_SEPARATORS)
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?: artist.trim()

    private fun coreOf(title: String): String = normalized(cleanTitle(title)).ifEmpty { normalized(title) }

    private fun versionOf(title: String): Set<String> {
        val extras = BRACKETS.findAll(title).joinToString(" ") { it.value } + " " + title.substringAfter(" - ", "")
        return normalized(extras).split(' ').filter { it in VERSION_WORDS }.toSet()
    }

    private fun artistsOf(artist: String): Set<String> =
        artist.split(ARTIST_SEPARATORS).map(::normalized).filter { it.isNotEmpty() }.toSet()

    private fun normalized(value: String): String =
        Normalizer
            .normalize(value, Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .lowercase(Locale.ROOT)
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .replace(WHITESPACE, " ")
            .trim()
}
