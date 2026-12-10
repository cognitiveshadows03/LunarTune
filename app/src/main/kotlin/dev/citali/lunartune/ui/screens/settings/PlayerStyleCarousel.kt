/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 */
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.citali.lunartune.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import dev.citali.lunartune.LocalPlayerConnection
import dev.citali.lunartune.LocalPlayerAwareWindowInsets
import dev.citali.lunartune.R
import dev.citali.lunartune.constants.*
import dev.citali.lunartune.models.ActiveOutputDevice
import dev.citali.lunartune.models.MediaMetadata
import dev.citali.lunartune.models.toMediaMetadata
import dev.citali.lunartune.ui.player.PreviewPreferences
import dev.citali.lunartune.ui.player.RealPlayerStylePreview
import dev.citali.lunartune.ui.player.rememberPreviewPreferences
import dev.citali.lunartune.ui.theme.LunarMotion
import dev.citali.lunartune.utils.PreferenceStore
import dev.citali.lunartune.utils.rememberEnumPreference
import dev.citali.lunartune.utils.rememberPreference
import dev.citali.lunartune.viewmodels.PlayerStylePreviewViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.pow
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.painterResource
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.citali.lunartune.ui.component.HazeLiveBlurSupported
import dev.citali.lunartune.ui.component.frostedTopMenuStyle
import dev.citali.lunartune.ui.player.CustomisablePlayerStyles
import dev.citali.lunartune.ui.player.StyleOverrides

@Composable
fun PlayerStyleCarousel(
    navController: NavHostController,
    viewModel: PlayerStylePreviewViewModel = hiltViewModel(),
) {
    val configuration = LocalConfiguration.current
    val deviceRatio = configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.coerceAtLeast(1)
    val context = LocalContext.current
    val connection = LocalPlayerConnection.current
    val currentMetadata by remember(connection) { connection?.mediaMetadata ?: flowOf(null) }
        .collectAsStateWithLifecycle(initialValue = null)
    val lastSong by viewModel.lastPlayedSong.collectAsStateWithLifecycle()
    val metadata = currentMetadata ?: lastSong?.toMediaMetadata()
    // One subscriber for the output device, handed to every preview: each card used to
    // collect it separately to render the same speaker pill.
    val audioDevice by remember(connection) {
        connection?.service?.activeAudioDevice ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    val (savedStyle) = rememberEnumPreference(PlayerDesignStyleKey, PlayerDesignStyle.V7)
    val (savedSlider) = rememberEnumPreference(SliderStyleKey, SliderStyle.Standard)
    val (savedButtons) = rememberEnumPreference(PlayerButtonsStyleKey, PlayerButtonsStyle.DEFAULT)
    val (savedBackground) = rememberEnumPreference(PlayerBackgroundStyleKey, PlayerBackgroundStyle.DEFAULT)
    val (customImage) = rememberPreference(PlayerCustomImageUriKey, "")
    // Every card renders with the same settings, so the page reads them once and
    // hands the bundle to all of them instead of each card subscribing on its own.
    val previewPreferences = rememberPreviewPreferences(savedSlider, savedButtons, savedBackground)
    val families = remember {
        listOf(
            listOf(PlayerDesignStyle.V2), listOf(PlayerDesignStyle.V4), listOf(PlayerDesignStyle.V5),
            listOf(PlayerDesignStyle.V6, PlayerDesignStyle.V9),
            listOf(PlayerDesignStyle.V7, PlayerDesignStyle.V8), listOf(PlayerDesignStyle.V10),
        )
    }
    val familyPagers = families.map { family ->
        rememberPagerState(initialPage = family.indexOf(savedStyle).coerceAtLeast(0)) { family.size }
    }
    val pager = rememberPagerState(initialPage = families.indexOfFirst { savedStyle in it }.coerceAtLeast(0)) { families.size }
    // rememberPagerState is saveable down to the fractional scroll offset, so a restored
    // state can leave the selected card resting between slots. Snap back on entry.
    LaunchedEffect(Unit) {
        if (pager.currentPageOffsetFraction != 0f) pager.scrollToPage(pager.currentPage)
        familyPagers.forEach { state ->
            if (state.currentPageOffsetFraction != 0f) state.scrollToPage(state.currentPage)
        }
    }
    val selected = families[pager.currentPage][familyPagers[pager.currentPage].currentPage]
    var draftSlider by rememberSaveable { mutableStateOf(savedSlider) }
    var draftButtons by rememberSaveable { mutableStateOf(savedButtons) }
    var draftBackground by rememberSaveable { mutableStateOf(savedBackground) }
    val hazeState = remember { HazeState() }
    var showOptions by rememberSaveable { mutableStateOf(false) }
    var optionsTab by rememberSaveable { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    // The Apply moment: the chosen card grows into the full-screen player, rests
    // there a beat, then is put away before the page dismisses.
    var applyRequest by remember { mutableStateOf<ApplyRequest?>(null) }
    val applyProgress = remember { Animatable(0f) }
    var applyFading by remember { mutableStateOf(false) }
    // Where the pager sits in the window, so the resting slot of the chosen card
    // can be worked out as the overlay's start rect.
    var pagerBounds by remember { mutableStateOf(Rect.Zero) }
    var applyStartBounds by remember { mutableStateOf<Rect?>(null) }
    val scope = rememberCoroutineScope()
    val customizable = selected in CustomisablePlayerStyles
    // Every style keeps its own slider/buttons/background; switching the selection
    // loads that style's stored look back into the drafts.
    LaunchedEffect(selected) {
        draftSlider = StyleOverrides.sliderStyle(selected) ?: savedSlider
        draftButtons = StyleOverrides.buttonsStyle(selected) ?: savedButtons
        draftBackground = StyleOverrides.backgroundStyle(selected) ?: savedBackground
    }
    // Applying has to change something. If the card in the slot is the style already
    // in use and the drafts still match what is stored for it, there is nothing to
    // apply - the button stands down until the choice or a draft actually moves.
    val storedForSelected =
        remember(selected, savedSlider, savedButtons, savedBackground) {
            Triple(
                StyleOverrides.sliderStyle(selected) ?: savedSlider,
                StyleOverrides.buttonsStyle(selected) ?: savedButtons,
                StyleOverrides.backgroundStyle(selected) ?: savedBackground,
            )
        }
    val applyWouldChange =
        selected != savedStyle ||
            draftSlider != storedForSelected.first ||
            draftButtons != storedForSelected.second ||
            draftBackground != storedForSelected.third

    // The page, with the Apply moment able to play over all of it: the overlay is a
    // sibling drawn last, so it covers the picker completely while it runs.
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(bottom = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding())
            .hazeSource(hazeState),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { navController.navigateUp() }, enabled = !saving) {
                Text(stringResource(R.string.player_styles_exit))
            }
            Spacer(Modifier.weight(1f))
            ApplyStyleButton(
                enabled = applyWouldChange,
                saving = saving,
                pager = pager,
                familyPagers = familyPagers,
                onClick = {
                    val styleToApply = selected
                    val sliderToApply = draftSlider
                    val buttonsToApply = draftButtons
                    val backgroundToApply = draftBackground
                    val withMoment = metadata != null && connection != null
                    saving = true
                    saveFailed = false
                    scope.launch {
                        try {
                            PreferenceStore.editAndPublish(context) {
                                this[PlayerDesignStyleKey] = styleToApply.name
                                // Per-style, so switching styles later brings each
                                // one's own look back instead of overwriting it.
                                this[SliderStyleKeyFor(styleToApply.name)] = sliderToApply.name
                                this[PlayerButtonsStyleKeyFor(styleToApply.name)] = buttonsToApply.name
                                this[PlayerBackgroundStyleKeyFor(styleToApply.name)] = backgroundToApply.name
                                if (backgroundToApply == PlayerBackgroundStyle.CUSTOM) {
                                    this[LyricsBackgroundStyleKey] = LyricsBackgroundStyle.CUSTOM.name
                                } else if (this[LyricsBackgroundStyleKey] == LyricsBackgroundStyle.CUSTOM.name) {
                                    this[LyricsBackgroundStyleKey] = LyricsBackgroundStyle.DEFAULT.name
                                }
                            }
                            if (withMoment) {
                                // The choice lands first, then the card shows what it
                                // became: bloom into the player, rest a beat, put it
                                // away, and let the page dismiss itself.
                                applyProgress.snapTo(0f)
                                applyFading = false
                                applyRequest =
                                    ApplyRequest(styleToApply, sliderToApply, buttonsToApply, backgroundToApply)
                                applyProgress.animateTo(
                                    1f,
                                    tween(durationMillis = 450, easing = FastOutSlowInEasing),
                                )
                                delay(420)
                                applyFading = true
                                applyProgress.animateTo(
                                    0f,
                                    tween(durationMillis = 400, easing = FastOutSlowInEasing),
                                )
                            }
                            navController.navigateUp()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            saveFailed = true
                        } finally {
                            applyRequest = null
                            applyFading = false
                            saving = false
                        }
                    }
                },
            )
        }
        Text(
            stringResource(R.string.player_design_style),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
        )
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { pagerBounds = it.boundsInRoot() },
        ) {
            // HyperOS-small cards: the card slot is centered vertically; the sibling
            // (base/extended) peeks as a strip from the bottom edge (next) or the top
            // edge (previous), always aligned to the same slot as the selected card.
            val pageGap = 20.dp
            val topPeekHeight = maxHeight * 0.10f
            val cardHeight = maxHeight - topPeekHeight * 2 - pageGap * 2
            val cardWidth = minOf(maxWidth * 0.72f, cardHeight * deviceRatio)
            val cardH = cardWidth / deviceRatio
            // Center the card slot vertically so the selected card always lands in the
            // same position and sibling peeks are symmetric strips at both edges.
            val slotPadding = ((maxHeight - cardH) / 2).coerceAtLeast(0.dp)
            // The resting slot of the centred card, in the window's coordinates - the
            // rect the Apply moment grows from. At rest the card's own layer scale is
            // exactly 1, so the slot is the card.
            val slotBounds =
                with(LocalDensity.current) {
                    val left = pagerBounds.left + ((maxWidth - cardWidth) / 2).coerceAtLeast(0.dp).toPx()
                    val top = pagerBounds.top + slotPadding.toPx()
                    Rect(left, top, left + cardWidth.toPx(), top + cardH.toPx())
                }
            SideEffect { applyStartBounds = slotBounds }
            HorizontalPager(
                state = pager,
                pageSize = PageSize.Fixed(cardWidth),
                contentPadding = PaddingValues(horizontal = ((maxWidth - cardWidth) / 2).coerceAtLeast(0.dp)),
                pageSpacing = 16.dp,
                beyondViewportPageCount = 0,
                flingBehavior = PagerDefaults.flingBehavior(state = pager, snapAnimationSpec = LunarMotion.carouselSnap()),
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                // No offset is computed here on purpose. This used to read
                // `pager.currentPageOffsetFraction` while composing, which meant every
                // frame of a drag recomposed this page - and the page is a live player
                // preview. The transform now reads the pager inside graphicsLayer, in the
                // draw phase, so dragging only invalidates a layer.
                val familyState = familyPagers[page]
                // Full-size pager with symmetric content padding: the selected card
                // always lands in the centered slot, the sibling peeks as a clean
                // strip from the bottom (next) or top (previous) edge, and no card
                // is ever clipped mid-way.
                Box(Modifier.fillMaxSize().clipToBounds()) {
                VerticalPager(
                    state = familyState,
                    pageSize = PageSize.Fixed(cardH),
                    pageSpacing = pageGap,
                    contentPadding = PaddingValues(top = slotPadding, bottom = slotPadding),
                    userScrollEnabled = families[page].size > 1,
                    flingBehavior = PagerDefaults.flingBehavior(state = familyState, snapAnimationSpec = LunarMotion.carouselSnap()),
                    // Each page is a live player: keep the pager to the pages that can
                    // actually be on screen rather than speculatively composing more.
                    beyondViewportPageCount = 0,
                    modifier = Modifier.fillMaxSize(),
                ) { row ->
                val cardStyle = families[page][row]
                val isSelected = page == pager.currentPage && row == familyState.currentPage
                // The slot's own state, not the pager's: a card that has just taken
                // the centre pops once as it lands, and every card dips a hair while
                // a finger is on the pager, so grabbing the carousel feels like
                // picking something up rather than sliding a picture past a window.
                val focus by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = LunarMotion.carouselFocus(),
                    label = "styleCardFocus",
                )
                val grabbed by animateFloatAsState(
                    targetValue = if (pager.isScrollInProgress || familyState.isScrollInProgress) 1f else 0f,
                    animationSpec = LunarMotion.smooth(),
                    label = "styleCardGrab",
                )
                Surface(
                    modifier = Modifier.width(cardWidth).aspectRatio(deviceRatio).graphicsLayer {
                        val horizontal = page - pager.currentPage - pager.currentPageOffsetFraction
                        val vertical = row - familyState.currentPage - familyState.currentPageOffsetFraction
                        // Distance from the slot, unsigned. Every use below is a shrink, and
                        // a shrink driven by a signed number shrinks on one side of the slot
                        // and grows on the other: the neighbour to the left arrives as -1, and
                        // `1 - 0.15 * -1` is 1.15 - a peek a sixth LARGER than the card being
                        // chosen, running off the screen edge. The sign said which side a card
                        // sat on, never how deep it was.
                        //
                        // Eased, so a card does most of its shrinking early and then creeps. A
                        // linear mapping spreads the change evenly, and at 60 Hz the eye reads
                        // that as a crossfade rather than as depth.
                        val depthX = easedDepth(horizontal)
                        val depthY = easedDepth(vertical)
                        val lift = 0.965f + 0.035f * focus
                        // 15% off per axis, so both peeks sit at ~85% - the squeeze the picker
                        // used before the depth curve arrived, and the size at which a side
                        // card reads as "the next one" instead of as a competitor.
                        val scale = (1f - 0.15f * depthX) * (1f - 0.15f * depthY) * lift * (1f - 0.012f * grabbed)
                        scaleX = scale
                        scaleY = scale
                        // No tuck and no tilt. Both were applied with the signed depth, so the
                        // two peeks swung in opposite directions - one tucked under the centred
                        // card, the other pushed away from it - and on a strip that is already
                        // clipped by the screen edge the tilt reads as a card skidding out of
                        // frame rather than as depth. Equal, upright, smaller: nothing here
                        // should be doing anything the eye has to resolve.
                        alpha = ((1f - 0.35f * depthX) * (1f - 0.40f * depthY)).coerceIn(0f, 1f)
                    },
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp,
                        if (isSelected) Color.White else MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp))) {
                        if (metadata != null && connection != null) {
                            RealPlayerStylePreview(
                                style = cardStyle, mediaMetadata = metadata, navController = navController,
                                modifier = Modifier.fillMaxSize(),
                                sliderOverride = if (isSelected) draftSlider else null,
                                buttonsOverride = if (isSelected) draftButtons else null,
                                backgroundOverride = if (isSelected) draftBackground else null,
                                audioDevice = audioDevice,
                                preferences = previewPreferences,
                            )
                        } else {
                            Text(
                                stringResource(if (metadata == null) R.string.player_styles_no_history else R.string.player_styles_connecting),
                                modifier = Modifier.align(Alignment.Center).padding(24.dp), textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        // This sibling wins hit testing over the real player. It never consumes,
                        // so the ancestor pager owns swipes; player buttons never see a touch.
                        Box(Modifier.matchParentSize().pointerInput(Unit) {
                            awaitPointerEventScope { while (true) awaitPointerEvent() }
                        })
                        if (isSelected && cardStyle in CustomisablePlayerStyles) {
                            FilledTonalButton(
                                onClick = { showOptions = true },
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.Black.copy(alpha = 0.65f),
                                    contentColor = Color.White,
                                ),
                            ) { Text(stringResource(R.string.player_styles_customize)) }
                        }

                    }
                }
                }
                }
            }
            // Floating indicators — no background, hovering in the strip/gap below the
            // card. Horizontal always shows the family page; vertical only appears when
            // the selected family ships a base and an extended version.
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = slotPadding + cardH + pageGap / 2 - 3.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                families.forEachIndexed { index, _ ->
                    PageDot(active = pager.currentPage == index)
                }
            }
            if (families[pager.currentPage].size > 1) {
                val familyState = familyPagers[pager.currentPage]
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    families[pager.currentPage].indices.forEach { index ->
                        PageDot(active = familyState.currentPage == index)
                    }
                }
            }
        }
        if (saveFailed) {
            Text(stringResource(R.string.player_styles_save_failed), color = MaterialTheme.colorScheme.error)
        } else if (!applyWouldChange) {
            Text(
                stringResource(R.string.player_styles_already_active),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        }

        // The Apply moment plays over everything: the chosen style, full screen.
        applyRequest?.let { request ->
            ApplyPlayerOverlay(
                request = request,
                progress = applyProgress,
                fading = applyFading,
                startBounds = applyStartBounds,
                metadata = metadata,
                audioDevice = audioDevice,
                preferences = previewPreferences,
                navController = navController,
            )
        }
    }
    if (showOptions && customizable) {
        val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.72f).dp
        val sheetShape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
        val sheetScrim = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
        ModalBottomSheet(
            onDismissRequest = { showOptions = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.Transparent,
            scrimColor = Color.Black.copy(alpha = 0.26f),
            shape = sheetShape,
            dragHandle = null,
        ) {
            // Frosted like the top-bar sheet: the carousel behind is the haze source,
            // so the style cards stay visible and blurred under the options.
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .clip(sheetShape)
                    .then(
                        if (HazeLiveBlurSupported) {
                            Modifier.hazeBlur(
                                input = HazeInput.Sources(hazeState),
                                style =
                                    frostedTopMenuStyle(
                                        scrim = sheetScrim,
                                        fallbackScrim =
                                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
                                    ),
                                performanceMode = HazePerformanceMode.Performance,
                            )
                        } else {
                            Modifier.background(
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
                            )
                        },
                    )
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.22f))
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)), sheetShape),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(top = 10.dp, bottom = 20.dp),
                ) {
                    Box(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            onClick = { showOptions = false },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.close),
                                    contentDescription = stringResource(R.string.player_styles_done),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        StyleOptionTabs(
                            selected = optionsTab,
                            onSelect = { optionsTab = it },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Column(
                        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (optionsTab) {
                            0 -> {
                                SliderStyle.entries.toList().chunked(2).forEach { row ->
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        row.forEach { option ->
                                            SliderPreviewChoice(
                                                style = option,
                                                selected = draftSlider == option,
                                                modifier = Modifier.weight(1f),
                                                onClick = { draftSlider = option },
                                            )
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }

                            1 -> {
                                PlayerButtonsStyle.entries.forEach { option ->
                                    StyleOptionCard(
                                        label = stringResource(
                                            if (option == PlayerButtonsStyle.DEFAULT) R.string.default_style
                                            else R.string.secondary_color_style,
                                        ),
                                        selected = draftButtons == option,
                                        onClick = { draftButtons = option },
                                    )
                                }
                            }

                            else -> {
                                PlayerBackgroundStyle.entries.forEach { option ->
                                    StyleOptionCard(
                                        label = backgroundName(option),
                                        selected = draftBackground == option,
                                        onClick = { draftBackground = option },
                                    )
                                }
                                if (customImage.isBlank()) {
                                    Text(
                                        stringResource(R.string.player_styles_custom_image_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Text(
                            stringResource(R.string.player_styles_draft_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

/** HyperOS-style segmented control: one capsule, the chosen tab sliding into it. */
@Composable
private fun StyleOptionTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labels: List<Int> =
        listOf(
            R.string.player_styles_tab_slider,
            R.string.player_styles_tab_buttons,
            R.string.player_styles_tab_background,
        ),
) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, titleRes ->
            val active = selected == index
            val background by animateColorAsState(
                targetValue =
                    if (active) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent,
                animationSpec = LunarMotion.floaty(),
                label = "styleTabBackground",
            )
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(background)
                    .clickable { onSelect(index) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** A HyperOS-style option card: full-width, ringed when chosen, dot on the left. */
@Composable
private fun StyleOptionCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color =
            if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.40f),
        border =
            BorderStroke(
                if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (selected) 6.dp else 1.5.dp,
                        color =
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        shape = CircleShape,
                    ),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * Shapes a pager fraction into the carousel's depth curve.
 *
 * Returns magnitude only. The pager's fraction is signed by which side of the slot a card
 * sits on, and that sign was being read as depth: the range used to be clamped to
 * -0.35 ... 1, so the card one slot to the *left* (-1) arrived as a fifth of a slot deep and
 * rendered at nearly full size while the one on the right shrank. Anything that consumes
 * this is a shrink or a dim, and neither has a direction, so the sign stops here.
 *
 * The exponent is what makes the motion read as depth: most of the shrink happens in the
 * first third of the travel and then it creeps, so the eye sees a card fall back rather than
 * a rectangle fade.
 */
private fun easedDepth(fraction: Float): Float {
    return abs(fraction).coerceAtMost(1f).pow(1.6f)
}

/**
 * Apply waits for the pagers to settle before it can be pressed.
 *
 * The scroll state is read here rather than in the carousel body, so the moment a
 * drag starts or ends recomposes this button alone instead of the whole page —
 * whose pager content lambdas are the live previews.
 */
@Composable
private fun ApplyStyleButton(
    enabled: Boolean,
    saving: Boolean,
    pager: PagerState,
    familyPagers: List<PagerState>,
    onClick: () -> Unit,
) {
    val pagersIdle =
        !pager.isScrollInProgress && !familyPagers[pager.currentPage].isScrollInProgress
    Button(
        enabled = enabled && !saving && pagersIdle,
        onClick = onClick,
    ) {
        Text(stringResource(R.string.player_styles_apply))
    }
}

@Composable
private fun PageDot(active: Boolean) {
    // A pill rather than a bigger dot: the indicator travels between pages, so its
    // length is what the eye follows - and a low-damping spring gives it one small
    // bounce as it arrives instead of resizing in place.
    val width by animateDpAsState(
        targetValue = if (active) 18.dp else 5.dp,
        animationSpec = LunarMotion.carouselDot(),
        label = "pageDotWidth",
    )
    Box(
        Modifier
            .width(width)
            .height(5.dp)
            .clip(CircleShape)
            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun SliderPreviewChoice(
    style: SliderStyle,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tint = MaterialTheme.colorScheme.onSecondaryContainer
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color =
            if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.40f),
        border =
            BorderStroke(
                if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
        modifier = modifier.height(104.dp),
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Canvas(Modifier.fillMaxWidth().height(40.dp)) {
                val y = size.height / 2
                if (style == SliderStyle.Circular) {
                    drawArc(tint.copy(alpha = 0.2f), 0f, 360f, false, style = Stroke(4.dp.toPx()))
                    drawArc(tint, -90f, 220f, false, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                } else if (style == SliderStyle.Wavy) {
                    val path = Path()
                    for (i in 0..60) {
                        val x = size.width * i / 60f
                        val wave = kotlin.math.sin(i / 60f * 6f * kotlin.math.PI.toFloat()) * 4.dp.toPx()
                        if (i == 0) path.moveTo(x, y + wave) else path.lineTo(x, y + wave)
                    }
                    drawPath(path, tint, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                } else {
                    val thickness = if (style == SliderStyle.Thick) 10.dp.toPx() else 3.dp.toPx()
                    drawLine(tint.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), thickness, StrokeCap.Round)
                    drawLine(tint, Offset(0f, y), Offset(size.width * 0.6f, y), thickness, StrokeCap.Round)
                    if (style == SliderStyle.Standard) drawCircle(tint, 5.dp.toPx(), Offset(size.width * 0.6f, y))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(sliderName(style), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
internal fun playerStyleName(style: PlayerDesignStyle): String = stringResource(when (style) {
    PlayerDesignStyle.V2 -> R.string.player_design_v2
    PlayerDesignStyle.V4 -> R.string.player_design_v4
    PlayerDesignStyle.V5 -> R.string.player_design_v5
    PlayerDesignStyle.V6 -> R.string.player_design_v6
    PlayerDesignStyle.V7 -> R.string.player_design_v7
    PlayerDesignStyle.V8 -> R.string.player_design_v8
    PlayerDesignStyle.V9 -> R.string.player_design_v9
    PlayerDesignStyle.V10 -> R.string.player_design_v10
})

@Composable
private fun sliderName(style: SliderStyle): String = stringResource(when (style) {
    SliderStyle.Standard -> R.string.slider_style_standard
    SliderStyle.Wavy -> R.string.slider_style_wavy
    SliderStyle.Thick -> R.string.slider_style_thick
    SliderStyle.Circular -> R.string.slider_style_circular
    SliderStyle.Simple -> R.string.slider_style_simple
})

@Composable
private fun backgroundName(style: PlayerBackgroundStyle): String = when (style) {
    PlayerBackgroundStyle.DEFAULT -> stringResource(R.string.follow_theme)
    PlayerBackgroundStyle.GRADIENT -> stringResource(R.string.gradient)
    PlayerBackgroundStyle.CUSTOM -> stringResource(R.string.custom)
    PlayerBackgroundStyle.BLUR -> stringResource(R.string.player_background_blur)
    PlayerBackgroundStyle.COLORING -> stringResource(R.string.coloring)
    PlayerBackgroundStyle.BLUR_GRADIENT -> stringResource(R.string.blur_gradient)
    PlayerBackgroundStyle.GLOW -> stringResource(R.string.glow)
    PlayerBackgroundStyle.GLOW_ANIMATED -> stringResource(R.string.player_styles_animated_glow)
}

/** What Apply freezes when the moment starts: the style, and the drafts it was shown with. */
private data class ApplyRequest(
    val style: PlayerDesignStyle,
    val slider: SliderStyle,
    val buttons: PlayerButtonsStyle,
    val background: PlayerBackgroundStyle,
)

/**
 * The Apply moment: the chosen card grown into the full-screen player, then put away.
 *
 * The preview is laid out once at full-screen size and everything else is done in the
 * layer, in the draw phase: the progress reads here move scale and translation only,
 * so the bloom runs without laying out or recomposing the player behind it. At zero
 * the layer lands exactly on the resting slot of the card, which is the same rect the
 * card occupies - so the grown card and the real card swap places without a seam.
 */
@Composable
private fun ApplyPlayerOverlay(
    request: ApplyRequest,
    progress: Animatable<Float, AnimationVector1D>,
    fading: Boolean,
    startBounds: Rect?,
    metadata: MediaMetadata?,
    audioDevice: ActiveOutputDevice?,
    preferences: PreviewPreferences,
    navController: NavHostController,
) {
    val connection = LocalPlayerConnection.current
    if (metadata == null || connection == null) return
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progress.value
                val start = startBounds
                if (start == null) {
                    alpha = 1f
                } else {
                    scaleX = lerp(start.width / size.width, 1f, p)
                    scaleY = lerp(start.height / size.height, 1f, p)
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = lerp(start.left, 0f, p)
                    translationY = lerp(start.top, 0f, p)
                }
                // Putting it away fades as it shrinks, so the card it returns to
                // takes over rather than the moment simply stopping.
                alpha = if (fading) (p / 0.7f).coerceIn(0f, 1f) else 1f
                shape = RoundedCornerShape((28.dp * (1f - p)).coerceAtLeast(0.dp))
                clip = true
            },
    ) {
        RealPlayerStylePreview(
            style = request.style,
            mediaMetadata = metadata,
            navController = navController,
            modifier = Modifier.fillMaxSize(),
            sliderOverride = request.slider,
            buttonsOverride = request.buttons,
            backgroundOverride = request.background,
            audioDevice = audioDevice,
            preferences = preferences,
        )
        // Same shield the cards wear: it wins hit testing over the preview's own
        // buttons, so nothing in the player can be pressed while the moment runs.
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope { while (true) awaitPointerEvent() }
                },
        )
    }
}
