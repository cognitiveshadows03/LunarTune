/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Portions Copyright (C) 2026 alan7383 / KittyTune contributors — adapted from KittyTune's
 * SoundCloud streaming (github.com/alan7383/kittytune, GPL-3.0). Modified.
 */

package dev.citali.lunartune.modules

import dev.citali.lunartune.soundcloud.SoundCloudAuth
import dev.citali.lunartune.soundcloud.ScTrack
import java.util.concurrent.ConcurrentHashMap

/**
 * SoundCloud as a stream source (beta).
 *
 * When a YouTube Music song fails to play — or before YouTube is even asked, if SoundCloud
 * outranks it in the source order — this module searches SoundCloud for the same recording
 * and streams SoundCloud's own audio. This is the answer to "songs missing from YouTube
 * Music": SoundCloud has 300+ million tracks of its own, and they play directly.
 *
 * Works without any account (public api-v2); a signed-in session is used automatically when
 * present. Progressive mp3/aac renditions for now — Go+ (Widevine) renditions are skipped.
 */
class SoundCloudModule : SourceModule {

    override val info = SourceModuleInfo(
        id = Id,
        name = "SoundCloud",
        version = "1.0",
        description = "SoundCloud's catalog as a playback source — millions of tracks YouTube Music doesn't have. No account needed.",
        sourceUrl = "https://github.com/alan7383/kittytune",
        author = "LunarTune · ported from KittyTune (GPL-3.0)",
    )

    private lateinit var host: ModuleHost
    private val matches = ConcurrentHashMap<String, ScTrack>()
    private val misses = ConcurrentHashMap<String, Long>()

    override fun attach(host: ModuleHost) {
        this.host = host
    }

    override val choices: List<ModuleChoice> =
        listOf(
            ModuleChoice(
                id = ChoiceQuality,
                label = "Stream",
                options = listOf(
                    StreamOption(OptionHigh, "Best available", "AAC 256/160 or MP3 128, whichever SoundCloud serves"),
                    StreamOption(OptionLow, "Data saver", "Smallest progressive rendition"),
                ),
            ),
        )

    override fun accountState(): AccountState =
        if (SoundCloudAuth.isGuest()) AccountState.SignedIn(NO_ACCOUNT_LABEL)
        else AccountState.SignedIn("SoundCloud account")

    override suspend fun verifyAccount(): AccountState {
        // the lightest working probe: a one-item search on the public api-v2 (the legacy
        // /charts endpoint answers 404 since SoundCloud retired it)
        return try {
            dev.citali.lunartune.soundcloud.SoundCloudClient.searchTracks("test", 1)
            AccountState.SignedIn(if (SoundCloudAuth.isGuest()) "Guest · SoundCloud reachable" else "SoundCloud account · reachable")
        } catch (e: Exception) {
            AccountState.Expired("SoundCloud unreachable (${e.message})")
        }
    }

    override fun lastStreamLabel(): String? = host.storage.get(LastQualityKey)

    override fun clearLastStream() = host.storage.set(LastQualityKey, null)

    override fun signOut() {
        matches.clear()
        misses.clear()
    }

    override suspend fun resolve(track: TrackQuery, picks: Map<String, String>): ResolveResult =
        diagnose(track, picks) {}

    override suspend fun diagnose(
        track: TrackQuery,
        picks: Map<String, String>,
        report: (DiagnosticStep) -> Unit,
    ): ResolveResult {
        val key = "${track.title}|${track.artists.joinToString(",")}"

        // a track SoundCloud doesn't have is remembered for a while, so a long queue of
        // YouTube-only songs doesn't pay the search cost for the same misses again
        val missedAt = misses[key]
        if (missedAt != null && System.currentTimeMillis() - missedAt < MissMemoryMs) {
            report(DiagnosticStep("Find the song", false, "Not on SoundCloud (recently checked)"))
            return ResolveResult.NotFound("Not on SoundCloud")
        }

        report(DiagnosticStep("Find the song", null, "Searching SoundCloud…"))
        val query = "${track.artists.firstOrNull().orEmpty()} ${TrackMatcher.core(track.title)}".trim()
        val found =
            matches[key] ?: run {
                val page =
                    try {
                        dev.citali.lunartune.soundcloud.SoundCloudClient.searchTracks(query, SearchLimit)
                    } catch (e: Exception) {
                        report(DiagnosticStep("Find the song", false, "SoundCloud didn't answer"))
                        return ResolveResult.Unavailable("SoundCloud didn't answer")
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
                val best = TrackMatcher.best(track, candidates)
                if (best == null) {
                    misses[key] = System.currentTimeMillis()
                    report(DiagnosticStep("Find the song", false, "No matching recording of “${track.title}”"))
                    return ResolveResult.NotFound("No matching recording on SoundCloud")
                }
                val matched = page.items.first { it.id.toString() == best.track.id }
                matches[key] = matched
                matched
            }
        report(DiagnosticStep("Find the song", true, "${found.artistName} · ${found.title}"))

        // Go+ and snippet tracks need a paying account plus Widevine: say so instead of
        // trying renditions that can only fail
        if (found.isGoPlus || !found.streamable) {
            report(DiagnosticStep("Stream", false, "Go+ / preview track — not playable without SoundCloud Go+"))
            return ResolveResult.NotFound("SoundCloud Go+ track")
        }

        report(DiagnosticStep("Stream", null, "Resolving SoundCloud stream…"))
        val stream =
            try {
                dev.citali.lunartune.soundcloud.SoundCloudClient.resolveProgressive(found)
            } catch (e: Exception) {
                null
            }
        if (stream == null) {
            report(DiagnosticStep("Stream", false, "Only HLS renditions — progressive audio unavailable"))
            return ResolveResult.NotFound("No progressive rendition on SoundCloud")
        }

        val qualityLabel =
            when {
                stream.url.contains(".mp3") -> "MP3 128"
                else -> "AAC (progressive)"
            }
        host.storage.set(LastQualityKey, qualityLabel)
        report(DiagnosticStep("Stream", true, qualityLabel))

        return ResolveResult.Found(
            SourceStream(
                url = stream.url,
                format = StreamFormat.Progressive,
                sourceLabel = "SoundCloud",
                qualityLabel = qualityLabel,
                codec = if (stream.url.contains(".mp3")) "MP3" else "AAC",
                bitrateBps = 128_000,
                matched = MatchedTrack(
                    id = found.id.toString(),
                    title = found.title,
                    artist = found.artistName,
                    album = null,
                    durationMs = found.durationMs,
                    confidence = TrackMatcher.score(
                        track,
                        CatalogTrack(
                            id = found.id.toString(),
                            title = found.title,
                            artist = found.artistName,
                            durationMs = found.durationMs,
                        ),
                    ),
                ),
            ),
        )
    }

    companion object {
        const val Id = "soundcloud"
        private const val ChoiceQuality = "quality"
        private const val OptionHigh = "high"
        private const val OptionLow = "low"
        private const val SearchLimit = 20

        /** how long a miss (and, separately, a match) is remembered */
        private const val MissMemoryMs = 30 * 60 * 1000L
        private const val LastQualityKey = "last_quality"
    }
}
