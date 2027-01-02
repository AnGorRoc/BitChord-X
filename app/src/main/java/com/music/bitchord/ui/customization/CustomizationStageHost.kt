package com.music.bitchord.ui.customization

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.music.bitchord.ui.components.LocalMiniPlayerDemoTick
import com.music.bitchord.ui.player.LocalPlayerControlsDemoCue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.music.bitchord.R
import com.music.bitchord.ui.components.AlertAction
import com.music.bitchord.ui.components.FrostAlertDialog
import com.music.bitchord.ui.theme.cardSurface
import kotlin.math.abs
import kotlin.math.roundToInt

private const val COMPACT_FRACTION = 0.32f
private const val MEDIUM_FRACTION = 0.48f
private const val EXPANDED_FRACTION = 0.84f
private val SIDE_PANEL_WIDTH = 360.dp

/**
 * Root stage wrapper that coordinates the live app viewport and the
 * Personalization modal in a single Android window:
 *
 * - Portrait phones:
 *   - OVERLAY mode: app stays in place, modal rises over it with rounded top corners.
 *   - LIFT mode: app viewport translates upward dynamically and clips its bottom corners
 *     to match the device's physical screen corner radius, producing an inverted-corner
 *     junction so the app content appears to slide upward out of the modal.
 *   - MINIMIZED state: modal collapses into a floating, draggable pill positioned safely
 *     away from Android's bottom/side system gesture insets.
 * - Landscape / Tablets:
 *   - Uses a side panel on the right alongside the live app viewport.
 */
@Composable
fun CustomizationStageHost(
    controller: CustomizationController,
    windowWidth: Dp,
    windowHeight: Dp,
    onOpenThemeEditor: (themeId: String, asCopy: Boolean) -> Unit,
    onOpenSpotifyCanvasAuth: () -> Unit,
    onEditSignatureApi: () -> Unit,
    onFinishedClose: () -> Unit,
    modifier: Modifier = Modifier,
    appContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val deviceCornerRadius = rememberDeviceBottomCornerRadius()
    val useSidePanel = windowWidth >= 600.dp || windowWidth > windowHeight

    // Surface color for the sheet backdrop — always slightly elevated from pure black
    // so the inverted rounded corners remain clearly legible on AMOLED displays.
    val baseBg = MaterialTheme.colorScheme.background
    val sheetSurface = remember(baseBg, MaterialTheme.colorScheme.surface) {
        if (baseBg.luminance() < 0.05f) Color(0xFF141416)
        else if (baseBg.luminance() > 0.92f) Color(0xFFF2F2F7)
        else baseBg
    }

    // Intercept Back while Personalization is active.
    BackHandler(enabled = controller.isVisible) {
        when {
            controller.showExitConfirmDialog -> controller.showExitConfirmDialog = false
            controller.detent == CustomizationDetent.MINIMIZED -> controller.restoreFromMinimized()
            else -> {
                if (controller.requestClose()) {
                    onFinishedClose()
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (controller.isVisible) sheetSurface else baseBg),
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val totalHeightPx = with(density) { maxHeight.toPx() }
        val statusBarPx = WindowInsets.statusBars.getTop(density).toFloat()
        val navBarPx = WindowInsets.navigationBars.getBottom(density).toFloat()
        val scope = rememberCoroutineScope()

        // Single source-of-truth Animatable for portrait modal height fraction.
        // Dragging calls snapTo() directly on its live value (zero stale captures, zero jumps).
        val sheetFraction = remember { Animatable(0f) }
        var isDraggingSheet by remember { mutableStateOf(false) }

        val targetDetentFraction = when {
            !controller.isVisible -> 0f
            controller.detent == CustomizationDetent.MINIMIZED -> 0f
            controller.detent == CustomizationDetent.COMPACT -> COMPACT_FRACTION
            controller.detent == CustomizationDetent.MEDIUM -> MEDIUM_FRACTION
            else -> EXPANDED_FRACTION
        }

        LaunchedEffect(targetDetentFraction) {
            if (!isDraggingSheet) {
                sheetFraction.animateTo(
                    targetValue = targetDetentFraction,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
        }

        // Auto-demo sequence for live Player transport animations when user switches styles.
        var activePlayerDemoCue by remember { mutableIntStateOf(-1) }
        LaunchedEffect(controller.playerControlsDemoTick) {
            val tick = controller.playerControlsDemoTick
            if (tick > 0) {
                val base = tick * 3
                activePlayerDemoCue = base + 0 // previous skip
                delay(420L)
                activePlayerDemoCue = base + 1 // play/pause
                delay(420L)
                activePlayerDemoCue = base + 2 // next skip
                delay(420L)
                activePlayerDemoCue = -1
            }
        }

        val effectiveFraction = sheetFraction.value.coerceIn(0f, 0.92f)
        val modalHeightPx = (totalHeightPx * effectiveFraction).coerceAtLeast(0f)

        // Safe lift calculation: ensures bottom target elements stay below the status bar.
        val anchorPx = with(density) { controller.targetAnchorFromBottomDp.dp.toPx() }
        val safeTopMarginPx = statusBarPx + with(density) { 40.dp.toPx() }
        val maxSafeLiftPx = (totalHeightPx - safeTopMarginPx - anchorPx).coerceAtLeast(0f)

        val wantsLift = controller.isVisible &&
            !useSidePanel &&
            controller.detent != CustomizationDetent.MINIMIZED &&
            controller.viewportMode == CustomizationViewportMode.LIFT &&
            modalHeightPx > 1f

        // Smoothly release lift if user expands the modal past the safe lift ceiling.
        val liftReleaseRatio = if (wantsLift && maxSafeLiftPx > 0f) {
            val overflow = (modalHeightPx - maxSafeLiftPx).coerceAtLeast(0f)
            val fadeBand = with(density) { 80.dp.toPx() }
            (1f - (overflow / fadeBand)).coerceIn(0f, 1f)
        } else if (wantsLift) {
            0f
        } else {
            0f
        }

        val liftFraction by animateFloatAsState(
            targetValue = if (wantsLift) liftReleaseRatio else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "customizationLiftFraction",
        )

        val effectiveLiftPx = (modalHeightPx.coerceAtMost(maxSafeLiftPx)) * liftFraction
        val viewportBottomCorner = lerp(0.dp, deviceCornerRadius, liftFraction)
        val modalTopCorner = lerp(28.dp, 0.dp, liftFraction)

        val sidePanelWidthDp by animateDpAsState(
            targetValue = if (controller.isVisible && useSidePanel && controller.detent != CustomizationDetent.MINIMIZED) {
                SIDE_PANEL_WIDTH.coerceAtMost(maxWidth * 0.48f)
            } else {
                0.dp
            },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "customizationSidePanelWidth",
        )

        // Layer 1: Live app viewport
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .then(
                    if (useSidePanel && sidePanelWidthDp > 0.dp) {
                        Modifier.width((maxWidth - sidePanelWidthDp).coerceAtLeast(200.dp))
                    } else {
                        Modifier.fillMaxWidth()
                    },
                )
                .graphicsLayer {
                    translationY = if (!useSidePanel) -effectiveLiftPx else 0f
                }
                .then(
                    if (!useSidePanel && viewportBottomCorner > 0.5.dp) {
                        val shape = RoundedCornerShape(
                            topStart = 0.dp,
                            topEnd = 0.dp,
                            bottomStart = viewportBottomCorner,
                            bottomEnd = viewportBottomCorner,
                        )
                        Modifier
                            .clip(shape)
                            .border(
                                width = 0.75.dp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f * liftFraction),
                                shape = shape,
                            )
                    } else {
                        Modifier
                    },
                ),
        ) {
            CompositionLocalProvider(
                LocalPlayerControlsDemoCue provides activePlayerDemoCue,
                LocalMiniPlayerDemoTick provides controller.miniPlayerDemoTick,
            ) {
                appContent()
            }
        }

        // Layer 2A: Portrait resizable bottom modal
        if (!useSidePanel) {
            val showBottomSheet = controller.isVisible && effectiveFraction > 0.02f
            if (showBottomSheet) {
                val sheetHeightDp = with(density) { modalHeightPx.toDp() }
                val sheetShape = RoundedCornerShape(
                    topStart = modalTopCorner,
                    topEnd = modalTopCorner,
                    bottomStart = 0.dp,
                    bottomEnd = 0.dp,
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(sheetHeightDp)
                        .then(
                            if (modalTopCorner > 1.dp) {
                                Modifier.shadow(16.dp, sheetShape, clip = false)
                            } else {
                                Modifier
                            },
                        )
                        .clip(sheetShape)
                        .background(sheetSurface)
                        .navigationBarsPadding(),
                ) {
                    // Draggable header + handle
                    CustomizationSheetHeader(
                        controller = controller,
                        showDragHandle = true,
                        onSave = {
                            controller.confirmSaveAndClose()
                            onFinishedClose()
                        },
                        onMinimize = { controller.minimize() },
                        onClose = {
                            if (controller.requestClose()) onFinishedClose()
                        },
                        modifier = Modifier.pointerInput(totalHeightPx) {
                            val velocityTracker = VelocityTracker()
                            detectVerticalDragGestures(
                                onDragStart = {
                                    isDraggingSheet = true
                                    velocityTracker.resetTracking()
                                },
                                onDragEnd = {
                                    isDraggingSheet = false
                                    val velocityY = velocityTracker.calculateVelocity().y
                                    val current = sheetFraction.value
                                    val snapped = snapDetentWithVelocity(current, velocityY)
                                    val target = when (snapped) {
                                        CustomizationDetent.MINIMIZED -> 0f
                                        CustomizationDetent.COMPACT -> COMPACT_FRACTION
                                        CustomizationDetent.MEDIUM -> MEDIUM_FRACTION
                                        CustomizationDetent.EXPANDED -> EXPANDED_FRACTION
                                    }
                                    controller.updateDetent(snapped)
                                    scope.launch {
                                        sheetFraction.animateTo(
                                            targetValue = target,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                        )
                                    }
                                },
                                onDragCancel = {
                                    isDraggingSheet = false
                                    val snapped = snapDetentWithVelocity(sheetFraction.value, 0f)
                                    val target = when (snapped) {
                                        CustomizationDetent.MINIMIZED -> 0f
                                        CustomizationDetent.COMPACT -> COMPACT_FRACTION
                                        CustomizationDetent.MEDIUM -> MEDIUM_FRACTION
                                        CustomizationDetent.EXPANDED -> EXPANDED_FRACTION
                                    }
                                    controller.updateDetent(snapped)
                                    scope.launch {
                                        sheetFraction.animateTo(
                                            targetValue = target,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                        )
                                    }
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val deltaFraction = -dragAmount / totalHeightPx.coerceAtLeast(1f)
                                    val next = (sheetFraction.value + deltaFraction).coerceIn(0.05f, 0.90f)
                                    scope.launch { sheetFraction.snapTo(next) }
                                },
                            )
                        },
                    )

                    CustomizationTabStrip(
                        activeSection = controller.activeSection,
                        surfaceColor = sheetSurface,
                        onSelect = { controller.selectSection(it) },
                    )

                    CustomizationSectionContent(
                        controller = controller,
                        windowWidth = windowWidth,
                        onOpenThemeEditor = onOpenThemeEditor,
                        onOpenSpotifyCanvasAuth = onOpenSpotifyCanvasAuth,
                        onEditSignatureApi = onEditSignatureApi,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            // Layer 2B: Landscape / Tablet right side panel
            AnimatedVisibility(
                visible = controller.isVisible && controller.detent != CustomizationDetent.MINIMIZED,
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Column(
                    modifier = Modifier
                        .width(sidePanelWidthDp.coerceAtLeast(300.dp))
                        .fillMaxHeight()
                        .background(sheetSurface)
                        .border(
                            width = 0.75.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        )
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    CustomizationSheetHeader(
                        controller = controller,
                        showDragHandle = false,
                        onSave = {
                            controller.confirmSaveAndClose()
                            onFinishedClose()
                        },
                        onMinimize = { controller.minimize() },
                        onClose = {
                            if (controller.requestClose()) onFinishedClose()
                        },
                    )
                    CustomizationTabStrip(
                        activeSection = controller.activeSection,
                        surfaceColor = sheetSurface,
                        onSelect = { controller.selectSection(it) },
                    )
                    CustomizationSectionContent(
                        controller = controller,
                        windowWidth = windowWidth,
                        onOpenThemeEditor = onOpenThemeEditor,
                        onOpenSpotifyCanvasAuth = onOpenSpotifyCanvasAuth,
                        onEditSignatureApi = onEditSignatureApi,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Layer 3: Floating draggable pill when minimized (safe from Android system gestures)
        AnimatedVisibility(
            visible = controller.isVisible && controller.detent == CustomizationDetent.MINIMIZED,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut() + scaleOut(targetScale = 0.88f),
            modifier = Modifier.fillMaxSize(),
        ) {
            MinimizedDraggablePill(
                sectionLabel = sectionTitle(controller.activeSection),
                hasUnsavedChanges = controller.hasUnsavedChanges,
                containerWidthPx = totalWidthPx,
                containerHeightPx = totalHeightPx,
                statusBarPx = statusBarPx,
                navBarPx = navBarPx,
                onRestore = { controller.restoreFromMinimized() },
                onClose = {
                    if (controller.requestClose()) onFinishedClose()
                },
            )
        }
    }

    // Confirmation dialog when leaving with unsaved changes
    if (controller.showExitConfirmDialog) {
        FrostAlertDialog(
            onDismissRequest = { controller.showExitConfirmDialog = false },
            title = { Text(stringResource(R.string.personalization_unsaved_title)) },
            text = { Text(stringResource(R.string.personalization_unsaved_body)) },
            confirmButton = {
                AlertAction(
                    label = stringResource(R.string.personalization_save_changes),
                    emphasised = true,
                    onClick = {
                        controller.confirmSaveAndClose()
                        onFinishedClose()
                    },
                )
            },
            dismissButton = {
                AlertAction(
                    label = stringResource(R.string.personalization_discard_changes),
                    emphasised = false,
                    onClick = {
                        controller.discardAndClose(context)
                        onFinishedClose()
                    },
                )
            },
        )
    }
}

private fun snapDetentWithVelocity(fraction: Float, velocityY: Float): CustomizationDetent {
    val ordered = listOf(
        CustomizationDetent.MINIMIZED to 0f,
        CustomizationDetent.COMPACT to COMPACT_FRACTION,
        CustomizationDetent.MEDIUM to MEDIUM_FRACTION,
        CustomizationDetent.EXPANDED to EXPANDED_FRACTION,
    )
    // Strong fling downward -> step down one detent from current height
    if (velocityY > 1100f) {
        return ordered.lastOrNull { it.second < fraction - 0.04f }?.first ?: CustomizationDetent.MINIMIZED
    }
    // Strong fling upward -> step up one detent from current height
    if (velocityY < -1100f) {
        return ordered.firstOrNull { it.second > fraction + 0.04f }?.first ?: CustomizationDetent.EXPANDED
    }
    // Otherwise snap to nearest detent
    if (fraction < 0.16f) return CustomizationDetent.MINIMIZED
    return ordered.drop(1).minBy { abs(it.second - fraction) }.first
}

@Composable
private fun CustomizationSheetHeader(
    controller: CustomizationController,
    showDragHandle: Boolean,
    onSave: () -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasChanges = controller.hasUnsavedChanges
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (showDragHandle) 8.dp else 10.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showDragHandle) {
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
            )
            Spacer(Modifier.height(6.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = stringResource(R.string.personalization),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
            )
            IconButton(
                onClick = onMinimize,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.personalization_minimize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (hasChanges) MaterialTheme.colorScheme.primary
                        else cardSurface(),
                    )
                    .clickable(role = Role.Button, onClick = onSave)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (hasChanges) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.save),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasChanges) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomizationTabStrip(
    activeSection: CustomizationSection,
    surfaceColor: Color,
    onSelect: (CustomizationSection) -> Unit,
) {
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CustomizationSection.entries.forEach { section ->
                val selected = section == activeSection
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.onBackground
                            else cardSurface(),
                        )
                        .clickable(role = Role.Tab) { onSelect(section) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = sectionIcon(section),
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.background
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = sectionTitle(section),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.background
                        else MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
        }

        if (scrollState.canScrollBackward) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(24.dp)
                    .height(40.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(surfaceColor, surfaceColor.copy(alpha = 0f)),
                        ),
                    ),
            )
        }

        if (scrollState.canScrollForward) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(36.dp)
                    .height(40.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(surfaceColor.copy(alpha = 0f), surfaceColor.copy(alpha = 0.92f), surfaceColor),
                        ),
                    ),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun MinimizedDraggablePill(
    sectionLabel: String,
    hasUnsavedChanges: Boolean,
    containerWidthPx: Float,
    containerHeightPx: Float,
    statusBarPx: Float,
    navBarPx: Float,
    onRestore: () -> Unit,
    onClose: () -> Unit,
) {
    val density = LocalDensity.current
    val edgeMarginPx = with(density) { 12.dp.toPx() }
    val bottomSafePx = navBarPx + with(density) { 12.dp.toPx() }
    var pillSize by remember { mutableStateOf(IntSize.Zero) }

    val measuredWidth = pillSize.width.toFloat().takeIf { it > 0f } ?: with(density) { 148.dp.toPx() }
    val measuredHeight = pillSize.height.toFloat().takeIf { it > 0f } ?: with(density) { 44.dp.toPx() }

    val minX = edgeMarginPx
    val maxX = (containerWidthPx - measuredWidth - edgeMarginPx).coerceAtLeast(minX)
    val minY = statusBarPx + with(density) { 10.dp.toPx() }
    val maxY = (containerHeightPx - bottomSafePx - measuredHeight).coerceAtLeast(minY)

    var initialized by remember { mutableStateOf(false) }
    var offsetX by remember { mutableFloatStateOf(edgeMarginPx) }
    var offsetY by remember { mutableFloatStateOf(minY) }

    LaunchedEffect(pillSize, containerWidthPx, containerHeightPx, minX, maxX, minY, maxY) {
        if (!initialized && pillSize.width > 0) {
            offsetX = ((containerWidthPx - measuredWidth) / 2f).coerceIn(minX, maxX)
            offsetY = minY
            initialized = true
        } else {
            offsetX = offsetX.coerceIn(minX, maxX)
            offsetY = offsetY.coerceIn(minY, maxY)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .onSizeChanged { pillSize = it }
                .shadow(12.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), CircleShape)
                .pointerInput(minX, maxX, minY, maxY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(minX, maxX)
                        offsetY = (offsetY + dragAmount.y).coerceIn(minY, maxY)
                    }
                }
                .clickable(role = Role.Button, onClick = onRestore)
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = if (hasUnsavedChanges) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = sectionLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private fun sectionIcon(section: CustomizationSection): ImageVector = when (section) {
    CustomizationSection.THEME -> Icons.Rounded.Palette
    CustomizationSection.HOME_DETAIL -> Icons.Rounded.Home
    CustomizationSection.BARS_MINI -> Icons.Rounded.ViewCarousel
    CustomizationSection.PLAYER -> Icons.Rounded.PlayCircle
    CustomizationSection.LYRICS_QUEUE -> Icons.Rounded.Lyrics
    CustomizationSection.EFFECTS -> Icons.Rounded.AutoAwesome
}

@Composable
private fun sectionTitle(section: CustomizationSection): String = stringResource(
    when (section) {
        CustomizationSection.THEME -> R.string.theme
        CustomizationSection.HOME_DETAIL -> R.string.personalization_tab_home
        CustomizationSection.BARS_MINI -> R.string.personalization_tab_bars
        CustomizationSection.PLAYER -> R.string.settings_player
        CustomizationSection.LYRICS_QUEUE -> R.string.personalization_tab_lyrics_queue
        CustomizationSection.EFFECTS -> R.string.personalization_tab_effects
    },
)
