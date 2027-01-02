/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.ui.screens.recap

import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.foundation.Image
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.citali.lunartune.R
import dev.citali.lunartune.ui.player.rememberOfflineArtworkImageRequest
import dev.citali.lunartune.ui.screens.yearinmusic.RecapStoryAppearance
import dev.citali.lunartune.ui.theme.LyricsFontFamily
import dev.citali.lunartune.viewmodels.YearInMusicUiState
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * The share artefacts are designed frames, not screenshots: near-black, one accent, giant
 * numerals — the poster half of the hybrid look. They exist solely in the export path; the
 * hub and reel stay in their high-key pastel system.
 *
 * The canvas is a fixed 1080×1350 export: the host sizes the holder so it renders at exactly
 * that many pixels, and the poster forces unit density internally so every dimension below is
 * literally a pixel and the user's font scale cannot distort the frame.
 */
object RecapPosterTokens {
    val Background = Color(0xFF0E0E10)
    val Foreground = Color(0xFFFFFFFF)
    val Secondary = Color(0xB3FFFFFF)
    val Muted = Color(0x61FFFFFF)
    const val EXPORT_WIDTH = 1080
    const val EXPORT_HEIGHT = 1350

    /** The one accent, borrowed from the year's atmosphere so posters stay period-tinted. */
    fun accent(year: Int): Color = Color(RecapStoryAppearance.atmosphere(year)[1])
}

private val Grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

private fun number(value: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)

/** "LunarTune ’25" — the brand line the wordmark and both posters' chrome share. */
@Composable
private fun brandLine(year: Int): String = stringResource(R.string.app_name) + " \u2019" + "%02d".format(Math.floorMod(year, 100))

/**
 * The year poster: a slat wall of the period's top artwork, the giant numeral, and the four
 * numbers that matter — album, song, minutes, artist — over one soft accent glow.
 */
@Composable
internal fun RecapPosterYear(content: YearInMusicUiState.Content, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
        val accent = RecapPosterTokens.accent(content.period.year)
        Box(modifier.fillMaxSize().background(RecapPosterTokens.Background)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent),
                            center = Offset(300f, 820f),
                            radius = 1000f,
                        )
                    )
            )
            Column(Modifier.fillMaxSize()) {
                PosterArtworkWall(content)
                Spacer(Modifier.height(64.dp))
                Text(
                    content.period.year.toString(),
                    Modifier.padding(horizontal = 52.dp),
                    color = RecapPosterTokens.Foreground,
                    fontSize = 320.sp,
                    fontFamily = LyricsFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-12).sp,
                    maxLines = 1,
                )
                Spacer(Modifier.height(88.dp))
                Column(
                    Modifier.padding(horizontal = 52.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(52.dp),
                ) {
                    Row(Modifier.fillMaxWidth()) {
                        val album = content.topAlbums.firstOrNull()
                        PosterStat(
                            labelRes = R.string.recap_top_album,
                            value = album?.title ?: "\u2014",
                            sub = album?.artists?.joinToString(", ") { it.name } ?: "",
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(44.dp))
                        val song = content.topSongsStats.firstOrNull()
                        PosterStat(
                            labelRes = R.string.recap_top_song,
                            value = song?.title ?: "\u2014",
                            sub = song?.artistsText ?: "",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(Modifier.fillMaxWidth()) {
                        PosterStat(
                            labelRes = R.string.recap_poster_total_minutes,
                            value = number(content.totalListeningTime / 60_000),
                            sub = "",
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(44.dp))
                        val artist = content.topArtists.firstOrNull()
                        PosterStat(
                            labelRes = R.string.recap_top_artist,
                            value = artist?.title ?: "\u2014",
                            sub = "",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                PosterBrandRow(
                    content.period.year,
                    Modifier.padding(horizontal = 52.dp).padding(bottom = 44.dp),
                    tint = RecapPosterTokens.Muted,
                )
            }
            // the wall melts into the black field instead of ending on a hard line
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, RecapPosterTokens.Background),
                            startY = 220f,
                            endY = 420f,
                        )
                    )
            )
        }
    }
}

/** The top-artist poster: circular black-and-white portraits cascading over the bleeding wordmark. */
@Composable
internal fun RecapPosterTopArtist(content: YearInMusicUiState.Content, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
        val artist = content.topArtists.firstOrNull()
        val word = brandLine(content.period.year)
        Box(modifier.fillMaxSize().background(RecapPosterTokens.Background)) {
            // the wordmark bleeds behind the portraits — twice, so the crop never feels empty
            Text(
                word,
                Modifier.offset(x = (-64).dp, y = 470.dp),
                color = RecapPosterTokens.Foreground.copy(alpha = 0.92f),
                fontSize = 224.sp,
                fontFamily = LyricsFontFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-9).sp,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                word,
                Modifier.offset(x = 350.dp, y = 1120.dp),
                color = RecapPosterTokens.Foreground.copy(alpha = 0.92f),
                fontSize = 224.sp,
                fontFamily = LyricsFontFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-9).sp,
                maxLines = 1,
                softWrap = false,
            )
            // the cascade: three discs, two of them deliberately off-canvas
            PosterPortrait(artist?.thumbnailUrl, 540.dp, Modifier.offset(x = 640.dp, y = 110.dp))
            PosterPortrait(artist?.thumbnailUrl, 700.dp, Modifier.offset(x = 10.dp, y = 380.dp))
            PosterPortrait(artist?.thumbnailUrl, 640.dp, Modifier.offset(x = (-180).dp, y = 900.dp))
            Column(Modifier.fillMaxSize().padding(horizontal = 52.dp, vertical = 48.dp)) {
                PosterBrandRow(content.period.year, Modifier.fillMaxWidth(), tint = RecapPosterTokens.Foreground)
                Spacer(Modifier.height(64.dp))
                Text(
                    stringResource(R.string.recap_poster_top_artist, content.period.label(Locale.getDefault())),
                    color = RecapPosterTokens.Secondary,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    artist?.title ?: "\u2014",
                    color = RecapPosterTokens.Foreground,
                    fontSize = 64.sp,
                    fontFamily = LyricsFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PosterBrandRow(year: Int, modifier: Modifier = Modifier, tint: Color) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
            brandLine(year),
            color = tint,
            fontSize = 30.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Image(
            painterResource(R.drawable.lunartune_mark),
            null,
            Modifier.height(30.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.FillHeight,
            colorFilter = ColorFilter.tint(tint),
        )
    }
}

/** One artwork slat per top song; the period rarely fills the wall, so silence tints as the accent. */
@Composable
private fun PosterArtworkWall(content: YearInMusicUiState.Content, modifier: Modifier = Modifier) {
    val accent = RecapPosterTokens.accent(content.period.year)
    Row(modifier.fillMaxWidth().height(400.dp)) {
        repeat(5) { index ->
            val song = content.topSongsStats.getOrNull(index)
            Box(Modifier.weight(1f).fillMaxHeight().background(if (song == null) accent.copy(alpha = 0.10f) else Color(0xFF232326))) {
                song?.thumbnailUrl?.let { url ->
                    AsyncImage(
                        rememberOfflineArtworkImageRequest(url),
                        null,
                        Modifier.matchParentSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    )
                }
            }
        }
    }
}

/** A grayscale disc of the artist; the mark stands in when the artwork is missing. */
@Composable
private fun PosterPortrait(url: String?, diameter: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(diameter)
            .clip(CircleShape)
            .background(Color(0xFF232326)),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            painterResource(R.drawable.lunartune_mark),
            null,
            Modifier.size(diameter * 0.36f),
            tint = RecapPosterTokens.Muted,
        )
        url?.let {
            AsyncImage(
                rememberOfflineArtworkImageRequest(it),
                null,
                Modifier.matchParentSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                colorFilter = Grayscale,
            )
        }
    }
}

@Composable
private fun PosterStat(labelRes: Int, value: String, sub: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            stringResource(labelRes),
            color = RecapPosterTokens.Secondary,
            fontSize = 26.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            value,
            color = RecapPosterTokens.Foreground,
            fontSize = 42.sp,
            fontFamily = LyricsFontFamily,
            fontWeight = FontWeight.Bold,
            lineHeight = 48.sp,
            letterSpacing = (-1).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (sub.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                sub,
                color = RecapPosterTokens.Muted,
                fontSize = 26.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Waits one composition pass. The capture flow needs two: one to lay out the poster in
 * capture mode, one to let its images resolve before the pixels are read.
 */
internal suspend fun awaitNextPreDraw(view: View) {
    suspendCancellableCoroutine { cont ->
        val vto = view.viewTreeObserver
        val listener =
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (vto.isAlive) vto.removeOnPreDrawListener(this)
                    cont.resume(Unit) { }
                    return true
                }
            }
        vto.addOnPreDrawListener(listener)
        cont.invokeOnCancellation {
            if (vto.isAlive) vto.removeOnPreDrawListener(listener)
        }
        view.invalidate()
    }
}
