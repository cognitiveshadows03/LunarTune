/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.viewmodels

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import dev.citali.lunartune.db.MusicDatabase
import dev.citali.lunartune.db.entities.Album
import dev.citali.lunartune.db.entities.Artist
import dev.citali.lunartune.db.entities.RecapDayHourRow
import dev.citali.lunartune.db.entities.RecapTotalsRow
import dev.citali.lunartune.db.entities.SongWithStats
import dev.citali.lunartune.recap.RecapEngine
import dev.citali.lunartune.recap.RecapHabits
import dev.citali.lunartune.recap.RecapStreak
import moe.rukamori.archivetune.innertube.YouTube
import dev.citali.lunartune.utils.reportException
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class YearInMusicViewModel
    @Inject
    constructor(
        val database: MusicDatabase,
    ) : ViewModel() {
        private val selectedYear = MutableStateFlow(LocalDateTime.now().year)

        private val firstEvent =
            database
                .firstEvent()
                .stateIn(viewModelScope, SharingStarted.Lazily, null)

        private val availableYears =
            firstEvent
                .map { event ->
                    val startYear = event?.event?.timestamp?.year ?: LocalDateTime.now().year
                    val currentYear = LocalDateTime.now().year
                    (currentYear downTo startYear).toList()
                }.stateIn(viewModelScope, SharingStarted.Lazily, listOf(LocalDateTime.now().year))

        private fun getYearStartTimestamp(year: Int): Long =
            LocalDateTime
                .of(year, 1, 1, 0, 0, 0)
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()

        private fun getYearEndTimestamp(year: Int): Long =
            LocalDateTime
                .of(year, 12, 31, 23, 59, 59)
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()

        private val topSongsStats =
            selectedYear
                .flatMapLatest { year ->
                    database.mostPlayedSongsStats(
                        fromTimeStamp = getYearStartTimestamp(year),
                        limit = 5,
                        toTimeStamp = getYearEndTimestamp(year),
                    )
                }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

        private val topArtists =
            selectedYear
                .flatMapLatest { year ->
                    database
                        .mostPlayedArtists(
                            fromTimeStamp = getYearStartTimestamp(year),
                            limit = 5,
                            toTimeStamp = getYearEndTimestamp(year),
                        ).map { artists ->
                            artists.filter { it.artist.blockedAt == null && it.artist.isYouTubeArtist }
                        }
                }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

        private val topAlbums =
            selectedYear
                .flatMapLatest { year ->
                    database
                        .mostPlayedAlbums(
                            fromTimeStamp = getYearStartTimestamp(year),
                            limit = 5,
                            toTimeStamp = getYearEndTimestamp(year),
                        ).map { albums -> albums.filter { album -> album.artists.none { it.blockedAt != null } } }
                }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

        /**
         * The period's headline counts, on the recap's own terms.
         *
         * Not [dev.citali.lunartune.db.DatabaseDao.listeningTotals]: the reel shares what it
         * prints, so an event has to have left audible time and must not belong to a blocked
         * artist. `tracks` is the distinct songs behind those events, which is the number the
         * totals page needs next to the play count — a year of 400 plays of three records reads
         * very differently once both are on the card.
         */
        private val recapTotals =
            selectedYear
                .flatMapLatest { year ->
                    database.recapTotals(
                        fromTimestamp = getYearStartTimestamp(year),
                        toTimestamp = getYearEndTimestamp(year),
                    )
                }.stateIn(viewModelScope, SharingStarted.Lazily, RecapTotalsRow(0L, 0, 0))

        /**
         * The year's listening, at day-and-hour grain.
         *
         * One query rather than the three the reel used to run (`listeningTotals`,
         * `listeningActiveDays`, `listeningByDate`) because every habit is a fold over these
         * same rows, and the streak in particular needs the day keys — a per-day aggregate that
         * omits idle days tells you nothing about whether two busy days were adjacent.
         */
        private val dayHours =
            selectedYear
                .flatMapLatest { year ->
                    database.recapDayHours(
                        fromTimestamp = getYearStartTimestamp(year),
                        toTimestamp = getYearEndTimestamp(year),
                    )
                }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList<RecapDayHourRow>())

        /**
         * Active days, the longest run, the busiest month and the favourite hour — folded once, so
         * the habits the reel prints cannot disagree with each other.
         */
        private val habits =
            dayHours
                .map(RecapEngine::habits)
                .stateIn(viewModelScope, SharingStarted.Lazily, RecapHabits.Empty)

        /**
         * The long arc: the day history starts and the distinct songs played since.
         *
         * This is the reel's one figure that spans every year at once, so it deliberately runs
         * from the first event to now through the same eligibility rule as the rest of the recap.
         * A library with no events answers "nothing since nothing", and the reel drops the page.
         */
        private val sinceData =
            firstEvent
                .flatMapLatest { event ->
                    if (event == null) {
                        flowOf(SinceData())
                    } else {
                        val fromTimestamp = event.event.timestamp.toInstant(ZoneOffset.UTC).toEpochMilli()
                        database
                            .recapTotals(fromTimestamp = fromTimestamp, toTimestamp = Long.MAX_VALUE)
                            .map { totals -> SinceData(event.event.timestamp.toLocalDate(), totals.tracks) }
                    }
                }.stateIn(viewModelScope, SharingStarted.Lazily, SinceData())

        private val recapData =
            combine(
                topSongsStats,
                topArtists,
                topAlbums,
                recapTotals,
            ) { songStats, artists, albums, totals ->
                YearInMusicRecapData(
                    topSongsStats = songStats,
                    topArtists = artists,
                    topAlbums = albums,
                    totalListeningTime = totals.milliseconds,
                    totalSongsPlayed = totals.plays.toLong(),
                    totalTracks = totals.tracks,
                )
            }

        val uiState: StateFlow<YearInMusicUiState> =
            combine(
                selectedYear,
                availableYears,
                recapData,
                habits,
                sinceData,
            ) { year, years, data, periodHabits, since ->
                YearInMusicUiState.Content(
                    selectedYear = year,
                    availableYears = years,
                    topSongsStats = data.topSongsStats,
                    topArtists = data.topArtists,
                    topAlbums = data.topAlbums,
                    totalListeningTime = data.totalListeningTime,
                    totalSongsPlayed = data.totalSongsPlayed,
                    totalTracks = data.totalTracks,
                    habits = periodHabits,
                    firstPlayedOn = since.firstPlayedOn,
                    sinceTracks = since.tracks,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue =
                    YearInMusicUiState.Content(
                        selectedYear = LocalDateTime.now().year,
                        availableYears = listOf(LocalDateTime.now().year),
                    ),
            )

        fun selectYear(year: Int) {
            selectedYear.value = year
        }

        init {
            viewModelScope.launch {
                topArtists.collect { artists ->
                    artists
                        .map { it.artist }
                        .filter {
                            it.thumbnailUrl == null || Duration.between(
                                it.lastUpdateTime,
                                LocalDateTime.now(),
                            ) > Duration.ofDays(10)
                        }.forEach { artist ->
                            YouTube.artist(artist.id).onSuccess { artistPage ->
                                database.query {
                                    update(artist, artistPage)
                                }
                            }
                        }
                }
            }

            viewModelScope.launch {
                topAlbums.collect { albums ->
                    albums
                        .filter { it.album.songCount == 0 }
                        .forEach { album ->
                            YouTube
                                .album(album.id)
                                .onSuccess { albumPage ->
                                    database.query {
                                        update(album.album, albumPage, album.artists)
                                    }
                                }.onFailure {
                                    reportException(it)
                                    if (it.message?.contains("NOT_FOUND") == true) {
                                        database.query {
                                            delete(album.album)
                                        }
                                    }
                                }
                        }
                }
            }
        }
    }

/** The arc the "since" page draws: where history starts, and how many songs it holds. */
@Immutable
private data class SinceData(
    val firstPlayedOn: LocalDate? = null,
    val tracks: Int = 0,
)

@Immutable
private data class YearInMusicRecapData(
    val totalListeningTime: Long,
    val totalSongsPlayed: Long,
    val totalTracks: Int,
    val topSongsStats: List<SongWithStats>,
    val topArtists: List<Artist>,
    val topAlbums: List<Album>,
)

sealed interface YearInMusicUiState {
    val selectedYear: Int
    val availableYears: List<Int>

    @Immutable
    data class Content(
        override val selectedYear: Int,
        override val availableYears: List<Int>,
        val totalListeningTime: Long = 0L,
        val totalSongsPlayed: Long = 0L,
        val totalTracks: Int = 0,
        val habits: RecapHabits = RecapHabits.Empty,
        /** When the history starts; null only for a library with no plays at all. */
        val firstPlayedOn: LocalDate? = null,
        val sinceTracks: Int = 0,
        val topSongsStats: List<SongWithStats> = emptyList(),
        val topArtists: List<Artist> = emptyList(),
        val topAlbums: List<Album> = emptyList(),
    ) : YearInMusicUiState {
        val hasData: Boolean
            get() = topSongsStats.isNotEmpty() || topArtists.isNotEmpty() || topAlbums.isNotEmpty()

        /** Kept as a name the reel's page list already reads; it is a habit like any other. */
        val activeDays: Int
            get() = habits.activeDays

        val longestStreak: RecapStreak?
            get() = habits.longestStreak
    }
}
