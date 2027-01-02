/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package dev.citali.lunartune.ui.screens.recap

import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import dev.citali.lunartune.LocalPlayerAwareWindowInsets
import dev.citali.lunartune.LocalPlayerConnection
import dev.citali.lunartune.R
import dev.citali.lunartune.constants.DisableAnimationsKey
import dev.citali.lunartune.utils.ComposeToImage
import dev.citali.lunartune.db.entities.Album
import dev.citali.lunartune.db.entities.Artist
import dev.citali.lunartune.recap.RecapMonthArtist
import dev.citali.lunartune.db.entities.SongWithStats
import dev.citali.lunartune.extensions.toMediaItem
import dev.citali.lunartune.playback.queues.ListQueue
import dev.citali.lunartune.recap.RecapPeriod
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import dev.citali.lunartune.ui.component.LocalMenuState
import dev.citali.lunartune.ui.menu.AlbumMenu
import dev.citali.lunartune.ui.menu.ArtistMenu
import dev.citali.lunartune.ui.screens.yearinmusic.RecapArtwork
import dev.citali.lunartune.utils.rememberPreference
import dev.citali.lunartune.viewmodels.YearInMusicUiState
import dev.citali.lunartune.viewmodels.YearInMusicViewModel
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ContentMaxWidth = 720.dp

/**
 * The recap's front door, dressed the way ArchiveTune's is: a stats-like page that opens on the
 * year's story — the highlight card, the statement, the ranked lists, the months, the rhythm —
 * and hands the reel to whoever taps the highlight card.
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
    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val playerConnection = LocalPlayerConnection.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val disableAnimations by rememberPreference(DisableAnimationsKey, false)
    var yearPickerOpen by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current
    var posterCaptureMode by remember { mutableStateOf(false) }
    var posterRect by remember { mutableStateOf(Rect.Zero) }

    val openReel: (RecapPeriod) -> Unit = { period ->
        val monthPart = period.month?.let { "&month=$it" } ?: ""
        navController.navigate("year_in_music?year=${period.year}$monthPart")
    }

    Box(Modifier.fillMaxSize()) {
        RecapHubContent(
            content = content,
            listState = listState,
            onSelectPeriod = viewModel::selectPeriod,
            onSelectYear = {
                yearPickerOpen = false
                viewModel.selectYear(it)
            },
            onYearPicker = { open -> yearPickerOpen = open },
            yearPickerOpen = yearPickerOpen,
            onOpenReel = { openReel(content?.period ?: RecapPeriod(java.time.LocalDate.now().year)) },
            onOpenArtist = { artist -> navController.navigate("artist/${artist.id}") },
            onOpenAlbum = { album -> navController.navigate("album/${album.id}") },
            onOpenArtistMenu = { artist ->
                menuState.show {
                    ArtistMenu(
                        originalArtist = artist,
                        coroutineScope = coroutineScope,
                        onDismiss = menuState::dismiss,
                    )
                }
            },
            onOpenAlbumMenu = { album ->
                menuState.show {
                    AlbumMenu(
                        originalAlbum = album,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                    )
                }
            },
            onPlaySongs = { songs, startIndex ->
                val items =
                    songs
                        .mapNotNull { song ->
                            song.toSongItem()?.toMediaItem()
                        }
                if (items.isNotEmpty()) {
                    playerConnection?.playQueue(
                        ListQueue(
                            title = content?.period?.label(Locale.getDefault()),
                            items = items,
                            startIndex = startIndex.coerceIn(items.indices),
                        ),
                    )
                }
            },
        )

        val collapseDistancePx = with(LocalDensity.current) { 56.dp.toPx() }
        RecapHubTopBar(
            collapse = {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / collapseDistancePx).coerceIn(0f, 1f)
            },
            accent = RecapHubAppearance.atmosphere(content?.period?.year ?: java.time.LocalDate.now().year)[1],
            onBack = { navController.navigateUp() },
            onShare = {
                val current = content
                if (current != null && current.hasData && !posterCaptureMode) {
                    coroutineScope.launch {
                        posterCaptureMode = true
                        try {
                            awaitNextPreDraw(view)
                            awaitNextPreDraw(view)

                            // The poster is a designed frame rendered at a fixed export size;
                            // it is captured straight out of this composition.
                            val raw = ComposeToImage.captureViewBitmap(view = view, backgroundColor = RecapPosterTokens.Background.toArgb())
                            val rect = posterRect
                            val cropped =
                                if (rect != Rect.Zero && rect.width >= 1f && rect.height >= 1f) {
                                    ComposeToImage.cropBitmap(
                                        source = raw,
                                        left = rect.left.roundToInt().coerceIn(0, raw.width - 1),
                                        top = rect.top.roundToInt().coerceIn(0, raw.height - 1),
                                        width = rect.width.roundToInt(),
                                        height = rect.height.roundToInt(),
                                    )
                                } else {
                                    raw
                                }
                            val fitted =
                                ComposeToImage.fitBitmap(
                                    source = cropped,
                                    targetWidth = RecapPosterTokens.EXPORT_WIDTH,
                                    targetHeight = RecapPosterTokens.EXPORT_HEIGHT,
                                    backgroundColor = RecapPosterTokens.Background.toArgb(),
                                )
                            val uri =
                                ComposeToImage.saveBitmapAsFile(
                                    context = context,
                                    bitmap = fitted,
                                    fileName =
                                        "LunarTune_YearInMusic_${current.period.year}" +
                                            (current.period.month?.let { "_%02d".format(it) } ?: ""),
                                )
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    },
                                    context.getString(R.string.share_summary),
                                ),
                            )
                        } finally {
                            posterCaptureMode = false
                        }
                    }
                }
            },
            shareEnabled = content?.hasData == true,
        )
        if (posterCaptureMode) {
            content?.let { capture ->
                Box(Modifier.fillMaxSize().background(RecapPosterTokens.Background)) {
                    val density = LocalDensity.current
                    Box(
                        Modifier
                            .size(
                                (RecapPosterTokens.EXPORT_WIDTH / density.density).dp,
                                (RecapPosterTokens.EXPORT_HEIGHT / density.density).dp,
                            )
                            .onGloballyPositioned { posterRect = it.boundsInRoot() }
                    ) {
                        RecapPosterYear(capture)
                    }
                }
            }
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
    }
}

private fun SongWithStats.toSongItem(): moe.rukamori.archivetune.innertube.models.SongItem? =
    thumbnailUrl?.let { artwork ->
        moe.rukamori.archivetune.innertube.models.SongItem(
            id = id,
            title = title,
            artists = artistsText.split(", ").filter { it.isNotBlank() }.map { moe.rukamori.archivetune.innertube.models.Artist(name = it, id = null) },
            thumbnail = artwork,
        )
    }

private object RecapHubAppearance {
    /** One of three orb palettes, picked by the year so each January lands somewhere new. */
    fun atmosphere(year: Int): List<Color> =
        listOf(
            listOf(Color(0xFFF7C948), Color(0xFF7BDCB5), Color(0xFF4FB3E8), Color(0xFFF29E4C)),
            listOf(Color(0xFFF59A3C), Color(0xFFF6D04D), Color(0xFF6FDDB0), Color(0xFFF06A5D)),
            listOf(Color(0xFF5B8CF0), Color(0xFF7FD6EE), Color(0xFFB79CF2), Color(0xFF6FDDB0)),
        )[Math.floorMod(year, 3)]
}

private fun number(value: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)

private fun minutesText(milliseconds: Long): String = number(milliseconds / 60_000)

@Composable
private fun RecapHubContent(
    content: YearInMusicUiState.Content?,
    listState: LazyListState,
    onSelectPeriod: (RecapPeriod) -> Unit,
    onSelectYear: (Int) -> Unit,
    onYearPicker: (Boolean) -> Unit,
    yearPickerOpen: Boolean,
    onOpenReel: () -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenArtistMenu: (Artist) -> Unit,
    onOpenAlbumMenu: (Album) -> Unit,
    onPlaySongs: (List<SongWithStats>, Int) -> Unit,
) {
    val disableAnimations by rememberPreference(DisableAnimationsKey, false)
    val animate = !disableAnimations
    val surface = MaterialTheme.colorScheme.surface
    val atmosphere = remember(content?.period?.year) {
        RecapHubAppearance.atmosphere(content?.period?.year ?: java.time.LocalDate.now().year)
    }
    val topInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
    val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
    val hubFadeDistancePx = with(LocalDensity.current) { 360.dp.toPx() }
    val atmosphereFade = remember(listState, hubFadeDistancePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 1) 1f
            else (listState.firstVisibleItemScrollOffset / hubFadeDistancePx + listState.firstVisibleItemIndex * 0.5f).coerceIn(0f, 1f)
        }
    }

    Box(Modifier.fillMaxSize().background(surface)) {
        Box(Modifier.fillMaxWidth().height(topInset + 440.dp).graphicsLayer { alpha = 1f - atmosphereFade.value }) {
            RecapHubAtmosphere(
                atmosphere,
                animate,
                Modifier.matchParentSize().graphicsLayer { alpha = if (surface.luminance() < 0.5f) 0.5f else 0.85f },
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to surface.copy(alpha = 0f),
                        0.45f to surface.copy(alpha = 0.35f),
                        1f to surface,
                    ),
                ),
            )
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = topInset + 64.dp, bottom = bottomInset + 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            item("title") {
                RecapHubTitle(
                    year = content?.period?.year,
                    years = content?.availableYears ?: emptyList(),
                    yearPickerOpen = yearPickerOpen,
                    onYearPicker = onYearPicker,
                    onSelectYear = onSelectYear,
                )
            }
            if (content != null && content.availableYears.isNotEmpty()) {
                item("periods") {
                    RecapHubPeriodTabs(
                        year = content.period.year,
                        month = content.period.month,
                        monthMilliseconds = content.monthMilliseconds,
                        onSelectPeriod = onSelectPeriod,
                    )
                }
            }
            when {
                content == null -> item("status") { RecapHubStatus(R.string.recap_loading, loading = true) }
                !content.hasData -> item("status") {
                    RecapHubStatus(
                        R.string.year_in_music_empty_title,
                        detail =
                            if (content.period.month == null) {
                                stringResource(R.string.year_in_music_empty_subtitle, content.period.year)
                            } else {
                                stringResource(R.string.recap_empty_subtitle_month, content.period.label(Locale.getDefault()))
                            },
                    )
                }
                else -> recapHubSections(
                    content = content,
                    atmosphere = atmosphere,
                    animate = animate,
                    onOpenReel = onOpenReel,
                    onOpenArtist = onOpenArtist,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtistMenu = onOpenArtistMenu,
                    onOpenAlbumMenu = onOpenAlbumMenu,
                    onPlaySongs = onPlaySongs,
                    onSelectPeriod = onSelectPeriod,
                )
            }
        }
    }
}

private fun LazyListScope.recapHubSections(
    content: YearInMusicUiState.Content,
    atmosphere: List<Color>,
    animate: Boolean,
    onOpenReel: () -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenArtistMenu: (Artist) -> Unit,
    onOpenAlbumMenu: (Album) -> Unit,
    onPlaySongs: (List<SongWithStats>, Int) -> Unit,
    onSelectPeriod: (RecapPeriod) -> Unit,
) {
    val periodLabel = content.period.label(Locale.getDefault())
    val isYear = content.period.month == null
    if (isYear) {
        item("highlights") {
            RecapHubHighlightCard(atmosphere, animate, Modifier.then(revealModifier(animate)), onPlay = onOpenReel)
        }
    }
    item("statement") { RecapHubListeningStatement(content, revealModifier(animate)) }
    if (content.topArtists.isNotEmpty()) {
        item("artists_heading") {
            RecapHubSectionTitle(stringResource(R.string.recap_top_artists_period, periodLabel))
        }
        item("artists") {
            LazyRow(
                Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().then(revealModifier(animate)),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(content.topArtists, key = { _, entry -> entry.id }, contentType = { _, _ -> "artist" }) { index, artist ->
                    RecapHubArtistCard(artist, index + 1, onClick = { onOpenArtist(artist) }, onLongClick = { onOpenArtistMenu(artist) })
                }
            }
        }
    }
    if (content.topSongsStats.isNotEmpty()) {
        item("songs_heading") {
            RecapHubSectionTitle(stringResource(R.string.recap_top_songs_period, periodLabel)) {
                TextButton(
                    onClick = { onPlaySongs(content.topSongsStats, 0) },
                    enabled = content.topSongsStats.any { it.toSongItem() != null },
                ) {
                    Icon(painterResource(R.drawable.play), null, Modifier.size(18.dp))
                    Text(stringResource(R.string.play_all), Modifier.padding(start = 6.dp), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        itemsIndexed(content.topSongsStats, key = { _, entry -> "song_${entry.id}" }, contentType = { _, _ -> "song" }) { index, song ->
            RecapHubSongRow(
                song = song,
                rank = index + 1,
                last = index == content.topSongsStats.lastIndex,
                onPlay = { onPlaySongs(content.topSongsStats, index) },
            )
        }
    }
    if (content.topAlbums.isNotEmpty()) {
        item("albums_heading") {
            RecapHubSectionTitle(stringResource(R.string.recap_top_albums_period, periodLabel))
        }
        item("albums") {
            LazyRow(
                Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().then(revealModifier(animate)),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(content.topAlbums, key = { _, entry -> entry.id }, contentType = { _, _ -> "album" }) { index, album ->
                    RecapHubAlbumCard(album, index + 1, onClick = { onOpenAlbum(album) }, onLongClick = { onOpenAlbumMenu(album) })
                }
            }
        }
    }
    if (isYear) {
        item("months_heading") { RecapHubSectionTitle(stringResource(R.string.recap_months)) }
        item("months") {
            RecapHubMonthsShelf(content, revealModifier(animate), onSelectPeriod)
        }
        item("habits_heading") { RecapHubSectionTitle(stringResource(R.string.recap_habits)) }
        item("habits") { RecapHubListeningHabits(content, revealModifier(animate)) }
    }
    item("attribution") {
        Text(
            stringResource(R.string.recap_ranked_by_time),
            Modifier
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .padding(top = 24.dp, start = 20.dp, end = 20.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RecapHubTopBar(
    collapse: () -> Float,
    accent: Color,
    onBack: () -> Unit,
    onShare: () -> Unit,
    shareEnabled: Boolean,
) {
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = collapse() }
                .background(surface.copy(alpha = 0.9f)),
        )
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecapHubGlassButton(R.drawable.arrow_back, stringResource(R.string.recap_back), onBack, container = surface.copy(alpha = 0.88f), content = onSurface)
            Text(
                stringResource(R.string.year_in_music),
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .graphicsLayer { alpha = ((collapse() - 0.5f) * 2f).coerceIn(0f, 1f) }
                    .clearAndSetSemantics { },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            RecapHubGlassButton(
                R.drawable.share,
                stringResource(R.string.share),
                onShare,
                enabled = shareEnabled,
                container = accent.copy(alpha = if (shareEnabled) 0.92f else 0.4f),
                content = Color(0xFF1C1C1E),
            )
        }
        HorizontalDivider(
            Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { alpha = collapse() },
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun RecapHubGlassButton(
    icon: Int,
    label: String,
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
        contentColor = content.copy(alpha = if (enabled) 1f else 0.38f),
        shadowElevation = 3.dp,
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), label, Modifier.size(22.dp))
        }
    }
}

@Composable
private fun RecapHubTitle(
    year: Int?,
    years: List<Int>,
    yearPickerOpen: Boolean,
    onYearPicker: (Boolean) -> Unit,
    onSelectYear: (Int) -> Unit,
) {
    Row(
        Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.year_in_music),
            Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
        )
        if (year != null && years.isNotEmpty()) {
            Box {
                val chooseYear = stringResource(R.string.recap_choose_year)
                Surface(
                    onClick = { onYearPicker(true) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    modifier = Modifier.semantics { contentDescription = chooseYear },
                ) {
                    Row(
                        Modifier.padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(year.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Icon(painterResource(R.drawable.expand_more), null, Modifier.size(22.dp))
                    }
                }
                DropdownMenu(
                    expanded = yearPickerOpen,
                    onDismissRequest = { onYearPicker(false) },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        chooseYear,
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    years.forEach { candidate ->
                        DropdownMenuItem(
                            text = {
                                Text(candidate.toString(), fontWeight = if (candidate == year) FontWeight.SemiBold else FontWeight.Normal)
                            },
                            onClick = { onSelectYear(candidate) },
                            trailingIcon = if (candidate == year) {
                                { Icon(painterResource(R.drawable.check), null, Modifier.size(20.dp)) }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapHubPeriodTabs(
    year: Int,
    month: Int?,
    monthMilliseconds: List<Long>,
    onSelectPeriod: (RecapPeriod) -> Unit,
) {
    val tabs = remember(monthMilliseconds) { listOf<Int?>(null) + (1..12).toList() }
    val selectedIndex = tabs.indexOf(month).coerceAtLeast(0)
    val rowState = rememberLazyListState(initialFirstVisibleItemIndex = (selectedIndex - 1).coerceAtLeast(0))
    val disableAnimations by rememberPreference(DisableAnimationsKey, false)
    LaunchedEffect(selectedIndex) {
        val target = (selectedIndex - 1).coerceAtLeast(0)
        if (disableAnimations) rowState.scrollToItem(target) else rowState.animateScrollToItem(target)
    }
    val locale = Locale.getDefault()
    LazyRow(
        Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .selectableGroup(),
        state = rowState,
        contentPadding = PaddingValues(horizontal = 10.dp),
    ) {
        items(tabs, key = { it ?: 0 }, contentType = { "period" }) { tab ->
            val available = tab == null || monthMilliseconds.getOrNull(tab - 1)?.let { it > 0L } == true
            val selected = month == tab
            val onSurface = MaterialTheme.colorScheme.onSurface
            val color by animateColorAsState(
                when {
                    selected -> onSurface
                    available -> onSurface.copy(alpha = 0.34f)
                    else -> onSurface.copy(alpha = 0.14f)
                },
                label = "period_color",
            )
            val label = if (tab == null) year.toString() else Month.of(tab).getDisplayName(TextStyle.SHORT, locale)
            Text(
                label,
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(selected = selected, enabled = available, role = Role.Tab, onClick = { onSelectPeriod(RecapPeriod(year, tab)) })
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                color = color,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun RecapHubHighlightCard(
    colors: List<Color>,
    animate: Boolean,
    modifier: Modifier = Modifier,
    onPlay: () -> Unit,
) {
    val emphasis = stringResource(R.string.recap_hero_emphasis)
    val statement = stringResource(R.string.recap_hero_statement, emphasis)
    val action = stringResource(R.string.recap_highlights)
    BoxWithConstraints(modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(minOf(maxWidth, 440.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(colors[2])
                .clickable(onClickLabel = action, role = Role.Button, onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            RecapHubAtmosphere(colors.reversed(), animate, Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.1f)))
            Column(
                Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                val start = statement.indexOf(emphasis)
                Text(
                    buildAnnotatedString {
                        append(statement)
                        if (start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White), start, start + emphasis.length)
                    },
                    color = Color.White.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.headlineMedium.copy(shadow = Shadow(Color.Black.copy(alpha = 0.16f), blurRadius = 16f)),
                    modifier = Modifier.semantics { heading() },
                )
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(painterResource(R.drawable.play), null, Modifier.size(18.dp), tint = Color.White)
                    Text(action, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun RecapHubListeningStatement(
    content: YearInMusicUiState.Content,
    modifier: Modifier = Modifier,
) {
    val minutes = minutesText(content.totalListeningTime)
    val scope = content.period.month?.let { Month.of(it).getDisplayName(TextStyle.FULL, Locale.getDefault()) } ?: content.period.year.toString()
    val statement = stringResource(R.string.recap_month_listening, minutes, scope)
    val emphasis = stringResource(R.string.recap_listening_minutes, minutes)
    val start = statement.indexOf(emphasis)
    val foreground = MaterialTheme.colorScheme.onSurface
    Text(
        buildAnnotatedString {
            append(statement)
            if (start >= 0) addStyle(SpanStyle(color = foreground), start, start + emphasis.length)
        },
        modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
        color = foreground.copy(alpha = 0.4f),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun RecapHubSectionTitle(
    title: String,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 28.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        action?.invoke()
    }
}

@Composable
private fun RecapHubArtistCard(
    artist: Artist,
    rank: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Box(
        Modifier
            .width(232.dp)
            .aspectRatio(0.78f)
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        RecapArtwork(artist.thumbnailUrl, Modifier.matchParentSize(), shape = RectangleShape)
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.32f),
                        0.28f to Color.Transparent,
                        0.62f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.7f),
                    ),
                ),
        )
        Text(
            number(rank.toLong()),
            Modifier
                .align(Alignment.TopStart)
                .padding(start = 18.dp, top = 12.dp)
                .clearAndSetSemantics { },
            color = Color.White,
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
                .clearAndSetSemantics { },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                artist.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                minutesText((artist.timeListened ?: 0).toLong()),
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun RecapHubSongRow(
    song: SongWithStats,
    rank: Int,
    last: Boolean,
    onPlay: () -> Unit,
) {
    Row(
        Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .combinedClickable(onClick = onPlay)
            .padding(start = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            number(rank.toLong()),
            Modifier.width(28.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RecapArtwork(song.thumbnailUrl, Modifier.size(52.dp), shape = RoundedCornerShape(6.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Row(Modifier.heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(song.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (song.artistsText.isNotBlank()) {
                        Text(
                            song.artistsText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                    Text(
                        minutesText(song.timeListened ?: 0L),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        number(song.songCountListened.toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
            }
            if (!last) HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun RecapHubAlbumCard(
    album: Album,
    rank: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        Modifier
            .width(164.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box {
            RecapArtwork(album.thumbnailUrl, Modifier.fillMaxWidth().aspectRatio(1f), shape = RoundedCornerShape(12.dp))
            Text(
                number(rank.toLong()),
                Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            album.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (album.artists.isNotEmpty()) {
            Text(
                album.artists.joinToString { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            minutesText(album.timeListened ?: 0L),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RecapHubMonthsShelf(
    content: YearInMusicUiState.Content,
    modifier: Modifier = Modifier,
    onSelectPeriod: (RecapPeriod) -> Unit,
) {
    val locale = Locale.getDefault()
    LazyRow(
        modifier.widthIn(max = ContentMaxWidth).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items((1..12).toList(), key = { it }, contentType = { "month" }) { monthNumber ->
            val milliseconds = content.monthMilliseconds.getOrNull(monthNumber - 1) ?: 0L
            val monthArtist = content.monthTopArtists.getOrNull(monthNumber - 1)?.takeIf { it.month == monthNumber }
            val available = milliseconds > 0L
            Column(
                Modifier
                    .width(112.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = available, onClick = { onSelectPeriod(RecapPeriod(content.period.year, monthNumber)) })
                    .padding(vertical = 6.dp)
                    .graphicsLayer { alpha = if (available) 1f else 0.45f },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    if (monthArtist != null) {
                        RecapArtwork(monthArtist.thumbnailUrl, Modifier.matchParentSize(), shape = CircleShape)
                    } else {
                        Text(
                            Month.of(monthNumber).getDisplayName(TextStyle.SHORT, locale),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    Month.of(monthNumber).getDisplayName(TextStyle.FULL, locale),
                    Modifier.clearAndSetSemantics { },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (available) minutesText(milliseconds) else stringResource(R.string.recap_future_month),
                    Modifier.clearAndSetSemantics { },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RecapHubListeningHabits(
    content: YearInMusicUiState.Content,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val habits = content.habits
    val facts = remember(content, locale) {
        buildList {
            add(context.getString(R.string.recap_active_days) to number(habits.activeDays.toLong()))
            habits.longestStreak?.let {
                add(
                    context.getString(R.string.recap_longest_streak) to
                        context.resources.getQuantityString(R.plurals.recap_days_value, it.days, number(it.days.toLong())),
                )
            }
            habits.busiestMonth?.let {
                add(context.getString(R.string.recap_busiest_month) to Month.of(it).getDisplayName(TextStyle.FULL, locale))
            }
            habits.favouriteWeekday?.let {
                add(context.getString(R.string.recap_weekday) to DayOfWeek.of(it).getDisplayName(TextStyle.FULL, locale))
            }
            habits.favouriteHour?.let {
                val pattern = DateFormat.getBestDateTimePattern(locale, if (DateFormat.is24HourFormat(context)) "Hm" else "hm")
                add(context.getString(R.string.recap_hour) to LocalTime.of(it, 0).format(java.time.format.DateTimeFormatter.ofPattern(pattern, locale)))
            }
            add(context.getString(R.string.year_in_music_plays_label) to number(content.totalSongsPlayed))
            add(context.getString(R.string.recap_distinct_tracks) to number(content.totalTracks.toLong()))
        }
    }
    Column(
        modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        facts.forEachIndexed { index, (label, value) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .semantics(mergeDescendants = true) { },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(
                    value,
                    Modifier.padding(start = 12.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
            if (index < facts.lastIndex) {
                HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun RecapHubStatus(
    message: Int,
    detail: String? = null,
    loading: Boolean = false,
) {
    Box(
        Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .heightIn(min = 320.dp)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loading) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp)
            Text(
                stringResource(message),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun revealModifier(animate: Boolean): Modifier {
    var revealed by rememberSaveable { mutableStateOf(!animate) }
    val progress = remember { Animatable(if (revealed) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (revealed) return@LaunchedEffect
        delay(40)
        progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow))
        revealed = true
    }
    return Modifier.graphicsLayer {
        val value = progress.value
        alpha = value.coerceIn(0f, 1f)
        translationY = (1f - value) * 32.dp.toPx()
    }
}

@Composable
private fun RecapHubAtmosphere(
    colors: List<Color>,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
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
