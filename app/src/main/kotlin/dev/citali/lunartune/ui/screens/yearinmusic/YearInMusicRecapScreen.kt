/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.ui.screens.yearinmusic

import android.content.Intent
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import android.view.ViewTreeObserver
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.citali.lunartune.R
import dev.citali.lunartune.utils.ComposeToImage
import dev.citali.lunartune.viewmodels.YearInMusicUiState
import dev.citali.lunartune.viewmodels.YearInMusicViewModel
import dev.citali.lunartune.recap.RecapPeriod
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The reel route: the year's story as chapters — one at a time, the way ArchiveTune tells it.
 * The hub is the front door; this screen is what its highlight card opens.
 */
@Composable
fun YearInMusicScreen(
    navController: androidx.navigation.NavController,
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
        content = content,
        onBack = { navController.navigateUp() },
    )
}

@Composable
private fun YearInMusicRecapScreen(
    content: YearInMusicUiState.Content,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    var chapter by rememberSaveable { mutableStateOf(RecapChapter.INTRO) }
    var isGeneratingImage by remember { mutableStateOf(false) }
    var isShareCaptureMode by remember { mutableStateOf(false) }

    val share: () -> Unit = {
        if (!isGeneratingImage) {
            isGeneratingImage = true
            coroutineScope.launch {
                try {
                    isShareCaptureMode = true
                    awaitNextPreDraw(view)
                    awaitNextPreDraw(view)

                    // The story is the whole picture: a full-bleed panel, so whatever the
                    // device gave it is what the reader was looking at. Width is normalised
                    // so every export is the same size across devices.
                    val raw = ComposeToImage.captureViewBitmap(view = view, backgroundColor = GutterBlack.toArgb())
                    val exportWidth = 1080
                    val exportHeight = (raw.height.toFloat() * exportWidth / raw.width).roundToInt().coerceAtLeast(1)
                    val fitted = ComposeToImage.fitBitmap(source = raw, targetWidth = exportWidth, targetHeight = exportHeight, backgroundColor = GutterBlack.toArgb())
                    val uri =
                        ComposeToImage.saveBitmapAsFile(
                            context = context,
                            bitmap = fitted,
                            fileName =
                                "LunarTune_YearInMusic_${content.period.year}" +
                                    (content.period.month?.let { "_%02d".format(it) } ?: "") +
                                    "_${chapter.ordinal + 1}",
                        )
                    val shareIntent =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.share_summary)))
                } finally {
                    isShareCaptureMode = false
                    isGeneratingImage = false
                }
            }
        }
    }

    if (!content.hasData) {
        Box(modifier = Modifier.fillMaxSize().background(GutterBlack), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.year_in_music_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = Color.White,
                )
                Text(
                    stringResource(R.string.year_in_music_empty_subtitle, content.period.year),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(GutterBlack)) {
        RecapStories(
            content = content,
            chapter = chapter,
            onChapter = { chapter = it },
            shareCaptureMode = isShareCaptureMode,
            onShare = share,
            onClose = onBack,
        )
        if (isGeneratingImage) {
            CircularProgressIndicator(Modifier.align(Alignment.Center).padding(24.dp))
        }
    }
}

private suspend fun awaitNextPreDraw(view: View) {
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
            // `this` inside the OnPreDrawListener refers to the listener, so removal on
            // cancellation must reach it through the captured reference.
            if (vto.isAlive) vto.removeOnPreDrawListener(listener)
        }
        view.invalidate()
    }
}

private val GutterBlack = Color(0xFF000000)
