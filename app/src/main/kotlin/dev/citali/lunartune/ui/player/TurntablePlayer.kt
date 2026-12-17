/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.ui.player

import android.content.Intent
import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import dev.citali.lunartune.R
import dev.citali.lunartune.constants.LyricsMode
import dev.citali.lunartune.constants.LyricsModeKey
import dev.citali.lunartune.constants.PlayerDesignStyle
import dev.citali.lunartune.constants.PlayerDesignStyleKey
import dev.citali.lunartune.constants.SliderStyle
import dev.citali.lunartune.db.entities.FormatEntity
import dev.citali.lunartune.db.entities.containerLabel
import dev.citali.lunartune.db.entities.formattedBitrate
import dev.citali.lunartune.db.entities.formattedFileSize
import dev.citali.lunartune.db.entities.formattedSampleRate
import dev.citali.lunartune.models.MediaMetadata
import dev.citali.lunartune.ui.component.LyricsEnhanced
import dev.citali.lunartune.ui.component.LyricsV2
import dev.citali.lunartune.ui.component.karaoke.LunarLyricsListState
import dev.citali.lunartune.ui.component.karaoke.rememberLunarLyricsListState
import dev.citali.lunartune.ui.utils.YtimgResizePolicy
import dev.citali.lunartune.ui.utils.resize
import dev.citali.lunartune.utils.makeTimeString
import dev.citali.lunartune.utils.rememberEnumPreference
import dev.citali.lunartune.viewmodels.LyricsRenderScreenState
import dev.citali.lunartune.viewmodels.LyricsRenderViewModel
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.sin

// The deck: a dark room lit by the artwork behind it. The record sits under a
// tonearm, the lyrics run beneath it like liner notes — vinyl and lyrics on
// one page, which is this style's signature.
private val DeckText = Color.White
private val DeckSecondaryText = Color(0xFFB9BAC4)
private val VinylBase = Color(0xFF131316)
private val TonearmLight = Color(0xFFF1F1F6)
private val TonearmDark = Color(0xFFA5A6B2)
private val HeadshellDark = Color(0xFF23232B)

/** one revolution of the record, in nanoseconds */
private const val REVOLUTION_NS = 1_800_000_000L

/**
 * The Turntable player style (V11), portrait: a big spinning record under a
 * tonearm on an ambient backdrop, the karaoke lyrics running underneath, and
 * the transport arranged like a deck around them. The record keeps its angle
 * across pause, so it never snaps home.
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
    currentFormat: FormatEntity?,
    volume: Float,
    showVolumeBar: Boolean,
    foreground: Color,
    secondaryForeground: Color,
    onMenuClick: () -> Unit,
    onToggleLike: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSliderValueChange: (Long) -> Unit,
    onSliderValueChangeFinished: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    lyricsSyncOffset: Int,
    onLyricsSyncOffsetChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    lyricsRenderViewModel: LyricsRenderViewModel? = null,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    val noClick = remember { MutableInteractionSource() }

    // The edge chevrons flip through the player styles, like turning pages.
    val designStyleState = rememberEnumPreference(PlayerDesignStyleKey, PlayerDesignStyle.V7)
    val cycleDesignStyle: (Int) -> Unit = { delta ->
        val styles = PlayerDesignStyle.entries
        val current = designStyleState.value
        designStyleState.value = styles[(styles.indexOf(current) + delta + styles.size) % styles.size]
    }

    var lyricsVisible by rememberSaveable { mutableStateOf(true) }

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

    val shareSong = {
        val intent =
            Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${mediaMetadata.id}")
            }
        context.startActivity(Intent.createChooser(intent, null))
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color(0xFF0B0B0E)),
    ) {
        AmbientBackdrop(artworkUrl = artworkUrl)

        Column(modifier = Modifier.fillMaxSize()) {
            // ── the record band ──
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val discTarget =
                    if (lyricsVisible && !previewMode && lyricsRenderViewModel != null) {
                        maxWidth
                            .coerceAtMost(maxHeight * 0.40f)
                            .coerceAtMost(430.dp)
                    } else {
                        maxWidth
                            .coerceAtMost(maxHeight * 0.50f)
                            .coerceAtMost(460.dp)
                    }
                val discSize by animateDpAsState(
                    targetValue = discTarget,
                    animationSpec = tween(durationMillis = 450),
                    label = "turntableDiscSize",
                )

                Box(modifier = Modifier.fillMaxWidth().height(discSize)) {
                    VinylRecord(
                        artworkUrl = artworkUrl,
                        isPlaying = isPlaying,
                        previewMode = previewMode,
                        discSize = discSize,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    Tonearm(
                        discSize = discSize,
                        isPlaying = isPlaying,
                        modifier =
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(width = discSize * 0.56f, height = discSize * 0.82f),
                    )

                    if (!previewMode) {
                        DeckChevron(
                            isLeft = true,
                            onClick = { cycleDesignStyle(-1) },
                            modifier = Modifier.align(Alignment.CenterStart),
                        )
                        DeckChevron(
                            isLeft = false,
                            onClick = { cycleDesignStyle(1) },
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )

                        // the right-hand stack, like the deck's control column
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 12.dp, bottom = 4.dp),
                        ) {
                            DeckRoundButton(iconRes = R.drawable.more_vert, onClick = onMenuClick)
                            DeckRoundButton(
                                iconRes = if (currentSongLiked) R.drawable.favorite else R.drawable.favorite_border,
                                tint = if (currentSongLiked) MaterialTheme.colorScheme.primary else DeckText,
                                onClick = onToggleLike,
                            )
                            DeckRoundButton(
                                iconRes = R.drawable.skip_previous,
                                tint = if (canSkipPrevious) DeckText else DeckSecondaryText.copy(alpha = 0.45f),
                                onClick = onPreviousClick,
                            )
                            DeckRoundButton(
                                iconRes = if (isPlaying) R.drawable.pause else R.drawable.play,
                                buttonSize = 56.dp,
                                iconSize = 26.dp,
                                background = Color.White.copy(alpha = 0.20f),
                                onClick = onPlayPauseClick,
                            )
                            DeckRoundButton(
                                iconRes = R.drawable.skip_next,
                                tint = if (canSkipNext) DeckText else DeckSecondaryText.copy(alpha = 0.45f),
                                onClick = onNextClick,
                            )
                        }
                    }
                }
            }

            // ── the liner notes: karaoke lyrics riding under the record ──
            if (!previewMode && lyricsRenderViewModel != null && lyricsVisible) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                ) {
                    TurntableLyrics(
                        lyricsMode = lyricsMode,
                        lyricsState = lyricsState,
                        sliderPositionProvider = { sliderPositionProvider.value },
                        lyricsSyncOffset = lyricsSyncOffset,
                        enhancedLyricsListState = enhancedLyricsListState,
                        v2LyricsListState = v2LyricsListState,
                        lyricsRenderViewModel = lyricsRenderViewModel,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            // ── the bottom block ──
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 10.dp),
            ) {
                Text(
                    text = mediaMetadata.title,
                    style = MaterialTheme.typography.titleLarge,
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
                mediaMetadata.album?.title?.takeIf { it.isNotBlank() }?.let { albumTitle ->
                    Text(
                        text = "Playing from $albumTitle",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = DeckText.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                Spacer(Modifier.height(10.dp))

                DeckSeekBlock(
                    sliderPosition = sliderPosition,
                    position = position,
                    duration = duration,
                    isPlaying = isPlaying,
                    onSliderValueChange = onSliderValueChange,
                    onSliderValueChangeFinished = onSliderValueChangeFinished,
                )

                // the signature: what the deck is actually reading from the disc
                currentFormat?.let { format ->
                    Text(
                        text = format.deckFormatLine(),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = DeckText.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                if (showVolumeBar) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.volume_off),
                            contentDescription = null,
                            tint = DeckSecondaryText,
                            modifier = Modifier.size(18.dp),
                        )
                        StyledPlaybackSlider(
                            sliderStyle = SliderStyle.Standard,
                            value = volume.coerceIn(0f, 1f),
                            valueRange = 0f..1f,
                            onValueChange = onVolumeChange,
                            onValueChangeFinished = {},
                            activeColor = DeckText,
                            isPlaying = isPlaying,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painter = painterResource(R.drawable.volume_up),
                            contentDescription = null,
                            tint = DeckSecondaryText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                if (!previewMode) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.share),
                            contentDescription = null,
                            tint = DeckSecondaryText,
                            modifier =
                                Modifier
                                    .size(22.dp)
                                    .clickable(interactionSource = noClick, indication = null) { shareSong() },
                        )
                        currentFormat?.let { format ->
                            CodecBadge(format = format, tint = DeckSecondaryText)
                        }
                        Icon(
                            painter = painterResource(R.drawable.lyrics),
                            contentDescription = null,
                            tint = if (lyricsVisible) DeckText else DeckSecondaryText,
                            modifier =
                                Modifier
                                    .size(22.dp)
                                    .clickable(interactionSource = noClick, indication = null) {
                                        lyricsVisible = !lyricsVisible
                                    },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The Turntable player style (V11), landscape: the record on the left under
 * its tonearm, the liner notes and the deck controls on the right.
 */
@Composable
fun TurntableLandscapeContent(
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
    currentFormat: FormatEntity?,
    volume: Float,
    foreground: Color,
    secondaryForeground: Color,
    onMenuClick: () -> Unit,
    onToggleLike: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSliderValueChange: (Long) -> Unit,
    onSliderValueChangeFinished: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    lyricsSyncOffset: Int,
    onLyricsSyncOffsetChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    lyricsRenderViewModel: LyricsRenderViewModel? = null,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    val noClick = remember { MutableInteractionSource() }

    val lyricsMode by rememberEnumPreference(LyricsModeKey, LyricsMode.ENHANCED)

    val idleLyricsRenderState =
        remember { kotlinx.coroutines.flow.MutableStateFlow<LyricsRenderScreenState>(LyricsRenderScreenState.Loading) }
    val lyricsRenderState by (lyricsRenderViewModel?.state ?: idleLyricsRenderState)
        .collectAsStateWithLifecycle()
    val lyricsState = lyricsRenderState
    val lyricsDurationMs = duration.takeIf { it > 0L } ?: 0L
    LaunchedEffect(mediaMetadata.id, lyricsDurationMs) {
        lyricsRenderViewModel?.bind(mediaMetadata.id, lyricsDurationMs)
    }
    val enhancedLyricsListState = key(mediaMetadata.id, "turntable-l-enhanced") { rememberLunarLyricsListState() }
    val v2LyricsListState = key(mediaMetadata.id, "turntable-l-v2") { rememberLazyListState() }

    val sliderPositionProvider = rememberUpdatedStateCompat(sliderPosition)

    val shareSong = {
        val intent =
            Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${mediaMetadata.id}")
            }
        context.startActivity(Intent.createChooser(intent, null))
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color(0xFF0B0B0E)),
    ) {
        AmbientBackdrop(artworkUrl = artworkUrl)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 10.dp)
                    .navigationBarsPadding(),
        ) {
            BoxWithConstraints(
                modifier =
                    Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                val discSize = maxWidth.coerceAtMost(maxHeight) * 0.86f
                VinylRecord(
                    artworkUrl = artworkUrl,
                    isPlaying = isPlaying,
                    previewMode = previewMode,
                    discSize = discSize,
                    modifier = Modifier.align(Alignment.Center),
                )
                Tonearm(
                    discSize = discSize,
                    isPlaying = isPlaying,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(width = discSize * 0.56f, height = discSize * 0.82f),
                )
            }

            Column(
                modifier =
                    Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .padding(start = 16.dp),
            ) {
                Text(
                    text = mediaMetadata.title,
                    style = MaterialTheme.typography.titleLarge,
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
                mediaMetadata.album?.title?.takeIf { it.isNotBlank() }?.let { albumTitle ->
                    Text(
                        text = "Playing from $albumTitle",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = DeckText.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                if (!previewMode && lyricsRenderViewModel != null) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                    ) {
                        TurntableLyrics(
                            lyricsMode = lyricsMode,
                            lyricsState = lyricsState,
                            sliderPositionProvider = { sliderPositionProvider.value },
                            lyricsSyncOffset = lyricsSyncOffset,
                            enhancedLyricsListState = enhancedLyricsListState,
                            v2LyricsListState = v2LyricsListState,
                            lyricsRenderViewModel = lyricsRenderViewModel,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                DeckSeekBlock(
                    sliderPosition = sliderPosition,
                    position = position,
                    duration = duration,
                    isPlaying = isPlaying,
                    onSliderValueChange = onSliderValueChange,
                    onSliderValueChangeFinished = onSliderValueChangeFinished,
                )

                currentFormat?.let { format ->
                    Text(
                        text = format.deckFormatLine(),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = DeckText.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                if (!previewMode) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.share),
                            contentDescription = null,
                            tint = DeckSecondaryText,
                            modifier =
                                Modifier
                                    .size(20.dp)
                                    .clickable(interactionSource = noClick, indication = null) { shareSong() },
                        )
                        Icon(
                            painter = painterResource(R.drawable.skip_previous),
                            contentDescription = null,
                            tint = if (canSkipPrevious) DeckText else DeckSecondaryText.copy(alpha = 0.45f),
                            modifier =
                                Modifier
                                    .size(34.dp)
                                    .clickable(interactionSource = noClick, indication = null, onClick = onPreviousClick),
                        )
                        DeckRoundButton(
                            iconRes = if (isPlaying) R.drawable.pause else R.drawable.play,
                            buttonSize = 52.dp,
                            iconSize = 24.dp,
                            background = Color.White.copy(alpha = 0.20f),
                            onClick = onPlayPauseClick,
                        )
                        Icon(
                            painter = painterResource(R.drawable.skip_next),
                            contentDescription = null,
                            tint = if (canSkipNext) DeckText else DeckSecondaryText.copy(alpha = 0.45f),
                            modifier =
                                Modifier
                                    .size(34.dp)
                                    .clickable(interactionSource = noClick, indication = null, onClick = onNextClick),
                        )
                        Icon(
                            painter = painterResource(if (currentSongLiked) R.drawable.favorite else R.drawable.favorite_border),
                            contentDescription = null,
                            tint = if (currentSongLiked) MaterialTheme.colorScheme.primary else DeckText,
                            modifier =
                                Modifier
                                    .size(20.dp)
                                    .clickable(interactionSource = noClick, indication = null, onClick = onToggleLike),
                        )
                        Icon(
                            painter = painterResource(R.drawable.more_vert),
                            contentDescription = null,
                            tint = DeckText,
                            modifier =
                                Modifier
                                    .size(20.dp)
                                    .clickable(interactionSource = noClick, indication = null, onClick = onMenuClick),
                        )
                    }
                }
            }
        }
    }
}

/** the lyrics pane shared by both orientations of the deck */
@Composable
private fun TurntableLyrics(
    lyricsMode: LyricsMode,
    lyricsState: LyricsRenderScreenState,
    sliderPositionProvider: () -> Long?,
    lyricsSyncOffset: Int,
    enhancedLyricsListState: LunarLyricsListState,
    v2LyricsListState: androidx.compose.foundation.lazy.LazyListState,
    lyricsRenderViewModel: LyricsRenderViewModel?,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        if (lyricsRenderViewModel == null) return@Box
        when (lyricsMode) {
            LyricsMode.V2 ->
                LyricsV2(
                    lyricsState = lyricsState,
                    sliderPositionProvider = sliderPositionProvider,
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
                    sliderPositionProvider = sliderPositionProvider,
                    lyricsSyncOffset = lyricsSyncOffset,
                    modifier = Modifier.fillMaxSize(),
                    textColorOverride = DeckText,
                    rememberedKaraokeListState = enhancedLyricsListState,
                    lyricsRenderViewModel = lyricsRenderViewModel,
                    isActive = true,
                )
        }
    }
}

/** the seek slider and its two time stamps */
@Composable
private fun DeckSeekBlock(
    sliderPosition: Long?,
    position: Long,
    duration: Long,
    isPlaying: Boolean,
    onSliderValueChange: (Long) -> Unit,
    onSliderValueChangeFinished: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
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
    }
}

/** "WEBM · 320 kbps · 44.1 kHz · 8.2 MB" — what the deck is reading off the disc */
private fun FormatEntity.deckFormatLine(): String =
    listOfNotNull(
        containerLabel().takeIf { it.isNotBlank() },
        formattedBitrate(),
        formattedSampleRate(),
        formattedFileSize().takeIf { it.isNotBlank() },
    ).joinToString(separator = " · ")

/** the dark room: the artwork blown up, blurred and dimmed behind the deck */
@Composable
private fun AmbientBackdrop(artworkUrl: String?) {
    val resized = remember(artworkUrl) {
        artworkUrl?.resize(
            width = 1024,
            height = 1024,
            maxresAllowed = true,
            ytimgResizePolicy = YtimgResizePolicy.AllowAnyAspect,
        )
    }
    val backdropRequest = rememberOfflineArtworkImageRequest(resized)
    if (backdropRequest != null) {
        AsyncImage(
            model = backdropRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.25f
                        scaleY = 1.25f
                        alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.55f else 0.30f
                    }
                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(52.dp) else Modifier),
        )
    }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.42f),
                        0.55f to Color.Black.copy(alpha = 0.58f),
                        1f to Color.Black.copy(alpha = 0.80f),
                    ),
                ),
    )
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
    discSize: Dp,
    modifier: Modifier = Modifier,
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

    Box(contentAlignment = Alignment.Center, modifier = modifier.size(discSize)) {
        // the spinning record
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(discSize)
                    .graphicsLayer { rotationZ = angle }
                    .clip(CircleShape)
                    .background(VinylBase),
        ) {
            // the grooves: fine light rings with darker track separators
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val labelR = r * 0.42f
                val rings = 30
                for (i in 0 until rings) {
                    val t = i.toFloat() / (rings - 1)
                    val radius = labelR + t * (r * 0.96f - labelR)
                    val alpha = 0.030f + 0.045f * (sin(i * 1.7f) * 0.5f + 0.5f)
                    drawCircle(color = Color.White, alpha = alpha, radius = radius, style = Stroke(width = 1.4f))
                    if (i % 9 == 4) {
                        drawCircle(color = Color.Black, alpha = 0.30f, radius = radius, style = Stroke(width = r * 0.018f))
                    }
                }
                // the rim
                drawCircle(color = Color.White, alpha = 0.08f, radius = r * 0.99f, style = Stroke(width = r * 0.025f))
                // a shadow where the label meets the grooves
                drawCircle(color = Color.Black, alpha = 0.35f, radius = labelR + r * 0.03f, style = Stroke(width = r * 0.035f))
            }

            // the label: the artwork, like a record's centre
            if (artworkUrl != null) {
                AsyncImage(
                    model = rememberOfflineArtworkImageRequest(artworkUrl),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .size(discSize * 0.42f)
                            .clip(CircleShape)
                            .border(1.dp, Color.Black.copy(alpha = 0.55f), CircleShape),
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .size(discSize * 0.42f)
                            .clip(CircleShape)
                            .background(Color(0xFF2A2A32)),
                )
            }

            // spindle
            Box(
                modifier =
                    Modifier
                        .size(maxOf(6.dp, discSize * 0.03f))
                        .clip(CircleShape)
                        .background(Color(0xFF0A0A0D)),
            )
        }

        // the sheen does not spin with the record; it is the room's light
        Canvas(
            modifier =
                Modifier
                    .size(discSize)
                    .clip(CircleShape),
        ) {
            drawArc(
                brush =
                    Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.12f to Color.White.copy(alpha = 0.13f),
                        0.26f to Color.Transparent,
                        1f to Color.Transparent,
                    ),
                startAngle = -45f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = size.minDimension / 2f),
            )
            drawArc(
                brush =
                    Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.16f to Color.White.copy(alpha = 0.06f),
                        0.32f to Color.Transparent,
                        1f to Color.Transparent,
                    ),
                startAngle = 135f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = size.minDimension / 2f),
            )
        }
    }
}

/**
 * The tonearm: pivots from the top-right corner, rests on the record while
 * playing and lifts a few degrees when paused.
 */
@Composable
private fun Tonearm(
    discSize: Dp,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val lift by animateFloatAsState(
        targetValue = if (isPlaying) 0f else -8f,
        animationSpec = tween(durationMillis = 450),
        label = "tonearmLift",
    )
    Canvas(
        modifier =
            modifier.graphicsLayer {
                rotationZ = lift
                transformOrigin = TransformOrigin(0.80f, 0.10f)
            },
    ) {
        val w = size.width
        val h = size.height
        val pivot = Offset(w * 0.80f, h * 0.10f)
        val elbow = Offset(w * 0.54f, h * 0.58f)
        val head = Offset(w * 0.40f, h * 0.74f)
        val tip = Offset(w * 0.32f, h * 0.84f)
        val armBrush = Brush.linearGradient(listOf(TonearmLight, TonearmDark), start = pivot, end = head)
        val armWidth = w * 0.055f

        // counterweight stub behind the pivot
        drawLine(
            brush = armBrush,
            start = pivot,
            end = Offset(w * 0.97f, h * 0.015f),
            strokeWidth = armWidth * 1.7f,
            cap = StrokeCap.Round,
        )
        // the arm reaching onto the record
        drawLine(brush = armBrush, start = pivot, end = elbow, strokeWidth = armWidth, cap = StrokeCap.Round)
        drawLine(brush = armBrush, start = elbow, end = head, strokeWidth = armWidth * 0.9f, cap = StrokeCap.Round)
        // the headshell and its stylus
        drawLine(color = HeadshellDark, start = head, end = tip, strokeWidth = armWidth * 1.5f, cap = StrokeCap.Round)
        // the pivot base
        drawCircle(
            brush = Brush.radialGradient(listOf(TonearmLight, TonearmDark), center = pivot, radius = w * 0.16f),
            radius = w * 0.16f,
            center = pivot,
        )
        drawCircle(color = HeadshellDark, radius = w * 0.055f, center = pivot)
    }
}

/** one of the deck's translucent round control buttons */
@Composable
private fun DeckRoundButton(
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 50.dp,
    iconSize: Dp = 22.dp,
    tint: Color = DeckText,
    background: Color = Color.White.copy(alpha = 0.14f),
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(buttonSize)
                .clip(CircleShape)
                .background(background)
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                ),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** an edge chevron that flips the player to the previous or next style */
@Composable
private fun DeckChevron(
    isLeft: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .padding(horizontal = 10.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                ),
    ) {
        Icon(
            painter = painterResource(R.drawable.navigate_next),
            contentDescription = null,
            tint = DeckText.copy(alpha = 0.9f),
            modifier =
                Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = if (isLeft) 180f else 0f },
        )
    }
}

@Composable
private fun rememberUpdatedStateCompat(value: Long?): androidx.compose.runtime.State<Long?> =
    androidx.compose.runtime.rememberUpdatedState(value)
