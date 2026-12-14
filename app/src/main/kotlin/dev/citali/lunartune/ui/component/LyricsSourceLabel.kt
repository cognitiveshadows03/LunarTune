/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * The ride-along behaviour follows ArchiveTune's lyrics source label
 * (github.com/rukamori/ArchiveTune, GPL-3.0): the label sits a gap above
 * the first lyric line and translates with it, so it scrolls away with
 * the lyrics instead of being pinned chrome.
 */

package dev.citali.lunartune.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.citali.lunartune.ui.component.karaoke.LunarLyricsListState

private const val LyricsSourceLabelAlpha = 0.6f
private val LyricsSourceLabelGap = 12.dp

/**
 * The lyrics source label for the karaoke list ([LunarLyricsListState]):
 * renders nothing when [text] is null, otherwise rides a gap above the
 * first lyric line and scrolls off with it.
 */
@Composable
fun KaraokeLyricsSourceLabel(
    text: String?,
    textColor: Color,
    listState: LunarLyricsListState,
    anchorOffset: Dp,
    modifier: Modifier = Modifier,
) {
    if (text == null) return
    val density = LocalDensity.current
    val anchorPx = with(density) { anchorOffset.toPx() }
    val gapPx = with(density) { LyricsSourceLabelGap.toPx() }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = textColor.copy(alpha = LyricsSourceLabelAlpha),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .graphicsLayer {
                    if (listState.firstVisibleItemIndex != 0) {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val firstLineTop = anchorPx - listState.firstVisibleItemScrollOffset
                    val labelTop = firstLineTop - gapPx - size.height
                    translationY = labelTop
                    alpha = ((labelTop + size.height) / size.height).coerceIn(0f, 1f)
                },
    )
}

/**
 * The same ride-along label for ordinary lazy lists (V2, plain lyrics):
 * anchored to the top of the list's content.
 */
@Composable
fun LazyListSourceLabel(
    text: String?,
    textColor: Color,
    listState: LazyListState,
    anchorOffset: Dp,
    modifier: Modifier = Modifier,
) {
    if (text == null) return
    val density = LocalDensity.current
    val anchorPx = with(density) { anchorOffset.toPx() }
    val gapPx = with(density) { LyricsSourceLabelGap.toPx() }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = textColor.copy(alpha = LyricsSourceLabelAlpha),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .graphicsLayer {
                    if (listState.firstVisibleItemIndex != 0) {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val firstLineTop = anchorPx - listState.firstVisibleItemScrollOffset
                    val labelTop = firstLineTop - gapPx - size.height
                    translationY = labelTop
                    alpha = ((labelTop + size.height) / size.height).coerceIn(0f, 1f)
                },
    )
}
