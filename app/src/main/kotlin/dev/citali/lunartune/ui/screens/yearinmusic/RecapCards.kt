/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(ExperimentalFoundationApi::class)

package dev.citali.lunartune.ui.screens.yearinmusic

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.allowHardware
import dev.citali.lunartune.R
import dev.citali.lunartune.db.entities.Album
import dev.citali.lunartune.db.entities.Artist
import dev.citali.lunartune.db.entities.SongWithStats
import dev.citali.lunartune.ui.component.AutoResizeText
import dev.citali.lunartune.ui.component.FontSizeRange
import dev.citali.lunartune.ui.player.rememberOfflineArtworkImageRequest
import dev.citali.lunartune.utils.makeTimeString
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val CardPadding = 22.dp
private val FloatingControlsClearance = 92.dp

private fun formatCount(value: Long): String = NumberFormat.getIntegerInstance().format(value)

private fun formatCount(value: Int): String = formatCount(value.toLong())

/** Plural "99 plays" for a song. */
@Composable
private fun playsLabel(plays: Long): String {
    val count = plays.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    return pluralStringResource(R.plurals.recap_plays_value, count.coerceAtLeast(1), formatCount(plays))
}

/** Shared page scaffold: safe insets, steady card margins and share-button clearance. */
@Composable
private fun RecapPage(
    applySafeContentInsets: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .then(if (applySafeContentInsets) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                .padding(
                    start = CardPadding,
                    end = CardPadding,
                    top = CardPadding,
                    bottom = if (applySafeContentInsets) FloatingControlsClearance else CardPadding,
                ),
    ) {
        content()
    }
}

// ---------------------------------------------------------------------------------------------
// Intro
// ---------------------------------------------------------------------------------------------

@Composable
internal fun IntroRecapCard(
    card: YearInMusicRecapCard.Intro,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
) {
    val ink = tone.ink()
    val periodLabel =
        card.month
            ?.let { Month.of(it).getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()) }
            ?: card.year.toString()
    RecapPage(applySafeContentInsets = applySafeContentInsets) {
        Column(modifier = Modifier.fillMaxSize()) {
            RecapSignature(
                text = stringResource(R.string.app_name),
                tone = tone,
                modifier = Modifier.recapEntrance(motion, blur = 8f),
            )
            // Cover page: the year takes the middle of the card and everything else hangs off
            // it. The previous pass spread the blocks top and bottom with a weight between them,
            // which left a dead band across the middle on a tall phone. Here the year group is
            // what the two weights centre, so the air ends up above and below the whole block,
            // where it reads as margin, rather than through the middle of the composition.
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = stringResource(R.string.year_in_music_recap_word),
                style = RecapType.eyebrow.copy(fontSize = 13.sp, letterSpacing = 5.sp),
                fontWeight = FontWeight.SemiBold,
                color = tone.secondaryInk(),
                modifier = Modifier.recapEntrance(motion, delay = 60, blur = 8f),
            )
            Spacer(modifier = Modifier.height(2.dp))
            if (card.month != null) {
                // A month's name is a word, not a run of digits, so the year signs the word
                // instead of the word pretending to be a numeral.
                Text(
                    text = card.year.toString(),
                    style = RecapType.eyebrow.copy(fontSize = 17.sp, letterSpacing = 3.5.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = tone.secondaryInk(),
                    modifier = Modifier.recapEntrance(motion, delay = 90, blur = 8f),
                )
            }
            RecapFitText(
                text = periodLabel,
                style = RecapType.statementLarge.copy(letterSpacing = if (card.month == null) (-6).sp else (-3).sp),
                color = ink,
                minSize = 72.sp,
                maxSize = if (card.month == null) 190.sp else 120.sp,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .recapEntrance(motion, delay = 110, fromY = 40f, initialScale = 0.94f, blur = 16f),
            )
            // The rule is the page's only decoration and gives the copy block something to hang
            // from, so the invitation is anchored to the year instead of floating below it.
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .height(1.dp)
                        .background(tone.ink().copy(alpha = 0.14f))
                        .recapEntrance(motion, delay = 200, blur = 6f),
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text =
                    stringResource(
                        if (card.month == null) R.string.year_in_music_intro_hero else R.string.recap_intro_hero_month,
                    ),
                style = RecapType.statement.copy(fontSize = 30.sp, lineHeight = 37.sp),
                fontWeight = FontWeight.Bold,
                color = ink,
                modifier = Modifier.recapEntrance(motion, delay = 280, blur = 12f),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.year_in_music_intro_details),
                style = RecapType.rowMeta.copy(fontSize = 15.sp, lineHeight = 22.sp),
                color = tone.secondaryInk(),
                modifier = Modifier.recapEntrance(motion, delay = 360, blur = 10f),
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = stringResource(R.string.year_in_music_tap_begin),
                style = RecapType.rowTitle.copy(fontSize = 15.sp),
                fontWeight = FontWeight.SemiBold,
                color = tone.secondaryInk(),
                modifier = Modifier.recapEntrance(motion, delay = 480, blur = 8f),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Totals
// ---------------------------------------------------------------------------------------------

/**
 * The year in two numbers.
 *
 * The reference opens with one strip of its own artwork pinned to the top of the card and then
 * lets the figures own a flat field: no scattering of tiles around the type, no wash heavy enough
 * to drown the colour. Here the strip is full-bleed and butted together — two covers and a centre
 * album shape — and everything under it sits on the scene's own base colour.
 */
@Composable
internal fun TotalsRecapCard(
    card: YearInMusicRecapCard.Totals,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
) {
    val ink = tone.ink()
    val lead = remember(card.totalListeningTime) { listeningTimeLead(card.totalListeningTime) }
    val tail = remember(card.totalListeningTime) { listeningTimeTail(card.totalListeningTime) }
    val playsText = formatCount(card.totalSongsPlayed)
    val band = remember(card.floating) { card.floating.map { it.artwork } }

    Box(modifier = Modifier.fillMaxSize().background(scene.base[1])) {
        // The band: a single row of art across the very top of the card, cropped by the edges so
        // it reads as a continuous surface rather than a gallery.
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(TotalsBandHeightFraction).clipToBounds(),
        ) {
            val bandHeight = maxHeight
            val sideWidth = maxWidth * TotalsBandSideFraction
            val gap = 10.dp
            val sides = band.drop(1)
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Top,
            ) {
                BandTile(
                    artwork = sides.getOrNull(0) ?: band.firstOrNull(),
                    motion = motion,
                    delay = 40,
                    modifier = Modifier.width(sideWidth).height(bandHeight * 0.88f),
                    radius = 0.dp,
                )
                // The centre plate is the one rounded, taller cell, the way the reference lets
                // its middle cover break the line of an otherwise flush strip.
                BandTile(
                    artwork = band.firstOrNull(),
                    motion = motion,
                    delay = 110,
                    modifier = Modifier.weight(1f).height(bandHeight),
                    radius = 10.dp,
                )
                BandTile(
                    artwork = sides.getOrNull(1) ?: band.getOrNull(2) ?: band.firstOrNull(),
                    motion = motion,
                    delay = 180,
                    modifier = Modifier.width(sideWidth).height(bandHeight * 0.88f),
                    radius = 0.dp,
                )
            }
        }

        // A soft foot of the scene colour keeps the band from ending on a hard line, and leaves
        // the rest of the page a quiet, single-colour field for the figures.
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(TotalsBandHeightFraction)
                    .background(
                        Brush.verticalGradient(
                            0.62f to Color.Transparent,
                            1.00f to scene.base[1],
                        ),
                    ),
        )

        RecapPage(applySafeContentInsets = applySafeContentInsets) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                // The band is a share of the card, so the space reserved for it has to be too:
                // a fixed spacer drifts off the artwork on tall phones and overruns it on short
                // ones, which is how copy ends up sitting on top of the covers.
                val bandSpace = maxHeight * TotalsBandHeightFraction
                val compact = maxHeight < 620.dp
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(modifier = Modifier.height(bandSpace + 14.dp))
                    RecapEyebrow(
                        text = stringResource(R.string.total_listening_time),
                        tone = tone,
                        modifier = Modifier.recapEntrance(motion, blur = 8f),
                    )
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        RecapFitText(
                            text = lead,
                            style = DisplayStyle,
                            color = ink,
                            minSize = if (compact) 44.sp else 56.sp,
                            maxSize = if (compact) 104.sp else 150.sp,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .offset(x = DisplayBleed)
                                    .recapEntrance(motion, delay = 90, fromY = 46f, initialScale = 0.94f, blur = 18f),
                        )
                        // The residue and the unit sentence sit together as one quiet block
                        // beneath the figure: a single display line, one readable line under it.
                        Row(
                            modifier =
                                Modifier
                                    .offset(x = DisplayBleed)
                                    .padding(top = 2.dp)
                                    .recapEntrance(motion, delay = 200, blur = 8f),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = tail,
                                style = RecapType.statementLarge.copy(fontSize = 30.sp, lineHeight = 34.sp),
                                fontWeight = FontWeight.Bold,
                                color = ink.copy(alpha = 0.9f),
                                letterSpacing = (-1).sp,
                            )
                            Text(
                                text = stringResource(R.string.year_in_music_of_music),
                                style = RecapType.rowMeta.copy(fontSize = 17.sp, lineHeight = 22.sp),
                                color = ink.copy(alpha = 0.8f),
                                modifier = Modifier.padding(start = 10.dp, bottom = 4.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(if (compact) 20.dp else 34.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().offset(x = DisplayBleed),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            RecapFitText(
                                text = playsText,
                                style = DisplayStyle.copy(fontSize = 80.sp, lineHeight = 76.sp),
                                color = ink,
                                minSize = 26.sp,
                                maxSize = if (compact) 56.sp else 80.sp,
                                // fill = false keeps the numeral its natural width, so its unit
                                // sits against it instead of being pushed to the far margin.
                                modifier =
                                    Modifier
                                        .weight(1f, fill = false)
                                        .recapEntrance(motion, delay = 320, fromY = 30f, blur = 14f),
                            )
                            // The noun rides the numeral's baseline instead of floating beside
                            // its centre, which keeps the pair reading as one figure with a unit.
                            // This figure has always been a play count, and saying "songs" over it
                            // claimed a year of heavy rotation was a year of that many tracks.
                            Text(
                                text = stringResource(R.string.year_in_music_plays_word),
                                style = RecapType.rowTitle.copy(fontSize = 21.sp, lineHeight = 24.sp),
                                fontWeight = FontWeight.Bold,
                                color = ink.copy(alpha = 0.86f),
                                modifier =
                                    Modifier
                                        .padding(start = 12.dp, bottom = 10.dp)
                                        .recapEntrance(motion, delay = 380, blur = 8f),
                            )
                        }
                    }
                    // The distinct figure earns a line only when it disagrees with the play count.
                    // "412 plays / 412 different songs" states something a reader can already
                    // infer; "412 plays / 18 different songs" is the year's actual story, and it is
                    // the difference between a heavy-rotation year and an exploratory one.
                    if (card.tracks > 0 && card.tracks.toLong() != card.totalSongsPlayed) {
                        Text(
                            text =
                                pluralStringResource(
                                    R.plurals.recap_tracks_value,
                                    card.tracks,
                                    formatCount(card.tracks),
                                ),
                            style = RecapType.rowMeta.copy(fontSize = 17.sp, lineHeight = 22.sp),
                            color = ink.copy(alpha = 0.8f),
                            modifier =
                                Modifier
                                    .offset(x = DisplayBleed)
                                    .padding(top = 6.dp)
                                    .recapEntrance(motion, delay = 430, blur = 8f),
                        )
                    }
                    Text(
                        text = stringResource(R.string.year_in_music_totals_title),
                        style = RecapType.footer,
                        color = ink.copy(alpha = 0.8f),
                        modifier = Modifier.offset(x = DisplayBleed).recapEntrance(motion, delay = 460, blur = 6f),
                    )
                }
            }
        }
    }
}

/** One tile of the totals band; square-cropped and sliding in with the rest of the page. */
@Composable
private fun BandTile(
    artwork: String?,
    motion: () -> Long,
    delay: Int,
    modifier: Modifier = Modifier,
    radius: Dp,
) {
    Box(modifier = modifier.recapEntrance(motion, delay = delay, fromY = -18f, initialScale = 1f, blur = 0f)) {
        RecapArtwork(
            artwork = artwork,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(radius),
        )
    }
}

/** Display face for the page's figures: black weight, tight tracking, near-solid leading. */
private val DisplayStyle =
    RecapType.statementLarge.copy(
        fontSize = 150.sp,
        lineHeight = 140.sp,
        letterSpacing = (-7).sp,
    )

/** How far the figures hang past the page margin, in dp. */
private val DisplayBleed = (-8).dp

/** Share of the card height the art band occupies, and of the width each flanking tile takes. */
private const val TotalsBandHeightFraction = 0.40f
private const val TotalsBandSideFraction = 0.28f

/** "[h]h [m]m" once an hour is on the clock, "[m]m" before that. */
private fun listeningTimeLead(milliseconds: Long): String {
    val totalMinutes = (milliseconds / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (totalMinutes >= 60L) "${hours}h ${minutes}m" else "${minutes}m"
}

/** The residue under the lead line: seconds, zero-padded so the figure never jitters. */
private fun listeningTimeTail(milliseconds: Long): String {
    val seconds = ((milliseconds / 1_000L) % 60L).coerceAtLeast(0L)
    return "%02ds".format(seconds)
}

/**
 * One progress ring with the figure it stands for in its centre.
 *
 * The track is the ink at a whisper, the arc is the ink itself, and both are drawn round-capped
 * from twelve o'clock the way the reference draws its milestone rings. The label pair inside is
 * a figure and its unit — "20K" over "MINUTES" — so a row of rings reads as a row of facts
 * rather than a row of gauges.
 */
@Composable
private fun RecapRing(
    fraction: Float,
    label: String,
    sublabel: String?,
    ringSize: Dp,
    strokeWidth: Dp,
    tone: RecapTone,
    modifier: Modifier = Modifier,
) {
    val ink = tone.ink()
    Box(modifier = modifier.size(ringSize), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = ink.copy(alpha = 0.13f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = ink,
                startAngle = -90f,
                sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = RecapType.rank,
                fontWeight = FontWeight.Black,
                color = ink,
                letterSpacing = (-0.5).sp,
            )
            if (sublabel != null) {
                Text(
                    text = sublabel,
                    style = RecapType.caption.copy(fontSize = 8.sp, letterSpacing = 1.4.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = ink.copy(alpha = 0.62f),
                )
            }
        }
    }
}

/** A quiet pill for a secondary fact — "50K is 85% done" — that must not fight the figure. */
@Composable
private fun RecapChip(
    text: String,
    tone: RecapTone,
    modifier: Modifier = Modifier,
) {
    val ink = tone.ink()
    Box(
        modifier =
            modifier
                .background(ink.copy(alpha = 0.09f), RoundedCornerShape(50))
                .padding(horizontal = 11.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            style = RecapType.caption.copy(fontSize = 11.sp),
            fontWeight = FontWeight.SemiBold,
            color = ink.copy(alpha = 0.85f),
        )
    }
}

/** "1K", "20K" — the compact threshold figure the rings carry. */
private fun compactThreshold(minutes: Int): String =
    if (minutes >= 1_000) "${minutes / 1_000}K" else "$minutes"

/**
 * The thresholds the year crossed.
 *
 * One ring leads the page — the latest reached, at full sweep, with the day it happened as the
 * sentence — and the whole ladder trails as mini-rings beneath it, reached ones full and dated,
 * unreached ones dimmed and showing exactly how far the year got. A year short of its first
 * thousand minutes still gets a page: the leading ring simply reports progress instead.
 */
@Composable
internal fun MilestonesRecapCard(
    card: YearInMusicRecapCard.Milestones,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
) {
    val ink = tone.ink()
    val locale = Locale.getDefault()
    val hero = card.milestones.lastOrNull { it.reachedOn != null }
    val next = card.milestones.firstOrNull { it.reachedOn == null }
    val minutesWord = stringResource(R.string.recap_milestones_ring_minutes)
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("d MMMM", locale) }
    val miniDateFormatter = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }

    RecapPage(applySafeContentInsets = applySafeContentInsets) {
        Column(modifier = Modifier.fillMaxSize()) {
            RecapEyebrow(
                text = stringResource(R.string.recap_milestones_title),
                tone = tone,
                modifier = Modifier.recapEntrance(motion, blur = 8f),
            )
            Spacer(modifier = Modifier.height(if (hero != null) 20.dp else 24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hero != null) {
                    RecapRing(
                        fraction = 1f,
                        label = compactThreshold(hero.thresholdMinutes),
                        sublabel = minutesWord,
                        ringSize = 118.dp,
                        strokeWidth = 12.dp,
                        tone = tone,
                        modifier = Modifier.recapEntrance(motion, delay = 80, fromY = 26f, blur = 10f),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        RecapFitText(
                            text =
                                stringResource(
                                    R.string.recap_milestones_hero_statement,
                                    compactThreshold(hero.thresholdMinutes),
                                    hero.reachedOn?.format(dateFormatter).orEmpty(),
                                ),
                            style = RecapType.statement.copy(fontSize = 27.sp, lineHeight = 33.sp),
                            color = ink,
                            minSize = 19.sp,
                            maxSize = 27.sp,
                            maxLines = 3,
                            softWrap = true,
                            modifier = Modifier.fillMaxWidth().recapEntrance(motion, delay = 170, fromY = 20f, blur = 12f),
                        )
                        next?.let {
                            RecapChip(
                                text =
                                    stringResource(
                                        R.string.recap_milestones_next_chip,
                                        compactThreshold(it.thresholdMinutes),
                                        "${(it.progress * 100).roundToInt()}%",
                                    ),
                                tone = tone,
                                modifier = Modifier.recapEntrance(motion, delay = 260, blur = 8f),
                            )
                        }
                    }
                } else if (next != null) {
                    RecapRing(
                        fraction = next.progress,
                        label = compactThreshold(next.thresholdMinutes),
                        sublabel = minutesWord,
                        ringSize = 118.dp,
                        strokeWidth = 12.dp,
                        tone = tone,
                        modifier = Modifier.recapEntrance(motion, delay = 80, fromY = 26f, blur = 10f),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        RecapFitText(
                            text =
                                stringResource(
                                    R.string.recap_milestones_first_statement,
                                    compactThreshold(next.thresholdMinutes),
                                ),
                            style = RecapType.statement.copy(fontSize = 27.sp, lineHeight = 33.sp),
                            color = ink,
                            minSize = 19.sp,
                            maxSize = 27.sp,
                            maxLines = 3,
                            softWrap = true,
                            modifier = Modifier.fillMaxWidth().recapEntrance(motion, delay = 170, fromY = 20f, blur = 12f),
                        )
                        RecapChip(
                            text =
                                stringResource(
                                    R.string.recap_milestones_next_chip,
                                    compactThreshold(next.thresholdMinutes),
                                    "${(next.progress * 100).roundToInt()}%",
                                ),
                            tone = tone,
                            modifier = Modifier.recapEntrance(motion, delay = 260, blur = 8f),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            // The whole ladder: every threshold in order, reached ones dated, the rest dimmed to
            // their progress. It is the page's receipt, and it keeps the hero ring honest.
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                card.milestones.forEachIndexed { index, milestone ->
                    val reached = milestone.reachedOn != null
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier =
                            Modifier.alpha(if (reached) 1f else 0.45f)
                                .recapEntrance(motion, delay = 340 + index * 60, fromY = 14f, blur = 6f),
                    ) {
                        RecapRing(
                            fraction = milestone.progress,
                            label = compactThreshold(milestone.thresholdMinutes),
                            sublabel = null,
                            ringSize = 44.dp,
                            strokeWidth = 5.dp,
                            tone = tone,
                        )
                        Text(
                            text =
                                milestone.reachedOn?.format(miniDateFormatter)
                                    ?: compactThreshold(milestone.thresholdMinutes),
                            style = RecapType.caption.copy(fontSize = 10.sp),
                            color = ink.copy(alpha = 0.66f),
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.recap_milestones_footer),
                style = RecapType.footer,
                color = ink.copy(alpha = 0.66f),
                modifier = Modifier.recapEntrance(motion, delay = 620, blur = 6f),
            )
        }
    }
}

/**
 * Rank one, alone on a page.
 *
 * The same blurred-print backdrop the songs page gives its leader, but the whole page belongs to
 * one cover here: a large square up front, then the title and the two facts that matter — how
 * many times it played and how long it held the room. No ranks, no rows; the list page above it
 * already did that work.
 */
@Composable
internal fun TrackHeroRecapCard(
    card: YearInMusicRecapCard.TrackHero,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
) {
    val ink = tone.ink()
    val song = card.song

    Box(modifier = Modifier.fillMaxSize()) {
        if (song.thumbnailUrl != null) {
            Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                AsyncImage(
                    model = rememberOfflineArtworkImageRequest(song.thumbnailUrl),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.62f)
                            .align(Alignment.TopCenter)
                            .blur(46.dp)
                            .recapHeroBreath(motion, initialScale = 1.22f),
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.00f to scene.base[2].copy(alpha = 0.30f),
                                    0.32f to scene.base[1].copy(alpha = 0.60f),
                                    0.64f to scene.base[0].copy(alpha = 0.96f),
                                    1.00f to scene.base[0],
                                ),
                            ),
                )
            }
        }

        RecapPage(applySafeContentInsets = applySafeContentInsets) {
            Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = stringResource(R.string.recap_track_hero_title).uppercase(),
                    style = RecapType.eyebrow.copy(fontSize = 17.sp, letterSpacing = 2.6.sp),
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    modifier = Modifier.recapEntrance(motion, blur = 10f),
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(top = 22.dp, bottom = 24.dp),
                ) {
                    RecapArtwork(
                        artwork = song.thumbnailUrl,
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth(0.72f)
                                .aspectRatio(1f)
                                .shadow(elevation = 30.dp, shape = RoundedCornerShape(12.dp), clip = false)
                                .recapEntrance(motion, delay = 110, fromY = 34f, initialScale = 0.95f, blur = 0f),
                        shape = RoundedCornerShape(12.dp),
                    )
                }
                RecapFitText(
                    text = song.title,
                    style = RecapType.title.copy(fontSize = 34.sp, lineHeight = 40.sp),
                    color = ink,
                    minSize = 22.sp,
                    maxSize = 34.sp,
                    maxLines = 3,
                    softWrap = true,
                    modifier = Modifier.fillMaxWidth().recapEntrance(motion, delay = 220, fromY = 26f, blur = 12f),
                )
                Text(
                    text =
                        pluralStringResource(
                            R.plurals.recap_plays_value,
                            song.songCountListened,
                            formatCount(song.songCountListened.toLong()),
                        ),
                    style = RecapType.rowMeta.copy(fontSize = 16.sp, lineHeight = 21.sp),
                    color = ink.copy(alpha = 0.85f),
                    modifier =
                        Modifier.padding(top = 8.dp).recapEntrance(motion, delay = 320, fromY = 16f, blur = 8f),
                )
                Text(
                    text =
                        stringResource(
                            R.string.recap_track_hero_time,
                            listeningTimeLead(song.timeListened ?: 0L),
                        ),
                    style = RecapType.rowMeta.copy(fontSize = 16.sp, lineHeight = 21.sp),
                    color = ink.copy(alpha = 0.85f),
                    modifier =
                        Modifier.padding(top = 3.dp).recapEntrance(motion, delay = 380, fromY = 16f, blur = 8f),
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.recap_track_hero_footer),
                    style = RecapType.footer,
                    color = ink.copy(alpha = 0.66f),
                    modifier = Modifier.recapEntrance(motion, delay = 470, blur = 6f),
                )
            }
        }
    }
}

/**
 * The year's twelve months as one wall.
 *
 * Each tile is a calendar month and the listening it held; the busiest is inverted, so the
 * shape of the year is visible before a single number is read. Months with nothing in them
 * keep their tile at zero rather than vanishing — an empty tile is a fact about the year too.
 */
@Composable
internal fun MonthsRecapCard(
    card: YearInMusicRecapCard.Months,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
    onSelectMonth: (Int) -> Unit,
) {
    val ink = tone.ink()
    val locale = Locale.getDefault()
    val minutes =
        remember(card.monthMilliseconds) { card.monthMilliseconds.map { it / 60_000L } }
    val busiest =
        remember(minutes) {
            minutes.indices.maxByOrNull { index -> minutes[index] }?.takeIf { index -> minutes[index] > 0L }
        }
    val busiestName =
        busiest?.let { Month.of(it + 1).getDisplayName(java.time.format.TextStyle.FULL, locale) }
    val artists = card.monthTopArtists

    RecapPage(applySafeContentInsets = applySafeContentInsets) {
        Column(modifier = Modifier.fillMaxSize()) {
            RecapEyebrow(
                text = stringResource(R.string.recap_months_title),
                tone = tone,
                modifier = Modifier.recapEntrance(motion, blur = 8f),
            )
            if (busiestName != null) {
                Text(
                    text = stringResource(R.string.recap_months_statement, busiestName),
                    style = RecapType.statement.copy(fontSize = 28.sp, lineHeight = 34.sp),
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp,
                    color = ink,
                    modifier =
                        Modifier.padding(top = 8.dp).recapEntrance(motion, delay = 80, fromY = 22f, blur = 12f),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                minutes.chunked(4).forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEachIndexed { columnIndex, monthMinutes ->
                            val monthIndex = rowIndex * 4 + columnIndex
                            MonthTile(
                                month = Month.of(monthIndex + 1).getDisplayName(java.time.format.TextStyle.SHORT, locale),
                                minutes = monthMinutes,
                                artistName = artists.getOrNull(monthIndex)?.artistName,
                                highlighted = monthIndex == busiest,
                                scene = scene,
                                tone = tone,
                                motion = motion,
                                delay = 200 + monthIndex * 34,
                                // A tile with listening is the door into that month's reel; an
                                // idle month's tile stays shut, because there is nothing behind it.
                                enabled = monthMinutes > 0L,
                                onSelect = { onSelectMonth(monthIndex + 1) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }
            Text(
                text = stringResource(R.string.recap_months_footer),
                style = RecapType.footer,
                color = ink.copy(alpha = 0.66f),
                modifier = Modifier.padding(top = 12.dp).recapEntrance(motion, delay = 620, blur = 6f),
            )
        }
    }
}

/**
 * One month of the wall: its abbreviation, the artist it listened to most, its minutes, and its
 * inversion when busiest.
 *
 * The artist line is the wall's point — it is the idea upstream tiles as "Nov Nov Nov" and the
 * reason the months are worth a page rather than a chart — and it only exists for a month that
 * listened. Tapping a tile with listening opens that month's own reel.
 */
@Composable
private fun MonthTile(
    month: String,
    minutes: Long,
    artistName: String?,
    highlighted: Boolean,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    delay: Int,
    enabled: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = tone.ink()
    val front = if (highlighted) scene.base[0] else ink
    Box(
        modifier =
            modifier
                .background(
                    if (highlighted) ink else ink.copy(alpha = 0.08f),
                    RoundedCornerShape(12.dp),
                )
                .clipToBounds()
                .combinedClickable(
                    enabled = enabled,
                    onClick = onSelect,
                )
                .recapEntrance(motion, delay = delay, fromY = 14f, initialScale = 0.92f, blur = 0f),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = month.uppercase(locale = Locale.getDefault()),
                style = RecapType.caption.copy(fontSize = 10.sp, letterSpacing = 1.6.sp),
                fontWeight = FontWeight.SemiBold,
                color = front.copy(alpha = if (highlighted) 1f else 0.62f),
            )
            if (artistName != null) {
                Text(
                    text = artistName,
                    style = RecapType.rowTitle.copy(fontSize = 12.sp, lineHeight = 15.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = front.copy(alpha = if (highlighted) 0.92f else 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
            Text(
                text = formatCount(minutes),
                style = RecapType.rank.copy(fontSize = if (artistName == null) 17.sp else 13.sp, lineHeight = 17.sp),
                fontWeight = FontWeight.Bold,
                color = front.copy(alpha = if (highlighted) 1f else 0.92f),
            )
        }
    }
}

/**
 * How the year was spent, as three rings.
 *
 * Days, weekday and hour, each a ring with its figure inside, and one sentence underneath that
 * lands what the rings only show. The sentence is the page's punchline and it needs both a
 * favourite weekday and an hour; when the year has no answer for either, the rings still stand
 * and the sentence is simply left out rather than blurred into vagueness.
 */
@Composable
internal fun HabitsRecapCard(
    card: YearInMusicRecapCard.Habits,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
) {
    val ink = tone.ink()
    val locale = Locale.getDefault()
    val habits = card.habits
    val weekdayFull =
        remember(habits.favouriteWeekday, locale) {
            habits.favouriteWeekday?.let { DayOfWeek.of(it).getDisplayName(java.time.format.TextStyle.FULL, locale) }
        }
    val weekdayShort =
        remember(habits.favouriteWeekday, locale) {
            habits.favouriteWeekday?.let { DayOfWeek.of(it).getDisplayName(java.time.format.TextStyle.SHORT, locale) }
        }
    val hourText =
        remember(habits.favouriteHour, locale) {
            habits.favouriteHour?.let { hour ->
                DateTimeFormatter.ofPattern("h a", locale).format(LocalTime.of(hour, 0))
            }
        }

    RecapPage(applySafeContentInsets = applySafeContentInsets) {
        Column(modifier = Modifier.fillMaxSize()) {
            RecapEyebrow(
                text = stringResource(R.string.recap_habits_title),
                tone = tone,
                modifier = Modifier.recapEntrance(motion, blur = 8f),
            )
            Spacer(modifier = Modifier.height(26.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                RecapRing(
                    fraction = habits.activeDays / 365f,
                    label = formatCount(habits.activeDays.toLong()),
                    sublabel = stringResource(R.string.recap_habits_ring_days),
                    ringSize = 96.dp,
                    strokeWidth = 10.dp,
                    tone = tone,
                    modifier = Modifier.recapEntrance(motion, delay = 80, fromY = 22f, blur = 10f),
                )
                RecapRing(
                    fraction = 1f / 7f,
                    label = weekdayShort?.uppercase(locale = locale) ?: "—",
                    sublabel = stringResource(R.string.recap_habits_ring_weekday),
                    ringSize = 96.dp,
                    strokeWidth = 10.dp,
                    tone = tone,
                    modifier = Modifier.recapEntrance(motion, delay = 170, fromY = 22f, blur = 10f),
                )
                RecapRing(
                    fraction = ((habits.favouriteHour ?: 0) + 1) / 24f,
                    label = hourText ?: "—",
                    sublabel = stringResource(R.string.recap_habits_ring_hour),
                    ringSize = 96.dp,
                    strokeWidth = 10.dp,
                    tone = tone,
                    modifier = Modifier.recapEntrance(motion, delay = 260, fromY = 22f, blur = 10f),
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            if (weekdayFull != null) {
                RecapFitText(
                    text = stringResource(R.string.recap_habits_statement, weekdayFull),
                    style = RecapType.statementLarge.copy(fontSize = 33.sp, lineHeight = 40.sp),
                    color = ink,
                    minSize = 23.sp,
                    maxSize = 33.sp,
                    maxLines = 3,
                    softWrap = true,
                    modifier = Modifier.fillMaxWidth().recapEntrance(motion, delay = 360, fromY = 26f, blur = 12f),
                )
            }
            if (hourText != null) {
                Text(
                    text = stringResource(R.string.recap_habits_meta, formatCount(habits.activeDays.toLong()), hourText),
                    style = RecapType.rowMeta.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    color = ink.copy(alpha = 0.8f),
                    modifier =
                        Modifier.padding(top = 10.dp).recapEntrance(motion, delay = 460, fromY = 16f, blur = 8f),
                )
            }
            Text(
                text = stringResource(R.string.recap_habits_footer),
                style = RecapType.footer,
                color = ink.copy(alpha = 0.66f),
                modifier =
                    Modifier.padding(top = 16.dp).recapEntrance(motion, delay = 540, blur = 6f),
            )
        }
    }
}

/**
 * The long arc: the reel's one page that reaches past its own year.
 *
 * The day the history starts opens the page as its eyebrow, the distinct songs played since
 * carry it as the figure, and the caption admits what the number can't — that a few of them
 * mattered far more than the rest. Only shown when the first play predates the reel's year:
 * inside a first year there is no arc, just the totals.
 */
@Composable
internal fun SinceRecapCard(
    card: YearInMusicRecapCard.Since,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
) {
    val ink = tone.ink()
    val locale = Locale.getDefault()
    val dateText =
        remember(card.firstPlayedOn, locale) {
            card.firstPlayedOn.format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale))
        }

    RecapPage(applySafeContentInsets = applySafeContentInsets) {
        Column(modifier = Modifier.fillMaxSize()) {
            RecapEyebrow(
                text = stringResource(R.string.recap_since_eyebrow, dateText),
                tone = tone,
                modifier = Modifier.recapEntrance(motion, blur = 8f),
            )
            Spacer(modifier = Modifier.weight(1f))
            RecapFitText(
                text = formatCount(card.tracks.toLong()),
                style = RecapType.statementLarge.copy(fontSize = 92.sp, lineHeight = 96.sp),
                color = ink,
                minSize = 48.sp,
                maxSize = 92.sp,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .offset(x = DisplayBleed)
                        .recapEntrance(motion, delay = 90, fromY = 40f, initialScale = 0.94f, blur = 16f),
            )
            Text(
                text = stringResource(R.string.recap_since_statement),
                style = RecapType.statementLarge,
                fontWeight = FontWeight.SemiBold,
                color = ink.copy(alpha = 0.92f),
                modifier =
                    Modifier
                        .offset(x = DisplayBleed)
                        .padding(top = 4.dp)
                        .recapEntrance(motion, delay = 220, fromY = 24f, blur = 12f),
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = stringResource(R.string.recap_since_caption),
                style = RecapType.rowMeta.copy(fontSize = 15.sp, lineHeight = 20.sp),
                color = ink.copy(alpha = 0.75f),
                modifier = Modifier.recapEntrance(motion, delay = 340, fromY = 16f, blur = 8f),
            )
            Text(
                text = stringResource(R.string.recap_since_footer),
                style = RecapType.footer,
                color = ink.copy(alpha = 0.66f),
                modifier =
                    Modifier.padding(top = 14.dp).recapEntrance(motion, delay = 420, blur = 6f),
            )
        }
    }
}

/**
 * The longest run of days with music on, stated the way the reader will check it.
 *
 * A streak is a claim about a calendar, so the page gives the figure, then the window it fell
 * in, and nothing that could distract from either. The note underneath is the only flourish:
 * the run's own arithmetic does the persuading.
 */
@Composable
internal fun LongestStreakRecapCard(
    card: YearInMusicRecapCard.LongestStreak,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
) {
    val ink = tone.ink()
    val days = remember(card.days) { maxOf(card.days, 1) }
    val streakFigure =
        stringResource(
            R.string.year_in_music_streak_figure,
            pluralStringResource(R.plurals.year_in_music_streak_days, days, days),
        )
    val span =
        stringResource(
            R.string.year_in_music_streak_span,
            remember(card.startDay) { shortDate(card.startDay) },
            remember(card.endDay) { shortDate(card.endDay) },
        )

    Box(modifier = Modifier.fillMaxSize()) {
        // A warm radial breath behind the copy: the page is otherwise a flat scene colour, and
        // the figure needs something under it so it does not sit on dead flatness.
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.15f to scene.glows.first().copy(alpha = 0.22f),
                            0.75f to Color.Transparent,
                        ),
                    ),
        )
        RecapPage(applySafeContentInsets = applySafeContentInsets) {
            Column(modifier = Modifier.fillMaxSize()) {
                RecapEyebrow(
                    text = stringResource(R.string.year_in_music_streak_title),
                    tone = tone,
                    modifier = Modifier.recapEntrance(motion, blur = 8f),
                )
                Spacer(modifier = Modifier.height(14.dp))
                // The sentence, then the figure it is about, set as the largest thing on the page.
                RecapFitText(
                    text = stringResource(R.string.year_in_music_streak_lead),
                    style = RecapType.statement.copy(fontSize = 30.sp, lineHeight = 38.sp),
                    color = ink.copy(alpha = 0.92f),
                    minSize = 21.sp,
                    maxSize = 30.sp,
                    maxLines = 3,
                    softWrap = true,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .recapEntrance(motion, delay = 80, fromY = 26f, blur = 12f),
                )
                RecapFitText(
                    text = streakFigure,
                    style = RecapType.statementLarge.copy(fontSize = 56.sp, lineHeight = 58.sp),
                    color = ink,
                    minSize = 34.sp,
                    maxSize = 56.sp,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                            .recapEntrance(motion, delay = 150, fromY = 34f, blur = 14f),
                )
                Text(
                    text = span,
                    style = RecapType.caption.copy(fontSize = 14.sp),
                    color = tone.secondaryInk(),
                    modifier = Modifier.padding(top = 6.dp).recapEntrance(motion, delay = 240, blur = 8f),
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.recap_streak_note),
                    style = RecapType.rowMeta.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    color = tone.secondaryInk(),
                    modifier = Modifier.recapEntrance(motion, delay = 480, blur = 8f),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.year_in_music_streak_footer),
                    style = RecapType.footer,
                    color = ink.copy(alpha = 0.66f),
                    modifier = Modifier.recapEntrance(motion, delay = 560, blur = 6f),
                )
            }
        }
    }
}

/** "12 Feb" for the streak's date line, from the ISO keys the calendar stores. */
private fun shortDate(isoDay: String): String =
    runCatching {
        LocalDate
            .parse(isoDay)
            .format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }.getOrDefault(isoDay)


/**
 * The five tracks that owned the year, in one editorial ladder.
 *
 * The reference makes its type do the work: numerals bigger than the rows that hold them, art
 * cropped hard into the page. Here the leader gets a full-width cover with its rank set ghosted
 * behind the title, and ranks two to five sit on hairline rules with oversized outlined numerals
 * hanging off the left gutter.
 */
@Composable
internal fun TopSongsRecapCard(
    card: YearInMusicRecapCard.TopSongs,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
) {
    val ink = tone.ink()
    val songs = card.songs.take(5)
    val leader = songs.firstOrNull()
    val rest = songs.drop(1)

    Box(modifier = Modifier.fillMaxSize()) {
        // The same treatment the artists page gets, and for the same reason: a tall blurred
        // print of the leader held in its own clipped box, with a wash over it that reaches
        // full opacity before the rows start. The clip is what keeps the blurred image's own
        // edge from showing, and ending on an opaque stop is what removes the seam: the page
        // below the art has to be the page the rows sit on, not a shade of it.
        if (leader != null) {
            Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                AsyncImage(
                    model = rememberOfflineArtworkImageRequest(leader.thumbnailUrl),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.58f)
                            .align(Alignment.TopCenter)
                            .blur(46.dp)
                            .recapHeroBreath(motion, initialScale = 1.22f),
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.00f to scene.base[2].copy(alpha = 0.30f),
                                    0.30f to scene.base[1].copy(alpha = 0.58f),
                                    0.62f to scene.base[0].copy(alpha = 0.96f),
                                    1.00f to scene.base[0],
                                ),
                            ),
                )
            }
        }

        RecapPage(applySafeContentInsets = applySafeContentInsets) {
            // The page is measured before it is laid out: on a tall phone every row fits at its
            // natural size, and on a short one the leader's cover concedes height first so the
            // five ranks never get pushed past the share button.
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val compact = maxHeight < 660.dp
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = stringResource(R.string.top_songs).uppercase(),
                        style = RecapType.eyebrow.copy(fontSize = 17.sp, letterSpacing = 2.6.sp),
                        fontWeight = FontWeight.Bold,
                        color = ink,
                        modifier = Modifier.recapEntrance(motion, blur = 10f),
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    if (leader != null) {
                        LeaderSong(song = leader, tone = tone, motion = motion, compact = compact)
                    }
                    if (rest.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(if (compact) 16.dp else 22.dp))
                        rest.forEachIndexed { index, song ->
                            if (index > 0) {
                                RecapDivider(
                                    tone = tone,
                                    modifier = Modifier.padding(vertical = if (compact) 6.dp else 9.dp),
                                )
                            }
                                RankedSongRow(
                                rank = index + 2,
                                song = song,
                                tone = tone,
                                compact = compact,
                                modifier =
                                    Modifier.recapEntrance(
                                        motion,
                                        delay = 300 + index * 80,
                                        fromX = 24f,
                                        fromY = 0f,
                                        blur = 6f,
                                    ),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = stringResource(R.string.year_in_music_top_songs_footer),
                        style = RecapType.footer,
                        color = ink.copy(alpha = 0.66f),
                        modifier = Modifier.recapEntrance(motion, delay = 640, blur = 6f),
                    )
                }
            }
        }
    }
}

/**
 * Rank one: an offset spread, the way the reference composes its pages.
 *
 * A giant cover on one side and the number and facts stacked on the other, with a ghosted "1"
 * bleeding off the top corner and the title hanging beneath the facts. Nothing is centred; the
 * asymmetry is the point.
 */
@Composable
private fun LeaderSong(
    song: SongWithStats,
    tone: RecapTone,
    motion: () -> Long,
    compact: Boolean,
) {
    val ink = tone.ink()
    Box(modifier = Modifier.fillMaxWidth().recapEntrance(motion, delay = 120, fromY = 34f, blur = 0f)) {
        RecapGhostNumeral(
            text = "1",
            tone = tone,
            fontSize = 176.sp,
            fillAlpha = 0.16f,
            strokeAlpha = 0.5f,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 26.dp, y = (-40).dp),
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .weight(1.18f)
                            .aspectRatio(if (compact) 1.3f else 1f)
                            .shadow(elevation = 26.dp, shape = RoundedCornerShape(10.dp), clip = false),
                ) {
                    RecapArtwork(
                        artwork = song.thumbnailUrl,
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(10.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(0.82f).align(Alignment.CenterVertically),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = formatCount(song.songCountListened.toLong()),
                        style = RecapType.statementLarge.copy(fontSize = 44.sp, lineHeight = 46.sp),
                        fontWeight = FontWeight.Black,
                        color = ink,
                        letterSpacing = (-2).sp,
                        maxLines = 1,
                    )
                    Text(
                        text = stringResource(R.string.year_in_music_plays_short).uppercase(),
                        style = RecapType.eyebrow.copy(fontSize = 12.sp, letterSpacing = 2.sp),
                        color = ink.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    RecapDivider(tone = tone)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = makeTimeString(song.timeListened ?: 0L),
                        style = RecapType.caption.copy(fontSize = 14.sp),
                        color = ink.copy(alpha = 0.82f),
                        maxLines = 2,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = song.title,
                style = RecapType.title.copy(fontSize = 33.sp, lineHeight = 37.sp),
                fontWeight = FontWeight.Bold,
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.recapEntrance(motion, delay = 220, blur = 10f),
            )
        }
    }
}

@Composable
private fun RankedSongRow(
    rank: Int,
    song: SongWithStats,
    tone: RecapTone,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // The numeral hangs off the gutter, oversized and outlined, the way a magazine sets a
        // list number — it takes real space, but as an outline it never competes with the art.
        Box(modifier = Modifier.width(38.dp), contentAlignment = Alignment.CenterStart) {
            RecapGhostNumeral(
                text = rank.toString(),
                tone = tone,
                fillAlpha = 0.1f,
                strokeAlpha = 0.42f,
            )
        }
        RecapArtwork(
            artwork = song.thumbnailUrl,
            modifier = Modifier.size(if (compact) 40.dp else 48.dp),
            shape = RoundedCornerShape(7.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = RecapType.rowTitle.copy(fontSize = 17.sp, lineHeight = 21.sp),
                color = tone.ink(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = playsLabel(song.songCountListened.toLong()),
                style = RecapType.caption,
                color = tone.secondaryInk(),
                maxLines = 1,
            )
        }
        Text(
            text = makeTimeString(song.timeListened ?: 0L),
            style = RecapType.caption,
            color = tone.secondaryInk(),
            maxLines = 1,
        )
    }
}

@Composable
internal fun TopArtistsRecapCard(
    card: YearInMusicRecapCard.TopArtists,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
    onArtistLongClick: (Artist) -> Unit,
) {
    val standout = card.artists.firstOrNull()
    val rest = card.artists.drop(1).take(4)
    val ink = tone.ink()

    Box(modifier = Modifier.fillMaxSize()) {
        // The page's art is the leader's own portrait: a tall blurred print of it bleeding past
        // both edges, so the olive scene reads as a wash over the artist rather than a flat field.
        if (standout?.artist?.thumbnailUrl != null) {
            Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                AsyncImage(
                    model = rememberOfflineArtworkImageRequest(standout.artist.thumbnailUrl),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.62f)
                            .align(Alignment.TopCenter)
                            .blur(46.dp)
                            .recapHeroBreath(motion, initialScale = 1.22f),
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.00f to scene.base[2].copy(alpha = 0.30f),
                                    0.30f to scene.base[1].copy(alpha = 0.58f),
                                    0.62f to scene.base[0].copy(alpha = 0.96f),
                                    1.00f to scene.base[0],
                                ),
                            ),
                )
            }
        }

        RecapPage(applySafeContentInsets = applySafeContentInsets) {
            Column(modifier = Modifier.fillMaxSize()) {
                RecapEyebrow(
                    text = stringResource(R.string.top_artists),
                    tone = tone,
                    modifier = Modifier.recapEntrance(motion, blur = 8f),
                )
                if (standout != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    ArtistHero(
                        artist = standout,
                        tone = tone,
                        motion = motion,
                        onLongClick = { onArtistLongClick(standout) },
                    )
                }
                if (rest.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    rest.forEachIndexed { index, artist ->
                        if (index > 0) RecapDivider(tone = tone, modifier = Modifier.padding(vertical = 9.dp))
                        RankedArtistRow(
                            rank = index + 2,
                            artist = artist,
                            tone = tone,
                            onLongClick = { onArtistLongClick(artist) },
                            modifier =
                                Modifier.recapEntrance(
                                    motion,
                                    delay = 300 + index * 80,
                                    fromX = 22f,
                                    fromY = 0f,
                                    blur = 6f,
                                ),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.year_in_music_ranked_artists),
                    style = RecapType.footer,
                    color = ink.copy(alpha = 0.78f),
                    modifier = Modifier.recapEntrance(motion, delay = 680, blur = 6f),
                )
            }
        }
    }
}

/**
 * The #1 artist, set as a poster: the name leads at display size, the minutes follow as the
 * supporting line, and a ghosted numeral hangs over the far corner of the block.
 */
@Composable
private fun ArtistHero(
    artist: Artist,
    tone: RecapTone,
    motion: () -> Long,
    onLongClick: () -> Unit,
) {
    val ink = tone.ink()
    val minutes = formatCount(((artist.timeListened ?: 0) / 60_000).toLong())
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                // Long press only: an empty onClick would register the row as a button that
                // TalkBack announces and then does nothing when activated.
                .pointerInput(artist.id) {
                    detectTapGestures(onLongPress = { onLongClick() })
                },
    ) {
        RecapGhostNumeral(
            text = "1",
            tone = tone,
            fontSize = 200.sp,
            fillAlpha = 0.10f,
            strokeAlpha = 0.34f,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 30.dp, y = (-52).dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().recapEntrance(motion, delay = 90, fromY = 30f, blur = 0f),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Portrait large enough to be the subject, ringed so it still reads as a circle
            // against the blurred print behind it.
            Box(
                modifier =
                    Modifier
                        .size(152.dp)
                        .shadow(elevation = 22.dp, shape = CircleShape, clip = false),
            ) {
                RecapArtistPortrait(artwork = artist.artist.thumbnailUrl, modifier = Modifier.fillMaxSize())
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AutoResizeText(
                    text = artist.artist.name,
                    fontSizeRange = FontSizeRange(min = 20.sp, max = 40.sp),
                    style = RecapType.title.copy(fontSize = 38.sp, lineHeight = 42.sp),
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    maxLines = 3,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.year_in_music_minutes_line, minutes),
                    style = RecapType.caption.copy(fontSize = 14.sp),
                    color = ink.copy(alpha = 0.76f),
                    modifier = Modifier.recapEntrance(motion, delay = 280, blur = 8f),
                )
            }
        }
    }
}

@Composable
private fun RankedArtistRow(
    rank: Int,
    artist: Artist,
    tone: RecapTone,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                // Long press only, for the same reason as the hero above.
                .pointerInput(artist.id) {
                    detectTapGestures(onLongPress = { onLongClick() })
                },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // The rank hangs in the gutter as an outline, matching the song ladder beside it.
        Box(modifier = Modifier.width(34.dp), contentAlignment = Alignment.CenterStart) {
            RecapGhostNumeral(
                text = rank.toString(),
                tone = tone,
                fontSize = 60.sp,
                fillAlpha = 0.1f,
                strokeAlpha = 0.4f,
            )
        }
        RecapArtistPortrait(
            artwork = artist.artist.thumbnailUrl,
            modifier = Modifier.size(44.dp),
        )
        Text(
            text = artist.artist.name,
            style = RecapType.rowTitle.copy(fontSize = 18.sp),
            fontWeight = FontWeight.Bold,
            color = tone.ink(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = makeTimeString((artist.timeListened ?: 0).toLong()),
            style = RecapType.caption,
            color = tone.secondaryInk(),
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Albums
// ---------------------------------------------------------------------------------------------

/**
 * The records that kept coming back.
 *
 * Same language as the songs and artists pages: a blurred print of the leader's cover carries the
 * page, the leader gets an offset spread with a ghosted numeral bleeding off the corner, and the
 * remaining four sit on hairline rules with outlined ranks in the gutter.
 */
@Composable
internal fun TopAlbumsRecapCard(
    card: YearInMusicRecapCard.TopAlbums,
    scene: RecapScene,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
    onAlbumLongClick: (Album) -> Unit,
) {
    // Four albums, not five: the leader plus three ranked rows is what the card can hold above
    // its footer and the floating share pill. A fifth row was being cut in half by the card edge.
    val albums = card.albums.take(4)
    val leader = albums.firstOrNull()
    val rest = albums.drop(1).take(3)
    val ink = tone.ink()

    Box(modifier = Modifier.fillMaxSize()) {
        // Same construction as the songs page. The album leader is a squarer print than the
        // track's, so the art sits a little lower and the wash reaches full opacity sooner,
        // but the principle is identical: clipped, opaque by the time the first row starts.
        if (leader != null) {
            Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                AsyncImage(
                    model = rememberOfflineArtworkImageRequest(leader.thumbnailUrl),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.62f)
                            .align(Alignment.TopCenter)
                            .blur(46.dp)
                            .recapHeroBreath(motion, initialScale = 1.22f),
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.00f to scene.base[2].copy(alpha = 0.26f),
                                    0.34f to scene.base[1].copy(alpha = 0.55f),
                                    0.66f to scene.base[0].copy(alpha = 0.97f),
                                    1.00f to scene.base[0],
                                ),
                            ),
                )
            }
        }

        RecapPage(applySafeContentInsets = applySafeContentInsets) {
            Column(modifier = Modifier.fillMaxSize()) {
                RecapEyebrow(
                    text = stringResource(R.string.top_albums),
                    tone = tone,
                    modifier = Modifier.recapEntrance(motion, blur = 8f),
                )
                Spacer(modifier = Modifier.height(18.dp))
                if (leader != null) {
                    AlbumLeader(
                        album = leader,
                        ink = ink,
                        tone = tone,
                        motion = motion,
                        onLongClick = { onAlbumLongClick(leader) },
                    )
                }
                if (rest.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    rest.forEachIndexed { index, album ->
                        if (index > 0) {
                            RecapDivider(tone = tone, modifier = Modifier.padding(vertical = 9.dp))
                        }
                        RankedAlbumRow(
                            rank = index + 2,
                            album = album,
                            tone = tone,
                            onLongClick = { onAlbumLongClick(album) },
                            modifier =
                                Modifier.recapEntrance(
                                    motion,
                                    delay = 300 + index * 80,
                                    fromX = 24f,
                                    fromY = 0f,
                                    blur = 6f,
                                ),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.year_in_music_top_albums_footer),
                    style = RecapType.footer,
                    color = ink.copy(alpha = 0.72f),
                    modifier = Modifier.recapEntrance(motion, delay = 660, blur = 6f),
                )
            }
        }
    }
}

/**
 * Rank one: the cover large on the left, its facts stacked on the right, a ghosted "1" hanging
 * off the top corner — the same offset spread the songs page uses, so the reel reads as a set.
 */
@Composable
private fun AlbumLeader(
    album: Album,
    ink: Color,
    tone: RecapTone,
    motion: () -> Long,
    onLongClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .pointerInput(album.id) {
                    detectTapGestures(onLongPress = { onLongClick() })
                },
    ) {
        RecapGhostNumeral(
            text = "1",
            tone = tone,
            fontSize = 176.sp,
            fillAlpha = 0.14f,
            strokeAlpha = 0.4f,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 26.dp, y = (-40).dp),
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .recapEntrance(motion, delay = 120, fromY = 34f, initialScale = 1f, blur = 0f),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .weight(1.18f)
                        .aspectRatio(1f)
                        .shadow(elevation = 26.dp, shape = RoundedCornerShape(10.dp), clip = false),
            ) {
                RecapArtwork(
                    artwork = album.thumbnailUrl,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(10.dp),
                )
            }
            Column(
                modifier = Modifier.weight(0.82f).align(Alignment.CenterVertically),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = album.album.title,
                    style = RecapType.title.copy(fontSize = 26.sp, lineHeight = 29.sp),
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.recapEntrance(motion, delay = 200, blur = 10f),
                )
                val artists = album.artists.take(2).joinToString(" / ") { it.name }
                if (artists.isNotBlank()) {
                    Text(
                        text = artists,
                        style = RecapType.caption.copy(fontSize = 14.sp, lineHeight = 18.sp),
                        color = tone.secondaryInk(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.recapEntrance(motion, delay = 260, blur = 8f),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                RecapDivider(tone = tone)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = makeTimeString(album.timeListened ?: 0L),
                    style = RecapType.caption.copy(fontSize = 14.sp),
                    color = tone.secondaryInk(),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun RankedAlbumRow(
    rank: Int,
    album: Album,
    tone: RecapTone,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .pointerInput(album.id) {
                    detectTapGestures(onLongPress = { onLongClick() })
                },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.width(38.dp), contentAlignment = Alignment.CenterStart) {
            RecapGhostNumeral(
                text = rank.toString(),
                tone = tone,
                fillAlpha = 0.1f,
                strokeAlpha = 0.34f,
            )
        }
        RecapArtwork(
            artwork = album.thumbnailUrl,
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(7.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.album.title,
                style = RecapType.rowTitle.copy(fontSize = 17.sp, lineHeight = 21.sp),
                color = tone.ink(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val artists = album.artists.take(2).joinToString(" / ") { it.name }
            if (artists.isNotBlank()) {
                Text(
                    text = artists,
                    style = RecapType.caption,
                    color = tone.secondaryInk(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = makeTimeString(album.timeListened ?: 0L),
            style = RecapType.caption,
            color = tone.secondaryInk(),
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Summary — the Replay "your year at a glance" page
// ---------------------------------------------------------------------------------------------

@Composable
internal fun SummaryRecapCard(
    card: YearInMusicRecapCard.Summary,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
) {
    val ink = tone.ink()
    val minutes = (card.totalListeningTime / 60_000L).coerceAtLeast(if (card.totalListeningTime > 0L) 1L else 0L)
    val topSongLabel = stringResource(R.string.year_in_music_summary_top_song)
    val topArtistLabel = stringResource(R.string.year_in_music_summary_top_artist)
    val topAlbumLabel = stringResource(R.string.albums)
    val picks =
        remember(card, topSongLabel, topArtistLabel, topAlbumLabel) {
            buildList {
                card.topArtists.firstOrNull()?.let { add(topArtistLabel to it.artist.thumbnailUrl) }
                card.topSongs.firstOrNull()?.let { add(topSongLabel to it.thumbnailUrl) }
                card.topAlbums.firstOrNull()?.let { add(topAlbumLabel to it.thumbnailUrl) }
            }
        }
    // The chrome row — story segments and the two round controls — is drawn over the top of the
    // page rather than above it, which a short caption can live with and a full-width line of
    // display type cannot. This page is the one whose headline runs edge to edge, so it pays for
    // the clearance itself.
    RecapPage(
        applySafeContentInsets = applySafeContentInsets,
        modifier = Modifier.padding(top = 56.dp),
    ) {
        // One box, two layers. The year is painted first and the copy second, so the figures and
        // the three covers sit on top of the big numerals instead of beside them: the numeral is
        // the card's terrain, not a line of text with room left around it.
        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                // The frame's own height, not the padded box inside it: the numerals are allowed to
                // run past the padding, so that is the height they have to be legible within. The
                // bottom of that box IS the clearance rather than a padding on top of it, which is
                // why only the top of the card is added twice.
                val pageHeight =
                    maxHeight +
                        CardPadding +
                        56.dp +
                        (if (applySafeContentInsets) FloatingControlsClearance else CardPadding)
                // Four digits at 0.605em each minus the tracking: the whole run measures 2.06 times
                // the type size, and both of those numbers were measured off an exported card rather
                // than trusted from metrics tables. 0.47 of the frame is the largest size that lands
                // the run inside the page. At 470sp the run was about 1125dp on an 817dp frame, which
                // centred the first and last figure on the edge of the card and cut each of them in
                // half — a shape, not a year.
                val yearSize = pageHeight * 0.47f
                // Spelled in dp and converted once, so a reader running a large system font scale
                // gets the same rail at the same size instead of one that overruns the frame.
                val yearFont = with(LocalDensity.current) { yearSize.toSp() }
                // No lean is set here, and that is the whole placement: what a turned line throws
                // across the card is the height of the glyphs, not the length of the run, and that
                // band rides about a third of a size to the LEFT of the point it turns around,
                // because digits sit above their baseline. Centring the block is therefore what
                // puts the rail against the left edge and lets it bleed past the frame. Measured at
                // 0.32 of a size, so it holds on any frame by itself, where a fixed offset would
                // only happen to land right on the one screen it was tuned on.
                Text(
                    text = card.year.toString(),
                    // The required box is what the turn happens about, and it has to be as long as
                    // the run: asking for a box wider than the column is how the ink ends up
                    // centred on that point while the layout keeps the column's width, and it is what
                    // lets the card crop the line instead of the text run truncating itself.
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .requiredWidth(pageHeight * 1.2f)
                            .requiredHeight(yearSize * 1.91f)
                            // Only the slide, nothing else: the rail arrives from the right with
                            // the copy and then stops. No blur to sit on a layer this size, no
                            // scale to breathe under it, no drift to keep it moving after that —
                            // the year is the field of the page, and a field that keeps animating
                            // reads as an effect laid over the top of it.
                            .recapEntrance(
                                motion,
                                delay = 240,
                                fromX = 120f,
                                fromY = 0f,
                                blur = 0f,
                            ).rotate(-90f),
                    style =
                        RecapType.heroStatement.copy(
                            fontSize = yearFont,
                            // The line box the glyphs are centred in, at the ratio the drift was
                            // measured against: change one without the other and the rail walks.
                            lineHeight = yearFont * 1.91f,
                            fontWeight = FontWeight.Black,
                            letterSpacing = yearFont * (-0.12f),
                        ),
                    // Not black: a quarter of the page's own ink over its own field is about a fifth
                    // darker than whichever stop of the gradient it lands on, so it stays darker than
                    // everything it sits under while the small type on top of it keeps its contrast.
                    color =
                        if (tone == RecapTone.LIGHT) {
                            ink.copy(alpha = 0.24f)
                        } else {
                            Color.White.copy(alpha = 0.18f)
                        },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
            }
            Column(modifier = Modifier.fillMaxSize()) {
                // Flush left like every other page in the reel: the closing frame is the one people
                // post, so it earns its scale from one large line and one large numeral, not from
                // decoration spread around the edges.
                RecapEyebrow(
                    text = stringResource(R.string.year_in_music),
                    tone = tone,
                    modifier = Modifier.recapEntrance(motion, blur = 10f),
                )
                Spacer(modifier = Modifier.height(10.dp))
                RecapFitText(
                    text = stringResource(R.string.year_in_music_conclusion_title),
                    style = RecapType.heroStatement.copy(fontWeight = FontWeight.Black),
                    color = ink,
                    minSize = 26.sp,
                    maxSize = 54.sp,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .recapEntrance(
                                motion,
                                delay = 110,
                                fromY = 34f,
                                initialScale = 0.96f,
                                blur = 14f,
                            ),
                )
                Spacer(modifier = Modifier.height(24.dp))
                RecapDivider(tone, modifier = Modifier.recapEntrance(motion, delay = 200, fromY = 12f))
                Spacer(modifier = Modifier.height(20.dp))
                val cells =
                    buildList {
                        add(stringResource(R.string.year_in_music_summary_stat_minutes) to formatCount(minutes))
                        add(stringResource(R.string.year_in_music_summary_stat_days) to formatCount(card.activeDays))
                        add(stringResource(R.string.year_in_music_summary_stat_songs) to formatCount(card.totalSongsPlayed))
                        // The fourth cell takes whatever the year actually has: the record it kept
                        // going back to, and failing that the person. A hole in a two-by-two grid is
                        // the one thing this shape cannot carry, so the cell is filled or the last row
                        // is short — never half-empty.
                        val album = card.topAlbums.firstOrNull()
                        val artist = card.topArtists.firstOrNull()
                        if (album != null) {
                            add(stringResource(R.string.year_in_music_summary_top_album) to album.album.title)
                        } else if (artist != null) {
                            add(topArtistLabel to artist.artist.name)
                        }
                    }
                cells.chunked(2).forEachIndexed { row, rowCells ->
                    if (row > 0) {
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        rowCells.forEachIndexed { column, (label, value) ->
                            SummaryCell(
                                label = label,
                                value = value,
                                tone = tone,
                                motion = motion,
                                delay = 240 + (row * 2 + column) * 70,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        // A lonely last cell keeps its column instead of stretching across the card.
                        if (rowCells.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                // Whatever height the page has left over is spent at the bottom of it, below the
                // grid. The numerals in the layer above run down through this row, so the covers
                // are where the frame resolves: what they carry is the year, what they leave is the
                // field. It is also why that layer stays at a quarter of the ink — type has to be
                // read across it, and a black mass would swallow the captions under it.
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (picks.isNotEmpty()) {
                        // The three faces of the year, in one quiet rank-free row, riding over the
                        // numeral so the frame ends on the music rather than on the arithmetic.
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .recapEntrance(
                                        motion,
                                        delay = 600,
                                        fromY = 28f,
                                        initialScale = 0.92f,
                                        blur = 0f,
                                    ),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                picks.forEachIndexed { index, (label, artwork) ->
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        // Lifted off the page rather than printed on it: the shadow is
                                        // what says the artwork is above the numeral and not merely in
                                        // front of a colour that happens to be darker.
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .shadow(
                                                        elevation = 16.dp,
                                                        shape = if (index == 0) CircleShape else RoundedCornerShape(12.dp),
                                                        clip = false,
                                                    ),
                                        ) {
                                            RecapArtwork(
                                                artwork = artwork,
                                                modifier = Modifier.fillMaxSize(),
                                                shape = if (index == 0) CircleShape else RoundedCornerShape(12.dp),
                                            )
                                        }
                                        Text(
                                            text = label,
                                            style = RecapType.caption.copy(fontSize = 11.sp, lineHeight = 14.sp),
                                            color = tone.secondaryInk(),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // The wordmark used to sit a hair under the first cover's label. The gap is
                    // paid for out of the empty band above, which the numerals are only glad to
                    // have crossed, and the sign-off keeps its place on the bottom line: the 92dp
                    // of clearance under it is what keeps the chrome's round buttons off the art.
                    Spacer(modifier = Modifier.height(34.dp))
                }
                // The sign-off is the mark alone. The reel closes itself when this segment ends, so
                // a way out would be a second exit the page does not need to advertise — and the
                // stamp that used to sit beside it said aloud what the whole frame already shows.
                RecapSignature(
                    text = stringResource(R.string.app_name),
                    tone = tone,
                    modifier = Modifier.fillMaxWidth().recapEntrance(motion, delay = 700, blur = 6f),
                )
            }
        }
    }
}

/**
 * One cell of the closing grid: the label in tracked caps over the figure, the pair flush left
 * like the rest of the reel.
 *
 * The figure is measured to its own column rather than set at a fixed size, because the honest
 * range of these values is wide — four digits of minutes beside a two-digit day count, and a whole
 * album title beside both — and a cell that clips a comma is worse than one that steps down a
 * point or breaks onto a second line.
 */
@Composable
private fun SummaryCell(
    label: String,
    value: String,
    tone: RecapTone,
    motion: () -> Long,
    delay: Int,
    modifier: Modifier = Modifier,
) {
    val wraps = value.length > 16
    Column(
        modifier = modifier.recapEntrance(motion, delay = delay, fromY = 20f, blur = 8f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = RecapType.caption.copy(fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 1.sp),
            color = tone.secondaryInk(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        RecapFitText(
            text = value,
            style =
                RecapType.rowTitle.copy(
                    fontSize = 28.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                ),
            color = tone.ink(),
            minSize = 16.sp,
            maxSize = 32.sp,
            maxLines = if (wraps) 2 else 1,
            softWrap = wraps,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Empty state
// ---------------------------------------------------------------------------------------------

@Composable
internal fun EmptyRecapCard(
    card: YearInMusicRecapCard.Empty,
    tone: RecapTone,
    motion: () -> Long,
    applySafeContentInsets: Boolean,
) {
    val ink = tone.ink()
    RecapPage(applySafeContentInsets = applySafeContentInsets) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(color = ink.copy(alpha = 0.14f), shape = CircleShape, contentColor = ink) {
                Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.stats), contentDescription = null, Modifier.size(26.dp))
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.year_in_music_empty_title),
                style = RecapType.statement,
                color = ink,
                modifier = Modifier.recapEntrance(motion, delay = 120, fromY = 26f, blur = 14f),
            )
            Spacer(modifier = Modifier.height(10.dp))
            val periodLabel =
                card.month?.let { month ->
                    Month.of(month).getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()) + " " + card.year
                } ?: card.year.toString()
            Text(
                text =
                    if (card.month == null) {
                        stringResource(R.string.year_in_music_empty_subtitle, card.year)
                    } else {
                        stringResource(R.string.recap_empty_subtitle_month, periodLabel)
                    },
                style = RecapType.rowMeta.copy(fontSize = 16.sp, lineHeight = 22.sp),
                color = tone.secondaryInk(),
                modifier = Modifier.recapEntrance(motion, delay = 220, blur = 10f),
            )
        }
    }
}
