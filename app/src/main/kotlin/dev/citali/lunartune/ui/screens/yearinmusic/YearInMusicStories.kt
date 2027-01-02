/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.ui.screens.yearinmusic

import android.content.Context
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.citali.lunartune.R
import dev.citali.lunartune.constants.DisableAnimationsKey
import dev.citali.lunartune.recap.RecapMonthArtist
import dev.citali.lunartune.db.entities.SongWithStats
import dev.citali.lunartune.ui.player.rememberOfflineArtworkImageRequest
import dev.citali.lunartune.utils.rememberPreference
import dev.citali.lunartune.viewmodels.YearInMusicUiState
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.Month
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.PI
import androidx.compose.ui.layout.ContentScale

private class CircleSpot(val x: Float, val y: Float, val size: Float)

/** Where the month-wall circles sit, as fractions of the canvas, plus their relative size. */
private val MonthCircles =
    listOf(
        CircleSpot(0.22f, 0.14f, 0.54f),
        CircleSpot(0.9f, 0.2f, 0.5f),
        CircleSpot(0.04f, 0.52f, 0.42f),
        CircleSpot(0.58f, 0.52f, 0.56f),
        CircleSpot(0.2f, 0.88f, 0.54f),
        CircleSpot(0.92f, 0.86f, 0.5f),
    )

/** The reel's chapters, in the order the story is told. */
internal enum class RecapChapter {
    INTRO,
    TIME,
    TRACK,
    SONGS,
    SONGS_TOTAL,
    ARTISTS,
    TOP_ARTIST,
    MORE_ARTISTS,
    ARTISTS_TOTAL,
    ALBUMS,
    MONTHS,
    HABITS,
    SUMMARY,
    END,
}

/**
 * The scene behind a chapter: a vertical wash plus the glow colours the atmosphere orbs drift
 * through. [light] scenes keep near-black ink and no scrim; the rest are dark with white ink and
 * a fade into black at the bottom third.
 */
internal class RecapStoryScene(val base: IntArray, val glow: IntArray, val light: Boolean)

internal object RecapStoryAppearance {
    const val Foreground = 0xFFFFFFFF.toInt()
    const val Secondary = 0xB3FFFFFF.toInt()
    const val Surface = 0x33FFFFFF
    const val Ink = 0xFF1C1C1E.toInt()

    private val Pastel =
        RecapStoryScene(
            intArrayOf(0xFFFBF3D5.toInt(), 0xFFF3EDC4.toInt(), 0xFFDDEFC9.toInt()),
            intArrayOf(0xFFF8DC7C.toInt(), 0xFFB5E6C2.toInt(), 0xFFFFF4DC.toInt()),
            light = true,
        )
    private val Lagoon =
        RecapStoryScene(
            intArrayOf(0xFF5CB9DD.toInt(), 0xFF4A92A8.toInt(), 0xFF27474F.toInt()),
            intArrayOf(0xFF7FD6EE.toInt(), 0xFF3E7F92.toInt(), 0xFF8FD3C5.toInt()),
            light = false,
        )
    private val Cobalt =
        RecapStoryScene(
            intArrayOf(0xFF2A5BD0.toInt(), 0xFF3F78E0.toInt(), 0xFF1D2C47.toInt()),
            intArrayOf(0xFF4F8BF0.toInt(), 0xFF3AA5A0.toInt(), 0xFF8E5A3C.toInt()),
            light = false,
        )
    private val Ember =
        RecapStoryScene(
            intArrayOf(0xFFF0A23A.toInt(), 0xFFE0703A.toInt(), 0xFF4A2230.toInt()),
            intArrayOf(0xFFFFC85A.toInt(), 0xFFE2565A.toInt(), 0xFF6CCB9A.toInt()),
            light = false,
        )
    private val Grove =
        RecapStoryScene(
            intArrayOf(0xFF4FB98A.toInt(), 0xFF2F8F86.toInt(), 0xFF17363A.toInt()),
            intArrayOf(0xFF9BE3A5.toInt(), 0xFF2FA7C9.toInt(), 0xFFF2C14E.toInt()),
            light = false,
        )
    // the spotlight chapters: a near-monochrome field the palette tint breathes over
    private val Ash =
        RecapStoryScene(
            intArrayOf(0xFF3A3A3E.toInt(), 0xFF232326.toInt(), 0xFF101012.toInt()),
            intArrayOf(0xFFB9B9BD.toInt(), 0xFF8E8E93.toInt(), 0xFF5A5A5F.toInt()),
            light = false,
        )
    // the big-number chapters: warm dark ground, the wash supplies the colour
    private val Basalt =
        RecapStoryScene(
            intArrayOf(0xFF4A2E2B.toInt(), 0xFF321F1D.toInt(), 0xFF161010.toInt()),
            intArrayOf(0xFFD97A6A.toInt(), 0xFF8E4A3E.toInt(), 0xFFC25E52.toInt()),
            light = false,
        )

    fun scene(chapter: RecapChapter): RecapStoryScene =
        when (chapter) {
            RecapChapter.INTRO -> Pastel
            RecapChapter.TIME, RecapChapter.HABITS -> Lagoon
            RecapChapter.ARTISTS -> Ember
            RecapChapter.ALBUMS -> Grove
            RecapChapter.TOP_ARTIST, RecapChapter.MORE_ARTISTS -> Ash
            RecapChapter.SONGS_TOTAL, RecapChapter.ARTISTS_TOTAL -> Basalt
            else -> Cobalt
        }

    /** One of three orb palettes, picked by the year so each January lands somewhere new. */
    fun atmosphere(year: Int): IntArray =
        listOf(
            intArrayOf(0xFFF7C948.toInt(), 0xFF7BDCB5.toInt(), 0xFF4FB3E8.toInt(), 0xFFF29E4C.toInt()),
            intArrayOf(0xFFF59A3C.toInt(), 0xFFF6D04D.toInt(), 0xFF6FDDB0.toInt(), 0xFFF06A5D.toInt()),
            intArrayOf(0xFF5B8CF0.toInt(), 0xFF7FD6EE.toInt(), 0xFFB79CF2.toInt(), 0xFF6FDDB0.toInt()),
        )[Math.floorMod(year, 3)]
}

/** One ranked thing the story names, whatever list it came from. */
internal class StoryEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val artwork: String?,
    val milliseconds: Long,
    val plays: Long,
    val isArtist: Boolean = false,
)

internal class StoryMonth(
    val month: Int,
    val milliseconds: Long,
    val artist: StoryEntry?,
)

private fun SongWithStats.toStoryEntry(): StoryEntry =
    StoryEntry(
        id = id,
        title = title,
        subtitle = artistsText,
        artwork = thumbnailUrl,
        milliseconds = timeListened ?: 0L,
        plays = songCountListened.toLong(),
    )

private fun RecapMonthArtist.toStoryEntry(): StoryEntry =
    StoryEntry(
        id = artistId,
        title = artistName,
        subtitle = "",
        artwork = thumbnailUrl,
        milliseconds = 0L,
        plays = 0L,
        isArtist = true,
    )

private class StoryData(
    val year: Int,
    val isMonth: Boolean,
    val milliseconds: Long,
    val plays: Long,
    val distinctTracks: Int,
    val songs: List<StoryEntry>,
    val artists: List<StoryEntry>,
    val albums: List<StoryEntry>,
    val months: List<StoryMonth>,
    val longestStreakDays: Int,
    val totalArtists: Int,
)

private fun buildStoryData(content: YearInMusicUiState.Content): StoryData =
    StoryData(
        year = content.period.year,
        isMonth = content.period.month != null,
        milliseconds = content.totalListeningTime,
        plays = content.totalSongsPlayed,
        distinctTracks = content.totalTracks,
        songs = content.topSongsStats.map { it.toStoryEntry() },
        artists =
            content.topArtists.map {
                StoryEntry(
                    id = it.id,
                    title = it.title,
                    subtitle = "",
                    artwork = it.thumbnailUrl,
                    milliseconds = (it.timeListened ?: 0).toLong(),
                    plays = it.songCount.toLong(),
                    isArtist = true,
                )
            },
        albums =
            content.topAlbums.map {
                StoryEntry(
                    id = it.id,
                    title = it.title,
                    subtitle = it.artists.joinToString { artist -> artist.name },
                    artwork = it.thumbnailUrl,
                    milliseconds = it.timeListened ?: 0L,
                    plays = (it.songCountListened ?: 0).toLong(),
                )
            },
        months =
            (1..12).map { monthNumber ->
                val milliseconds = content.monthMilliseconds.getOrNull(monthNumber - 1) ?: 0L
                val artist =
                    content.monthTopArtists
                        .getOrNull(monthNumber - 1)
                        ?.takeIf { it.month == monthNumber }
                StoryMonth(monthNumber, milliseconds, artist?.toStoryEntry())
            },
        longestStreakDays = content.habits.longestStreak?.days ?: 0,
        totalArtists = content.totalArtists,
    )

/**
 * The reel: one chapter at a time, a segment bar counting them down, and the year's story told
 * the same way ArchiveTune tells it — statement, hero track, ranked lists, the month wall, the
 * summary, and the door back out.
 */
@Composable
internal fun RecapStories(
    content: YearInMusicUiState.Content,
    chapter: RecapChapter,
    onChapter: (RecapChapter) -> Unit,
    shareCaptureMode: Boolean,
    onShare: () -> Unit,
    onClose: () -> Unit,
) {
    val data = remember(content) { buildStoryData(content) }
    val chapters = remember { RecapChapter.entries }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val index = chapters.indexOf(chapter).coerceAtLeast(0)
    var paused by rememberSaveable(data.year) { mutableStateOf(false) }
    var elapsed by rememberSaveable(data.year, chapter) { mutableLongStateOf(0L) }
    var pressing by remember(chapter) { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    val context = LocalContext.current
    val accessibility = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager }
    var touchExploration by remember(accessibility) { mutableStateOf(accessibility.isTouchExplorationEnabled) }
    DisposableEffect(lifecycle, accessibility) {
        val observer = LifecycleEventObserver { _, event -> resumed = event.targetState.isAtLeast(Lifecycle.State.RESUMED) }
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { touchExploration = it }
        lifecycle.addObserver(observer)
        accessibility.addTouchExplorationStateChangeListener(listener)
        onDispose {
            lifecycle.removeObserver(observer)
            accessibility.removeTouchExplorationStateChangeListener(listener)
        }
    }
    val scroll = key(chapter) { rememberScrollState() }
    val move =
        rememberUpdatedState { direction: Int ->
            chapters.getOrNull(index + direction)?.let(onChapter)
        }
    val duration =
        when (chapter) {
            RecapChapter.INTRO -> 2_000L
            RecapChapter.SUMMARY -> 12_000L
            RecapChapter.END -> 0L
            else -> 8_000L
        }
    val running =
        resumed && !paused && !pressing && !shareCaptureMode &&
            !touchExploration && !scroll.isScrollInProgress
    val disableAnimations by rememberPreference(DisableAnimationsKey, false)
    val durationScale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val motionEnabled = !disableAnimations && durationScale > 0f && !touchExploration
    var motionElapsed by rememberSaveable(data.year, chapter) {
        mutableLongStateOf(if (running && motionEnabled) 0L else 12_000L)
    }
    val motion =
        remember(chapter, motionEnabled) { { if (motionEnabled) motionElapsed else 12_000L } }
    LaunchedEffect(chapter, running, motionEnabled, durationScale) {
        if (!motionEnabled) {
            motionElapsed = 12_000L
            return@LaunchedEffect
        }
        if (!running) return@LaunchedEffect
        val startedAt = withFrameNanos { it }
        val beforeResume = motionElapsed
        val motionDuration = if (chapter == RecapChapter.END) 1_600L else 12_000L
        while (motionElapsed < motionDuration) {
            val now = withFrameNanos { it }
            motionElapsed = (beforeResume + ((now - startedAt) / 1_000_000.0 / durationScale).toLong())
                .coerceAtMost(motionDuration)
        }
    }
    LaunchedEffect(chapter, running) {
        if (!running || duration == 0L) return@LaunchedEffect
        val startedAt = withFrameNanos { it }
        val elapsedBeforeResume = elapsed
        while (elapsed < duration) {
            val now = withFrameNanos { it }
            elapsed = (elapsedBeforeResume + (now - startedAt) / 1_000_000L).coerceAtMost(duration)
        }
        move.value(1)
    }
    val light = RecapStoryAppearance.scene(chapter).light
    val foreground by animateColorAsState(
        Color(if (light) RecapStoryAppearance.Ink else RecapStoryAppearance.Foreground),
        tween(if (motionEnabled) 480 else 0),
        label = "recap_foreground",
    )
    val page = MaterialTheme.colorScheme.surface
    val pageDark = page.luminance() < 0.5f
    val atmosphere = remember(data.year) { RecapStoryAppearance.atmosphere(data.year).map(::Color) }
    val colors =
        remember(light) {
            if (light) {
                lightColorScheme(
                    primary = Color(RecapStoryAppearance.Ink),
                    onPrimary = Color.White,
                    onSurface = Color(RecapStoryAppearance.Ink),
                    onSurfaceVariant = Color(RecapStoryAppearance.Ink).copy(alpha = 0.7f),
                    surface = Color.Transparent,
                    surfaceContainerHigh = Color(RecapStoryAppearance.Ink).copy(alpha = 0.08f),
                )
            } else {
                darkColorScheme(
                    primary = Color.White,
                    onPrimary = Color(RecapStoryAppearance.Ink),
                    surface = Color.Transparent,
                    onSurface = Color(RecapStoryAppearance.Foreground),
                    onSurfaceVariant = Color(RecapStoryAppearance.Secondary),
                    surfaceContainerHigh = Color(RecapStoryAppearance.Surface),
                )
            }
        }
    MaterialTheme(colorScheme = colors) {
        Box(Modifier.fillMaxSize().background(page)) {
            RecapStoryAtmosphere(
                atmosphere,
                motionEnabled,
                Modifier.matchParentSize().graphicsLayer { alpha = if (pageDark) 0.5f else 0.85f },
            )
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.12f)))
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp)),
            ) {
                AnimatedContent(
                    chapter,
                    transitionSpec = {
                        fadeIn(tween(if (motionEnabled) 560 else 0)) togetherWith fadeOut(tween(if (motionEnabled) 560 else 0))
                    },
                    label = "recap_scene_background",
                ) { scene ->
                    RecapStoryBackground(scene, motionEnabled, Modifier.fillMaxSize())
                }
                Column(
                    Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 1000.dp)
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
                ) {
                    if (!shareCaptureMode) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Spacer(Modifier.weight(1f))
                            if (!touchExploration && chapter != RecapChapter.END) {
                                StoryButton(
                                    if (paused) R.drawable.play else R.drawable.pause,
                                    if (paused) R.string.recap_resume_highlights else R.string.recap_pause_highlights,
                                    { paused = !paused },
                                    container = foreground.copy(alpha = 0.16f),
                                    content = foreground,
                                )
                            }
                            StoryButton(
                                R.drawable.close,
                                R.string.close,
                                onClose,
                                container = foreground.copy(alpha = 0.16f),
                                content = foreground,
                            )
                        }
                        val progressDescription = stringResource(R.string.recap_progress, index + 1, chapters.size)
                        Canvas(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .height(3.dp)
                                .semantics { contentDescription = progressDescription },
                        ) {
                            val gap = 5.dp.toPx()
                            val corner = CornerRadius(size.height / 2f)
                            val segmentWidth = ((size.width - gap * (chapters.size - 1)) / chapters.size).coerceAtLeast(0f)
                            chapters.indices.forEach { segment ->
                                val left = (if (rtl) chapters.lastIndex - segment else segment) * (segmentWidth + gap)
                                drawRoundRect(foreground.copy(alpha = 0.3f), Offset(left, 0f), Size(segmentWidth, size.height), corner)
                                val fill =
                                    when {
                                        segment < index -> 1f
                                        segment == index && duration > 0 -> elapsed.toFloat() / duration
                                        segment == index -> 1f
                                        else -> 0f
                                    }
                                if (fill > 0f) {
                                    drawRoundRect(
                                        foreground,
                                        Offset(left + if (rtl) segmentWidth * (1 - fill) else 0f, 0f),
                                        Size(segmentWidth * fill, size.height),
                                        corner,
                                    )
                                }
                            }
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.recap_reel_label, (data.year % 100).toString().padStart(2, '0')),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = foreground,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.lunartune_mark),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = foreground,
                                )
                                Text(
                                    stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = foreground,
                                )
                            }
                        }
                    }
                    val previousLabel = stringResource(R.string.recap_previous)
                    val nextLabel = stringResource(R.string.recap_next)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .semantics {
                                customActions =
                                    buildList {
                                        if (index > 0) add(CustomAccessibilityAction(previousLabel) { move.value(-1); true })
                                        if (index < chapters.lastIndex) add(CustomAccessibilityAction(nextLabel) { move.value(1); true })
                                    }
                            }.pointerInput(chapter, rtl, touchExploration) {
                                if (touchExploration) return@pointerInput
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    pressing = true
                                    var position = down.position
                                    var cancelled = false
                                    var dragging = false
                                    var releasedAt = down.uptimeMillis
                                    try {
                                        do {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                            if (change == null) {
                                                cancelled = true
                                                break
                                            }
                                            position = change.position
                                            releasedAt = change.uptimeMillis
                                            val distance = position - down.position
                                            if (change.isConsumed) {
                                                cancelled = true
                                                break
                                            }
                                            if (abs(distance.x) > viewConfiguration.touchSlop && abs(distance.x) > abs(distance.y)) {
                                                dragging = true
                                                change.consume()
                                            } else if (abs(distance.y) > viewConfiguration.touchSlop && !dragging) {
                                                cancelled = true
                                                break
                                            }
                                        } while (event.changes.any { it.id == down.id && it.pressed })
                                        if (!cancelled) {
                                            val distance = position.x - down.position.x
                                            if (dragging && abs(distance) > viewConfiguration.touchSlop * 3) {
                                                move.value(if ((distance < 0) != rtl) 1 else -1)
                                            } else if (!dragging && releasedAt - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) {
                                                val previousSide = if (rtl) down.position.x > size.width * 0.65f else down.position.x < size.width * 0.35f
                                                move.value(if (previousSide) -1 else 1)
                                            }
                                        }
                                    } finally {
                                        pressing = false
                                    }
                                }
                            },
                    ) {
                        key(chapter) {
                            RecapStorySceneContent(
                                data = data,
                                chapter = chapter,
                                scroll = scroll,
                                motion = motion,
                                onReplay = {
                                    paused = false
                                    onChapter(RecapChapter.INTRO)
                                },
                                onClose = onClose,
                            )
                        }
                    }
                    if (!shareCaptureMode) {
                        CompositionLocalProvider(LocalContentColor provides foreground) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Spacer(Modifier.weight(1f))
                                if (chapter != RecapChapter.INTRO && chapter != RecapChapter.END) {
                                    StoryButton(
                                        R.drawable.share,
                                        R.string.share,
                                        onShare,
                                        container = Color.Black.copy(alpha = 0.32f),
                                        content = Color.White,
                                    )
                                } else {
                                    Spacer(Modifier.size(46.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryButton(
    icon: Int,
    label: Int,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = container,
        contentColor = content.copy(alpha = if (enabled) 1f else 0.4f),
        modifier = Modifier.size(46.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), stringResource(label), Modifier.size(22.dp))
        }
    }
}


private fun Modifier.storyEntrance(
    motion: () -> Long,
    delay: Int = 0,
    fromX: Float = 0f,
    fromY: Float = 32f,
    initialScale: Float = 1f,
    blur: Float = 14f,
    drift: Float = 0f,
): Modifier =
    graphicsLayer {
        val elapsed = motion()
        val fraction = ((elapsed - delay) / 900f).coerceIn(0f, 1f)
        val progress = springCurve(fraction)
        alpha = (fraction * 2.4f).coerceIn(0f, 1f)
        translationY = (1f - progress) * fromY.dp.toPx()
        translationX = (1f - progress) * fromX.dp.toPx() +
            ((elapsed - delay - 900) / 10_000f).coerceIn(0f, 1f) * drift.dp.toPx()
        scaleX = initialScale + (1f - initialScale) * progress
        scaleY = scaleX
        val radius = (1f - fraction * 1.6f).coerceIn(0f, 1f) * blur.dp.toPx()
        renderEffect =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.5f) {
                BlurEffect(radius, radius, TileMode.Decal)
            } else {
                null
            }
    }

@Composable
private fun RecapStoryBackground(chapter: RecapChapter, animate: Boolean, modifier: Modifier = Modifier) {
    val scene = RecapStoryAppearance.scene(chapter)
    val base = remember(scene) { scene.base.map(::Color) }
    val glow = remember(scene) { scene.glow.map { Color(it).copy(alpha = 0.6f) } }
    Box(modifier.background(Brush.verticalGradient(base))) {
        RecapStoryAtmosphere(glow, animate, Modifier.matchParentSize())
        if (!scene.light) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.35f),
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun RecapStorySceneContent(
    data: StoryData,
    chapter: RecapChapter,
    scroll: ScrollState,
    motion: () -> Long,
    onReplay: () -> Unit,
    onClose: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight && maxWidth >= 600.dp
        when (chapter) {
            RecapChapter.INTRO -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.recap_story_intro),
                    Modifier
                        .storyEntrance(motion, initialScale = 0.94f, blur = 20f)
                        .semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            RecapChapter.TIME, RecapChapter.HABITS -> {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                        .heightIn(min = maxHeight),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (chapter == RecapChapter.TIME) {
                            val minutes = storyNumber(data.milliseconds / 60_000)
                            StoryStatement(
                                stringResource(R.string.recap_month_listening, minutes, data.year.toString()),
                                stringResource(R.string.recap_listening_minutes, minutes),
                                motion,
                            )
                            Text(
                                storyPlays(data.plays) + " · " + stringResource(R.string.recap_distinct_tracks) + " " +
                                    storyNumber(data.distinctTracks.toLong()),
                                Modifier.storyEntrance(motion, delay = 420),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                        } else {
                            val days = storyDays(data.longestStreakDays)
                            StoryStatement(
                                stringResource(R.string.recap_streak_statement, days),
                                days,
                                motion,
                            )
                        }
                    }
                    StoryArtworkWall(data, motion, Modifier.fillMaxWidth().padding(bottom = 8.dp))
                }
            }
            RecapChapter.TRACK -> data.songs.firstOrNull()?.let { entry ->
                val content: @Composable () -> Unit = {
                    Text(
                        stringResource(R.string.year_in_music_top_track),
                        Modifier.storyEntrance(motion),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Text(
                        entry.title,
                        Modifier
                            .storyEntrance(motion, delay = 320)
                            .semantics { heading() },
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = if (landscape) TextAlign.Start else TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (entry.subtitle.isNotBlank()) {
                        Text(
                            entry.subtitle,
                            Modifier.storyEntrance(motion, delay = 400),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            textAlign = if (landscape) TextAlign.Start else TextAlign.Center,
                        )
                    }
                    Text(
                        storyMinutes(entry.milliseconds) + " · " + storyPlays(entry.plays),
                        Modifier.storyEntrance(motion, delay = 480),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.6f),
                    )
                }
                if (landscape) {
                    Row(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeroArtwork(entry, motion, Modifier.weight(1f).fillMaxHeight(0.8f))
                        Column(Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(scroll)
                            .heightIn(min = maxHeight)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                    ) {
                        HeroArtwork(entry, motion, Modifier.fillMaxWidth(0.78f).padding(bottom = 18.dp))
                        content()
                    }
                }
            }
            RecapChapter.SONGS, RecapChapter.ARTISTS, RecapChapter.ALBUMS -> {
                val entries =
                    when (chapter) {
                        RecapChapter.ARTISTS -> data.artists
                        RecapChapter.ALBUMS -> data.albums
                        else -> data.songs
                    }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                        .heightIn(min = maxHeight)
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        stringResource(
                            when (chapter) {
                                RecapChapter.ARTISTS -> R.string.top_artists
                                RecapChapter.ALBUMS -> R.string.albums
                                else -> R.string.top_songs
                            },
                        ),
                        Modifier
                            .padding(bottom = 8.dp)
                            .storyEntrance(motion, blur = 18f)
                            .semantics { heading() },
                        style = storyDisplay(MaterialTheme.typography.displaySmall),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    entries.forEachIndexed { position, entry ->
                        RankedStoryRow(entry, position + 1, motion, 240 + position * 110)
                    }
                }
            }
            RecapChapter.SONGS_TOTAL -> TotalNumberSlide(
                count = data.plays,
                word = stringResource(R.string.recap_reel_songs_word),
                portraits =
                    remember(data) {
                        (data.songs + data.albums).mapNotNull { it.artwork }
                            .distinctBy { it?.substringBefore('?') }
                            .let { covers -> if (covers.size >= 6) covers else covers + data.artists.mapNotNull { it.artwork } }
                            .distinctBy { it?.substringBefore('?') }
                    },
                washUrl = data.songs.firstOrNull()?.artwork,
                motion = motion,
            )
            RecapChapter.ARTISTS_TOTAL -> TotalNumberSlide(
                count = data.totalArtists.toLong(),
                word = stringResource(R.string.recap_reel_artists_word),
                portraits =
                    remember(data) {
                        (data.artists.map { it.artwork } + data.months.mapNotNull { it.artist?.artwork })
                            .distinctBy { it?.substringBefore('?') }
                            .let { faces -> if (faces.size >= 6) faces else faces + data.albums.mapNotNull { it.artwork } }
                            .distinctBy { it?.substringBefore('?') }
                    },
                washUrl = data.artists.firstOrNull()?.artwork,
                motion = motion,
            )
            RecapChapter.TOP_ARTIST -> ArtistSpotlightSlide(data, motion)
            RecapChapter.MORE_ARTISTS -> RestArtistsSlide(data, motion)
            RecapChapter.MONTHS -> MonthWall(data, motion)
            RecapChapter.SUMMARY -> Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll),
            ) {
                Row(Modifier.fillMaxWidth().height(if (landscape) 150.dp else 220.dp).clearAndSetSemantics { }) {
                    (data.songs + data.albums).take(5).ifEmpty { data.artists.take(5) }
                        .forEachIndexed { position, entry ->
                            StoryArtwork(
                                entry,
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .storyEntrance(motion, delay = position * 90, fromY = -48f, initialScale = 1.08f, blur = 0f),
                                shape = RectangleShape,
                            )
                        }
                }
                Column(
                    Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(26.dp),
                ) {
                    val yearSize = with(LocalDensity.current) { 96.dp.toSp() }
                    Text(
                        data.year.toString(),
                        Modifier.storyEntrance(motion, delay = 260, initialScale = 0.9f, blur = 22f),
                        color = Color.White,
                        style = TextStyle(fontSize = yearSize, lineHeight = yearSize, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp),
                    )
                    val facts = buildList {
                        data.albums.firstOrNull()?.let { add(Triple(stringResource(R.string.recap_top_album), it.title, it.subtitle)) }
                        data.songs.firstOrNull()?.let { add(Triple(stringResource(R.string.recap_top_song), it.title, it.subtitle)) }
                        add(Triple(stringResource(R.string.year_in_music_minutes_unit), storyNumber(data.milliseconds / 60_000), null))
                        data.artists.firstOrNull()?.let { add(Triple(stringResource(R.string.recap_top_artist), it.title, null)) }
                    }
                    facts.chunked(2).forEachIndexed { rowIndex, row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            row.forEachIndexed { column, (label, value, subtitle) ->
                                SummaryFact(
                                    label,
                                    value,
                                    subtitle,
                                    Modifier
                                        .weight(1f)
                                        .storyEntrance(motion, delay = 460 + rowIndex * 180 + column * 100),
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            RecapChapter.END -> Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    stringResource(R.string.recap_story_end),
                    Modifier
                        .storyEntrance(motion, initialScale = 0.94f, blur = 20f)
                        .semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = Color.White.copy(alpha = 0.9f),
                )
                Spacer(Modifier.height(28.dp))
                TextButton(onReplay, modifier = Modifier.storyEntrance(motion, delay = 300)) {
                    Icon(painterResource(R.drawable.replay), null, Modifier.size(20.dp), tint = Color.White)
                    Text(stringResource(R.string.recap_replay), Modifier.padding(start = 8.dp), color = Color.White, style = MaterialTheme.typography.bodyLarge)
                }
                TextButton(onClose, modifier = Modifier.storyEntrance(motion, delay = 420)) {
                    Text(stringResource(R.string.recap_return_overview), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun storyDisplay(style: TextStyle): TextStyle =
    if (LocalDensity.current.fontScale > 1.3f) MaterialTheme.typography.headlineLarge else style

@Composable
private fun StoryStatement(statement: String, emphasis: String, motion: () -> Long) {
    val start = statement.indexOf(emphasis)
    Text(
        buildAnnotatedString {
            append(statement)
            if (start >= 0) addStyle(SpanStyle(color = Color.White), start, start + emphasis.length)
        },
        Modifier
            .fillMaxWidth()
            .storyEntrance(motion, delay = 80, blur = 18f)
            .semantics { heading() },
        color = Color.White.copy(alpha = 0.6f),
        style = storyDisplay(MaterialTheme.typography.displaySmall),
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun HeroArtwork(entry: StoryEntry, motion: () -> Long, modifier: Modifier) {
    StoryArtwork(
        entry,
        modifier
            .widthIn(max = 340.dp)
            .aspectRatio(1f)
            .storyEntrance(motion, delay = 120, initialScale = 0.84f, blur = 0f)
            .shadow(28.dp, if (entry.isArtist) CircleShape else RoundedCornerShape(14.dp)),
        shape = if (entry.isArtist) CircleShape else RoundedCornerShape(14.dp),
    )
}

@Composable
private fun RankedStoryRow(entry: StoryEntry, rank: Int, motion: () -> Long, delay: Int) {
    Row(
        Modifier.storyEntrance(motion, delay = delay, fromX = 40f, fromY = 0f, blur = 8f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            storyNumber(rank.toLong()),
            Modifier.widthIn(min = 28.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.55f),
        )
        StoryArtwork(entry, Modifier.size(if (rank == 1) 76.dp else 60.dp), shape = if (entry.isArtist) CircleShape else RoundedCornerShape(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                entry.title,
                style = if (rank == 1) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.subtitle.isNotBlank()) {
                Text(
                    entry.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                storyMinutes(entry.milliseconds) + " · " + storyPlays(entry.plays),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.6f),
            )
        }
    }
}

/** The quiet ash a palette tint darkens into; every spotlight slide starts from it. */
private class PaletteColors(val background: Color, val accent: Color)

private val PaletteFallback = PaletteColors(Color(0xFF2A2A2E), Color(0xFF8E8E93))

private val GrayscaleFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * The dominant colour of one artwork, pulled through the Palette API in two tempers: a dark
 * wash for the slide's background (white ink still reads over it) and a brighter accent that
 * rings the discs and glows around them.
 */
@Composable
private fun rememberPaletteColors(url: String?, backgroundSaturation: Float = 0.4f): PaletteColors {
    val context = LocalContext.current
    return produceState(PaletteFallback, url, backgroundSaturation) {
        if (url.isNullOrBlank()) return@produceState
        runCatching {
            val bitmap =
                context.imageLoader
                    .execute(
                        ImageRequest.Builder(context)
                            .data(url)
                            .allowHardware(false)
                            .build(),
                    )
                    .image
                    ?.toBitmap() ?: return@produceState
            val swatch =
                Palette.from(bitmap).maximumColorCount(24).generate().let { palette ->
                    palette.dominantSwatch ?: palette.vibrantSwatch ?: palette.mutedSwatch ?: palette.swatches.firstOrNull()
                } ?: return@produceState
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(swatch.rgb, hsv)
            val backgroundHsv = hsv.copyOf().also {
                it[1] = (it[1] * backgroundSaturation).coerceIn(0f, 1f)
                it[2] = (0.20f + it[2] * 0.34f).coerceIn(0f, 0.62f)
            }
            val accentHsv = hsv.copyOf().also {
                it[1] = (it[1] * 1.4f).coerceIn(0.35f, 1f)
                it[2] = (0.42f + it[2] * 0.28f).coerceIn(0f, 0.78f)
            }
            value = PaletteColors(Color.hsv(backgroundHsv[0], backgroundHsv[1], backgroundHsv[2]), Color.hsv(accentHsv[0], accentHsv[1], accentHsv[2]))
        }
    }.value
}

/** A disc of one artwork with a palette ring and a soft glow — the collage cell everywhere. */
@Composable
private fun SpotDisc(
    url: String?,
    diameter: Dp,
    ring: Color,
    motion: () -> Long,
    delay: Int,
    modifier: Modifier = Modifier,
    grayscale: Boolean = true,
) {
    Box(modifier.size(diameter * 1.45f), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(diameter * 1.45f)
                .background(Brush.radialGradient(listOf(ring.copy(alpha = 0.4f), Color.Transparent))),
        )
        Box(
            Modifier
                .size(diameter)
                .storyEntrance(motion, delay = delay, initialScale = 0.55f, blur = 0f, fromY = 0f)
                .clip(CircleShape)
                .border(3.dp, ring.copy(alpha = 0.85f), CircleShape)
                .background(Color(0xFF232326)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.lunartune_mark),
                null,
                Modifier.size(diameter * 0.34f),
                tint = Color.White.copy(alpha = 0.35f),
            )
            url?.let {
                AsyncImage(
                    rememberOfflineArtworkImageRequest(it),
                    null,
                    Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                    colorFilter = if (grayscale) GrayscaleFilter else null,
                )
            }
        }
    }
}

/** The year's #1 artist, told the way a poster would: discs cascading over the bleeding wordmark. */
@Composable
private fun ArtistSpotlightSlide(data: StoryData, motion: () -> Long, modifier: Modifier = Modifier) {
    val entry = data.artists.firstOrNull()
    val palette = rememberPaletteColors(entry?.artwork, backgroundSaturation = 0.30f)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val unit = minOf(maxWidth, maxHeight)
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(palette.background.copy(alpha = 0.62f), palette.background.copy(alpha = 0.18f), palette.background.copy(alpha = 0.34f)),
                    )
                )
                .storyEntrance(motion, fromY = 0f, blur = 0f),
        )
        val word = stringResource(R.string.app_name) + " \u2019" + (data.year % 100).toString().padStart(2, '0')
        val wordSize = with(LocalDensity.current) { (unit.value / 5.6f).sp }
        Text(
            word,
            Modifier
                .align(Alignment.CenterStart)
                .offset(y = unit * -0.18f),
            color = Color.White.copy(alpha = 0.88f),
            fontSize = wordSize,
            lineHeight = wordSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-3).sp,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            word,
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = unit * 0.10f, y = unit * 0.06f),
            color = Color.White.copy(alpha = 0.88f),
            fontSize = wordSize,
            lineHeight = wordSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-3).sp,
            maxLines = 1,
            softWrap = false,
        )
        // the cascade, placed the way the reference frame places it: one clipped top-right,
        // the large one left of centre, one clipped bottom-left — never overlapping
        if (entry != null) {
            val top = maxWidth * 0.42f
            SpotDisc(
                entry.artwork, top, palette.accent, motion, 140,
                Modifier.align(Alignment.TopStart).offset(x = maxWidth * 0.85f - top * 0.725f, y = maxHeight * 0.15f - top * 0.725f),
            )
            val middle = maxWidth * 0.62f
            SpotDisc(
                entry.artwork, middle, palette.accent, motion, 260,
                Modifier.align(Alignment.TopStart).offset(x = maxWidth * 0.36f - middle * 0.725f, y = maxHeight * 0.50f - middle * 0.725f),
            )
            val bottom = maxWidth * 0.56f
            SpotDisc(
                entry.artwork, bottom, palette.accent, motion, 380,
                Modifier.align(Alignment.TopStart).offset(x = maxWidth * 0.12f - bottom * 0.725f, y = maxHeight * 0.86f - bottom * 0.725f),
            )
        }
        Column(
            Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
        ) {
            Text(
                stringResource(R.string.recap_top_artist),
                Modifier.storyEntrance(motion),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.72f),
            )
            Text(
                entry?.title ?: "\u2014",
                Modifier
                    .fillMaxWidth(0.72f)
                    .storyEntrance(motion, delay = 320, blur = 16f)
                    .semantics { heading() },
                style = storyDisplay(MaterialTheme.typography.displaySmall),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry != null && entry.milliseconds > 0L) {
                Text(
                    storyMinutes(entry.milliseconds),
                    Modifier.storyEntrance(motion, delay = 480),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
        }
    }
}

/** The rest of the top five, ranked pairs over the same ash field. */
@Composable
private fun RestArtistsSlide(data: StoryData, motion: () -> Long, modifier: Modifier = Modifier) {
    val rest = data.artists.drop(1)
    val palette = rememberPaletteColors(rest.firstOrNull()?.artwork ?: data.artists.firstOrNull()?.artwork, backgroundSaturation = 0.30f)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val unit = minOf(maxWidth, maxHeight)
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(palette.background.copy(alpha = 0.62f), palette.background.copy(alpha = 0.18f), palette.background.copy(alpha = 0.34f)),
                    )
                )
                .storyEntrance(motion, fromY = 0f, blur = 0f),
        )
        val word = stringResource(R.string.app_name) + " \u2019" + (data.year % 100).toString().padStart(2, '0')
        val wordSize = with(LocalDensity.current) { (unit.value / 6.4f).sp }
        Text(
            word,
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = unit * 0.08f, y = unit * 0.04f),
            color = Color.White.copy(alpha = 0.82f),
            fontSize = wordSize,
            lineHeight = wordSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-3).sp,
            maxLines = 1,
            softWrap = false,
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                stringResource(R.string.recap_reel_rest_artists),
                Modifier
                    .fillMaxWidth(0.8f)
                    .storyEntrance(motion, blur = 18f)
                    .semantics { heading() },
                style = storyDisplay(MaterialTheme.typography.displaySmall),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            rest.forEachIndexed { position, entry ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .storyEntrance(motion, delay = 180 + position * 130, fromX = 36f, fromY = 0f, blur = 8f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        "#" + (position + 2),
                        Modifier.widthIn(min = 34.dp),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.55f),
                    )
                    SpotDisc(entry.artwork, unit * 0.17f, palette.accent, motion, 220 + position * 130)
                    Column(Modifier.weight(1f)) {
                        Text(
                            entry.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** A big number and its collage: the period's plays or its distinct artists, counted up on screen. */
@Composable
private fun TotalNumberSlide(
    count: Long,
    word: String,
    portraits: List<String?>,
    washUrl: String?,
    motion: () -> Long,
    modifier: Modifier = Modifier,
) {
    val palette = rememberPaletteColors(washUrl, backgroundSaturation = 0.55f)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val unit = minOf(maxWidth, maxHeight)
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(palette.background.copy(alpha = 0.58f), palette.background.copy(alpha = 0.16f))))
                .storyEntrance(motion, fromY = 0f, blur = 0f),
        )
        val spots = listOf(0.70f to 0.14f, 0.14f to 0.26f, 0.82f to 0.40f, 0.40f to 0.58f, 0.10f to 0.72f, 0.66f to 0.84f)
        spots.forEachIndexed { position, (cx, cy) ->
            SpotDisc(
                portraits.getOrNull(position % portraits.size.coerceAtLeast(1)),
                unit * (0.20f + (position % 3) * 0.05f),
                palette.accent,
                motion,
                120 + position * 130,
                Modifier
                    .align(Alignment.Center)
                    .offset(x = unit * ((cx - 0.5f) * 0.9f), y = unit * ((cy - 0.5f) * 0.9f)),
                grayscale = false,
            )
        }
        val countSize = with(LocalDensity.current) { (unit.value / (0.58f * storyNumber(count).length.coerceIn(2, 6))).sp }
        val fraction = ((motion() - 200) / 1100f).coerceIn(0f, 1f)
        Text(
            storyNumber((count * fraction).toLong()),
            Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 22.dp, vertical = 16.dp)
                .storyEntrance(motion, initialScale = 0.92f, blur = 14f),
            color = Color.White,
            fontSize = countSize,
            lineHeight = countSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-2).sp,
            maxLines = 1,
            softWrap = false,
        )
        val wordSize = with(LocalDensity.current) { (unit.value / (0.58f * word.length.coerceAtLeast(4))).sp }
        Text(
            word,
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = -unit * 0.05f, y = unit * 0.02f),
            color = Color.White.copy(alpha = 0.9f),
            fontSize = wordSize,
            lineHeight = wordSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-3).sp,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun StoryArtworkWall(data: StoryData, motion: () -> Long, modifier: Modifier = Modifier) {
    val artwork = remember(data) { (data.albums + data.songs).distinctBy { it.artwork ?: it.id } }
    if (artwork.isEmpty()) return
    BoxWithConstraints(modifier.clipToBounds().clearAndSetSemantics { }) {
        val tile = maxWidth * 0.3f
        val gap = 14.dp
        val rowWidth = tile * 5 + gap * 4
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(3) { row ->
                val direction = if (row % 2 == 0) -1f else 1f
                Row(
                    Modifier
                        .requiredWidth(rowWidth)
                        .graphicsLayer {
                            val drift = (motion() / 12_000f).coerceIn(0f, 1f) * tile.toPx() * 0.9f
                            translationX = (if (row % 2 == 0) 0.25f else -0.35f) * tile.toPx() + direction * drift
                        },
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    repeat(5) { column ->
                        StoryArtwork(
                            artwork[(row * 5 + column + row) % artwork.size],
                            Modifier
                                .width(tile)
                                .aspectRatio(1f)
                                .storyEntrance(motion, delay = 200 + row * 130 + column * 60, fromX = 28f * -direction, initialScale = 0.92f, blur = 0f),
                            shape = RoundedCornerShape(6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthWall(data: StoryData, motion: () -> Long) {
    val months = remember(data) { data.months.filter { it.milliseconds > 0 } }
    val locale = Locale.getDefault()
    val description = months.joinToString("; ") { month ->
        listOfNotNull(
            Month.of(month.month).getDisplayName(java.time.format.TextStyle.FULL, locale),
            month.artist?.title,
            storyMinutes(month.milliseconds),
        ).joinToString(", ")
    }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().semantics { contentDescription = description }) {
        val circles = remember(months) { months.mapNotNull { it.artist }.distinctBy { it.id }.take(MonthCircles.size) }
        circles.forEachIndexed { position, artist ->
            val spot = MonthCircles[position]
            val diameter = maxWidth * spot.size
            StoryArtwork(
                artist,
                Modifier
                    .size(diameter)
                    .offset(x = maxWidth * spot.x - diameter / 2, y = maxHeight * spot.y - diameter / 2)
                    .storyEntrance(motion, delay = position * 140, fromY = 0f, initialScale = 0.6f, blur = 0f, drift = if (position % 2 == 0) 14f else -14f)
                    .clearAndSetSemantics { },
                shape = CircleShape,
            )
        }
        val names = remember(months, locale) { months.map { Month.of(it.month).getDisplayName(java.time.format.TextStyle.SHORT, locale) } }
        if (names.isNotEmpty()) {
            val rows = 4
            val fontSize = with(LocalDensity.current) { (maxHeight / 4.6f).coerceIn(48.dp, 128.dp).toSp() }
            val width = maxWidth
            Column(Modifier.fillMaxSize().clearAndSetSemantics { }, verticalArrangement = Arrangement.SpaceEvenly) {
                repeat(rows) { row ->
                    val line = remember(names, row) {
                        List(6) { names[(row * 3 + it) % names.size] }.joinToString(" ")
                    }
                    val direction = if (row % 2 == 0) -1f else 1f
                    Text(
                        line,
                        Modifier
                            .wrapContentWidth(Alignment.Start, unbounded = true)
                            .graphicsLayer {
                                val drift = (motion() / 12_000f).coerceIn(0f, 1f) * width.toPx() * 0.22f
                                translationX = (if (row % 2 == 0) 0f else -0.42f) * width.toPx() + direction * drift
                            }
                            .storyEntrance(motion, delay = 220 + row * 120, fromX = 90f * -direction, fromY = 0f, blur = 10f),
                        color = Color.White,
                        softWrap = false,
                        maxLines = 1,
                        style = TextStyle(fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryFact(label: String, value: String, subtitle: String?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.8f))
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (!subtitle.isNullOrBlank()) {
            Text(
                subtitle.uppercase(LocalConfiguration.current.locales[0]),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The fork's shared artwork tile, fed by the story's flat entries. */
@Composable
internal fun StoryArtwork(entry: StoryEntry, modifier: Modifier = Modifier, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp)) {
    val request = rememberOfflineArtworkImageRequest(entry.artwork)
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        Icon(
            painterResource(R.drawable.lunartune_mark),
            null,
            Modifier.fillMaxSize(0.38f),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AsyncImage(request, null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun RecapStoryAtmosphere(colors: List<Color>, animate: Boolean, modifier: Modifier = Modifier) {
    val phase =
        if (animate) {
            rememberInfiniteTransition("recap_atmosphere").animateFloat(
                0f,
                1f,
                infiniteRepeatable(tween(20_000, easing = LinearEasing)),
                label = "recap_atmosphere_phase",
            )
        } else {
            null
        }
    Canvas(modifier) {
        val turn = (phase?.value ?: 0.12f) * 2f * PI.toFloat()
        colors.forEachIndexed { index, color ->
            val angle = turn + index * 1.9f
            val center = Offset(size.width * (0.5f + 0.4f * cos(angle)), size.height * (0.45f + 0.32f * sin(angle * 0.7f + index)))
            val radius = size.maxDimension * (0.55f + 0.07f * index)
            drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius), radius, center)
        }
    }
}

private fun storyNumber(value: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)

private fun storyMinutes(milliseconds: Long): String = storyNumber(milliseconds / 60_000) + " min"

@Composable
private fun storyPlays(value: Long): String =
    pluralStringResource(R.plurals.recap_plays_value, value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), storyNumber(value))

@Composable
private fun storyDays(days: Int): String =
    pluralStringResource(R.plurals.recap_days_value, days, storyNumber(days.toLong()))
