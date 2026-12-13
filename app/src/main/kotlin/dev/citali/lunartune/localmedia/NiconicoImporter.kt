/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.localmedia

import dev.citali.lunartune.db.MusicDatabase
import dev.citali.lunartune.db.entities.ArtistEntity
import dev.citali.lunartune.db.entities.FormatEntity
import dev.citali.lunartune.db.entities.SongArtistMap
import dev.citali.lunartune.db.entities.SongEntity
import dev.citali.lunartune.db.entities.Song
import dev.citali.lunartune.modules.NiconicoImport
import dev.citali.lunartune.modules.NiconicoModule
import dev.citali.lunartune.modules.StreamSourceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adds a song to the library from a nicovideo.jp link: the module reads the
 * video's names from the watch API, and the song lands in the local songs
 * list with its owner as the artist. The audio itself is fetched the first
 * time the song plays (or downloads), by the module, which needs the
 * user_session cookie set on its settings page.
 */
@Singleton
class NiconicoImporter
    @Inject
    constructor(
        private val database: MusicDatabase,
    ) {
        /**
         * The outcome of one import: the song that was added, or why it wasn't.
         * A link whose song is already in the library reports [Added] again —
         * importing twice refreshes the names instead of duplicating the song.
         */
        sealed interface ImportResult {
            data class Added(
                val songId: String,
                val title: String,
                /** the stored song as the player reads it, when it could be read back */
                val song: Song?,
            ) : ImportResult

            data class Failed(val reason: String) : ImportResult
        }

        suspend fun import(link: String): ImportResult =
            withContext(Dispatchers.IO) {
                val module =
                    StreamSourceManager.moduleById(NiconicoModule.Id) as? NiconicoModule
                        ?: return@withContext ImportResult.Failed("The Niconico module isn't available")

                when (val outcome = module.importFromLink(link)) {
                    is NiconicoImport.Failure -> ImportResult.Failed(outcome.reason)
                    is NiconicoImport.Success -> {
                        val video = outcome.video
                        val songId = "${NiconicoModule.IdPrefix}${video.videoId}"
                        val artistId = artistIdFor(video.owner)
                        database.withTransaction {
                            database.upsert(
                                SongEntity(
                                    id = songId,
                                    title = video.title,
                                    duration = video.durationSeconds ?: -1,
                                    thumbnailUrl = video.thumbnailUrl,
                                    dateDownload = LocalDateTime.now(),
                                    isLocal = true,
                                ),
                            )
                            database.upsert(
                                FormatEntity(
                                    id = songId,
                                    itag = -1,
                                    mimeType = "audio/mp4",
                                    codecs = "mp4a.40.2",
                                    bitrate = 0,
                                    sampleRate = null,
                                    contentLength = 0L,
                                    loudnessDb = null,
                                    perceptualLoudnessDb = null,
                                    playbackUrl = null,
                                ),
                            )
                            database.upsert(
                                ArtistEntity(
                                    id = artistId,
                                    name = video.owner,
                                    isLocal = true,
                                ),
                            )
                            database.deleteSongArtistMaps(songId)
                            database.insert(SongArtistMap(songId = songId, artistId = artistId, position = 0))
                        }
                        ImportResult.Added(
                            songId = songId,
                            title = video.title,
                            song = database.song(songId).first(),
                        )
                    }
                }
            }

        /** the same owner always maps to the same artist row, across imports */
        private fun artistIdFor(owner: String): String =
            "LOCAL_ARTIST_" +
                UUID
                    .nameUUIDFromBytes("niconico|$owner".toByteArray(StandardCharsets.UTF_8))
                    .toString()
                    .replace("-", "")
    }
