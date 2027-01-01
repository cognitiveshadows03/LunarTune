/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.ui.screens.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import dev.citali.lunartune.R
import dev.citali.lunartune.db.entities.Album
import dev.citali.lunartune.db.entities.Artist
import dev.citali.lunartune.recap.RecapMilestone
import dev.citali.lunartune.recap.RecapPeriod
import dev.citali.lunartune.ui.component.LocalMenuState
import dev.citali.lunartune.ui.menu.AlbumMenu
import dev.citali.lunartune.ui.menu.ArtistMenu
import dev.citali.lunartune.ui.screens.yearinmusic.RecapArtwork
import dev.citali.lunartune.ui.screens.yearinmusic.RecapChip
import dev.citali.lunartune.ui.screens.yearinmusic.RecapGlassButton
import dev.citali.lunartune.ui.screens.yearinmusic.RecapRing
import dev.citali.lunartune.ui.screens.yearinmusic.RecapScene
import dev.citali.lunartune.ui.screens.yearinmusic.RecapSceneBackdrop
import dev.citali.lunartune.ui.screens.yearinmusic.RecapScenes
import dev.citali.lunartune.ui.screens.yearinmusic.RecapSignature
import dev.citali.lunartune.ui.screens.yearinmusic.RecapTone
import dev.citali.lunartune.ui.screens.yearinmusic.RecapType
import dev.citali.lunartune.ui.screens.yearinmusic.compactThreshold
import dev.citali.lunartune.ui.screens.yearinmusic.formatCount
import dev.citali.lunartune.ui.screens.yearinmusic.ink
import dev.citali.lunartune.ui.screens.yearinmusic.listeningTimeLead
import dev.citali.lunartune.ui.screens.yearinmusic.secondaryInk
import dev.citali.lunartune.viewmodels.YearInMusicUiState
import dev.citali.lunartune.viewmodels.YearInMusicViewModel
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** The gutter the drill container paints; the hub uses it only for its loading frame. */
private val RecapHubBlack = Color(0xFF000000)

/**
 * One row of the hub's ranked lists, already resolved.
 *
 * The hub draws songs, artists and albums the same way, but only artists and albums have a
 * detail page and a long-press menu, so each row carries its own pre-bound gestures and the
 * list stays a dumb renderer.
 */
private data class RecapHubRow(
    val id: String,
    val title: String,
    val thumbnailUrl: String?,
    val meta: String,
    val circle: Boolean,
    val onClick: (() -> Unit)? = null,
    val onLongPress: (() -> Unit)? = null,
)

/**
 * The recap hub: the feature's front door.
 *
 * Everything the reel celebrates is here first, as a page the reader can browse — the period's
 * headline, its thresholds, the top three of each list, the year's months, the habits — and the
 * reel itself is one prominent door away. The page keeps the reel's pastel register (the cover's
 * own parchment) rather than the app's dark drill chrome, because it is the same feature at
 * rest, not a different one.
 *
 * The period lives entirely in the view model; the tabs change it and every number below
 * re-answers for the new scope.
 */
@Composable
fun RecapHubScreen(
    navController: NavController,
    initialYear: Int? = null,
    initialMonth: Int? = null,
    viewModel: YearInMusicViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialYear, initialMonth) {
        if (initialYear != null) {
            viewModel.selectPeriod(RecapPeriod(initialYear, initialMonth?.takeIf { it in 1..12 }))
        }
    }

    val content = uiState as? YearInMusicUiState.Content
    if (content == null) {
        Box(modifier = Modifier.fillMaxSize().background(RecapHubBlack))
        return
    }

    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    fun openArtistMenu(artist: Artist) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuState.show {
            ArtistMenu(
                originalArtist = artist,
                coroutineScope = coroutineScope,
                onDismiss = menuState::dismiss,
            )
        }
    }

    fun openAlbumMenu(album: Album) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuState.show {
            AlbumMenu(
                originalAlbum = album,
                navController = navController,
                onDismiss = menuState::dismiss,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(RecapHubBlack)) {
        RecapSceneBackdrop(
            scene = RecapScenes.Parchment,
            phase = 0.12f,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 32.dp),
        ) {
            // The hub's own chrome is one row — a landing page has a header, not a toolbar.
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RecapGlassButton(
                    icon = R.drawable.arrow_back,
                    label = stringResource(R.string.back_button_desc),
                    onClick = { navController.navigateUp() },
                    tone = RecapTone.LIGHT,
                )
            }

            RecapSignature(
                text = stringResource(R.string.app_name),
                tone = RecapTone.LIGHT,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(modifier = Modifier.height(18.dp))

            if (!content.hasData) {
                RecapHubEmpty(content = content, onSelectPeriod = viewModel::selectPeriod)
            } else {
                RecapHubContent(
                    content = content,
                    scene = RecapScenes.Parchment,
                    onSelectPeriod = viewModel::selectPeriod,
                    onOpenReel = {
                        val monthPart = content.period.month?.let { "&month=$it" } ?: ""
                        navController.navigate("year_in_music?year=${content.period.year}$monthPart")
                    },
                    onOpenArtist = { artist -> navController.navigate("artist/${artist.id}") },
                    onOpenAlbum = { album -> navController.navigate("album/${album.id}") },
                    onOpenArtistMenu = ::openArtistMenu,
                    onOpenAlbumMenu = ::openAlbumMenu,
                    onOpenCharts = { navController.navigate("stats") },
                )
            }
        }
    }
}

/** The quiet page: the period holds nothing, but the tabs still work, so the way out is up. */
@Composable
private fun RecapHubEmpty(
    content: YearInMusicUiState.Content,
    onSelectPeriod: (RecapPeriod) -> Unit,
) {
    val tone = RecapTone.LIGHT
    val ink = tone.ink()
    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        RecapHubPeriodTabs(content = content, onSelectPeriod = onSelectPeriod)
        Spacer(modifier = Modifier.height(48.dp))
        Text(
            text = stringResource(R.string.year_in_music_empty_title),
            style = RecapType.statement,
            color = ink,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text =
                if (content.period.month == null) {
                    stringResource(R.string.year_in_music_empty_subtitle, content.period.year)
                } else {
                    stringResource(
                        R.string.recap_empty_subtitle_month,
                        content.period.label(Locale.getDefault()),
                    )
                },
            style = RecapType.rowMeta.copy(fontSize = 16.sp, lineHeight = 22.sp),
            color = tone.secondaryInk(),
        )
    }
}

/** The full hub, top to bottom: tabs, reel door, statement, milestones, lists, months, habits. */
@Composable
private fun RecapHubContent(
    content: YearInMusicUiState.Content,
    scene: RecapScene,
    onSelectPeriod: (RecapPeriod) -> Unit,
    onOpenReel: () -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenArtistMenu: (Artist) -> Unit,
    onOpenAlbumMenu: (Album) -> Unit,
    onOpenCharts: () -> Unit,
) {
    val tone = RecapTone.LIGHT
    val ink = tone.ink()
    val period = content.period
    val habits = content.habits

    RecapHubPeriodTabs(content = content, onSelectPeriod = onSelectPeriod)
    Spacer(modifier = Modifier.height(24.dp))

    // The reel door: the hub's one loud element. Ink against the parchment, carrying the
    // period's own covers, because everything else here is figures and this is the invitation.
    val reelCovers =
        remember(content.topArtists, content.topSongsStats, content.topAlbums) {
            (content.topArtists.map { it.thumbnailUrl } +
                content.topSongsStats.map { it.thumbnailUrl } +
                content.topAlbums.map { it.thumbnailUrl })
                .filterNot { it.isNullOrBlank() }
                .distinct()
                .take(3)
        }
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .shadow(elevation = 18.dp, shape = RoundedCornerShape(24.dp), clip = false)
                .clip(RoundedCornerShape(24.dp))
                .background(ink)
                .clickable(onClick = onOpenReel)
                .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.recap_hub_reel_eyebrow),
                    style = RecapType.eyebrow.copy(fontSize = 11.sp),
                    color = scene.base[0].copy(alpha = 0.72f),
                )
                Text(
                    text = stringResource(R.string.recap_hub_reel_cta, period.label(Locale.getDefault())),
                    style = RecapType.title.copy(fontSize = 24.sp, lineHeight = 29.sp),
                    fontWeight = FontWeight.Bold,
                    color = scene.base[0],
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                reelCovers.forEach { artwork ->
                    RecapArtwork(
                        artwork = artwork,
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(10.dp),
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(28.dp))

    // The period's headline, as a sentence rather than a card.
    RecapHubSectionTitle(stringResource(R.string.recap_hub_listening_title))
    Text(
        text = listeningTimeLead(content.totalListeningTime),
        style = RecapType.statementLarge.copy(fontSize = 52.sp, lineHeight = 56.sp, letterSpacing = (-2).sp),
        fontWeight = FontWeight.Black,
        color = ink,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
    )
    Text(
        text =
            stringResource(
                R.string.recap_hub_listening_meta,
                formatCount(content.totalSongsPlayed),
                formatCount(content.totalTracks),
                formatCount(habits.activeDays.toLong()),
            ),
        style = RecapType.rowMeta.copy(fontSize = 15.sp, lineHeight = 20.sp),
        color = tone.secondaryInk(),
        modifier = Modifier.padding(horizontal = 24.dp),
    )
    Spacer(modifier = Modifier.height(28.dp))

    // Thresholds: the row of rings, reached ones dated, the rest showing how far the period got.
    if (habits.milestones.any { it.reachedOn != null }) {
        RecapHubSectionTitle(stringResource(R.string.recap_milestones_title))
        Spacer(modifier = Modifier.height(12.dp))
        RecapHubMilestonesRow(milestones = habits.milestones)
        Spacer(modifier = Modifier.height(28.dp))
    }

    val context = LocalContext.current
    val songMeta: (dev.citali.lunartune.db.entities.SongWithStats) -> String = { song ->
        context.resources.getQuantityString(
            R.plurals.recap_plays_value,
            song.songCountListened,
            formatCount(song.songCountListened.toLong()),
        )
    }
    RecapHubTopList(
        title = stringResource(R.string.top_artists),
        rows =
            content.topArtists.take(3).map { artist ->
                RecapHubRow(
                    id = artist.id,
                    title = artist.title,
                    thumbnailUrl = artist.thumbnailUrl,
                    meta = listeningTimeLead(artist.timeListened?.toLong() ?: 0L),
                    circle = true,
                    onClick = { onOpenArtist(artist) },
                    onLongPress = { onOpenArtistMenu(artist) },
                )
            },
    )
    RecapHubTopList(
        title = stringResource(R.string.top_songs),
        rows =
            content.topSongsStats.take(3).map { song ->
                RecapHubRow(
                    id = song.id,
                    title = song.title,
                    thumbnailUrl = song.thumbnailUrl,
                    meta = songMeta(song),
                    circle = false,
                )
            },
    )
    RecapHubTopList(
        title = stringResource(R.string.albums),
        rows =
            content.topAlbums.take(3).map { album ->
                RecapHubRow(
                    id = album.id,
                    title = album.title,
                    thumbnailUrl = album.thumbnailUrl,
                    meta = listeningTimeLead(album.timeListened?.toLong() ?: 0L),
                    circle = false,
                    onClick = { onOpenAlbum(album) },
                    onLongPress = { onOpenAlbumMenu(album) },
                )
            },
    )
    Spacer(modifier = Modifier.height(28.dp))

    // The year's months: the shelf answers for the whole year even while a month is selected,
    // so the shape of the year stays legible from inside any of its months.
    RecapHubSectionTitle(stringResource(R.string.recap_hub_months_title))
    Spacer(modifier = Modifier.height(12.dp))
    RecapHubMonthsShelf(content = content, onSelectPeriod = onSelectPeriod)
    Spacer(modifier = Modifier.height(28.dp))

    // Habits, as chips — the reel's rings page compressed to the facts a skim can carry.
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RecapChip(
            text = stringResource(R.string.recap_hub_habit_days, formatCount(habits.activeDays.toLong())),
            tone = tone,
        )
        habits.favouriteWeekday?.let {
            RecapChip(
                text =
                    stringResource(
                        R.string.recap_hub_habit_weekday,
                        DayOfWeek.of(it).getDisplayName(TextStyle.FULL, Locale.getDefault()),
                    ),
                tone = tone,
            )
        }
        habits.favouriteHour?.let {
            RecapChip(
                text =
                    stringResource(
                        R.string.recap_hub_habit_hour,
                        DateTimeFormatter.ofPattern("h a", Locale.getDefault()).format(LocalTime.of(it, 0)),
                    ),
                tone = tone,
            )
        }
    }
    Spacer(modifier = Modifier.height(28.dp))

    // Charts are where the skimming ends and the digging begins; the hub hands the reader off.
    Text(
        text = stringResource(R.string.recap_hub_charts_footer),
        style = RecapType.rowMeta.copy(fontSize = 15.sp),
        fontWeight = FontWeight.SemiBold,
        color = ink.copy(alpha = 0.8f),
        modifier =
            Modifier
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenCharts)
                .padding(vertical = 6.dp),
    )
}

/** The tracked all-caps label each hub section opens with, at the page's own margins. */
@Composable
private fun RecapHubSectionTitle(text: String) {
    Text(
        text = text,
        style = RecapType.eyebrow,
        color = RecapTone.LIGHT.secondaryInk(),
        modifier = Modifier.padding(horizontal = 24.dp),
    )
}

/** Years across, then Year + the twelve months; idle months are labels, not buttons. */
@Composable
private fun RecapHubPeriodTabs(
    content: YearInMusicUiState.Content,
    onSelectPeriod: (RecapPeriod) -> Unit = {},
) {
    val tone = RecapTone.LIGHT
    val ink = tone.ink()
    val locale = Locale.getDefault()
    val front = RecapScenes.Parchment.base[0]

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
    ) {
        items(content.availableYears, key = { it }) { year ->
            val selected = year == content.period.year
            Text(
                text = year.toString(),
                style = RecapType.rowTitle.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Bold,
                color = if (selected) front else ink.copy(alpha = 0.75f),
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) ink else ink.copy(alpha = 0.10f))
                        .clickable(enabled = !selected) { onSelectPeriod(RecapPeriod(year, null)) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    val tabs = remember { buildList { add(null); (1..12).forEach(::add) } }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
    ) {
        items(tabs, key = { it ?: 0 }) { month ->
            val selected = month == content.period.month
            val available =
                month == null || content.monthMilliseconds.getOrNull(month - 1)?.let { it > 0L } == true
            val label =
                month?.let { Month.of(it).getDisplayName(TextStyle.SHORT, locale) }
                    ?: stringResource(R.string.recap_hub_tab_year)
            Text(
                text = label,
                style = RecapType.caption.copy(fontSize = 12.sp),
                fontWeight = FontWeight.SemiBold,
                color =
                    when {
                        selected -> front
                        available -> ink.copy(alpha = 0.75f)
                        else -> ink.copy(alpha = 0.32f)
                    },
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            when {
                                selected -> ink
                                available -> ink.copy(alpha = 0.10f)
                                else -> ink.copy(alpha = 0.05f)
                            },
                        ).clickable(enabled = available && !selected) {
                            onSelectPeriod(RecapPeriod(content.period.year, month))
                        }.padding(horizontal = 13.dp, vertical = 8.dp),
            )
        }
    }
}

/** The threshold row, exactly the reel's ladder: full rings dated, the rest dimmed to progress. */
@Composable
private fun RecapHubMilestonesRow(
    milestones: List<RecapMilestone>,
) {
    val locale = Locale.getDefault()
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
    ) {
        items(milestones, key = { it.thresholdMinutes }) { milestone ->
            val reached = milestone.reachedOn != null
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.alpha(if (reached) 1f else 0.45f),
            ) {
                RecapRing(
                    fraction = milestone.progress,
                    label = compactThreshold(milestone.thresholdMinutes),
                    sublabel = null,
                    ringSize = 58.dp,
                    strokeWidth = 6.dp,
                    tone = RecapTone.LIGHT,
                )
                Text(
                    text =
                        milestone.reachedOn?.format(dateFormatter)
                            ?: "${(milestone.progress * 100).roundToInt()}%",
                    style = RecapType.caption.copy(fontSize = 11.sp),
                    color = RecapTone.LIGHT.secondaryInk(),
                )
            }
        }
    }
}

/**
 * One ranked section of three. Rows open their detail page on tap where a page exists, and the
 * artist and album rows keep the long-press menus the reel uses, so the hub answers the same
 * gestures with the same sheets.
 */
@Composable
private fun RecapHubTopList(
    title: String,
    rows: List<RecapHubRow>,
) {
    if (rows.isEmpty()) return
    val tone = RecapTone.LIGHT
    val ink = tone.ink()
    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        Text(
            text = title.uppercase(),
            style = RecapType.eyebrow.copy(fontSize = 12.sp),
            color = tone.secondaryInk(),
        )
        Spacer(modifier = Modifier.height(10.dp))
        rows.forEachIndexed { index, row ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .pointerInput(row.id) {
                            detectTapGestures(
                                onTap = { row.onClick?.invoke() },
                                onLongPress = { row.onLongPress?.invoke() },
                            )
                        }.padding(vertical = 8.dp),
            ) {
                Text(
                    text = "${index + 1}",
                    style = RecapType.rank,
                    color = ink.copy(alpha = 0.55f),
                    modifier = Modifier.width(22.dp),
                )
                RecapArtwork(
                    artwork = row.thumbnailUrl,
                    modifier = Modifier.size(44.dp),
                    shape = if (row.circle) CircleShape else RoundedCornerShape(8.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.title,
                        style = RecapType.rowTitle,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = row.meta,
                        style = RecapType.rowMeta,
                        color = tone.secondaryInk(),
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(22.dp))
}

/** Twelve selectable tiles; the tile of the period on screen is inverted. */
@Composable
private fun RecapHubMonthsShelf(
    content: YearInMusicUiState.Content,
    onSelectPeriod: (RecapPeriod) -> Unit,
) {
    val tone = RecapTone.LIGHT
    val ink = tone.ink()
    val locale = Locale.getDefault()
    val front = RecapScenes.Parchment.base[0]
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
    ) {
        items((1..12).toList(), key = { it }) { month ->
            val milliseconds = content.monthMilliseconds.getOrNull(month - 1) ?: 0L
            val selected = month == content.period.month
            val artist = content.monthTopArtists.getOrNull(month - 1)
            val caption =
                when {
                    artist != null -> artist.artistName
                    milliseconds <= 0L -> stringResource(R.string.recap_hub_month_idle)
                    else -> ""
                }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier =
                    Modifier
                        .width(78.dp)
                        .height(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) ink else ink.copy(alpha = 0.08f))
                        .clickable(enabled = milliseconds > 0L && !selected) {
                            onSelectPeriod(RecapPeriod(content.period.year, month))
                        }.padding(8.dp),
            ) {
                Text(
                    text = Month.of(month).getDisplayName(TextStyle.SHORT, locale).uppercase(locale),
                    style = RecapType.caption.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) front else ink.copy(alpha = 0.62f),
                )
                Text(
                    text = caption,
                    style = RecapType.caption.copy(fontSize = 10.sp, lineHeight = 12.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) front.copy(alpha = 0.85f) else ink.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 3.dp),
                )
                Text(
                    text = formatCount(milliseconds / 60_000L),
                    style = RecapType.caption.copy(fontSize = 12.sp),
                    fontWeight = FontWeight.Bold,
                    color = if (selected) front else ink.copy(alpha = 0.9f),
                )
            }
        }
    }
}
