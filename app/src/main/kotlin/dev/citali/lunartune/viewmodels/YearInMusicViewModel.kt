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
import kotlinx.coroutines.flow.first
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
import dev.citali.lunartune.recap.RecapMonthArtist
import dev.citali.lunartune.recap.RecapPeriod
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
        private val selectedPeriod = MutableStateFlow(RecapPeriod(LocalDateTime.now().year))

        /**
         * Whether the listener (a route argument or a tab tap) already picked a scope. The hub
         * only redirects the untouched default to the latest year with plays; an explicit
         * choice always stands.
         */
        private var userChosePeriod = false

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

        /**
         * The period's boundaries, in the same convention the year bounds always used: UTC
         * epochs of the wall-clock range, inclusive to the second. A month is the first of the
         * month 00:00:00 through the last second before the next one, so February in a leap
         * year owns its 29th without any day arithmetic here.
         */
        private fun getPeriodStartTimestamp(period: RecapPeriod): Long =
            LocalDateTime
                .of(period.year, period.month ?: 1, 1, 0, 0, 0)
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()

        private fun getPeriodEndTimestamp(period: RecapPeriod): Long =
            if (period.month == null) {
                LocalDateTime
                    .of(period.year, 12, 31, 23, 59, 59)
                    .toInstant(ZoneOffset.UTC)
                    .toEpochMilli()
            } else {
                LocalDateTime
                    .of(period.year, period.month, 1, 0, 0, 0)
                    .plusMonths(1)
                    .minusSeconds(1)
                    .toInstant(ZoneOffset.UTC)
                    .toEpochMilli()
            }

        private val topSongsStats =
            selectedPeriod
                .flatMapLatest { period ->
                    database.mostPlayedSongsStats(
                        fromTimeStamp = getPeriodStartTimestamp(period),
                        limit = 5,
                        toTimeStamp = getPeriodEndTimestamp(period),
                    )
                }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

        private val topArtists =
            selectedPeriod
                .flatMapLatest { period ->
                    database
                        .mostPlayedArtists(
                            fromTimeStamp = getPeriodStartTimestamp(period),
                            limit = 5,
                            toTimeStamp = getPeriodEndTimestamp(period),
                        ).map { artists ->
                            artists.filter { it.artist.blockedAt == null && it.artist.isYouTubeArtist }
                        }
                }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

        private val topAlbums =
            selectedPeriod
                .flatMapLatest { period ->
                    database
                        .mostPlayedAlbums(
                            fromTimeStamp = getPeriodStartTimestamp(period),
                            limit = 5,
                            toTimeStamp = getPeriodEndTimestamp(period),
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
            selectedPeriod
                .flatMapLatest { period ->
                    database.recapTotals(
                        fromTimestamp = getPeriodStartTimestamp(period),
                        toTimestamp = getPeriodEndTimestamp(period),
                    )
                }.stateIn(viewModelScope, SharingStarted.Lazily, RecapTotalsRow(0L, 0, 0))

        /**
         * The period's distinct artists, counted on the same terms as [recapTotals] — the number
         * the reel's total-artists card is printed from.
         */
        private val recapTotalArtists =
            selectedPeriod
                .flatMapLatest { period ->
                    database.recapTotalArtists(
                        fromTimestamp = getPeriodStartTimestamp(period),
                        toTimestamp = getPeriodEndTimestamp(period),
                    )
                }.stateIn(viewModelScope, SharingStarted.Lazily, 0)

        /**
         * The year's listening, at day-and-hour grain.
         *
         * One query rather than the three the reel used to run (`listeningTotals`,
         * `listeningActiveDays`, `listeningByDate`) because every habit is a fold over these
         * same rows, and the streak in particular needs the day keys — a per-day aggregate that
         * omits idle days tells you nothing about whether two busy days were adjacent.
         */
        private val dayHours =
            selectedPeriod
                .flatMapLatest { period ->
                    database.recapDayHours(
                        fromTimestamp = getPeriodStartTimestamp(period),
                        toTimestamp = getPeriodEndTimestamp(period),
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
         * The selected year's twelve months, whatever the reel's period is.
         *
         * The months wall and the period picker both need the whole year's shape even while a
         * single month is on screen — a month's own fold only ever lights one bucket. Keyed on
         * the period's year, folded by the same engine, so the wall, the picker's enabled
         * months and the year reel's habits cannot tell three different stories.
         */
        private val yearMonthMilliseconds =
            selectedPeriod
                .flatMapLatest { period ->
                    val year = RecapPeriod(period.year)
                    database
                        .recapDayHours(
                            fromTimestamp = getPeriodStartTimestamp(year),
                            toTimestamp = getPeriodEndTimestamp(year),
                        ).map { rows -> RecapEngine.habits(rows).monthMilliseconds }
                }.stateIn(viewModelScope, SharingStarted.Lazily, List(12) { 0L })

        /**
         * The month wall's artists for the selected year: one per month that listened.
         *
         * Year-scoped like [yearMonthMilliseconds], because the wall is a fact about the year
         * and stays correct while a month reel is open.
         */
        private val monthTopArtists =
            selectedPeriod
                .flatMapLatest { period ->
                    val year = RecapPeriod(period.year)
                    database
                        .recapMonthArtists(
                            fromTimestamp = getPeriodStartTimestamp(year),
                            toTimestamp = getPeriodEndTimestamp(year),
                        ).map(RecapEngine::monthTopArtists)
                }.stateIn(viewModelScope, SharingStarted.Lazily, List(12) { null as RecapMonthArtist? })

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
                recapTotalArtists,
            ) { songStats, artists, albums, totals, artistCount ->
                YearInMusicRecapData(
                    topSongsStats = songStats,
                    topArtists = artists,
                    topAlbums = albums,
                    totalListeningTime = totals.milliseconds,
                    totalSongsPlayed = totals.plays.toLong(),
                    totalTracks = totals.tracks,
                    totalArtists = artistCount,
                )
            }

        /** Everything the card list needs about the period, gathered so the final combine stays typed. */
        private val periodData =
            combine(
                recapData,
                habits,
                yearMonthMilliseconds,
                monthTopArtists,
            ) { data, periodHabits, months, artists ->
                PeriodBundle(
                    data = data,
                    habits = periodHabits,
                    monthMilliseconds = months,
                    monthTopArtists = artists,
                )
            }

        val uiState: StateFlow<YearInMusicUiState> =
            combine(
                selectedPeriod,
                availableYears,
                periodData,
                sinceData,
            ) { period, years, bundle, since ->
                YearInMusicUiState.Content(
                    period = period,
                    availableYears = years,
                    topSongsStats = bundle.data.topSongsStats,
                    topArtists = bundle.data.topArtists,
                    topAlbums = bundle.data.topAlbums,
                    totalListeningTime = bundle.data.totalListeningTime,
                    totalSongsPlayed = bundle.data.totalSongsPlayed,
                    totalTracks = bundle.data.totalTracks,
                    totalArtists = bundle.data.totalArtists,
                    habits = bundle.habits,
                    monthMilliseconds = bundle.monthMilliseconds,
                    monthTopArtists = bundle.monthTopArtists,
                    firstPlayedOn = since.firstPlayedOn,
                    sinceTracks = since.tracks,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue =
                    YearInMusicUiState.Content(
                        period = RecapPeriod(LocalDateTime.now().year),
                        availableYears = listOf(LocalDateTime.now().year),
                    ),
            )

        /** Moves the reel to another scope. A period with no listening simply shows an empty reel. */
        fun selectPeriod(period: RecapPeriod) {
            userChosePeriod = true
            selectedPeriod.value = period
        }

        fun selectYear(year: Int) {
            selectPeriod(RecapPeriod(year))
        }

        init {
            // The hub opens on the year the listener last played in, not on the calendar year:
            // on New Year's Day the current year has nothing to show, and an empty page is the
            // one greeting a recap must never give. A brand-new library keeps the current year
            // and its empty state.
            viewModelScope.launch {
                val latestYear = database.latestEvent().first()?.event?.timestamp?.year
                if (!userChosePeriod && latestYear != null && latestYear != selectedPeriod.value.year) {
                    selectedPeriod.value = RecapPeriod(latestYear)
                }
            }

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

/** The card list's period facts, gathered so the state combine stays under five flows. */
@Immutable
private data class PeriodBundle(
    val data: YearInMusicRecapData,
    val habits: RecapHabits,
    val monthMilliseconds: List<Long>,
    val monthTopArtists: List<RecapMonthArtist?>,
)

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
    val totalArtists: Int = 0,
    val topSongsStats: List<SongWithStats>,
    val topArtists: List<Artist>,
    val topAlbums: List<Album>,
)

sealed interface YearInMusicUiState {
    /** The reel's scope: a year, or one month of one. */
    val period: RecapPeriod
    val availableYears: List<Int>

    @Immutable
    data class Content(
        override val period: RecapPeriod,
        override val availableYears: List<Int>,
        val totalListeningTime: Long = 0L,
        val totalSongsPlayed: Long = 0L,
        val totalTracks: Int = 0,
        val totalArtists: Int = 0,
        val habits: RecapHabits = RecapHabits.Empty,
        /** The selected year's twelve months and their artists, whatever period is on screen. */
        val monthMilliseconds: List<Long> = List(12) { 0L },
        val monthTopArtists: List<RecapMonthArtist?> = List(12) { null },
        /** When the history starts; null only for a library with no plays at all. */
        val firstPlayedOn: LocalDate? = null,
        val sinceTracks: Int = 0,
        val topSongsStats: List<SongWithStats> = emptyList(),
        val topArtists: List<Artist> = emptyList(),
        val topAlbums: List<Album> = emptyList(),
    ) : YearInMusicUiState {
        /** The reel's callers still think in years; the period's year is that, always. */
        val selectedYear: Int
            get() = period.year

        val hasData: Boolean
            get() = topSongsStats.isNotEmpty() || topArtists.isNotEmpty() || topAlbums.isNotEmpty()

        /** Kept as a name the reel's page list already reads; it is a habit like any other. */
        val activeDays: Int
            get() = habits.activeDays

        val longestStreak: RecapStreak?
            get() = habits.longestStreak
    }
}
