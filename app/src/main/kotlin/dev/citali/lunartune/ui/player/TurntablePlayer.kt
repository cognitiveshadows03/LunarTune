/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.citali.lunartune.R
import dev.citali.lunartune.constants.LyricsMode
import dev.citali.lunartune.constants.LyricsModeKey
import dev.citali.lunartune.constants.SliderStyle
import dev.citali.lunartune.models.MediaMetadata
import dev.citali.lunartune.ui.component.LyricsEnhanced
import dev.citali.lunartune.ui.component.LyricsV2
import dev.citali.lunartune.ui.component.karaoke.LunarLyricsListState
import dev.citali.lunartune.ui.component.karaoke.rememberLunarLyricsListState
import dev.citali.lunartune.utils.rememberEnumPreference
import dev.citali.lunartune.viewmodels.LyricsRenderScreenState
import dev.citali.lunartune.viewmodels.LyricsRenderViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.rememberLazyListState
import dev.citali.lunartune.utils.makeTimeString

// The deck: everything on it sits on one charcoal surface, the record
// spins under its own light, and the lyrics run beneath like liner notes.
private val DeckTop = Color(0xFF141418)
private val DeckBottom = Color(0xFF0A0A0D)
private val DeckAccent = Color(0xFF2A2A32)
private val DeckText = Color.White
private val DeckSecondaryText = Color(0xFFB8B8C2)

/** one revolution of the record, in nanoseconds */
private const val REVOLUTION_NS = 1_800_000_000L

/**
 * The Turntable player style (V11): the artwork as a spinning record with
 * lyrics running underneath on the same screen — no lyrics page needed.
 * The record keeps its angle across pause, so it never snaps home.
 */
@Composable
fun TurntablePortraitContent(
    navController: NavController,
    mediaMetadata: MediaMetadata,
    artworkUrl: String?,
    playbackState: Int,
    isPlaying: Boolean,
    isLoading: Boolean,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    currentSongLiked: Boolean,
    sliderPosition: Long?,
    position: Long,
    duration: Long,
    currentFormat: dev.citali.lunartune.db.entities.FormatEntity?,
    foreground: Color,
    secondaryForeground: Color,
    onMenuClick: () -> Unit,
    onToggleLike: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSliderValueChange: (Long) -> Unit,
    onSliderValueChangeFinished: () -> Unit,
    lyricsSyncOffset: Int,
    onLyricsSyncOffsetChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    lyricsRenderViewModel: LyricsRenderViewModel? = null,
    previewMode: Boolean = false,
) {
    val lyricsMode by rememberEnumPreference(LyricsModeKey, LyricsMode.ENHANCED)

    // A preview has no view model, so it collects a single idle flow instead of
    // subscribing to a controller it will never drive (same deal as V10).
    val idleLyricsRenderState =
        remember { kotlinx.coroutines.flow.MutableStateFlow<LyricsRenderScreenState>(LyricsRenderScreenState.Loading) }
    val lyricsRenderState by (lyricsRenderViewModel?.state ?: idleLyricsRenderState)
        .collectAsStateWithLifecycle()
    val lyricsState = lyricsRenderState
    val lyricsDurationMs = duration.takeIf { it > 0L } ?: 0L
    LaunchedEffect(mediaMetadata.id, lyricsDurationMs) {
        lyricsRenderViewModel?.bind(mediaMetadata.id, lyricsDurationMs)
    }
    // List states live in this always-composed parent, so reopening the same
    // song resumes where the reader left off.
    val enhancedLyricsListState = key(mediaMetadata.id, "turntable-enhanced") { rememberLunarLyricsListState() }
    val v2LyricsListState = key(mediaMetadata.id, "turntable-v2") { rememberLazyListState() }

    val sliderPositionProvider = rememberUpdatedStateCompat(sliderPosition)

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(DeckTop, DeckBottom)),
                ),
    ) {
        // top bar: menu, title block, like
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            IconButton(onClick = onMenuClick) {
                Icon(
                    painter = painterResource(R.drawable.more_vert),
                    contentDescription = null,
                    tint = DeckText,
                )
            }
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = mediaMetadata.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DeckText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = mediaMetadata.artists.joinToString { it.name },
                    style = MaterialTheme.typography.bodyMedium,
                    color = DeckSecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onToggleLike) {
                Icon(
                    painter = painterResource(R.drawable.favorite),
                    contentDescription = null,
                    tint = if (currentSongLiked) MaterialTheme.colorScheme.primary else DeckText,
                )
            }
        }

        // the record
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
        ) {
            VinylRecord(
                artworkUrl = artworkUrl,
                isPlaying = isPlaying,
                previewMode = previewMode,
            )
        }

        // lyrics: the liner notes, always on the deck
        if (!previewMode && lyricsRenderViewModel != null) {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
            ) {
                when (lyricsMode) {
                    LyricsMode.V2 ->
                        LyricsV2(
                            lyricsState = lyricsState,
                            sliderPositionProvider = { sliderPositionProvider.value },
                            lyricsSyncOffset = lyricsSyncOffset,
                            modifier = Modifier.fillMaxSize(),
                            textColorOverride = DeckText,
                            rememberedListState = v2LyricsListState,
                            lyricsRenderViewModel = lyricsRenderViewModel,
                            isActive = true,
                        )
                    LyricsMode.ENHANCED ->
                        LyricsEnhanced(
                            lyricsState = lyricsState,
                            sliderPositionProvider = { sliderPositionProvider.value },
                            lyricsSyncOffset = lyricsSyncOffset,
                            modifier = Modifier.fillMaxSize(),
                            textColorOverride = DeckText,
                            rememberedKaraokeListState = enhancedLyricsListState,
                            lyricsRenderViewModel = lyricsRenderViewModel,
                            isActive = true,
                        )
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }

        // transport: slider, times, buttons
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            val positionValue = ((sliderPosition ?: position).coerceIn(0L, duration.coerceAtLeast(1L))).toFloat()
            val durationValue = duration.coerceAtLeast(1L).toFloat()
            StyledPlaybackSlider(
                sliderStyle = SliderStyle.Thick,
                value = positionValue / durationValue,
                valueRange = 0f..1f,
                onValueChange = { fraction -> onSliderValueChange((fraction * durationValue).toLong()) },
                onValueChangeFinished = onSliderValueChangeFinished,
                activeColor = DeckText,
                isPlaying = isPlaying,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = makeTimeString((sliderPosition ?: position).coerceAtLeast(0L)),
                    style = MaterialTheme.typography.labelMedium,
                    color = DeckSecondaryText,
                )
                Text(
                    text = "-${makeTimeString((duration - (sliderPosition ?: position)).coerceAtLeast(0L))}",
                    style = MaterialTheme.typography.labelMedium,
                    color = DeckSecondaryText,
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val noClick = MutableInteractionSource()
                Icon(
                    painter = painterResource(R.drawable.shuffle),
                    contentDescription = null,
                    tint = DeckSecondaryText.copy(alpha = 0.6f),
                    modifier =
                        Modifier
                            .size(28.dp)
                            .clickable(interactionSource = noClick, indication = null) { },
                )
                Icon(
                    painter = painterResource(R.drawable.skip_previous),
                    contentDescription = null,
                    tint = DeckText,
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clickable(interactionSource = noClick, indication = null, onClick = onPreviousClick),
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(DeckText)
                            .clickable(
                                interactionSource = noClick,
                                indication = null,
                                onClick = onPlayPauseClick,
                            ),
                ) {
                    Icon(
                        painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                        contentDescription = null,
                        tint = DeckBottom,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.skip_next),
                    contentDescription = null,
                    tint = if (canSkipNext) DeckText else DeckSecondaryText.copy(alpha = 0.5f),
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clickable(interactionSource = noClick, indication = null, onClick = onNextClick),
                )
                Icon(
                    painter = painterResource(R.drawable.repeat),
                    contentDescription = null,
                    tint = DeckSecondaryText.copy(alpha = 0.6f),
                    modifier =
                        Modifier
                            .size(28.dp)
                            .clickable(interactionSource = noClick, indication = null) { },
                )
            }
        }
    }
}

/**
 * The record itself: artwork pressed onto vinyl, groove rings, a rotating
 * sheen and a spindle. Rotation is accumulated per frame while playing, so
 * pausing freezes the disc where it stands instead of snapping home.
 */
@Composable
private fun VinylRecord(
    artworkUrl: String?,
    isPlaying: Boolean,
    previewMode: Boolean,
) {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying || previewMode) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last > 0L) angle = (angle + (now - last).toFloat() / REVOLUTION_NS * 360f) % 360f
                last = now
            }
        }
    }

    val discSize = 260.dp
    val discModifier =
        Modifier
            .size(discSize)
            .clip(CircleShape)
            .background(Color(0xFF0D0D10))
            .border(2.dp, DeckAccent, CircleShape)
            .graphicsLayer { rotationZ = angle }

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(discSize)) {
        // the spinning record
        Box(modifier = discModifier, contentAlignment = Alignment.Center) {
            if (artworkUrl != null) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .size(discSize * 0.62f)
                            .clip(CircleShape),
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .size(discSize * 0.62f)
                            .clip(CircleShape)
                            .background(DeckAccent),
                )
            }
            // the label: same artwork, smaller, like a record's centre
            if (artworkUrl != null) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .size(discSize * 0.24f)
                            .clip(CircleShape)
                            .border(2.dp, Color(0xFF0D0D10), CircleShape),
                )
            }
            // spindle
            Box(
                modifier =
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0A0D)),
            )
        }
        // the sheen does not spin with the record; it is the room's light
        Box(
            modifier =
                Modifier
                    .size(discSize)
                    .clip(CircleShape)
                    .drawWithContent {
                        drawContent()
                        drawArc(
                            brush =
                                Brush.sweepGradient(
                                    0f to Color.Transparent,
                                    0.18f to Color.White.copy(alpha = 0.10f),
                                    0.36f to Color.Transparent,
                                    1f to Color.Transparent,
                                ),
                            startAngle = -60f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = size.minDimension / 2f, cap = StrokeCap.Butt),
                        )
                    },
        )
    }
}

@Composable
private fun rememberUpdatedStateCompat(value: Long?): androidx.compose.runtime.State<Long?> =
    androidx.compose.runtime.rememberUpdatedState(value)
