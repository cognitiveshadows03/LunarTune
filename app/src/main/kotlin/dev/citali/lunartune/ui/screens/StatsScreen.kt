/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.ui.screens

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.toShape
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.materialkolor.hct.Hct
import com.materialkolor.ktx.toColor
import com.materialkolor.ktx.toHct
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import dev.citali.lunartune.LocalPlayerAwareWindowInsets
import dev.citali.lunartune.LocalPlayerConnection
import dev.citali.lunartune.R
import dev.citali.lunartune.constants.StatPeriod
import dev.citali.lunartune.db.entities.Album
import dev.citali.lunartune.db.entities.Artist
import dev.citali.lunartune.db.entities.ListeningSummary
import dev.citali.lunartune.db.entities.Song
import dev.citali.lunartune.db.entities.SongWithStats
import dev.citali.lunartune.extensions.toMediaItem
import dev.citali.lunartune.extensions.togglePlayPause
import moe.rukamori.archivetune.innertube.models.WatchEndpoint
import dev.citali.lunartune.models.MediaMetadata
import dev.citali.lunartune.models.toMediaMetadata
import dev.citali.lunartune.playback.queues.ListQueue
import dev.citali.lunartune.playback.queues.YouTubeQueue
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.citali.lunartune.ui.component.FrostedFallbackAlpha
import dev.citali.lunartune.ui.component.HazeLiveBlurSupported
import dev.citali.lunartune.ui.component.frostedTopMenuStyle
import dev.citali.lunartune.ui.component.ChoiceChipsRow
import dev.citali.lunartune.ui.component.IconButton
import dev.citali.lunartune.ui.component.ItemThumbnail
import dev.citali.lunartune.ui.component.LocalAlbumsGrid
import dev.citali.lunartune.ui.component.LocalMenuState
import dev.citali.lunartune.ui.menu.AlbumMenu
import dev.citali.lunartune.ui.menu.ArtistMenu
import dev.citali.lunartune.ui.menu.SongMenu
import dev.citali.lunartune.ui.theme.LunarMotion
import dev.citali.lunartune.ui.utils.backToMain
import dev.citali.lunartune.utils.joinByBullet
import dev.citali.lunartune.utils.makeTimeString
import dev.citali.lunartune.viewmodels.CalendarRange
import dev.citali.lunartune.viewmodels.ListeningCalendarData
import dev.citali.lunartune.viewmodels.ListeningPatternSlot
import dev.citali.lunartune.viewmodels.ReplayHighlight
import dev.citali.lunartune.viewmodels.StatsScreenState
import dev.citali.lunartune.viewmodels.StatsViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sin
import kotlin.math.sqrt

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)
@Composable
fun StatsScreen(
    navController: NavController,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current
    val isPlayingFlow: Flow<Boolean> =
        remember(playerConnection) { playerConnection?.isPlaying ?: flowOf(false) }
    val mediaMetadataFlow: Flow<MediaMetadata?> =
        remember(playerConnection) { playerConnection?.mediaMetadata ?: flowOf(null) }
    val isPlaying by isPlayingFlow.collectAsStateWithLifecycle(initialValue = false)
    val mediaMetadata by mediaMetadataFlow.collectAsStateWithLifecycle(initialValue = null)
    val context = LocalContext.current

    val screenState by viewModel.screenState.collectAsStateWithLifecycle()
    val isYearPickerOpen by viewModel.yearPickerOpen.collectAsStateWithLifecycle()
    val selectedCalendarRange by viewModel.selectedCalendarRange.collectAsStateWithLifecycle()

    val data =
        when (val state = screenState) {
            StatsScreenState.Loading -> {
                StatsStatusScreen(
                    navController = navController,
                    loading = true,
                )
                return
            }

            StatsScreenState.Empty -> {
                StatsStatusScreen(navController = navController)
                return
            }

            is StatsScreenState.Error -> {
                StatsStatusScreen(
                    navController = navController,
                    errorMessage = stringResource(state.messageResId),
                    onRetry = viewModel::retry,
                )
                return
            }

            is StatsScreenState.Success -> {
                state.data
            }
        }

    val indexChips = data.selectedPeriodIndex
    val mostPlayedSongs = data.mostPlayedSongs
    val mostPlayedSongsStats = data.visibleRankedSongs
    val mostPlayedArtists = data.mostPlayedArtists
    val mostPlayedAlbums = data.mostPlayedAlbums
    val firstEvent = data.firstEvent
    val selectedOption = data.selectedOption
    val listeningByHour = data.listeningByHour
    val listeningByDayOfWeek = data.listeningByDayOfWeek
    val listeningCalendar = data.listeningCalendar
    val listeningSummary = data.listeningSummary
    val songsById = remember(mostPlayedSongs) { mostPlayedSongs.associateBy { it.id } }

    val coroutineScope = rememberCoroutineScope()
    val currentDate = remember { LocalDateTime.now() }

    val availableYears =
        remember(currentDate, firstEvent) {
            val startYear = firstEvent?.event?.timestamp?.year ?: currentDate.year
            (currentDate.year downTo startYear).toList()
        }

    val weeklyDates =
        remember(currentDate, firstEvent) {
            val first = firstEvent ?: return@remember emptyList<Pair<Int, String>>()
            generateSequence(currentDate) { it.minusWeeks(1) }
                .takeWhile { it.isAfter(first.event.timestamp.minusWeeks(1)) }
                .mapIndexed { index, date ->
                    val endDate = date.plusWeeks(1).minusDays(1).coerceAtMost(currentDate)
                    val formatter = DateTimeFormatter.ofPattern("dd MMM")
                    val startDateFormatted = formatter.format(date)
                    val endDateFormatted = formatter.format(endDate)
                    val text =
                        when {
                            date.year != currentDate.year -> "$startDateFormatted, ${date.year} - $endDateFormatted, ${endDate.year}"
                            date.month != endDate.month -> "$startDateFormatted - $endDateFormatted"
                            else -> "${date.dayOfMonth} - $endDateFormatted"
                        }
                    Pair(index, text)
                }.toList()
        }

    val monthlyDates =
        remember(currentDate, firstEvent) {
            val first = firstEvent ?: return@remember emptyList<Pair<Int, String>>()
            generateSequence(currentDate.plusMonths(1).withDayOfMonth(1).minusDays(1)) { it.minusMonths(1) }
                .takeWhile { it.isAfter(first.event.timestamp.withDayOfMonth(1)) }
                .mapIndexed { index, date ->
                    val formatter = DateTimeFormatter.ofPattern("MMM")
                    val text = if (date.year != currentDate.year) "${formatter.format(date)} ${date.year}" else formatter.format(date)
                    Pair(index, text)
                }.toList()
        }

    val yearlyDates =
        remember(currentDate, firstEvent) {
            val first = firstEvent ?: return@remember emptyList<Pair<Int, String>>()
            generateSequence(currentDate.plusYears(1).withDayOfYear(1).minusDays(1)) { it.minusYears(1) }
                .takeWhile { it.isAfter(first.event.timestamp) }
                .mapIndexed { index, date -> Pair(index, "${date.year}") }
                .toList()
        }

    val periodLabel = when (selectedOption) {
        OptionStats.WEEKS -> weeklyDates.getOrNull(indexChips)?.second
        OptionStats.MONTHS -> monthlyDates.getOrNull(indexChips)?.second
        OptionStats.YEARS -> yearlyDates.getOrNull(indexChips)?.second
        OptionStats.CONTINUOUS -> when (indexChips) {
            StatPeriod.WEEK_1.ordinal -> stringResource(R.string.stats_period_week)
            StatPeriod.MONTH_1.ordinal -> stringResource(R.string.stats_period_month)
            StatPeriod.YEAR_1.ordinal -> stringResource(R.string.stats_period_year)
            StatPeriod.ALL.ordinal -> stringResource(R.string.stats_period_all)
            else -> stringResource(R.string.continuous)
        }
    } ?: stringResource(R.string.stats_period_all)
    var showDetailedPeriods by remember { mutableStateOf(false) }
    var showAllArtists by remember(selectedOption, indexChips) { mutableStateOf(false) }

    // The replay backdrop is what the period selector's frost has to show
    // through, so it is captured as a blur source. Without a source the glass
    // has nothing to sample and falls back to a flat panel.
    val backdropHaze = rememberHazeState()

    Scaffold(modifier = Modifier.fillMaxSize()) { scaffoldPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            ReplayBackground(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .then(if (HazeLiveBlurSupported) Modifier.hazeSource(backdropHaze) else Modifier),
            )
            // The list spans the full height and only pads its first item below the header, so
            // scrolling content passes under the header instead of being cut off at a hard edge.
            LazyColumn(
                contentPadding =
                    LocalPlayerAwareWindowInsets.current
                        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                        .asPaddingValues(),
                modifier =
                    Modifier
                        .widthIn(max = 1040.dp)
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
            ) {
                // Reserves the header height inside the list, so content can scroll beneath the header.
                item(key = "headerSpacer", contentType = "spacer") {
                    Spacer(modifier = Modifier.height(scaffoldPadding.calculateTopPadding() + 64.dp))
                }
                item(key = "rangeControls", contentType = "controls") {
                    Column(Modifier.animateItem()) {
                        StatsReplayPeriods(
                            hazeState = backdropHaze,
                            selected = if (selectedOption == OptionStats.CONTINUOUS) indexChips else -1,
                            onSelect = { period ->
                                // Only when the selection actually moves: a tap on the
                                // segment already in force is a buzz with nothing behind
                                // it, and the haptic stops meaning "the page changed".
                                val current = if (selectedOption == OptionStats.CONTINUOUS) indexChips else -1
                                if (period != current) {
                                    haptic.performHapticFeedback(
                                        if (HapticsSupportSegmentTick) {
                                            HapticFeedbackType.SegmentTick
                                        } else {
                                            HapticFeedbackType.TextHandleMove
                                        },
                                    )
                                }
                                viewModel.onReplayPeriodSelected(period)
                            },
                            detailed = showDetailedPeriods,
                            onToggleDetailed = { showDetailedPeriods = !showDetailedPeriods },
                        )
                    if (showDetailedPeriods) StatsFilterPanel(hazeState = backdropHaze) {
                        ChoiceChipsRow(
                            chips =
                                when (selectedOption) {
                                    OptionStats.WEEKS -> {
                                        weeklyDates
                                    }

                                    OptionStats.MONTHS -> {
                                        monthlyDates
                                    }

                                    OptionStats.YEARS -> {
                                        yearlyDates
                                    }

                                    OptionStats.CONTINUOUS -> {
                                        listOf(
                                            StatPeriod.WEEK_1.ordinal to pluralStringResource(R.plurals.n_week, 1, 1),
                                            StatPeriod.MONTH_1.ordinal to pluralStringResource(R.plurals.n_month, 1, 1),
                                            StatPeriod.MONTH_3.ordinal to pluralStringResource(R.plurals.n_month, 3, 3),
                                            StatPeriod.MONTH_6.ordinal to pluralStringResource(R.plurals.n_month, 6, 6),
                                            StatPeriod.YEAR_1.ordinal to pluralStringResource(R.plurals.n_year, 1, 1),
                                            StatPeriod.ALL.ordinal to stringResource(R.string.filter_all),
                                        )
                                    }
                                },
                            options =
                                listOf(
                                    OptionStats.CONTINUOUS to stringResource(R.string.continuous),
                                    OptionStats.WEEKS to stringResource(R.string.weeks),
                                    OptionStats.MONTHS to stringResource(R.string.months),
                                    OptionStats.YEARS to stringResource(R.string.years),
                                ),
                            selectedOption = selectedOption,
                            onSelectionChange = viewModel::onOptionSelected,
                            currentValue = indexChips,
                            onValueUpdate = viewModel::onChipIndexChanged,
                        )
                    }
                    }
                }

                if (!data.hasPlaysInPeriod) {
                    item(key = "periodEmpty", contentType = "status") {
                        StatsPeriodEmptyMessage(modifier = Modifier.animateItem())
                    }
                    item(key = "listeningPatternsEmptyPeriod", contentType = "insights") {
                        StatsListeningPatterns(
                            daySlots = listeningByDayOfWeek,
                            hourSlots = listeningByHour,
                            modifier = Modifier.animateItem(),
                        )
                    }
                    item(key = "listeningCalendarEmptyPeriod", contentType = "insights") {
                        StatsListeningCalendar(
                            calendar = listeningCalendar,
                            selectedRange = selectedCalendarRange,
                            onRangeSelected = viewModel::onCalendarRangeSelected,
                            modifier = Modifier.animateItem(),
                        )
                    }
                    return@LazyColumn
                }

                item(key = "replayHeader", contentType = "replayHeader") {
                    ReplayHeader(
                        periodLabel = periodLabel,
                        modifier = Modifier.animateItem(),
                    )
                }

                item(key = "replayHero", contentType = "replayHero") {
                    val topSongStat = mostPlayedSongsStats.firstOrNull()
                    val topSongEntity = topSongStat?.let { ranked -> mostPlayedSongs.firstOrNull { it.id == ranked.id } }
                    val topArtist = mostPlayedArtists.firstOrNull()
                    ReplayHeroPager(
                        totalTimeListened = listeningSummary.totalTimeListened,
                        previousPeriodTimeListened = data.previousPeriodTimeListened,
                        comparisonLabelResId = data.comparisonLabelResId,
                        comparedYear = data.comparedYear,
                        replayHighlight = data.replayHighlight,
                        topSong = topSongStat,
                        topSongEntity = topSongEntity,
                        topArtist = topArtist,
                        topAlbum = mostPlayedAlbums.firstOrNull(),
                        onTopSongClick = {
                            topSongStat?.let { song ->
                                songsById[song.id]?.let { entity ->
                                    playerConnection?.playQueue(YouTubeQueue(endpoint = WatchEndpoint(song.id), preloadItem = entity.toMediaMetadata()))
                                }
                            }
                        },
                        onTopArtistClick = {
                            topArtist?.let { navController.navigate("artist/${it.id}") }
                        },
                        onTopAlbumClick = {
                            mostPlayedAlbums.firstOrNull()?.let { navController.navigate("album/${it.id}") }
                        },
                        modifier = Modifier.animateItem(),
                    )
                }

                item(key = "replayActions", contentType = "replayActions") {
                    ReplayActions(
                        enabled = playerConnection != null && mostPlayedSongs.isNotEmpty(),
                        onPlay = {
                            playerConnection?.playQueue(
                                ListQueue(
                                    title = context.getString(R.string.stats_replay_play),
                                    items = mostPlayedSongs.map { it.toMediaMetadata().toMediaItem() },
                                ),
                            )
                        },
                        onShuffle = {
                            playerConnection?.playQueue(
                                ListQueue(
                                    title = context.getString(R.string.stats_replay_play),
                                    items = mostPlayedSongs.map { it.toMediaMetadata().toMediaItem() }.shuffled(),
                                ),
                            )
                        },
                        modifier = Modifier.animateItem(),
                    )
                }

                item(key = "replayDetailsHeader", contentType = "sectionHeader") {
                    StatsSectionHeader(
                        title = stringResource(R.string.stats_replay_details),
                        supportingText = "",
                        modifier = Modifier.animateItem(),
                    )
                }

                item(key = "overview", contentType = "overview") {
                    StatsSummarySection(
                        summary = listeningSummary,
                        modifier = Modifier.animateItem(),
                    )
                }

                item(key = "listeningPatterns", contentType = "insights") {
                    StatsListeningPatterns(
                        daySlots = listeningByDayOfWeek,
                        hourSlots = listeningByHour,
                        modifier = Modifier.animateItem(),
                    )
                }

                item(key = "listeningCalendar", contentType = "insights") {
                    StatsListeningCalendar(
                        calendar = listeningCalendar,
                        selectedRange = selectedCalendarRange,
                        onRangeSelected = viewModel::onCalendarRangeSelected,
                        modifier = Modifier.animateItem(),
                    )
                }

                item(key = "artistDistribution", contentType = "insights") {
                    if (mostPlayedArtists.isNotEmpty()) {
                        val rankedArtistCount = mostPlayedArtists.count { (it.timeListened ?: 0) > 0 }
                        Column(modifier = Modifier.animateItem()) {
                            StatsSectionHeader(
                                title = stringResource(R.string.stats_artist_breakdown),
                                supportingText =
                                    pluralStringResource(
                                        R.plurals.stats_artist_count,
                                        rankedArtistCount,
                                        rankedArtistCount,
                                    ),
                            )
                            SegmentedArtistChart(
                                artists = mostPlayedArtists,
                                totalTimeListened = listeningSummary.totalTimeListened,
                                animationKey = selectedOption to indexChips,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                item(key = "mostPlayedAlbumsHeader", contentType = "sectionHeader") {
                    StatsSectionHeader(
                        title = stringResource(R.string.stats_replay_top_albums),
                        supportingText = mostPlayedAlbums.size.toString(),
                        modifier = Modifier.animateItem(),
                    )
                }

                item(key = "albumsRow", contentType = "albums_row") {
                    if (mostPlayedAlbums.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(
                                items = mostPlayedAlbums,
                                key = { _, album -> album.id },
                                contentType = { _, _ -> "album_grid" },
                            ) { index, album ->
                                val playCount = album.songCountListened ?: 0
                                LocalAlbumsGrid(
                                    title = "${index + 1}. ${album.album.title}",
                                    subtitle =
                                        joinByBullet(
                                            pluralStringResource(R.plurals.n_time, playCount, playCount),
                                            makeTimeString(album.timeListened?.toLong()),
                                        ),
                                    thumbnailUrl = album.album.thumbnailUrl,
                                    isActive = album.id == mediaMetadata?.album?.id,
                                    isPlaying = isPlaying,
                                    modifier =
                                        Modifier
                                            .width(172.dp)
                                            .combinedClickable(
                                                onClick = { navController.navigate("album/${album.id}") },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        AlbumMenu(
                                                            originalAlbum = album,
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ).animateItem(),
                                )
                            }
                        }
                    }
                }

                item(key = "mostPlayedSongsHeader", contentType = "sectionHeader") {
                    StatsSongsHeader(
                        title = stringResource(R.string.stats_top_songs),
                        count = data.rankedSongCount,
                        shuffleEnabled = playerConnection != null && mostPlayedSongs.isNotEmpty(),
                        onShuffle = {
                            playerConnection?.playQueue(
                                ListQueue(
                                    title = context.getString(R.string.most_played_songs),
                                    items = mostPlayedSongs.map { it.toMediaMetadata().toMediaItem() }.shuffled(),
                                ),
                            )
                        },
                        modifier = Modifier.animateItem(),
                    )
                }

                val visibleRankedSongs = mostPlayedSongsStats

                itemsIndexed(
                    items = visibleRankedSongs,
                    key = { _, song -> song.id },
                    contentType = { _, _ -> "ranked_song" },
                ) { index, song ->
                    val songEntity = songsById[song.id] ?: return@itemsIndexed
                    RankedSongItem(
                        song = song,
                        artistNames = songEntity.artists.joinToString { it.name },
                        rank = index + 1,
                        count = visibleRankedSongs.size,
                        isActive = song.id == mediaMetadata?.id,
                        isPlaying = isPlaying,
                        onClick = {
                            if (song.id == mediaMetadata?.id) {
                                playerConnection?.player?.togglePlayPause()
                            } else {
                                playerConnection?.playQueue(
                                    YouTubeQueue(
                                        endpoint = WatchEndpoint(song.id),
                                        preloadItem = songEntity.toMediaMetadata(),
                                    ),
                                )
                            }
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuState.show {
                                SongMenu(
                                    originalSong = songEntity,
                                    navController = navController,
                                    onDismiss = menuState::dismiss,
                                )
                            }
                        },
                        modifier = Modifier.animateItem(),
                    )
                }

                if (data.canExpandSongList) {
                    item(key = "songListExpansion", contentType = "sectionAction") {
                        TextButton(
                            onClick = viewModel::toggleSongListExpanded,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .animateItem(),
                        ) {
                            Icon(
                                painter =
                                    painterResource(
                                        if (data.isSongListExpanded) {
                                            R.drawable.expand_less
                                        } else {
                                            R.drawable.expand_more
                                        },
                                    ),
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text =
                                    if (data.isSongListExpanded) {
                                        stringResource(R.string.stats_show_top_songs)
                                    } else {
                                        stringResource(R.string.stats_show_all_songs, data.rankedSongCount)
                                    },
                            )
                        }
                    }
                }

                if (mostPlayedArtists.isNotEmpty()) {
                    item(key = "replayTopArtistsHeader", contentType = "sectionHeader") {
                        StatsSectionHeader(
                            title = stringResource(R.string.all_artists_filter),
                            supportingText = mostPlayedArtists.size.toString(),
                            modifier = Modifier.animateItem(),
                        )
                    }
                    val visibleArtists = if (showAllArtists) mostPlayedArtists else mostPlayedArtists.take(10)
                    itemsIndexed(
                        items = visibleArtists,
                        key = { _, artist -> "all_artist_${artist.id}" },
                        contentType = { _, _ -> "all_artist" },
                    ) { index, artist ->
                        ReplayRankedArtistItem(
                            artist = artist,
                            rank = index + 1,
                            count = visibleArtists.size,
                            onClick = { navController.navigate("artist/${artist.id}") },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuState.show {
                                    ArtistMenu(
                                        originalArtist = artist,
                                        coroutineScope = coroutineScope,
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (mostPlayedArtists.size > 10) {
                        item(key = "artistListExpansion", contentType = "sectionAction") {
                            TextButton(
                                onClick = { showAllArtists = !showAllArtists },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                        .animateItem(),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (showAllArtists) R.drawable.expand_less else R.drawable.expand_more,
                                    ),
                                    contentDescription = null,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text =
                                        if (showAllArtists) {
                                            stringResource(R.string.stats_show_top_artists)
                                        } else {
                                            stringResource(R.string.stats_show_all_artists, mostPlayedArtists.size)
                                        },
                                )
                            }
                        }
                    }
                }



            }

            Row(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val floatingButtonColors =
                    IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                    colors = floatingButtonColors,
                ) {
                    Icon(painterResource(R.drawable.arrow_back), contentDescription = stringResource(R.string.back_button_desc))
                }
                IconButton(
                    onClick = viewModel::showYearPicker,
                    onLongClick = {},
                    colors = floatingButtonColors,
                ) {
                    Icon(
                        painterResource(R.drawable.auto_awesome),
                        contentDescription = stringResource(R.string.year_in_music),
                    )
                }
            }

            if (isYearPickerOpen) {
                StatsYearPickerDialog(
                    availableYears = availableYears,
                    selectedYear = currentDate.year,
                    onSelectYear = { year ->
                        viewModel.dismissYearPicker()
                        navController.navigate("year_in_music?year=$year")
                    },
                    onDismiss = viewModel::dismissYearPicker,
                )
            }
        }
    }
}

@Composable
private fun StatsStatusScreen(
    navController: NavController,
    loading: Boolean = false,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
) {
    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.stats)) },
                navigationIcon = {
                    IconButton(
                        onClick = navController::navigateUp,
                        onLongClick = navController::backToMain,
                    ) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
                    }
                },
            )
        },
    ) { contentPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) {
                LoadingIndicator(modifier = Modifier.size(48.dp))
            } else {
                Column(
                    modifier = Modifier.widthIn(max = 420.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text =
                            if (errorMessage == null) {
                                stringResource(R.string.stats_empty_title)
                            } else {
                                errorMessage
                            },
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                    if (errorMessage == null) {
                        Text(
                            text = stringResource(R.string.stats_empty_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (onRetry != null) {
                        Button(onClick = onRetry) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsPeriodEmptyMessage(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.stats_period_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.stats_period_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StatsFilterPanel(
    hazeState: dev.chrisbanes.haze.HazeState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = FrostedFallbackAlpha)
    val glassColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = FilterPanelGlassAlpha)
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(22.dp),
        // The chips inside draw their own filled surfaces, so this panel is what
        // sits behind them: it frosts the replay backdrop exactly as the period
        // selector above it does, which keeps one glass language for the whole
        // controls area rather than a glass row over a solid box.
        color = if (HazeLiveBlurSupported) Color.Transparent else fallbackColor,
        // The rim moved down here. On the selector it outlined a bar whose edge
        // already read; on this panel it does real work, because the panel is the
        // same shape as the bar above it and the two would otherwise run together
        // with nothing between them.
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = PeriodRimAlpha)),
    ) {
        Column(
            modifier =
                Modifier
                    .then(
                        if (HazeLiveBlurSupported) {
                            Modifier.hazeBlur(
                                input = HazeInput.Sources(hazeState),
                                style =
                                    frostedTopMenuStyle(
                                        scrim = glassColor,
                                        fallbackScrim = fallbackColor,
                                    ),
                                // Same reasoning as the selector: the backdrop drifts
                                // slowly, so re-rendering only when the sampled area
                                // changes enough to matter keeps it cheap.
                                performanceMode = HazePerformanceMode.Adaptive,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_time_range),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            content()
        }
    }
}

@Composable
private fun StatsSongsHeader(
    title: String,
    count: Int,
    shuffleEnabled: Boolean,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 20.dp, top = 24.dp, end = 16.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FilledTonalButton(
            onClick = onShuffle,
            enabled = shuffleEnabled,
        ) {
            Icon(
                painter = painterResource(R.drawable.shuffle),
                contentDescription = null,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.shuffle))
        }
    }
}

@Composable
private fun StatsListeningPatterns(
    daySlots: List<ListeningPatternSlot>,
    hourSlots: List<ListeningPatternSlot>,
    modifier: Modifier = Modifier,
) {
    if (daySlots.isEmpty() && hourSlots.isEmpty()) return

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.stats_listening_rhythm),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        BoxWithConstraints {
            if (maxWidth >= 720.dp && daySlots.isNotEmpty() && hourSlots.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ListeningByDayChart(
                        slots = daySlots,
                        modifier = Modifier.weight(1f),
                    )
                    ListeningByHourChart(
                        slots = hourSlots,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (daySlots.isNotEmpty()) {
                        ListeningByDayChart(
                            slots = daySlots,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (hourSlots.isNotEmpty()) {
                        ListeningByHourChart(
                            slots = hourSlots,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsSectionHeader(
    title: String,
    supportingText: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 20.dp, top = 24.dp, end = 20.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = supportingText,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RankedSongItem(
    song: SongWithStats,
    artistNames: String,
    rank: Int,
    count: Int,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rowShapes = ListItemDefaults.segmentedShapes(index = rank - 1, count = count)
    val click = remember(song.id, onClick) { onClick }
    val longClick = remember(song.id, onLongClick) { onLongClick }

    SegmentedListItem(
        onClick = click,
        onLongClick = longClick,
        shapes = rowShapes,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 1.dp),
        colors =
            ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        leadingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = rank.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(24.dp),
                )
                ItemThumbnail(
                    thumbnailUrl = song.thumbnailUrl,
                    isActive = isActive,
                    isPlaying = isPlaying,
                    shape = MaterialTheme.shapes.small,
                    maxSizePx = 200,
                    modifier = Modifier.size(56.dp),
                )
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(makeCompactTimeString(song.timeListened ?: 0L), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(pluralStringResource(R.plurals.n_time, song.songCountListened, song.songCountListened), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        supportingContent = {
            Text(artistNames, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    ) {
        Text(
            text = song.title,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ReplayRankedArtistItem(
    artist: Artist,
    rank: Int,
    count: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rowShapes = ListItemDefaults.segmentedShapes(index = rank - 1, count = count)
    val click = remember(artist.id, onClick) { onClick }
    val longClick = remember(artist.id, onLongClick) { onLongClick }
    SegmentedListItem(
        onClick = click,
        onLongClick = longClick,
        shapes = rowShapes,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 1.dp),
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        leadingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = rank.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(24.dp),
                )
                ItemThumbnail(
                    thumbnailUrl = artist.artist.thumbnailUrl,
                    isActive = false,
                    isPlaying = false,
                    shape = CircleShape,
                    maxSizePx = 200,
                    modifier = Modifier.size(56.dp),
                )
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    makeTimeString(artist.timeListened?.toLong()) ?: "—",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    pluralStringResource(R.plurals.n_time, artist.songCount, artist.songCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) {
        Text(
            text = artist.artist.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReplayBackground(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val entryProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entryProgress.animateTo(
            targetValue = 1f,
            animationSpec = LunarMotion.floaty(),
        )
    }
    val infinite = rememberInfiniteTransition(label = "replayBgFloat")
    val floatOffset by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "replayBgFloatOffset",
    )
    // Two Material 3 Expressive shapes (same family used in settings icons), slowly rotating.
    val cookieShape = MaterialShapes.Cookie9Sided.toShape()
    val cloverShape = MaterialShapes.Clover4Leaf.toShape()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val t = entryProgress.value

        // Base: soft vertical wash from the primary container down into the surface.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    scheme.primaryContainer.copy(alpha = 0.45f * t),
                    scheme.surface,
                ),
                startY = 0f,
                endY = h * 0.6f,
            ),
        )

        // Shape 1 — large cookie, top-right, primary container tone.
        val cookieSide = w * 0.95f
        withTransform({
            translate(left = w * 0.42f, top = -h * 0.06f + floatOffset * 10f)
            rotate(degrees = floatOffset * 14f, pivot = Offset(cookieSide / 2f, cookieSide / 2f))
        }) {
            val cookieOutline = cookieShape.createOutline(Size(cookieSide, cookieSide), layoutDirection, this)
            if (cookieOutline is Outline.Generic) {
                drawPath(cookieOutline.path, scheme.primaryContainer.copy(alpha = 0.7f * t))
            }
        }

        // Shape 2 — four-leaf clover, lower-left, tertiary container tone.
        val cloverSide = w * 0.72f
        withTransform({
            translate(left = -w * 0.22f, top = h * 0.58f - floatOffset * 12f)
            rotate(degrees = -floatOffset * 18f, pivot = Offset(cloverSide / 2f, cloverSide / 2f))
        }) {
            val cloverOutline = cloverShape.createOutline(Size(cloverSide, cloverSide), layoutDirection, this)
            if (cloverOutline is Outline.Generic) {
                drawPath(cloverOutline.path, scheme.tertiaryContainer.copy(alpha = 0.55f * t))
            }
        }
    }
}

@Composable
private fun ReplayHeader(periodLabel: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.stats_replay),
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = periodLabel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReplayHeroPager(
    totalTimeListened: Long,
    previousPeriodTimeListened: Long?,
    comparisonLabelResId: Int?,
    comparedYear: Int?,
    replayHighlight: ReplayHighlight?,
    topSong: SongWithStats?,
    topSongEntity: Song?,
    topArtist: Artist?,
    topAlbum: Album?,
    onTopSongClick: () -> Unit,
    onTopArtistClick: () -> Unit,
    onTopAlbumClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { 4 })
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fill,
            pageSpacing = 12.dp,
            contentPadding = PaddingValues(horizontal = 16.dp),
            beyondViewportPageCount = 1,
        ) { page ->
            val pageOffset = (pagerState.currentPage - page + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
            val scale = 1f - 0.06f * abs(pageOffset)
            val alpha = 1f - 0.25f * abs(pageOffset)
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                },
            ) {
                when (page) {
                    0 -> ReplayMinutesCard(
                        totalTimeListened = totalTimeListened,
                        highlight = replayHighlight,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    1 -> ReplayTopSongCard(
                        topSong = topSong,
                        topSongEntity = topSongEntity,
                        onClick = onTopSongClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    2 -> ReplayTopArtistCard(
                        topArtist = topArtist,
                        onClick = onTopArtistClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    3 -> ReplayTopAlbumCard(
                        topAlbum = topAlbum,
                        onClick = onTopAlbumClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        ReplayTrendLine(
            totalTimeListened = totalTimeListened,
            previousPeriodTimeListened = previousPeriodTimeListened,
            comparisonLabelResId = comparisonLabelResId,
            comparedYear = comparedYear,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(4) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (selected) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.35f),
                        ),
                )
            }
        }
    }
}

@Composable
private fun ReplayTrendLine(
    totalTimeListened: Long,
    previousPeriodTimeListened: Long?,
    comparisonLabelResId: Int?,
    comparedYear: Int?,
) {
    if (comparisonLabelResId == null) return

    // A year comparison says the year itself — "vs 2025" needs no arithmetic from
    // the reader, where "vs last year" asks them to work out which one that is.
    val comparisonLabel = comparedYear?.toString() ?: stringResource(comparisonLabelResId)
    val trendText = when {
        previousPeriodTimeListened == null -> stringResource(R.string.stats_trend_no_comparison)
        previousPeriodTimeListened <= 0L -> stringResource(R.string.stats_trend_no_previous_listening)
        else -> {
            // The difference in time, not a percentage of it. "1h 40m less than
            // last week" is a thing a person can picture; "↓ 22% vs last week"
            // needs them to remember what last week was before it means anything.
            val delta = totalTimeListened - previousPeriodTimeListened
            when {
                delta > 0 -> stringResource(R.string.stats_trend_more, formatTrendDuration(delta), comparisonLabel)
                delta < 0 -> stringResource(R.string.stats_trend_less, formatTrendDuration(-delta), comparisonLabel)
                else -> stringResource(R.string.stats_trend_unchanged, comparisonLabel)
            }
        }
    }
    Text(
        text = trendText,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

/**
 * A span of listening as a person says it: "1h 40m", "45m", "2m".
 *
 * Hours and minutes only — a difference of seconds is never worth the width,
 * and the line it feeds sits at the foot of a card.
 */
private fun formatTrendDuration(millis: Long): String {
    val minutes = (millis / 60_000L).coerceAtLeast(0L)
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours <= 0 && rest <= 0 -> "0m"
        hours <= 0 -> "${rest}m"
        rest == 0L -> "${hours}h"
        else -> "${hours}h ${rest}m"
    }
}

@Composable
private fun ReplayMinutesCard(
    totalTimeListened: Long,
    highlight: ReplayHighlight?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val totalMinutes = totalTimeListened.coerceAtLeast(0L) / 60_000L
    val timeValue = totalMinutes.toString()
    Surface(
        modifier = modifier.aspectRatio(1.55f),
        shape = RoundedCornerShape(28.dp),
        color = scheme.primaryContainer,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(listOf(scheme.primaryContainer, scheme.secondaryContainer)),
                )
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.stats_replay_minutes_listened),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Text(
                    text = timeValue,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (timeValue.length > 5) {
                            MaterialTheme.typography.displayMedium.fontSize
                        } else {
                            MaterialTheme.typography.displayLarge.fontSize
                        },
                    ),
                    fontWeight = FontWeight.Bold,
                    color = scheme.onPrimaryContainer,
                    maxLines = 1,
                    softWrap = false,
                )
                // The fact under the total changes with the period; when there is
                // nothing in the range to describe, the block is left out rather
                // than filled with a dash.
                if (highlight != null) {
                    Text(
                        text = stringResource(highlight.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onPrimaryContainer.copy(alpha = 0.7f),
                    )
                    Text(
                        text = highlight.value,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplayTopSongCard(
    topSong: SongWithStats?,
    topSongEntity: Song?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.aspectRatio(1.55f),
        shape = RoundedCornerShape(28.dp),
        color = scheme.secondaryContainer,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(scheme.secondaryContainer, scheme.tertiaryContainer),
                    ),
                )
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = stringResource(R.string.stats_replay_top_song),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSecondaryContainer.copy(alpha = 0.85f),
                    )
                    Surface(
                        shape = CircleShape,
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ) {
                        Text(
                            text = "↑",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AsyncImage(
                        model = topSong?.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = topSong?.title ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSecondaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = topSongEntity?.artists?.joinToString { it.name } ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSecondaryContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = makeTimeString(topSong?.timeListened) ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSecondaryContainer.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayTopArtistCard(
    topArtist: Artist?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.aspectRatio(1.55f),
        shape = RoundedCornerShape(28.dp),
        color = scheme.tertiaryContainer,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(scheme.tertiaryContainer, scheme.primaryContainer),
                    ),
                )
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = stringResource(R.string.stats_replay_top_artist),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onTertiaryContainer.copy(alpha = 0.85f),
                    )
                    Surface(
                        shape = CircleShape,
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ) {
                        Text(
                            text = "↑",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AsyncImage(
                        model = topArtist?.artist?.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = topArtist?.artist?.name ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onTertiaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = makeTimeString(topArtist?.timeListened?.toLong()) ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onTertiaryContainer.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayTopAlbumCard(
    topAlbum: Album?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = dev.citali.lunartune.ui.theme.rememberProfileCardColors(topAlbum?.thumbnailUrl)
    val accent = palette.accent ?: scheme.primaryContainer
    val deep = palette.deep ?: scheme.secondaryContainer
    val foreground = if (deep.luminance() > 0.55f) Color.Black else Color.White

    Surface(
        onClick = onClick,
        modifier = modifier.aspectRatio(1.55f),
        shape = RoundedCornerShape(28.dp),
        color = deep,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(accent, deep)))
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.stats_favourite_album),
                    style = MaterialTheme.typography.labelLarge,
                    color = foreground.copy(alpha = 0.85f),
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AsyncImage(
                        model = topAlbum?.thumbnailUrl,
                        contentDescription = topAlbum?.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(16.dp)),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = topAlbum?.title ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = foreground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = topAlbum?.artists?.joinToString { it.name }.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = foreground.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = makeTimeString(topAlbum?.timeListened),
                            style = MaterialTheme.typography.labelMedium,
                            color = foreground.copy(alpha = 0.75f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayActions(
    enabled: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(
            onClick = onPlay,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(vertical = 16.dp),
        ) {
            Icon(painterResource(R.drawable.play), contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.stats_replay_play))
        }
        FilledTonalButton(
            onClick = onShuffle,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
        ) {
            Icon(painterResource(R.drawable.shuffle), contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.shuffle))
        }
    }
}

@Composable
private fun StatsYearPickerDialog(
    availableYears: List<Int>,
    selectedYear: Int,
    onSelectYear: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.year_in_music),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(
                    items = availableYears,
                    key = { year -> year },
                    contentType = { "year_chip" },
                ) { year ->
                    val isSelected = year == selectedYear
                    Text(
                        text = year.toString(),
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    },
                                ).clickable { onSelectYear(year) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color =
                            if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.dismiss))
            }
        },
    )
}

@Composable
private fun StatsSummarySection(
    summary: ListeningSummary,
    modifier: Modifier = Modifier,
) {
    if (summary.totalPlayCount == 0) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatMetricCard(
                label = stringResource(R.string.stats_total_plays),
                value = summary.totalPlayCount.toString(),
                modifier = Modifier.weight(1f),
            )
            StatMetricCard(
                label = stringResource(R.string.stats_unique_songs),
                value = summary.uniqueSongsCount.toString(),
                modifier = Modifier.weight(1f),
            )
            StatMetricCard(
                label = stringResource(R.string.stats_unique_artists),
                value = summary.uniqueArtistsCount.toString(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatsReplayPeriods(
    hazeState: dev.chrisbanes.haze.HazeState,
    selected: Int,
    onSelect: (Int) -> Unit,
    detailed: Boolean,
    onToggleDetailed: () -> Unit,
) {
    val periods = listOf(
        Triple(StatPeriod.WEEK_1.ordinal, R.string.stats_replay_weekly, R.drawable.history),
        Triple(StatPeriod.MONTH_1.ordinal, R.string.stats_replay_monthly, R.drawable.calendar_today),
        Triple(StatPeriod.YEAR_1.ordinal, R.string.stats_replay_yearly, R.drawable.update),
        Triple(StatPeriod.ALL.ordinal, R.string.stats_replay_lifetime, R.drawable.all_inclusive),
    )
    val labels = periods.map { stringResource(it.second) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val baseLabelStyle = MaterialTheme.typography.labelLarge
    // The page padding steps down on a narrow window, the way the platform's own layouts do:
    // sixteen dp of gutter on each side is comfortable on a 400dp phone and cramped on a 320dp
    // one, where it costs the four segments a third of their width for no gain.
    val horizontalPadding =
        when {
            LocalConfiguration.current.screenWidthDp <= NarrowWindowWidthDp -> 8.dp
            else -> 16.dp
        }
    // The frost's body. Translucent, so what the blur samples is what the eye
    // sees; the selected segment adds its own tint on top of it.
    val glassColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = PeriodGlassAlpha)
    val fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = FrostedFallbackAlpha)
    val motionScheme = MaterialTheme.motionScheme

    // Where the selection sits, in segment widths. A range that is not one of the
    // four reports -1 — no segment is current — and the pill is simply not drawn.
    // The tint is a single object that travels between segments, so it reads as one
    // selection moving rather than as two highlights blinking on and off.
    val animatedFraction by animateFloatAsState(
        targetValue = selected.toFloat(),
        animationSpec = motionScheme.defaultSpatialSpec<Float>(),
        label = "periodIndicator",
    )

    Column(Modifier.padding(horizontal = horizontalPadding, vertical = 8.dp)) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (HazeLiveBlurSupported) Color.Transparent else fallbackColor,
            // No rim here. The hairline was drawn to make the bar's edge legible
            // against the replay backdrop, but the bar is already a frosted panel
            // over a moving colour field - it reads as a surface on its own, and
            // the outline only competed with the selection travelling inside it.
        ) {
            Box(
                modifier =
                    if (HazeLiveBlurSupported) {
                        Modifier.hazeBlur(
                            input = HazeInput.Sources(hazeState),
                            style =
                                frostedTopMenuStyle(
                                    scrim = glassColor,
                                    fallbackScrim = fallbackColor,
                                ),
                            // The backdrop drifts, but slowly: the blur is only re-rendered
                            // when the sampled area changes enough to matter, so it does not
                            // cost a full-screen capture every frame.
                            performanceMode = HazePerformanceMode.Adaptive,
                        )
                    } else {
                        Modifier
                    },
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(6.dp)) {
                    // Each segment spends 4dp on both sides plus the icon and its gap, so the label
                    // has whatever is left. The width is measured once here and the label style is
                    // picked from it, which is what keeps the words whole on a narrow phone without
                    // changing the shape of the control.
                    val iconPx = with(density) { SegmentIconSize.roundToPx() }
                    val labelWidthPx = with(density) {
                        (
                            (maxWidth - SegmentGap * (periods.size - 1)) / periods.size -
                                SegmentInnerPadding * 2 - SegmentIconGap
                        ).roundToPx() - iconPx
                    }
                    val labelStyle = remember(labelWidthPx, labels, baseLabelStyle) {
                        fittingLabelStyle(measurer, labels, baseLabelStyle, labelWidthPx)
                    }
                    // Measured here, in the constrained scope: the Box below drops the
                    // BoxWithConstraints receiver, and maxWidth is a member of that scope.
                    val segmentWidthDp = (maxWidth - SegmentGap * (periods.size - 1)) / periods.size
                    Box(Modifier.fillMaxWidth()) {
                        // The indicator sits under the labels rather than inside one of
                        // them, so it can rest between two segments mid-slide. Its width
                        // is the row's divided evenly, which puts it exactly where a
                        // segment sits once the animation lands.
                        if (selected >= 0) {
                            // matchParentSize on the outer box, width on the inner one:
                            // the pair cannot share a chain, because matchParentSize
                            // passes the parent's size down as fixed constraints and a
                            // width() further in could not override them — the pill would
                            // stretch across the whole bar. The outer box is still what
                            // supplies the height, since this Box is only as tall as the
                            // row beneath it and that row is measured after this.
                            Box(Modifier.matchParentSize()) {
                                Box(
                                    modifier =
                                        Modifier
                                            .offset(x = (segmentWidthDp + SegmentGap) * animatedFraction)
                                            .width(segmentWidthDp)
                                            .fillMaxHeight()
                                            // The shadow goes on the outer box, before the
                                            // clip, so it is cast by the shape rather than
                                            // cropped to it.
                                            .shadow(
                                                elevation = 3.dp,
                                                shape = RoundedCornerShape(16.dp),
                                                clip = false,
                                            )
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                MaterialTheme.colorScheme.primaryContainer.copy(
                                                    alpha = PeriodSelectedAlpha,
                                                ),
                                            )
                                            // The rim. Where the replay backdrop's blob
                                            // crosses this bar it is almost the same green
                                            // as the fill, and the pill used to dissolve
                                            // into it - the label ended up looking like it
                                            // was floating on the backdrop. An edge is a
                                            // discontinuity rather than a tone, so it holds
                                            // on the pale blob, on the dark field, and
                                            // across the boundary between them.
                                            .border(
                                                width = 1.dp,
                                                color =
                                                    MaterialTheme.colorScheme.primary.copy(
                                                        alpha = PeriodPillRimAlpha,
                                                    ),
                                                shape = RoundedCornerShape(16.dp),
                                            ),
                                )
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SegmentGap),
                        ) {
                            periods.forEachIndexed { index, (value, _, iconRes) ->
                                val isSelected = selected == value
                                // Only the ink animates. Giving each segment a tint of its
                                // own is what made the selection snap, because two separate
                                // highlights cannot travel between each other.
                                val contentColor by animateColorAsState(
                                    targetValue =
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    animationSpec = motionScheme.fastEffectsSpec(),
                                    label = "periodSegmentContent",
                                )
                                Row(
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onSelect(value) }
                                            .padding(horizontal = SegmentInnerPadding, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // Icon beside the label, the way the control has always been drawn:
                                    // the icon and the word read as one unit, and the row of segments is
                                    // one line tall instead of two.
                                    Icon(
                                        painter = painterResource(iconRes),
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(SegmentIconSize),
                                    )
                                    Spacer(modifier = Modifier.width(SegmentIconGap))
                                    Text(
                                        text = labels[index],
                                        style = labelStyle,
                                        color = contentColor,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        TextButton(onClick = onToggleDetailed, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(if (detailed) R.string.stats_hide_periods else R.string.stats_more_periods))
        }
    }
}

/**
 * Whether the platform has a tick for "you moved one step in a control".
 *
 * [HapticFeedbackType.SegmentTick] arrived in API 34. Below it the type is accepted
 * but carries no vibration of its own, so stepping through the periods would be
 * silent on older devices and audible on newer ones — the inconsistency is worse
 * than picking the weaker cue everywhere.
 */
private val HapticsSupportSegmentTick: Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

/**
 * Windows at or below this width are treated as narrow: the gutter tightens and labels are
 * allowed to sit at their smallest size rather than being shrunk from a comfortable one.
 */
private const val NarrowWindowWidthDp = 360

/** Body of the period selector's frost: translucent enough for the blur to read. */
private const val PeriodGlassAlpha = 0.34f

/**
 * Body of the time-range panel's frost.
 *
 * A touch lighter than the selector's, because this panel is taller and the
 * chips inside it are already filled surfaces: at the selector's weight the
 * sheet tinted the page behind it too evenly and stopped reading as glass.
 */
private const val FilterPanelGlassAlpha = 0.30f

/** The selected segment over the glass — a tint, not a block. */
// Fully opaque now. At 0.88 the backdrop's blob showed through and pulled the
// fill toward its own green, which is half of why the pill lost its edge; the
// rim in PeriodPillRimAlpha is the other half.
private const val PeriodSelectedAlpha = 1f

/**
 * Hairline around the selector's glass.
 *
 * Taken from the primary hue rather than the theme's outline: on a coloured replay
 * backdrop a neutral grey hairline reads as dirt on the glass, where this reads as
 * the bar catching its own light — the same family as the selected tint.
 */
private const val PeriodRimAlpha = 0.22f

/**
 * Rim around the travelling selection pill.
 *
 * Much stronger than [PeriodRimAlpha], which is a hairline for a panel edge. This
 * one has to carry the element: the pill crosses a backdrop whose blob is close
 * to its own fill colour, and without a defined edge the selection disappears
 * into it. Primary at this alpha is a visible ring on both the pale blob and the
 * dark field without turning into a hard cartoon outline.
 */
private const val PeriodPillRimAlpha = 0.55f

private val SegmentGap = 4.dp
private val SegmentInnerPadding = 4.dp
private val SegmentIconSize = 16.dp
private val SegmentIconGap = 5.dp
private const val MIN_PERIOD_LABEL_SP = 10f

/** Shrinks the period label size in small steps until the longest label fits on one line. */
private fun fittingLabelStyle(
    measurer: TextMeasurer,
    labels: List<String>,
    base: TextStyle,
    maxWidthPx: Int,
): TextStyle {
    var style = base
    while (style.fontSize.value > MIN_PERIOD_LABEL_SP &&
        labels.any { measurer.measure(it, style, maxLines = 1).size.width > maxWidthPx }
    ) {
        style = style.copy(fontSize = (style.fontSize.value - 0.5f).sp)
    }
    return style
}

/**
 * The wide [StatsListeningCalendar] grid switches to a week-column layout when the window fits in
 * this many columns. Past it the cells would be smaller than the month-row grid's, which is the
 * thing the switch exists to avoid - twelve months land on 53 columns, so a year is exactly the
 * window that keeps the month rows.
 */
private const val MAX_CALENDAR_WEEK_COLUMNS = 27

/**
 * A ceiling on the week-column cell, in dp. Below it the grid always fills the card's width; at a
 * month or so it would otherwise stretch into oversized squares.
 */
private val MAX_CALENDAR_WEEK_CELL = 22.dp

private const val TOP_ARTIST_SLICES = 5
private const val AVATAR_STACK_SIZE = 4

private data class ArtistBreakdownSegment(
    val key: String,
    val artist: Artist,
    val startAngle: Float,
    val sweepAngle: Float,
    val percentage: Int,
)

/**
 * The chart's leading slices plus whatever is left over.
 *
 * The ring is deliberately not filled: [segments] cover only the leading
 * artists, each swept in proportion to [allocationTotal], and the remainder is
 * drawn as an unfilled track so the chart reads "these few make up N% of your
 * listening" instead of spending half the ring on an anonymous block.
 * [remainingArtists] feeds the avatar-stack row and the full-list sheet.
 */
private data class ArtistBreakdown(
    val segments: List<ArtistBreakdownSegment>,
    val rankedArtists: List<Artist>,
    val shownTime: Long,
    val allocationTotal: Long,
) {
    val remainingArtists: List<Artist> get() = rankedArtists.drop(segments.size)

    val remainingShare: Int
        get() =
            if (allocationTotal > 0L) {
                (((allocationTotal - shownTime).coerceAtLeast(0L) * 100f) / allocationTotal).roundToInt()
            } else {
                0
            }

    val shownShare: Int get() = 100 - remainingShare
}

private fun buildArtistBreakdown(
    artists: List<Artist>,
    totalTimeListened: Long,
): ArtistBreakdown {
    val rankedByTime =
        artists
            .mapNotNull { artist ->
                val time = artist.timeListened?.toLong() ?: 0L
                if (time <= 0L) null else artist to time
            }.sortedByDescending { it.second }
    val artistTotal = rankedByTime.sumOf { it.second }
    val displayTotal = totalTimeListened.takeIf { it > 0L } ?: artistTotal
    val allocationTotal = maxOf(displayTotal, artistTotal)
    if (allocationTotal <= 0L || rankedByTime.isEmpty()) {
        return ArtistBreakdown(emptyList(), emptyList(), 0L, 0L)
    }

    val topArtists = rankedByTime.take(TOP_ARTIST_SLICES)
    val shownTime = topArtists.sumOf { it.second }
    var startAngle = -90f
    val segments =
        topArtists.map { (artist, time) ->
            ArtistBreakdownSegment(
                key = artist.id,
                artist = artist,
                startAngle = startAngle,
                sweepAngle = (time.toDouble() / allocationTotal.toDouble() * 360.0).toFloat(),
                percentage = ((time * 100f) / allocationTotal).roundToInt(),
            ).also {
                startAngle += it.sweepAngle
            }
        }
    return ArtistBreakdown(segments, rankedByTime.map { it.first }, shownTime, allocationTotal)
}

/** "2h 0m" style duration for the tight centre readout of the artist ring. */
private fun makeCompactTimeString(durationMs: Long): String {
    val totalMinutes = (durationMs / 60_000L).coerceAtLeast(0L)
    val days = totalMinutes / 1440
    val hours = (totalMinutes % 1440) / 60
    val minutes = totalMinutes % 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}

@Composable
private fun SegmentedArtistChart(
    artists: List<Artist>,
    totalTimeListened: Long,
    animationKey: Any,
    modifier: Modifier = Modifier,
) {
    val breakdown = remember(artists, totalTimeListened) { buildArtistBreakdown(artists, totalTimeListened) }
    val segmentData = breakdown.segments
    if (segmentData.isEmpty()) return

    val menuState = LocalMenuState.current

    val segmentKeys = remember(segmentData) { segmentData.map { it.key } }
    val selectedKey = remember(animationKey, segmentKeys) { mutableStateOf(segmentKeys.firstOrNull()) }
    val selectedIndex = segmentData.indexOfFirst { it.key == selectedKey.value }.let { if (it >= 0) it else 0 }
    val selectedSegment = segmentData[selectedIndex]
    val sweepAnimation = remember(animationKey) { Animatable(0f) }
    LaunchedEffect(sweepAnimation) {
        sweepAnimation.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 950),
        )
    }
    val sweepProgress = sweepAnimation.value

    // Material You palette from the wallpaper seed (primary), not artwork extraction:
    // harmonious HCT hues at the primary tone so every slice matches the system theme.
    val primaryColor = MaterialTheme.colorScheme.primary
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val segmentColors =
        remember(primaryColor, segmentData.size, isDark) {
            createMaterialYouArtistColors(
                seedColor = primaryColor,
                count = segmentData.size,
                isDark = isDark,
            )
        }
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f)

    ElevatedCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.elevatedCardColors(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(140.dp)
                            .drawWithCache {
                                val strokeWidth = size.width * 0.18f
                                val inset = strokeWidth / 2f
                                val arcRect =
                                    Rect(
                                        left = inset,
                                        top = inset,
                                        right = size.width - inset,
                                        bottom = size.height - inset,
                                    )
                                val selectedOffsetPx = 5.dp.toPx()
                                onDrawBehind {
                                    // Unfilled remainder: the ring is only painted for the
                                    // leading slices, so whatever is left reads as an empty
                                    // track instead of an anonymous "Other" block.
                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = arcRect.topLeft,
                                        size = Size(arcRect.width, arcRect.height),
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                                    )
                                    val revealEnd = 360f * sweepProgress
                                    segmentData.forEachIndexed { index, segment ->
                                        val segmentStartFromTop = segment.startAngle + 90f
                                        val segmentEndFromTop = segmentStartFromTop + segment.sweepAngle
                                        val revealedSweep =
                                            (minOf(segmentEndFromTop, revealEnd) - segmentStartFromTop)
                                                .coerceAtLeast(0f)
                                        val gapDegrees =
                                            if (segmentData.size > 1) minOf(1.5f, segment.sweepAngle * 0.3f) else 0f
                                        val reachesSegmentEnd = revealedSweep >= segment.sweepAngle
                                        val visibleSweep =
                                            if (reachesSegmentEnd) {
                                                (segment.sweepAngle - gapDegrees).coerceAtLeast(0f)
                                            } else {
                                                (revealedSweep - gapDegrees / 2f).coerceAtLeast(0f)
                                            }
                                        if (visibleSweep > 0.25f) {
                                            val isSelected = index == selectedIndex
                                            val middleAngle = segment.startAngle + segment.sweepAngle / 2f
                                            val radians = middleAngle.toDouble() * PI / 180.0
                                            val dx = if (isSelected) cos(radians).toFloat() * selectedOffsetPx else 0f
                                            val dy = if (isSelected) sin(radians).toFloat() * selectedOffsetPx else 0f
                                            withTransform({ translate(left = dx, top = dy) }) {
                                                drawArc(
                                                    color =
                                                        segmentColors[index].copy(
                                                            alpha = if (isSelected) 1f else 0.36f,
                                                        ),
                                                    startAngle = segment.startAngle + gapDegrees / 2f,
                                                    sweepAngle = visibleSweep,
                                                    useCenter = false,
                                                    topLeft = arcRect.topLeft,
                                                    size = Size(arcRect.width, arcRect.height),
                                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                                                )
                                            }
                                        }
                                    }
                                }
                            }.pointerInput(animationKey, segmentData) {
                                detectTapGestures { offset ->
                                    val centerX = size.width / 2f
                                    val centerY = size.height / 2f
                                    val dx = offset.x - centerX
                                    val dy = offset.y - centerY
                                    val distance = sqrt(dx * dx + dy * dy)
                                    val outerRadius = minOf(size.width, size.height) / 2f
                                    val innerRadius = outerRadius - size.width * 0.18f
                                    val hitSlop = 8.dp.toPx()
                                    if (distance < innerRadius - hitSlop || distance > outerRadius + hitSlop) {
                                        return@detectTapGestures
                                    }

                                    val rawAngle = atan2(dy, dx) * 180f / PI.toFloat()
                                    val angleFromTop = (rawAngle + 90f + 360f) % 360f
                                    var sweepStart = 0f
                                    val tappedIndex =
                                        segmentData.indexOfFirst { segment ->
                                            val containsAngle =
                                                angleFromTop >= sweepStart &&
                                                    angleFromTop < sweepStart + segment.sweepAngle
                                            sweepStart += segment.sweepAngle
                                            containsAngle
                                        }
                                    if (tappedIndex >= 0) selectedKey.value = segmentData[tappedIndex].key
                                }
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.width(86.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        AsyncImage(
                            model = selectedSegment.artist.thumbnailUrl,
                            contentDescription = null,
                            placeholder = painterResource(R.drawable.person),
                            error = painterResource(R.drawable.person),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(34.dp).clip(CircleShape),
                        )
                        Text(
                            text = "${selectedSegment.percentage}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        // The name lives on the highlighted legend row; the centre
                        // keeps to photo, share and time so nothing ever truncates.
                        Text(
                            text = makeCompactTimeString(selectedSegment.artist.timeListened?.toLong() ?: 0L),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    segmentData.forEachIndexed { index, segment ->
                        val isSelected = index == selectedIndex
                        val alpha = if (isSelected) 1f else 0.48f
                        val rowColor = if (isSelected) segmentColors[index].copy(alpha = 0.12f) else Color.Transparent
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(rowColor)
                                    .clickable { selectedKey.value = segment.key }
                                    .padding(horizontal = 5.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            AsyncImage(
                                model = segment.artist.thumbnailUrl,
                                contentDescription = null,
                                placeholder = painterResource(R.drawable.person),
                                error = painterResource(R.drawable.person),
                                contentScale = ContentScale.Crop,
                                modifier =
                                    Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .graphicsLayer { this.alpha = alpha },
                            )
                            Text(
                                text = segment.artist.artist.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${segment.percentage}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                            )
                        }
                    }

                    if (breakdown.remainingArtists.isNotEmpty()) {
                        ArtistBreakdownMoreRow(
                            remainingArtists = breakdown.remainingArtists,
                            remainingShare = breakdown.remainingShare,
                            onClick = {
                                menuState.show {
                                    ArtistBreakdownSheetContent(
                                        rankedArtists = breakdown.rankedArtists,
                                        allocationTotal = breakdown.allocationTotal,
                                    )
                                }
                            },
                        )
                    }
                }
            }

            Text(
                text =
                    stringResource(
                        R.string.stats_top_share_insight,
                        segmentData.size,
                        breakdown.shownShare,
                    ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ArtistBreakdownMoreRow(
    remainingArtists: List<Artist>,
    remainingShare: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 5.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        // Overlapping avatars so the remainder promises real people; tapping the
        // row opens the full ranked list.
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            remainingArtists
                .take(AVATAR_STACK_SIZE)
                .reversed()
                .forEachIndexed { stackIndex, artist ->
                    AsyncImage(
                        model = artist.thumbnailUrl,
                        contentDescription = null,
                        placeholder = painterResource(R.drawable.person),
                        error = painterResource(R.drawable.person),
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .offset(x = ((AVATAR_STACK_SIZE - 1 - stackIndex) * 7).dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .border(2.dp, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                    )
                }
        }
        Text(
            text = stringResource(R.string.stats_more_artists, remainingArtists.size, remainingShare),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ArtistBreakdownSheetContent(
    rankedArtists: List<Artist>,
    allocationTotal: Long,
) {
    Text(
        text = stringResource(R.string.stats_artist_breakdown),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp),
    )
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        itemsIndexed(rankedArtists, key = { _, artist -> artist.id }) { index, artist ->
            val time = artist.timeListened?.toLong() ?: 0L
            val share = if (allocationTotal > 0L) ((time * 100f) / allocationTotal).roundToInt() else 0
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(24.dp),
                )
                AsyncImage(
                    model = artist.thumbnailUrl,
                    contentDescription = null,
                    placeholder = painterResource(R.drawable.person),
                    error = painterResource(R.drawable.person),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist.artist.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = makeCompactTimeString(time),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Text(
                    text = "$share%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Material You palette for the artist donut: HCT hues stepped from the wallpaper
 * seed (primary) at the primary tone, with Material You chroma levels cycling
 * through primary/tertiary/secondary so slices stay harmonious with the system
 * theme instead of rainbow HSV or artwork-extracted colours.
 */
private fun createMaterialYouArtistColors(
    seedColor: Color,
    count: Int,
    isDark: Boolean,
): List<Color> {
    if (count <= 0) return emptyList()
    val seed = seedColor.toHct()
    val baseHue = seed.hue
    val tone = if (isDark) 80.0 else 40.0
    // Primary (48), tertiary (24), secondary (16) chroma cycle — the same
    // tonal families Material You uses for its primary/tertiary/secondary roles.
    val chromas = doubleArrayOf(48.0, 24.0, 16.0, 36.0, 24.0, 16.0)
    return List(count) { index ->
        val hue = (baseHue + index * 60.0) % 360.0
        val chroma = chromas[index % chromas.size]
        Hct.from(hue, chroma, tone).toColor()
    }
}

@Composable
private fun ListeningByDayChart(
    slots: List<ListeningPatternSlot>,
    modifier: Modifier = Modifier,
) {
    val dayLabels =
        listOf(
            R.string.day_sun,
            R.string.day_mon,
            R.string.day_tue,
            R.string.day_wed,
            R.string.day_thu,
            R.string.day_fri,
            R.string.day_sat,
        )
    val weekdayPluralNames = stringArrayResource(R.array.stats_pattern_weekday_plural)
    val slotMap = remember(slots) { slots.associateBy { it.slot } }
    val maxTime = (slots.maxOfOrNull { it.averageTimeListened } ?: 0L).coerceAtLeast(1L)
    val peakSlot = slots.maxByOrNull { it.averageTimeListened }?.takeIf { it.averageTimeListened > 0L }?.slot
    val selectedSlot = remember(slots) { mutableIntStateOf(-1) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val containerColor = MaterialTheme.colorScheme.secondaryContainer
    val insight =
        peakSlot?.let { stringResource(R.string.stats_pattern_insight_day, weekdayPluralNames[it]) }
            ?: stringResource(R.string.stats_pattern_no_history)
    // The chip describes the highlighted (peak) bar only, comparing its month-to-date
    // average against the monthly baseline; guarded so tiny baselines stay absolute.
    val change =
        peakSlot
            ?.let { peak -> slotMap[peak] }
            ?.let { slot ->
                slot.monthToDateAverageTimeListened?.let { monthToDate ->
                    formatAverageChange(monthToDate, slot.averageTimeListened)?.let { changeText ->
                        stringResource(
                            R.string.stats_pattern_peak_change,
                            weekdayPluralNames[slot.slot],
                            changeText,
                        )
                    }
                }
            }

    ElevatedCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.elevatedCardColors(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.stats_listening_by_day),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            PatternChartMeta(
                insight = insight,
                change = change,
                periodLabel = stringResource(R.string.stats_pattern_avg_per_day),
            )
            val selected = slotMap[selectedSlot.intValue]
            if (selected != null) {
                Spacer(modifier = Modifier.height(8.dp))
                PatternTooltip(
                    text =
                        stringResource(
                            R.string.stats_pattern_tooltip_day,
                            stringResource(dayLabels[selected.slot]),
                            formatAverageListeningTime(selected.averageTimeListened),
                            selected.occurrenceCount,
                            weekdayPluralNames[selected.slot],
                        ),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                for (day in 0..6) {
                    val slot = slotMap[day]
                    val time = slot?.averageTimeListened ?: 0L
                    val fraction = time.toFloat() / maxTime
                    val isPeak = day == peakSlot
                    val isSelected = day == selectedSlot.intValue
                    val barColor = if (isPeak || isSelected) primaryColor else containerColor
                    val animatedFraction by animateFloatAsState(
                        targetValue = fraction,
                        animationSpec = tween(400),
                        label = "bar_$day",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedSlot.intValue = day }
                                .padding(vertical = 4.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .width(24.dp)
                                    .height(80.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .width(24.dp)
                                        .height((80 * animatedFraction).dp.coerceAtLeast(2.dp))
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(barColor),
                            )
                        }
                        Text(
                            text = stringResource(dayLabels[day]),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPeak || isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isPeak || isSelected) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListeningByHourChart(
    slots: List<ListeningPatternSlot>,
    modifier: Modifier = Modifier,
) {
    val formatter = remember { DateTimeFormatter.ofPattern("h a", Locale.getDefault()) }
    val hourLabels = remember(formatter) { (0..23).map { LocalTime.of(it, 0).format(formatter) } }
    val timeLabels = remember(formatter) { listOf(0, 6, 12, 18, 0).map { LocalTime.of(it, 0).format(formatter) } }
    val slotMap = remember(slots) { slots.associateBy { it.slot } }
    val maxTime = (slots.maxOfOrNull { it.averageTimeListened } ?: 0L).coerceAtLeast(1L)
    val peakSlot = slots.maxByOrNull { it.averageTimeListened }?.takeIf { it.averageTimeListened > 0L }?.slot
    val selectedSlot = remember(slots) { mutableIntStateOf(-1) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val containerColor = MaterialTheme.colorScheme.primaryContainer
    val insight =
        peakSlot?.let { stringResource(R.string.stats_pattern_insight_hour, hourLabels[it]) }
            ?: stringResource(R.string.stats_pattern_no_history)
    // The chip describes the highlighted (peak) hour only, comparing its month-to-date
    // average against the monthly baseline; guarded so tiny baselines stay absolute.
    val change =
        peakSlot
            ?.let { peak -> slotMap[peak] }
            ?.let { slot ->
                slot.monthToDateAverageTimeListened?.let { monthToDate ->
                    formatAverageChange(monthToDate, slot.averageTimeListened)?.let { changeText ->
                        stringResource(
                            R.string.stats_pattern_peak_change,
                            hourLabels[slot.slot],
                            changeText,
                        )
                    }
                }
            }

    ElevatedCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.elevatedCardColors(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.stats_listening_by_hour),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            PatternChartMeta(
                insight = insight,
                change = change,
                periodLabel = stringResource(R.string.stats_pattern_avg_per_hour),
            )
            val selected = slotMap[selectedSlot.intValue]
            if (selected != null) {
                Spacer(modifier = Modifier.height(8.dp))
                PatternTooltip(
                    text =
                        stringResource(
                            R.string.stats_pattern_tooltip_hour,
                            hourLabels[selected.slot],
                            formatAverageListeningTime(selected.averageTimeListened),
                            selected.occurrenceCount,
                        ),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .pointerInput(slots) {
                            detectTapGestures { offset ->
                                val slotWidth = size.width.toFloat() / 24f
                                selectedSlot.intValue = (offset.x / slotWidth).toInt().coerceIn(0, 23)
                            }
                        },
                verticalAlignment = Alignment.Bottom,
            ) {
                for (hour in 0..23) {
                    val slot = slotMap[hour]
                    val time = slot?.averageTimeListened ?: 0L
                    val fraction = time.toFloat() / maxTime
                    val isPeak = hour == peakSlot
                    val isSelected = hour == selectedSlot.intValue
                    val barColor =
                        if (isPeak || isSelected) {
                            primaryColor
                        } else {
                            containerColor.copy(alpha = 0.6f + fraction * 0.4f)
                        }
                    val animatedFraction by animateFloatAsState(
                        targetValue = fraction,
                        animationSpec = tween(400),
                        label = "hour_$hour",
                    )
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 1.dp)
                                    .height((48 * animatedFraction).dp.coerceAtLeast(2.dp))
                                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                    .background(barColor),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                timeLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Chip label for a preset window: months everywhere, except the twelve-month one, which reads
 * better as a year and matches how the page-level range chips already word it.
 */
@Composable
private fun CalendarRange.label(): String =
    when (this) {
        CalendarRange.TWELVE_MONTHS -> pluralStringResource(R.plurals.n_year, 1, 1)
        else -> pluralStringResource(R.plurals.n_month, months, months)
    }

/**
 * The calendar's own window picker: a chip naming the current preset that opens the rest. It
 * lives on the card instead of borrowing the page-level range chips so the grid can be narrowed
 * without disturbing the range every other chart on the screen is showing.
 */
@Composable
private fun CalendarRangeChip(
    selectedRange: CalendarRange,
    onRangeSelected: (CalendarRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        AssistChip(
            onClick = { expanded = true },
            label = { Text(selectedRange.label()) },
            trailingIcon = {
                Icon(
                    painter = painterResource(R.drawable.expand_more),
                    contentDescription = null,
                )
            },
            shape = RoundedCornerShape(16.dp),
            border = null,
            colors =
                AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                ),
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            CalendarRange.entries.forEach { range ->
                DropdownMenuItem(
                    text = { Text(range.label()) },
                    onClick = {
                        expanded = false
                        onRangeSelected(range)
                    },
                )
            }
        }
    }
}

/**
 * Listening calendar: one row per month in the selected window, one column per day of that
 * month, shaded by how long the day was listened to. It answers a different question than the
 * pattern charts above — those average habits per weekday/hour, this one shows the shape of
 * the last stretch of listening: streaks, quiet weeks, and the one day that carried the month.
 * The window is picked by the presets on the card itself, so the grid never has to render a
 * whole year just to say what the last few weeks looked like.
 */
@Composable
private fun StatsListeningCalendar(
    calendar: ListeningCalendarData,
    selectedRange: CalendarRange,
    onRangeSelected: (CalendarRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMM", Locale.getDefault()) }
    val monthYearFormatter = remember { DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()) }
    val dayFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()) }
    val months =
        remember(calendar.start, calendar.endInclusive) {
            buildList {
                var month = YearMonth.from(calendar.start)
                val lastMonth = YearMonth.from(calendar.endInclusive)
                while (!month.isAfter(lastMonth)) {
                    add(month)
                    month = month.plusMonths(1)
                }
            }
        }
    val byDate = remember(calendar.days) { calendar.days.associateBy { it.date } }
    val peakTime = (calendar.days.maxOfOrNull { it.timeListened } ?: 0L).coerceAtLeast(1L)
    var selectedDate by remember(calendar.days) { mutableStateOf<LocalDate?>(null) }

    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val accentColor = MaterialTheme.colorScheme.primary
    // Quartile shading, GitHub-style: four steps between "a little" and the range's best day.
    val levelColors =
        remember(emptyColor, accentColor) {
            listOf(
                emptyColor,
                accentColor.copy(alpha = 0.28f),
                accentColor.copy(alpha = 0.52f),
                accentColor.copy(alpha = 0.76f),
                accentColor,
            )
        }
    val labelStyle =
        MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        )
    val textMeasurer = rememberTextMeasurer()

    val rangeLabel =
        remember(calendar.start, calendar.endInclusive, monthFormatter, monthYearFormatter) {
            val startMonth = YearMonth.from(calendar.start)
            val endMonth = YearMonth.from(calendar.endInclusive)
            when {
                startMonth == endMonth -> monthYearFormatter.format(calendar.endInclusive)
                startMonth.year == endMonth.year ->
                    "${monthFormatter.format(calendar.start)} – ${monthYearFormatter.format(calendar.endInclusive)}"

                else ->
                    "${monthYearFormatter.format(calendar.start)} – ${monthYearFormatter.format(calendar.endInclusive)}"
            }
        }
    val activeDaysLabel =
        pluralStringResource(R.plurals.stats_calendar_active_days, calendar.activeDays, calendar.activeDays)
    val periodLabel =
        if (calendar.longestStreak > 1) {
            val streakLabel =
                pluralStringResource(R.plurals.stats_calendar_streak, calendar.longestStreak, calendar.longestStreak)
            "$activeDaysLabel · $streakLabel · $rangeLabel"
        } else {
            "$activeDaysLabel · $rangeLabel"
        }
    val insight =
        calendar.bestDay?.let { best ->
            stringResource(
                R.string.stats_calendar_best_day,
                "${dayFormatter.format(best.date)} · ${makeTimeString(best.timeListened)}",
            )
        } ?: stringResource(R.string.stats_calendar_no_history)

    ElevatedCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.elevatedCardColors(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.stats_listening_calendar),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                CalendarRangeChip(
                    selectedRange = selectedRange,
                    onRangeSelected = onRangeSelected,
                )
            }
            PatternChartMeta(
                insight = insight,
                change = null,
                periodLabel = periodLabel,
            )
            val pinned = selectedDate
            if (pinned != null) {
                val selected = byDate[pinned]
                Spacer(modifier = Modifier.height(8.dp))
                PatternTooltip(
                    text =
                        if (selected == null) {
                            stringResource(R.string.stats_calendar_tooltip_empty, dayFormatter.format(pinned))
                        } else {
                            stringResource(
                                R.string.stats_calendar_tooltip,
                                dayFormatter.format(selected.date),
                                makeTimeString(selected.timeListened),
                                pluralStringResource(R.plurals.n_time, selected.playCount, selected.playCount),
                            )
                        },
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            val weekFields = remember { WeekFields.of(Locale.getDefault()) }
            // A day-per-column grid can only ever be as wide as the longest month it shows, so a
            // window shorter than a year came out as a thin strip of tiny cells: 31 columns of
            // about 9dp, one row per month. Anything up to half a year is laid out the other way
            // round instead - a column per week, a row per weekday - which packs the same days
            // into half the columns and so roughly doubles the cell. A year keeps the month-row
            // grid: 53 week columns would come out smaller than the one it already has.
            val gridWeeks =
                remember(calendar.start, calendar.endInclusive, weekFields) {
                    val gridStart = calendar.start.with(weekFields.dayOfWeek(), 1)
                    val columns =
                        ((calendar.endInclusive.toEpochDay() - gridStart.toEpochDay()) / 7L).toInt() + 1
                    if (columns <= MAX_CALENDAR_WEEK_COLUMNS) gridStart to columns else null
                }
            if (gridWeeks != null) {
                val (gridStart, columns) = gridWeeks
                val weekdayLabels =
                    remember(weekFields) {
                        val locale = Locale.getDefault()
                        (0..6).map { index ->
                            weekFields.firstDayOfWeek
                                .plus(index.toLong())
                                .getDisplayName(JavaTextStyle.SHORT, locale)
                        }
                    }
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val labelWidth = 34.dp
                    val gap = 2.dp
                    val monthStrip = 18.dp
                    val available = (maxWidth - labelWidth).coerceAtLeast(1.dp)
                    val cellSize =
                        ((available - gap * (columns - 1)) / columns)
                            .coerceAtLeast(4.dp)
                            .coerceAtMost(MAX_CALENDAR_WEEK_CELL)
                    val step = cellSize + gap
                    val density = LocalDensity.current
                    val stepPx = with(density) { step.toPx() }
                    val monthStripPx = with(density) { monthStrip.toPx() }
                    Canvas(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(monthStrip + step * 7 - gap)
                                .pointerInput(calendar.days, gridStart, columns, cellSize) {
                                    detectTapGestures { offset ->
                                        val column =
                                            floor((offset.x - labelWidth.toPx()) / stepPx).toInt()
                                        val row =
                                            floor((offset.y - monthStripPx) / stepPx).toInt()
                                        val tapped =
                                            gridStart
                                                .plusDays((column * 7 + row).toLong())
                                                .takeIf {
                                                    column in 0 until columns &&
                                                        row in 0 until 7 &&
                                                        !it.isBefore(calendar.start) &&
                                                        !it.isAfter(calendar.endInclusive)
                                                }
                                        selectedDate =
                                            if (tapped == null || tapped == selectedDate) null else tapped
                                    }
                                },
                    ) {
                        val cellPx = Size(cellSize.toPx(), cellSize.toPx())
                        val corner = CornerRadius(cellSize.toPx() * 0.3f)
                        val labelWidthPx = labelWidth.toPx()
                        // Month names ride above the column their first day falls in, and take the
                        // year along when the window crosses into a new one.
                        months.forEach { month ->
                            val firstDay = month.atDay(1).coerceAtLeast(calendar.start)
                            val column = ((firstDay.toEpochDay() - gridStart.toEpochDay()) / 7L).toInt()
                            val label =
                                if (month.monthValue == 1) {
                                    monthYearFormatter.format(month)
                                } else {
                                    monthFormatter.format(month)
                                }
                            val measured = textMeasurer.measure(label, labelStyle)
                            drawText(
                                textLayoutResult = measured,
                                topLeft =
                                    Offset(
                                        x =
                                            (labelWidthPx + column * stepPx)
                                                .coerceIn(
                                                    0f,
                                                    (size.width - measured.size.width).coerceAtLeast(0f),
                                                ),
                                        y = 0f,
                                    ),
                            )
                        }
                        weekdayLabels.forEachIndexed { row, label ->
                            val measured = textMeasurer.measure(label, labelStyle)
                            drawText(
                                textLayoutResult = measured,
                                topLeft =
                                    Offset(
                                        x = (labelWidthPx - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                                        y =
                                            monthStripPx + row * stepPx +
                                                (cellSize.toPx() - measured.size.height) / 2f,
                                    ),
                            )
                        }
                        var date = calendar.start
                        while (!date.isAfter(calendar.endInclusive)) {
                            val offsetDays = (date.toEpochDay() - gridStart.toEpochDay()).toInt()
                            val x = labelWidthPx + (offsetDays / 7) * stepPx
                            val y = monthStripPx + (offsetDays % 7) * stepPx
                            val time = byDate[date]?.timeListened ?: 0L
                            drawRoundRect(
                                color = levelColors[calendarLevel(time, peakTime)],
                                topLeft = Offset(x, y),
                                size = cellPx,
                                cornerRadius = corner,
                            )
                            if (date == selectedDate) {
                                drawRoundRect(
                                    color = outlineColor,
                                    topLeft = Offset(x, y),
                                    size = cellPx,
                                    cornerRadius = corner,
                                    style = Stroke(width = 1.5.dp.toPx()),
                                )
                            }
                            date = date.plusDays(1)
                        }
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val labelWidth = 34.dp
                    val gap = 2.dp
                    val maxDays = 31
                    val available = (maxWidth - labelWidth).coerceAtLeast(1.dp)
                    val cellSize = ((available - gap * (maxDays - 1)) / maxDays).coerceAtLeast(4.dp)
                    Canvas(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(cellSize * months.size + gap * (months.size - 1).coerceAtLeast(0))
                                .pointerInput(calendar.days, months, cellSize) {
                                    detectTapGestures { offset ->
                                        val step = cellSize.toPx() + gap.toPx()
                                        val column = floor((offset.x - labelWidth.toPx()) / step).toInt()
                                        val row = floor(offset.y / step).toInt()
                                        val tapped =
                                            months
                                                .getOrNull(row)
                                                ?.takeIf { column in 0 until it.lengthOfMonth() }
                                                ?.atDay(column + 1)
                                                ?.takeIf {
                                                    !it.isBefore(calendar.start) && !it.isAfter(calendar.endInclusive)
                                                }
                                        selectedDate = if (tapped == null || tapped == selectedDate) null else tapped
                                    }
                                },
                    ) {
                        val step = cellSize.toPx() + gap.toPx()
                        val cellPx = Size(cellSize.toPx(), cellSize.toPx())
                        val corner = CornerRadius(cellSize.toPx() * 0.3f)
                        val labelWidthPx = labelWidth.toPx()
                        months.forEachIndexed { row, month ->
                            val y = row * step
                            for (day in 1..month.lengthOfMonth()) {
                                val date = month.atDay(day)
                                if (date.isBefore(calendar.start) || date.isAfter(calendar.endInclusive)) continue
                                val time = byDate[date]?.timeListened ?: 0L
                                val x = labelWidthPx + (day - 1) * step
                                drawRoundRect(
                                    color = levelColors[calendarLevel(time, peakTime)],
                                    topLeft = Offset(x, y),
                                    size = cellPx,
                                    cornerRadius = corner,
                                )
                                if (date == selectedDate) {
                                    drawRoundRect(
                                        color = outlineColor,
                                        topLeft = Offset(x, y),
                                        size = cellPx,
                                        cornerRadius = corner,
                                        style = Stroke(width = 1.5.dp.toPx()),
                                    )
                                }
                            }
                            val measured = textMeasurer.measure(monthFormatter.format(month), labelStyle)
                            drawText(
                                textLayoutResult = measured,
                                topLeft =
                                    Offset(
                                        x = (labelWidthPx - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                                        y = y + (cellSize.toPx() - measured.size.height) / 2f,
                                    ),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.stats_calendar_legend_less),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                levelColors.forEach { color ->
                    Box(
                        modifier =
                            Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color),
                    )
                }
                Text(
                    text = stringResource(R.string.stats_calendar_legend_more),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * One insight line per pattern chart: the change chip when there is a trustworthy one,
 * otherwise the plain insight text. The period caption rides along as a small subtitle.
 */
@Composable
private fun PatternChartMeta(
    insight: String,
    change: String?,
    periodLabel: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (change != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = change,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Text(
                text = insight,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = periodLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        )
    }
}

@Composable
private fun PatternTooltip(text: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Zero when the day has no plays, otherwise one of four shading steps against the peak day. */
private fun calendarLevel(
    timeListened: Long,
    peakTime: Long,
): Int {
    if (timeListened <= 0L) return 0
    val fraction = timeListened.toFloat() / peakTime.toFloat()
    return when {
        fraction >= 0.75f -> 4
        fraction >= 0.50f -> 3
        fraction >= 0.25f -> 2
        else -> 1
    }
}

private fun formatAverageListeningTime(durationMs: Long): String {
    if (durationMs <= 0L) return "0 min"
    val minutes = ((durationMs + 30_000L) / 60_000L).coerceAtLeast(1L)
    return when {
        minutes < 60L -> "$minutes min"
        minutes % 60L == 0L -> "${minutes / 60L} hr"
        else -> "${minutes / 60L} hr ${minutes % 60L} min"
    }
}

/** Per-occurrence baselines below this are too small for a percentage to mean anything. */
private const val MIN_RELIABLE_PERCENT_BASELINE_MS = 10 * 60_000L

/**
 * Compact change between two per-occurrence averages. Percentages are only shown when the
 * previous average passes a minimum baseline (~10 min per occurrence); tiny baselines get
 * an absolute delta instead, so "3 min → 11 min" never reads as a triumphant "+267%".
 * Returns null when there is nothing meaningful to say.
 */
private fun formatAverageChange(current: Long, previous: Long): String? {
    val delta = current - previous
    if (delta == 0L) return null
    val sign = if (delta > 0) "+" else "-"
    val percent =
        if (previous >= MIN_RELIABLE_PERCENT_BASELINE_MS) {
            (delta.toDouble() * 100.0 / previous).roundToInt()
        } else {
            0
        }
    return if (abs(percent) >= 1) {
        "$sign${abs(percent)}%"
    } else {
        "$sign${formatAverageListeningTime(abs(delta))}"
    }
}

enum class OptionStats { WEEKS, MONTHS, YEARS, CONTINUOUS }
