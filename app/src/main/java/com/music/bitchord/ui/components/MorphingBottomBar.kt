package com.music.bitchord.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.ui.unit.Dp
import com.music.bitchord.data.model.Song
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clipToBounds

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.delay
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.clear
import com.music.bitchord.sharedui.resources.search
import com.music.bitchord.sharedui.resources.search_hint
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlin.math.abs
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

private val GESTURE_BAR_FLOOR = 15.dp

/** How far above the keyboard the bar floats. */
private val KEYBOARD_GAP = 10.dp
private const val TAB_SEARCH = 3

/**
 * Morphing navigation bar:
 * In normal mode, displays the navigation tabs (Home, Explore, Library) on the left
 * with hold-and-slide scrubbing gesture and liquid selection indicator,
 * and an exact circular Search button (58x58dp) on the right.
 * When Search is tapped, the navigation tab pill continuously shrinks down to a
 * circular button showing the last active tab while the Search circle expands
 * leftward beside it. Tapping the last-tab circle exits Search and returns to it.
 * When the keyboard opens, it floats directly above the keyboard keys.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun MorphingBottomBar(
    tabs: List<BottomTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismissSearch: () -> Unit,
    searchFocusRequester: FocusRequester,
    hazeState: HazeState,
    isInline: Boolean = false,
    isSearching: Boolean = selectedIndex == TAB_SEARCH,
    onExpandInline: () -> Unit = {},
    inlineSong: Song? = null,
    isPlaying: Boolean = false,
    isLoading: Boolean = false,
    onPlayPause: () -> Unit = {},
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onExpandPlayer: () -> Unit = {},
    pull: MiniPlayerPull? = null,
    controlsLocked: Boolean = false,
    onBlockedControl: () -> Unit = {},
    autoMixArtwork: (@Composable (String?, Modifier) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val container = chromeSurface()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val showLabels by AppSettings.showNavLabels.collectAsStateWithLifecycle()
    val useGlass = LocalLiquidGlassEnabled.current && isGlassSupported()
    val barTint = glassBarTint()
    val contentColor = if (useGlass) glassContentColor() else MaterialTheme.colorScheme.onSurface
    val haptics = rememberHaptics()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val searchProgress by animateFloatAsState(
        targetValue = if (isSearching) 1f else 0f,
        animationSpec = if (reduceAnimation) snap() else spring(
            dampingRatio = 0.82f,
            stiffness = 380f,
        ),
        label = "searchMorphProgress",
    )

    val isInlineEffective = isInline && !isSearching
    val inlineProgress by animateFloatAsState(
        targetValue = if (isInlineEffective) 1f else 0f,
        animationSpec = if (reduceAnimation) snap() else tween(
            durationMillis = 220,
            easing = FastOutSlowInEasing,
        ),
        label = "inlineProgress",
    )

    // Keyboard and bottom padding.
    //
    // The bar rests above the gesture area, and while the keyboard is up it
    // rides a [KEYBOARD_GAP] above the keys. That is one continuous figure —
    // the larger of the two — read where the bar is laid out rather than here,
    // so it follows the keyboard's own animation frame for frame instead of
    // stepping to a fixed offset and recomposing on every frame of it.
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val restingBottomPx = with(density) { (max(navBottom, GESTURE_BAR_FLOOR) + 2.dp).roundToPx() }
    val keyboardGapPx = with(density) { KEYBOARD_GAP.roundToPx() }

    // Nav tabs setup (Home, Explore, Library — Explore is optional via AppSettings.showExploreTab)
    val showExploreTab by AppSettings.showExploreTab.collectAsStateWithLifecycle()
    val navTabs = remember(tabs) { tabs.take(3) }
    val displayIndices = remember(navTabs.size, showExploreTab) {
        navTabs.indices.filter { showExploreTab || it != 1 }
    }
    val n = displayIndices.size
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    val gapPx = with(density) { 6.dp.toPx() }

    val tabWidthPx = if (rowSize.width > 0 && n > 0) {
        (rowSize.width - gapPx * (n - 1)) / n
    } else 0f
    val tabStepPx = if (rowSize.width > 0 && n > 0) {
        (rowSize.width + gapPx) / n
    } else 0f

    var lastSelectedNavTab by remember {
        mutableIntStateOf(if (selectedIndex < 3) selectedIndex else 0)
    }
    if (selectedIndex < 3 && selectedIndex in navTabs.indices) {
        lastSelectedNavTab = selectedIndex
    }

    LaunchedEffect(selectedIndex) {
        dragOffset = 0f
    }

    val lastTab = navTabs.getOrNull(lastSelectedNavTab) ?: navTabs.firstOrNull()

    val selectedDisplayPos = displayIndices.indexOf(lastSelectedNavTab).coerceAtLeast(0)
    val glassSpec: AnimationSpec<Float> = if (reduceAnimation) snap() else GlassSpring

    val pillTargetPx = if (tabStepPx > 0f) {
        selectedDisplayPos * tabStepPx + dragOffset
    } else 0f

    val animatedPillOffset by animateFloatAsState(
        targetValue = pillTargetPx,
        animationSpec = glassSpec,
        label = "pillOffset",
    )

    val lag = if (tabStepPx > 0f) {
        (abs(pillTargetPx - animatedPillOffset) / tabStepPx).coerceIn(0f, 1f)
    } else {
        0f
    }

    var lastHapticTab by remember { mutableIntStateOf(selectedDisplayPos) }
    val currentSelectedDisplayPos by rememberUpdatedState(selectedDisplayPos)
    val currentDisplayIndices by rememberUpdatedState(displayIndices)
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    // The gesture handlers below live for the bar's lifetime; this is what
    // they read, so they see the step once the row has been measured.
    val currentTabStep by rememberUpdatedState(tabStepPx)

    LaunchedEffect(isSearching) {
        if (isSearching) {
            if (query.isEmpty()) {
                delay(100)
                try {
                    searchFocusRequester.requestFocus()
                    keyboardController?.show()
                } catch (_: Exception) {
                    delay(120)
                    try {
                        searchFocusRequester.requestFocus()
                        keyboardController?.show()
                    } catch (_: Exception) {}
                }
            }
        } else {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    val submitSearch: () -> Unit = {
        onSubmit()
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val dismissSearch: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
        onDismissSearch()
    }

    val surfaceModifier: @Composable () -> Modifier = {
        Modifier.then(
            if (reduceDynamicBlur) {
                Modifier.background(container)
            } else if (useGlass) {
                Modifier.liquidGlass(shape = pillShape, surfaceTint = barTint)
            } else {
                Modifier.optimizedHazeEffect(
                    state = hazeState,
                    style = HazeMaterials.regular(container),
                )
            },
        )
    }

    val barHeight = 58.dp
    val restingCircleSize = 58.dp

    BoxWithConstraints(
        modifier = modifier
            .padding(horizontal = BAR_GUTTER)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val bottom = maxOf(restingBottomPx, imeInsets.getBottom(this) + keyboardGapPx)
                layout(placeable.width, placeable.height + bottom) { placeable.place(0, 0) }
            }
            .fillMaxWidth(),
    ) {
        val totalWidth = maxWidth
        val safeSearchProgress = searchProgress.coerceIn(0f, 1f)
        val safeInlineProgress = inlineProgress.coerceIn(0f, 1f)
        val spacing = if (lastTab != null) 8.dp else (8.dp * (1f - safeSearchProgress)).coerceAtLeast(0.dp)
        val searchMaxWidth = if (lastTab != null) {
            (totalWidth - restingCircleSize - spacing).coerceAtLeast(restingCircleSize)
        } else {
            totalWidth
        }
        val searchWidth = lerp(restingCircleSize, searchMaxWidth, safeSearchProgress).coerceAtLeast(0.dp)
        val restingFullTabsWidth = (totalWidth - restingCircleSize - 8.dp).coerceAtLeast(0.dp)
        val desiredTabsWidth = if (n in 1..2) {
            (restingFullTabsWidth * (n.toFloat() / 3f)).coerceAtLeast(restingCircleSize)
        } else {
            restingFullTabsWidth
        }
        val showInline = safeInlineProgress > 0.001f && inlineSong != null && safeSearchProgress < 0.1f
        val collapseFactor = if (lastTab != null) {
            (safeSearchProgress + if (showInline) safeInlineProgress else 0f).coerceIn(0f, 1f)
        } else {
            if (showInline) safeInlineProgress else 0f
        }
        val effectiveTabsWidth = if (lastTab != null) {
            lerp(desiredTabsWidth, restingCircleSize, collapseFactor).coerceAtLeast(0.dp)
        } else {
            val maxTabsWidth = (totalWidth - searchWidth - spacing).coerceAtLeast(0.dp)
            val fullTabsWidth = minOf(maxTabsWidth, desiredTabsWidth).coerceAtLeast(0.dp)
            if (showInline) {
                lerp(fullTabsWidth, restingCircleSize, safeInlineProgress).coerceAtLeast(0.dp)
            } else {
                fullTabsWidth
            }
        }
        val showLeftPill = lastTab != null || (searchProgress < 0.99f && effectiveTabsWidth > 1.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 1. LEFT PILL: Navigation tabs (Home, Explore, Library) or Active Tab Circle when
            // searching or inline. Continuously shrinks in place down to a single circle showing
            // the last active tab while Search expands beside it.
            if (showLeftPill && effectiveTabsWidth > 1.dp) {
                val tabsPillAlpha = if (lastTab != null) 1f else (1f - searchProgress * 2.2f).coerceIn(0f, 1f)
                val tabsPillTranslationX = if (lastTab != null) 0f else -searchProgress * 50f
                val tabsContentAlpha = (1f - safeSearchProgress * 2.4f).coerceIn(0f, 1f) *
                    (if (showInline) (1f - safeInlineProgress * 1.4f).coerceIn(0f, 1f) else 1f)
                val searchIconAlpha = if (lastTab != null) {
                    ((safeSearchProgress - 0.18f) / 0.82f).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val inlineIconAlpha = if (showInline) {
                    ((safeInlineProgress - 0.20f) / 0.80f).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val singleTabIconAlpha = maxOf(searchIconAlpha, inlineIconAlpha)
                val leftCircleClickable = (isSearching && lastTab != null) || (inlineProgress > 0.6f && showInline)

                Box(
                    modifier = Modifier
                        .width(effectiveTabsWidth.coerceAtLeast(0.dp))
                        .fillMaxHeight()
                        .graphicsLayer {
                            alpha = tabsPillAlpha
                            translationX = tabsPillTranslationX
                        }
                        .clip(pillShape)
                        .then(surfaceModifier())
                        .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, pillShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = leftCircleClickable,
                            onClick = {
                                haptics.play(Haptic.Select)
                                if (isSearching) {
                                    dismissSearch()
                                } else {
                                    onExpandInline()
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (tabsContentAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                                .graphicsLayer {
                                    alpha = tabsContentAlpha
                                }
                                // Ahead of the padding, so the whole pill takes the
                                // tab gestures — its inset and the gaps between tabs
                                // included — rather than only the tabs' own boxes.
                                // A tap goes to the nearest tab: the boundaries sit
                                // halfway across each gap.
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        val step = currentTabStep
                                        val indices = currentDisplayIndices
                                        if (step <= 0f || indices.isEmpty()) return@detectTapGestures
                                        val x = offset.x - PILL_INSET.toPx() + gapPx / 2f
                                        val pos = (x / step).toInt().coerceIn(0, indices.size - 1)
                                        // The active tab is forwarded too: the host turns
                                        // that tap into "back to the root, or to the top".
                                        haptics.play(Haptic.Select)
                                        currentOnTabSelected(indices[pos])
                                    }
                                }
                                .pointerInput(Unit) {
                                    var totalDrag = 0f
                                    var dragStartPos = currentSelectedDisplayPos
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            totalDrag = 0f
                                            dragStartPos = currentSelectedDisplayPos
                                        },
                                        onDragCancel = { dragOffset = 0f },
                                        onDragEnd = {
                                            val step = currentTabStep
                                            val indices = currentDisplayIndices
                                            if (step > 0f && indices.isNotEmpty()) {
                                                val absoluteIndexFloat = (dragStartPos + totalDrag / step)
                                                    .coerceIn(0f, (indices.size - 1).toFloat())
                                                val newPos = absoluteIndexFloat.roundToInt()
                                                if (newPos != currentSelectedDisplayPos) {
                                                    currentOnTabSelected(indices[newPos])
                                                }
                                            }
                                            dragOffset = 0f
                                        },
                                        onHorizontalDrag = { _, delta ->
                                            val step = currentTabStep
                                            val indices = currentDisplayIndices
                                            if (step <= 0f || indices.isEmpty()) return@detectHorizontalDragGestures
                                            totalDrag += delta
                                            val absoluteIndexFloat = (dragStartPos + totalDrag / step)
                                                .coerceIn(0f, (indices.size - 1).toFloat())
                                            dragOffset = absoluteIndexFloat * step - dragStartPos * step

                                            val approxTab = absoluteIndexFloat.roundToInt()
                                            if (approxTab != lastHapticTab) {
                                                haptics.play(Haptic.Tick)
                                                lastHapticTab = approxTab
                                            }
                                        },
                                    )
                                }
                                .padding(horizontal = PILL_INSET, vertical = 4.dp),
                        ) {
                    // Liquid sliding indicator pill
                    val showNavPill = selectedIndex < 3
                    val navPillAlpha by animateFloatAsState(
                        targetValue = if (showNavPill) 1f else 0f,
                        animationSpec = glassSpec,
                        label = "navPillAlpha",
                    )
                    if (tabWidthPx > 0f) {
                        Box(
                            modifier = Modifier
                                .width(with(density) { tabWidthPx.toDp() })
                                .fillMaxHeight()
                                .graphicsLayer {
                                    translationX = animatedPillOffset
                                    scaleX = 1f + lag * STRETCH
                                    scaleY = 1f - lag * STRETCH * SQUASH
                                    alpha = navPillAlpha
                                }
                                .clip(pillShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged {
                                if (safeSearchProgress <= 0.001f && safeInlineProgress <= 0.001f) {
                                    rowSize = it
                                }
                            },
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        displayIndices.forEach { realIndex ->
                            val tab = navTabs[realIndex]
                            val isSelected = realIndex == lastSelectedNavTab && selectedIndex < 3
                            val scale by animateFloatAsState(
                                targetValue = if (isSelected) 1.08f else 1f,
                                animationSpec = glassSpec,
                                label = "tabScale",
                            )
                            val tint by animateColorAsState(
                                targetValue = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    contentColor.copy(alpha = 0.65f)
                                },
                                animationSpec = tween(200),
                                label = "tabTint",
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    // Taps are taken by the pill around the row (see
                                    // above); this only tells accessibility what is here.
                                    .semantics(mergeDescendants = true) {
                                        role = Role.Tab
                                        selected = isSelected
                                        onClick {
                                            haptics.play(Haptic.Select)
                                            onTabSelected(realIndex)
                                            true
                                        }
                                    },
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier
                                        .size(if (showLabels) 24.dp else 26.dp)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                        },
                                )
                                if (showLabels) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Single active tab circle view (shown when Search is expanded or bar is inline)
            if (singleTabIconAlpha > 0.01f && lastTab != null) {
                val iconTint = if (isSearching || safeSearchProgress > 0.18f) {
                    contentColor
                } else {
                    MaterialTheme.colorScheme.primary
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = singleTabIconAlpha
                            scaleX = 0.78f + 0.22f * singleTabIconAlpha
                            scaleY = 0.78f + 0.22f * singleTabIconAlpha
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = lastTab.icon,
                        contentDescription = lastTab.label,
                        tint = iconTint,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }

            // 2. MIDDLE PILL: Inline MiniPlayer (between Active Tab and Search)
            if (showInline) {
                val inlineSpacer = (8.dp * safeInlineProgress).coerceAtLeast(0.dp)
                val maxInlineMiddleWidth = (totalWidth - restingCircleSize - 8.dp - spacing - searchWidth).coerceAtLeast(0.dp)
                val inlineMiddleWidth = (maxInlineMiddleWidth * safeInlineProgress).coerceAtLeast(0.dp)
                Spacer(Modifier.width(inlineSpacer))

                val sway = remember { mutableFloatStateOf(0f) }
                val middleAlpha = ((safeInlineProgress - 0.05f) / 0.95f).coerceIn(0f, 1f)
                val middleScale = 0.85f + 0.15f * safeInlineProgress

                Box(
                    modifier = Modifier
                        .width(inlineMiddleWidth)
                        .fillMaxHeight()
                        .miniPlayerGestures(
                            pull = pull,
                            onNext = {
                                haptics.play(Haptic.SkipNext)
                                onNext()
                            },
                            onPrevious = {
                                haptics.play(Haptic.SkipPrevious)
                                onPrevious()
                            },
                            locked = controlsLocked,
                            onBlocked = onBlockedControl,
                            swayState = sway,
                        )
                        .graphicsLayer {
                            alpha = middleAlpha
                            scaleX = middleScale
                            scaleY = middleScale
                        }
                        .clip(pillShape)
                        .then(surfaceModifier())
                        .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, pillShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onExpandPlayer,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (inlineProgress > 0.10f) {
                        val contentProgress = ((inlineProgress - 0.10f) / 0.90f).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = contentProgress
                                    scaleX = 0.88f + 0.12f * contentProgress
                                    scaleY = 0.88f + 0.12f * contentProgress
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .miniSway(sway)
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                MiniPlayerArtwork(inlineSong, autoMixArtwork)
                            }

                            Spacer(Modifier.width(8.dp))

                            Column(
                                modifier = Modifier.weight(1f).miniSway(sway),
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = inlineSong.title,
                                    style = TextStyle(
                                        fontSize = 12.5f.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = contentColor,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = inlineSong.artist,
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = contentColor.copy(alpha = 0.65f),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Spacer(Modifier.width(4.dp))

                            if (isLoading) {
                                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(
                                        color = contentColor,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                val playPress = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .touchTarget(36.dp) {
                                            clickable(
                                                interactionSource = playPress,
                                                indication = null,
                                            ) {
                                                if (controlsLocked) {
                                                    onBlockedControl()
                                                } else {
                                                    haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                                                    onPlayPause()
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.width(spacing.coerceAtLeast(0.dp)))
            } else if (spacing > 0.dp && showLeftPill) {
                Spacer(Modifier.width(spacing.coerceAtLeast(0.dp)))
            }

            // 2. RIGHT PILL: Search button -> Expanding Mega-Pill
            // Starts on the right as a circle (58x58dp) and expands leftward up to the last-tab circle
            val searchBoxModifier = if (lastTab == null && safeSearchProgress >= 0.99f) {
                Modifier.fillMaxWidth().fillMaxHeight()
            } else {
                Modifier.width(searchWidth.coerceAtLeast(0.dp)).fillMaxHeight()
            }

            Box(
                modifier = Modifier
                    .then(searchBoxModifier)
                    .clip(pillShape)
                    .then(surfaceModifier())
                    .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, pillShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (!isSearching) {
                            haptics.play(Haptic.Select)
                            onTabSelected(TAB_SEARCH)
                        } else {
                            try {
                                searchFocusRequester.requestFocus()
                                keyboardController?.show()
                            } catch (_: Exception) {}
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (searchProgress < 0.4f) {
                    val iconAlpha = (1f - searchProgress * 2.5f).coerceIn(0f, 1f)
                    val iconScale = 1f - searchProgress * 0.25f
                    // Closed state: round search button with magnifying glass
                    Icon(
                        imageVector = tabs.getOrNull(TAB_SEARCH)?.icon ?: Icons.Rounded.Search,
                        contentDescription = stringResource(Res.string.search),
                        tint = if (selectedIndex == TAB_SEARCH) MaterialTheme.colorScheme.primary else contentColor.copy(alpha = 0.75f),
                        modifier = Modifier
                            .size(25.dp)
                            .graphicsLayer {
                                alpha = iconAlpha
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                    )
                }

                if (isSearching || searchProgress > 0.05f) {
                    // Expanding / Expanded state: full search field
                    val contentAlpha = ((searchProgress - 0.10f) / 0.90f).coerceIn(0f, 1f)
                    val contentScale = 0.90f + 0.10f * contentAlpha
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp)
                            .graphicsLayer {
                                alpha = contentAlpha
                                scaleX = contentScale
                                scaleY = contentScale
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val submitPress = remember { MutableInteractionSource() }
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(Res.string.search),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .touchTarget(26.dp) {
                                    clickable(
                                        interactionSource = submitPress,
                                        indication = null,
                                        enabled = query.isNotBlank(),
                                        onClick = submitSearch,
                                    )
                                }
                                .clip(CircleShape)
                                .indication(submitPress, LocalIndication.current),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(Res.string.search_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor.copy(alpha = 0.55f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = contentColor,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                            )
                        }
                        // Clear and back stand 4dp apart: each reaches only half
                        // the gap toward the other, so neither takes the other's taps.
                        if (query.isNotEmpty()) {
                            val clearPress = remember { MutableInteractionSource() }
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.clear),
                                tint = contentColor.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .touchTarget(26.dp, maxEnd = 2.dp) {
                                        clickable(interactionSource = clearPress, indication = null) { onQueryChange("") }
                                    }
                                    .clip(CircleShape)
                                    .indication(clearPress, LocalIndication.current)
                                    .padding(3.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        val backPress = remember { MutableInteractionSource() }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = androidx.compose.ui.res.stringResource(com.music.bitchord.R.string.back),
                            tint = contentColor.copy(alpha = 0.7f),
                            modifier = Modifier
                                .touchTarget(26.dp, maxStart = if (query.isNotEmpty()) 2.dp else Dp.Infinity) {
                                    clickable(interactionSource = backPress, indication = null, onClick = dismissSearch)
                                }
                                .clip(CircleShape)
                                .indication(backPress, LocalIndication.current)
                                .padding(3.dp),
                        )
                    }
                }
            }
        }
    }
}
