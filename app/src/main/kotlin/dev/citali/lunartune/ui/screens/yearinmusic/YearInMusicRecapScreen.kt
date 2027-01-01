/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.ui.screens.yearinmusic

import android.content.Intent
import android.os.Build
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.citali.lunartune.LocalPlayerAwareWindowInsets
import dev.citali.lunartune.R
import dev.citali.lunartune.constants.DisableAnimationsKey
import dev.citali.lunartune.constants.DisableBlurKey
import dev.citali.lunartune.db.entities.Album
import dev.citali.lunartune.db.entities.Artist
import dev.citali.lunartune.ui.component.FrostedFallbackAlpha
import dev.citali.lunartune.ui.component.LocalMenuState
import dev.citali.lunartune.ui.component.frostedTopMenuStyle
import dev.citali.lunartune.ui.menu.AlbumMenu
import dev.citali.lunartune.ui.menu.ArtistMenu
import dev.citali.lunartune.utils.ComposeToImage
import dev.citali.lunartune.utils.rememberPreference
import dev.citali.lunartune.recap.RecapPeriod
import dev.citali.lunartune.viewmodels.YearInMusicUiState
import dev.citali.lunartune.viewmodels.YearInMusicViewModel
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/** How long one card stays on screen when the reel plays itself. */
private const val CardDurationMs = 6_500L

/** Width of the "go back" tap zone, as a fraction of the card, matching the story convention. */
private const val BackZoneFraction = 1f / 3f

private val GutterBlack = Color(0xFF000000)
private val CardCorner = RoundedCornerShape(26.dp)

@Composable
fun YearInMusicScreen(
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
        Box(modifier = Modifier.fillMaxSize().background(GutterBlack))
        return
    }
    YearInMusicRecapScreen(
        navController = navController,
        content = content,
        onSelectPeriod = viewModel::selectPeriod,
    )
}

@Composable
private fun YearInMusicRecapScreen(
    navController: NavController,
    content: YearInMusicUiState.Content,
    onSelectPeriod: (RecapPeriod) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val (disableBlur) = rememberPreference(DisableBlurKey, false)
    val (disableAnimations) = rememberPreference(DisableAnimationsKey, false)
    val scaleFactor = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val motionEnabled = !disableAnimations && scaleFactor > 0f

    val cards = rememberYearInMusicCards(content)
    val pagerState = rememberPagerState(pageCount = { cards.size })

    var isGeneratingImage by remember { mutableStateOf(false) }
    var isShareCaptureMode by remember { mutableStateOf(false) }
    var currentCardBounds by remember { mutableStateOf<Rect?>(null) }
    var showPeriodPicker by rememberSaveable { mutableStateOf(false) }

    // The share pill is a sheet of glass over the page it rests on, so the pager has to be a
    // blur source for it. The source costs a texture pass per frame, so it is wired up only while
    // the frost can actually run: never during the export pass, where the button is not on screen
    // and the card must be captured without a haze layer under it.
    val hazeState = rememberHazeState()
    val canFrostShare =
        content.hasData && !isShareCaptureMode && !disableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    LaunchedEffect(content.period) { pagerState.scrollToPage(0) }

    Box(modifier = Modifier.fillMaxSize().background(GutterBlack)) {
        if (!disableBlur && !isShareCaptureMode) {
            RecapAmbientBackdrop(modifier = Modifier.fillMaxSize())
        }

        RecapCardPager(
            cards = cards,
            motionEnabled = motionEnabled,
            pagerState = pagerState,
            isShareCaptureMode = isShareCaptureMode,
            onCardBoundsChanged = { currentCardBounds = it },
            onTopArtistLongClick = { artist ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuState.show {
                    ArtistMenu(
                        originalArtist = artist,
                        coroutineScope = coroutineScope,
                        onDismiss = menuState::dismiss,
                    )
                }
            },
            onTopAlbumLongClick = { album ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuState.show {
                    AlbumMenu(
                        originalAlbum = album,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                    )
                }
            },
            onBack = { navController.navigateUp() },
            periodLabel = content.period.label(Locale.getDefault()),
            onOpenPeriodPicker = { showPeriodPicker = true },
            onSelectMonth = { month -> onSelectPeriod(RecapPeriod(content.selectedYear, month)) },
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(if (canFrostShare) Modifier.hazeSource(hazeState) else Modifier),
        )

        if (content.hasData && !isShareCaptureMode) {
            Box(modifier = Modifier.align(Alignment.BottomEnd)) {
                if (showPeriodPicker) {
                    RecapPeriodPickerDialog(
                        period = content.period,
                        availableYears = content.availableYears,
                        monthMilliseconds = content.monthMilliseconds,
                        onSelectPeriod = {
                            onSelectPeriod(it)
                            showPeriodPicker = false
                        },
                        onDismiss = { showPeriodPicker = false },
                    )
                }
                RecapShareButton(
                    isGenerating = isGeneratingImage,
                    hazeState = if (canFrostShare) hazeState else null,
                    onClick = {
                        if (isGeneratingImage) return@RecapShareButton
                        isGeneratingImage = true
                        coroutineScope.launch {
                            try {
                                isShareCaptureMode = true
                                awaitNextPreDraw(view)
                                awaitNextPreDraw(view)

                                val raw =
                                    ComposeToImage.captureViewBitmap(
                                        view = view,
                                        // Same as the page now: the card is the whole
                                        // picture, so there is no gutter to paint black.
                                        backgroundColor = GutterBlack.toArgb(),
                                    )
                                val bounds = currentCardBounds
                                val cardBitmap =
                                    if (bounds != null && bounds.width > 0f && bounds.height > 0f) {
                                        ComposeToImage.cropBitmap(
                                            source = raw,
                                            left = bounds.left.toInt().coerceAtLeast(0),
                                            top = bounds.top.toInt().coerceAtLeast(0),
                                            width = bounds.width.toInt().coerceAtLeast(1),
                                            height = bounds.height.toInt().coerceAtLeast(1),
                                        )
                                    } else {
                                        raw
                                    }
                                // Scaled to a consistent width, at whatever height that
                                // gives. Fitting the card into a fixed 9:16 frame padded
                                // it with black bars down the sides, because the card is
                                // narrower than that frame on most phones. Cropping to
                                // 9:16 instead would have fixed the bars by cutting 13%
                                // off the top and bottom on a 20:9 phone — which is where
                                // the wordmark sits.
                                //
                                // The card's own shape is the right answer: it is a
                                // full-bleed story panel, and whatever the device gave it
                                // is what the reader was looking at. Width is normalised
                                // so every export is the same size across devices.
                                val exportWidth = 1080
                                val exportHeight =
                                    (cardBitmap.height.toFloat() * exportWidth / cardBitmap.width)
                                        .roundToInt()
                                        .coerceAtLeast(1)
                                val fitted =
                                    ComposeToImage.fitBitmap(
                                        source = cardBitmap,
                                        targetWidth = exportWidth,
                                        targetHeight = exportHeight,
                                        backgroundColor = GutterBlack.toArgb(),
                                    )
                                val uri =
                                    ComposeToImage.saveBitmapAsFile(
                                        context = context,
                                        bitmap = fitted,
                                        fileName =
                                            "LunarTune_YearInMusic_${content.selectedYear}" +
                                                (content.period.month?.let { "_%02d".format(it) } ?: "") +
                                                "_${pagerState.currentPage + 1}",
                                    )
                                val shareIntent =
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, context.getString(R.string.share_summary)),
                                )
                            } finally {
                                isShareCaptureMode = false
                                isGeneratingImage = false
                            }
                        }
                    },
                    modifier =
                        Modifier
                            .windowInsetsPadding(
                                LocalPlayerAwareWindowInsets.current.only(
                                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                                ),
                            ).padding(end = 16.dp, bottom = 16.dp)
                            .widthIn(max = 178.dp),
                )
            }
        }
    }
}

/**
 * Soft warm wash behind the gutter, so the rounded card has something to sit on.
 *
 * The cards are all high-key now, and a near-black gutter around a cream card reads as a hard
 * black frame. The wash is warm and mid-toned, dark enough that the card's rounded corners are
 * clearly its own edge and light enough that it does not fight the page inside them.
 */
@Composable
private fun RecapAmbientBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier.background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF6B4A2E).copy(alpha = 0.55f), Color(0xFF2A2320), Color(0xFF161210)),
                    radius = 1_400f,
                ),
            ),
    )
}

// ---------------------------------------------------------------------------------------------
// Card list
// ---------------------------------------------------------------------------------------------

@Composable
private fun rememberYearInMusicCards(content: YearInMusicUiState.Content): List<YearInMusicRecapCard> =
    remember(
        content.period,
        content.hasData,
        content.totalListeningTime,
        content.totalSongsPlayed,
        content.totalTracks,
        content.habits,
        content.monthMilliseconds,
        content.monthTopArtists,
        content.topSongsStats,
        content.topArtists,
        content.topAlbums,
        content.firstPlayedOn,
        content.sinceTracks,
    ) {
        val year = content.selectedYear
        val month = content.period.month
        // The arc's gate is the period's own first day: a first play inside the period means
        // the period has no "since" to speak of, year or month alike.
        val periodStart = LocalDate.of(year, month ?: 1, 1)
        if (!content.hasData) {
            listOf(YearInMusicRecapCard.Empty(year, month))
        } else {
            buildList {
                add(
                    YearInMusicRecapCard.Intro(
                        year = year,
                        month = month,
                        totalListeningTime = content.totalListeningTime,
                        totalSongsPlayed = content.totalSongsPlayed,
                    ),
                )
                add(
                    YearInMusicRecapCard.Totals(
                        totalListeningTime = content.totalListeningTime,
                        totalSongsPlayed = content.totalSongsPlayed,
                        tracks = content.totalTracks,
                        floating = floatingArtwork(content),
                    ),
                )
                // Thresholds only earn a page once one has actually been crossed; a quiet
                // year gets no celebration of lines it missed.
                if (content.habits.milestones.any { it.reachedOn != null }) {
                    add(YearInMusicRecapCard.Milestones(milestones = content.habits.milestones))
                }
                if (content.topSongsStats.isNotEmpty()) {
                    add(YearInMusicRecapCard.TopSongs(songs = content.topSongsStats.take(5)))
                    content.topSongsStats.firstOrNull()?.let { song ->
                        add(YearInMusicRecapCard.TrackHero(song = song))
                    }
                }
                if (content.topArtists.isNotEmpty()) {
                    add(YearInMusicRecapCard.TopArtists(artists = content.topArtists.take(5)))
                }
                if (content.topAlbums.isNotEmpty()) {
                    add(YearInMusicRecapCard.TopAlbums(albums = content.topAlbums.take(5)))
                }
                // The wall is the year's shape, so a month reel has no page for it — the
                // reader is standing inside one of its tiles already.
                if (month == null) {
                    add(
                        YearInMusicRecapCard.Months(
                            year = year,
                            monthMilliseconds = content.monthMilliseconds,
                            monthTopArtists = content.monthTopArtists,
                        ),
                    )
                }
                if (content.habits.activeDays > 0) {
                    add(YearInMusicRecapCard.Habits(habits = content.habits))
                }
                // Un-parked: the engine hands the finished streak over, and the page states it
                // as figure and window — the one claim a reader will check against a calendar.
                content.longestStreak?.let { streak ->
                    add(
                        YearInMusicRecapCard.LongestStreak(
                            days = streak.days,
                            startDay = streak.start.toString(),
                            endDay = streak.end.toString(),
                        ),
                    )
                }
                // The arc page only exists when there is one: a period that contains the very
                // first play has no "since" to speak of.
                val firstPlayed = content.firstPlayedOn
                if (firstPlayed != null && firstPlayed.isBefore(periodStart) && content.sinceTracks > 0) {
                    add(YearInMusicRecapCard.Since(firstPlayedOn = firstPlayed, tracks = content.sinceTracks))
                }
                // The closing block paints the year as its numeral, which only a year period can
                // answer for; a month reel closes on the arc instead.
                if (month == null) {
                    add(
                        YearInMusicRecapCard.Summary(
                            year = year,
                            totalListeningTime = content.totalListeningTime,
                            totalSongsPlayed = content.totalSongsPlayed,
                            activeDays = content.activeDays,
                            topSongs = content.topSongsStats,
                            topArtists = content.topArtists,
                            topAlbums = content.topAlbums,
                        ),
                    )
                }
            }
        }
    }

/**
 * Artwork that drifts behind the totals sentence.
 *
 * Drawn from the year's own standings — artists as circles, songs and albums as squares — and
 * interleaved so no two of the same kind sit side by side. Anything without cover art is skipped
 * rather than leaving a grey placeholder floating across the page.
 */
private fun floatingArtwork(content: YearInMusicUiState.Content): List<RecapFloatingArt> {
    fun collect(artwork: List<String?>, kind: RecapArtKind) =
        artwork.filterNot { it.isNullOrBlank() }.map { RecapFloatingArt(artwork = it, kind = kind) }

    val songs = collect(content.topSongsStats.map { it.thumbnailUrl }, RecapArtKind.SONG)
    val albums = collect(content.topAlbums.map { it.thumbnailUrl }, RecapArtKind.ALBUM)
    val artists = collect(content.topArtists.map { it.thumbnailUrl }, RecapArtKind.ARTIST)

    // Songs and albums share the left curtain, artists take the right. Interleave the two
    // square lists so a 5-song year and a 1-album year still produce an alternating strip.
    val squares = mutableListOf<RecapFloatingArt>()
    for (index in 0 until maxOf(songs.size, albums.size)) {
        songs.getOrNull(index)?.let(squares::add)
        albums.getOrNull(index)?.let(squares::add)
    }
    return (squares.distinctBy { it.artwork } + artists.distinctBy { it.artwork }).take(14)
}

// ---------------------------------------------------------------------------------------------
// Pager and story clock
// ---------------------------------------------------------------------------------------------

@Composable
private fun RecapCardPager(
    cards: List<YearInMusicRecapCard>,
    motionEnabled: Boolean,
    pagerState: androidx.compose.foundation.pager.PagerState,
    isShareCaptureMode: Boolean,
    onCardBoundsChanged: (Rect) -> Unit,
    onTopArtistLongClick: (Artist) -> Unit,
    onTopAlbumLongClick: (Album) -> Unit,
    onBack: () -> Unit,
    periodLabel: String,
    onOpenPeriodPicker: () -> Unit,
    onSelectMonth: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var storyIndex by rememberSaveable { mutableStateOf(0) }
    var paused by rememberSaveable { mutableStateOf(false) }
    var storyElapsed by rememberSaveable { mutableStateOf(0L) }
    // Progress lives in a state holder that only the segment row reads, so a frame tick never
    // recomposes a whole card.
    val progress = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(cards.size) {
        if (storyIndex !in cards.indices) storyIndex = cards.lastIndex.coerceAtLeast(0)
    }

    // Keep the pager on the story's card. Keyed only on the index, so segment progress updates
    // can never interrupt a scroll.
    LaunchedEffect(storyIndex, cards.size) {
        if (cards.isNotEmpty()) pagerState.animateScrollToPage(storyIndex)
    }

    // Story clock: runs while the reel is allowed to play. Pausing freezes the current segment
    // where it is, and resuming picks it up from that point.
    LaunchedEffect(storyIndex, paused, isShareCaptureMode, cards.size) {
        progress.floatValue = (storyElapsed.toFloat() / CardDurationMs).coerceIn(0f, 1f)
        val card = cards.getOrNull(storyIndex) ?: return@LaunchedEffect
        if (paused || isShareCaptureMode) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (storyElapsed < CardDurationMs) {
            val now = withFrameNanos { it }
            storyElapsed = (storyElapsed + (now - last) / 1_000_000L).coerceAtMost(CardDurationMs)
            last = now
            progress.floatValue = (storyElapsed.toFloat() / CardDurationMs).coerceIn(0f, 1f)
        }
        if (storyIndex < cards.lastIndex) {
            storyIndex += 1
            storyElapsed = 0L
        } else if (cards.size > 1) {
            // The reel ends when the closing card's segment does. There is nowhere further to
            // go, so instead of idling on the last frame with a full bar, it lets the screen go
            // the way the close button would. The lone empty-state card is exempt: it is not a
            // reel, and closing it out from under the reader would only be rude.
            onBack()
        }
    }

    val goTo: (Int) -> Unit = { target ->
        if (target in cards.indices) {
            storyIndex = target
            storyElapsed = 0L
        }
    }

    HorizontalPager(
        state = pagerState,
        key = { index -> cards.getOrNull(index)?.id ?: "stale_year_in_music_page_$index" },
        userScrollEnabled = false,
        modifier = modifier,
    ) { page ->
        val card = cards.getOrNull(page) ?: run {
            Box(modifier = Modifier.fillMaxSize())
            return@HorizontalPager
        }
        val scene = RecapScenes.forCard(card)
        val tone = scene.tone
        val isCurrent = page == storyIndex
        val layoutDirection = LocalLayoutDirection.current

        // Entrance clock: restarts every time this card becomes the active one.
        var cardElapsed by remember(card.id) { mutableLongStateOf(0L) }
        LaunchedEffect(card.id, isCurrent) {
            if (!isCurrent) return@LaunchedEffect
            cardElapsed = 0L
            val started = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                cardElapsed = (now - started) / 1_000_000L
                if (cardElapsed > 12_000L) break
            }
        }
        val motion: () -> Long = { if (motionEnabled) cardElapsed else 12_000L }

        // No capture-time padding any more. It existed so the cropped card would not
        // sit flush against the bitmap edge, but with the export now framed by the
        // card itself that padding only reintroduced a black band top and bottom —
        // the same bars, moved from the sides.
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val distance =
                                (pagerState.currentPage - page + pagerState.currentPageOffsetFraction).absoluteValue
                            val transition = distance.coerceIn(0f, 1f)
                            alpha = 1f - transition * 0.3f
                            scaleX = 1f - transition * 0.02f
                            scaleY = 1f - transition * 0.02f
                        }.clip(CardCorner)
                        .background(GutterBlack)
                        .onGloballyPositioned { coordinates ->
                            if (page == pagerState.currentPage) onCardBoundsChanged(coordinates.boundsInRoot())
                        }.pointerInput(card.id, isCurrent, isShareCaptureMode, layoutDirection) {
                            // A parent-level tap detector only fires when nothing above consumed the
                            // press, so buttons and the artwork's own long-press menu keep priority.
                            detectTapGestures { offset ->
                                if (isShareCaptureMode || !isCurrent) return@detectTapGestures
                                // Go back from anywhere, but only forward on pages that say a
                                // tap should advance; the top-track page keeps its own taps.
                                //
                                // The back zone is the leading third of the card, so in RTL the
                                // threshold has to be measured from the right edge instead.
                                val inBackZone =
                                    if (layoutDirection == LayoutDirection.Rtl) {
                                        offset.x > size.width * (1f - BackZoneFraction)
                                    } else {
                                        offset.x < size.width * BackZoneFraction
                                    }
                                if (inBackZone) {
                                    if (storyIndex > 0) goTo(storyIndex - 1)
                                } else if (card.tapAdvances && storyIndex < cards.lastIndex) {
                                    goTo(storyIndex + 1)
                                }
                            }
                        },
            ) {
                RecapCardPage(
                    card = card,
                    scene = scene,
                    tone = tone,
                    motion = motion,
                    motionEnabled = motionEnabled,
                    paused = paused,
                    isCurrent = isCurrent,
                    applySafeContentInsets = true,
                    progress = { progress.floatValue },
                    pageIndex = page,
                    pageCount = cards.size,
                    periodLabel = periodLabel,
                    onOpenPeriodPicker = onOpenPeriodPicker,
                    onSelectMonth = onSelectMonth,
                    onBack = onBack,
                    onTogglePause = { paused = !paused },
                    shareCaptureMode = isShareCaptureMode,
                    onTopArtistLongClick = onTopArtistLongClick,
                    onTopAlbumLongClick = onTopAlbumLongClick,
                )
            }
        }
    }
}

@Composable
private fun RecapCardPage(
    card: YearInMusicRecapCard,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    motionEnabled: Boolean,
    paused: Boolean,
    isCurrent: Boolean,
    applySafeContentInsets: Boolean,
    progress: () -> Float,
    pageIndex: Int,
    pageCount: Int,
    periodLabel: String,
    onOpenPeriodPicker: () -> Unit,
    onSelectMonth: (Int) -> Unit,
    onBack: () -> Unit,
    onTogglePause: () -> Unit,
    shareCaptureMode: Boolean,
    onTopArtistLongClick: (Artist) -> Unit,
    onTopAlbumLongClick: (Album) -> Unit,
) {
    val ambientFlow =
        if (motionEnabled) {
            rememberInfiniteTransition(label = "recap_ambient").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 26_000, easing = LinearEasing),
                    ),
                label = "recap_ambient_phase",
            )
        } else {
            remember { mutableStateOf(0.12f) }
        }

    Box(modifier = Modifier.fillMaxSize()) {
        RecapSceneBackdrop(
            scene = scene,
            phase = ambientFlow.value,
            modifier = Modifier.fillMaxSize(),
        )

        when (card) {
            is YearInMusicRecapCard.Empty ->
                EmptyRecapCard(card, tone, motion, applySafeContentInsets)

            is YearInMusicRecapCard.Intro ->
                IntroRecapCard(card, tone, motion, applySafeContentInsets)

            is YearInMusicRecapCard.Totals ->
                TotalsRecapCard(card, scene, tone, motion, applySafeContentInsets)

            is YearInMusicRecapCard.LongestStreak ->
                LongestStreakRecapCard(card, scene, tone, motion, applySafeContentInsets)

            is YearInMusicRecapCard.Milestones ->
                MilestonesRecapCard(card, scene, tone, motion, applySafeContentInsets)

            is YearInMusicRecapCard.TrackHero ->
                TrackHeroRecapCard(card, scene, tone, motion, applySafeContentInsets)

            is YearInMusicRecapCard.TopSongs ->
                TopSongsRecapCard(card, scene, tone, motion, applySafeContentInsets)

            is YearInMusicRecapCard.TopArtists ->
                TopArtistsRecapCard(card, scene, tone, motion, applySafeContentInsets, onTopArtistLongClick)

            is YearInMusicRecapCard.TopAlbums ->
                TopAlbumsRecapCard(card, scene, tone, motion, applySafeContentInsets, onTopAlbumLongClick)

            is YearInMusicRecapCard.Months ->
                MonthsRecapCard(
                    card,
                    scene,
                    tone,
                    motion,
                    applySafeContentInsets,
                    onSelectMonth = onSelectMonth,
                )

            is YearInMusicRecapCard.Habits ->
                HabitsRecapCard(card, scene, tone, motion, applySafeContentInsets)

            is YearInMusicRecapCard.Since ->
                SinceRecapCard(card, tone, motion, applySafeContentInsets)

            is YearInMusicRecapCard.Summary ->
                SummaryRecapCard(card, tone, motion, applySafeContentInsets)
        }

        // Chrome: story segments plus the Replay-style pause and close buttons.
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (applySafeContentInsets) {
                            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                        } else {
                            Modifier
                        },
                    ).padding(top = 12.dp),
        ) {
            if (!shareCaptureMode) {
                RecapStoryProgress(
                    current = pageIndex,
                    count = pageCount,
                    progress = progress,
                    tone = tone,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!shareCaptureMode) {
                    // The period chip is the reel's only way to change scope from inside; it
                    // leads the chrome so a year and its months read as the page's address.
                    RecapPeriodChip(
                        label = periodLabel,
                        onClick = onOpenPeriodPicker,
                        tone = tone,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (!shareCaptureMode && isCurrent) {
                    RecapGlassButton(
                        icon = if (paused) R.drawable.play else R.drawable.pause,
                        label =
                            stringResource(
                                if (paused) R.string.recap_resume_highlights else R.string.recap_pause_highlights,
                            ),
                        onClick = onTogglePause,
                        tone = tone,
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                }
                if (!shareCaptureMode) {
                    RecapGlassButton(
                        icon = R.drawable.close,
                        label = stringResource(R.string.close),
                        onClick = onBack,
                        tone = tone,
                    )
                }
            }
        }
    }
}

/**
 * The reel's period, as a pill the chrome carries.
 *
 * The same glass recipe as the round buttons beside it, stretched into a pill: a period is an
 * address, not an action, so it reads as a label that happens to be pressable.
 */
@Composable
private fun RecapPeriodChip(
    label: String,
    onClick: () -> Unit,
    tone: RecapTone,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = tone.ink().copy(alpha = 0.14f),
        contentColor = tone.ink(),
        modifier = modifier.height(40.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = RecapType.caption.copy(fontSize = 13.sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

/**
 * The period picker: years across the top, the year's months in a grid beneath.
 *
 * Months that listened are doors and months that didn't are labels — an idle month is disabled
 * rather than opening onto an empty reel, which is what makes the grid safe to hand to the
 * reader without a loading state. Choosing applies immediately and closes, because the reel
 * restarts from its cover anyway.
 */
@Composable
private fun RecapPeriodPickerDialog(
    period: RecapPeriod,
    availableYears: List<Int>,
    monthMilliseconds: List<Long>,
    onSelectPeriod: (RecapPeriod) -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = Locale.getDefault()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.recap_period_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(
                        items = availableYears,
                        key = { year -> year },
                        contentType = { "recap_year_chip" },
                    ) { year ->
                        val selected = year == period.year
                        Text(
                            text = year.toString(),
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        },
                                    ).clickable { onSelectPeriod(RecapPeriod(year, null)) }
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color =
                                if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                        )
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    state = rememberLazyGridState(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(158.dp),
                ) {
                    items(12) { index ->
                        val month = index + 1
                        val available = monthMilliseconds.getOrNull(index)?.let { it > 0L } == true
                        val selected = period.month == month
                        Text(
                            text = Month.of(month).getDisplayName(TextStyle.SHORT, locale),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when {
                                            selected -> MaterialTheme.colorScheme.primary
                                            available -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                                        },
                                    ).clickable(enabled = available && !selected) {
                                        onSelectPeriod(RecapPeriod(period.year, month))
                                    }.padding(vertical = 12.dp),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color =
                                when {
                                    selected -> MaterialTheme.colorScheme.onPrimary
                                    available -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.recap_period_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.dismiss))
            }
        },
    )
}

/**
 * The reel's only action, as a sheet of frosted glass over the page it rests on — the same
 * frost the navigation bar and the top-bar menu use, so the control reads as part of the app
 * rather than as a white button pasted onto somebody's picture. Where the platform cannot blur
 * behind it, it stays the solid white pill it always was.
 */
@Composable
private fun RecapShareButton(
    isGenerating: Boolean,
    hazeState: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pill = RoundedCornerShape(50)
    val frost =
        hazeState?.let { state ->
            val style =
                frostedTopMenuStyle(
                    scrim = Color.White.copy(alpha = 0.38f),
                    fallbackScrim = Color.White.copy(alpha = FrostedFallbackAlpha),
                )
            state to style
        }

    Box(modifier = modifier) {
        if (frost != null) {
            // The blur is drawn on a clipped layer of its own rather than on the FAB, because the
            // pill's radius would otherwise clip the shadow away, and an unclipped blur would put
            // square corners outside the outline. The radius is the menu sheet's, not the nav
            // bar's: most of what sits under this pill is the card's own quiet field, and a
            // small kernel over a quiet field reads as nothing at all.
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .clip(pill)
                        .hazeBlur(
                            input = HazeInput.Sources(frost.first),
                            style = frost.second,
                            performanceMode = HazePerformanceMode.Performance,
                        ).background(Color.White.copy(alpha = 0.46f)),
            )
        }
        ExtendedFloatingActionButton(
            onClick = onClick,
            containerColor = if (frost == null) Color.White else Color.Transparent,
            contentColor = RecapInk,
            shape = pill,
            icon = {
                AnimatedContent(
                    targetState = isGenerating,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "shareProgress",
                ) { generating ->
                    if (generating) {
                        CircularWavyProgressIndicator(modifier = Modifier.size(20.dp), color = RecapInk)
                    } else {
                        Icon(painter = painterResource(R.drawable.share), contentDescription = null)
                    }
                }
            },
            text = {
                Text(
                    text = stringResource(R.string.year_in_music_share_card),
                    fontWeight = FontWeight.SemiBold,
                )
            },
        )
    }
}

private suspend fun awaitNextPreDraw(view: View) {
    suspendCancellableCoroutine { cont ->
        val vto = view.viewTreeObserver
        val listener =
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (vto.isAlive) vto.removeOnPreDrawListener(this)
                    cont.resume(Unit)
                    return true
                }
            }
        vto.addOnPreDrawListener(listener)
        cont.invokeOnCancellation {
            // `this` inside the OnPreDrawListener refers to the listener, so removal on
            // cancellation must reach it through the captured reference.
            if (vto.isAlive) vto.removeOnPreDrawListener(listener)
        }
        view.invalidate()
    }
}
