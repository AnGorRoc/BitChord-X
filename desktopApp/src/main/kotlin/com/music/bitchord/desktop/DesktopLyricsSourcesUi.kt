package com.music.bitchord.desktop

import com.music.bitchord.ui.theme.Ink
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.music.bitchord.ui.icons.BitChordIcons
import kotlin.math.abs

/**
 * Exact port of Electron's `LyricsSettings.tsx` modal:
 * 540dp dialog with "Lyric Sources" header + circular close button, grouped provider rows
 * with up/down arrows and iOS green switches, syllable-timing toggle, and "Restore Defaults".
 */
@Composable
internal fun DesktopLyricsSourcesModal(
    order: List<String>,
    enabled: Set<String>,
    prioritizeSyllables: Boolean,
    onReorder: (List<String>) -> Unit,
    onToggle: (String) -> Unit,
    onPrioritizeSyllables: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    DesktopDialogPanel(onDismiss = onDismiss, maxWidth = 540, popup = true, solid = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = DesktopStrings["lyrics_sources", "Lyric Sources"],
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
            )
            val closeInteraction = remember { MutableInteractionSource() }
            val closeHovered by closeInteraction.collectIsHoveredAsState()
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Ink.copy(alpha = if (closeHovered) 0.16f else 0.08f))
                    .hoverable(closeInteraction)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(
                        interactionSource = closeInteraction,
                        indication = null,
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = DesktopStrings["close", "Close"],
                    tint = if (closeHovered) Ink else DesktopSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = DesktopCardEdge)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp),
        ) {
            Text(
                text = "PROVIDERS",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp,
                color = DesktopSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = DesktopStrings[
                    "d_sources_are_tried_in_this_order",
                    "Asked all at once; the first in this order with word-timed lyrics wins.",
                ],
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = DesktopSecondary,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .desktopCardInset(RoundedCornerShape(14.dp)),
            ) {
                order.forEachIndexed { index, name ->
                    val source = DesktopLyricsClient.sources.firstOrNull { it.name == name }
                    if (source != null) {
                        if (index > 0) {
                            HorizontalDivider(thickness = 0.5.dp, color = DesktopCardEdge)
                        }
                        val isOn = name in enabled
                        val canDisable = !isOn || enabled.size > 1
                        val rowInteraction = remember { MutableInteractionSource() }
                        val rowHovered by rowInteraction.collectIsHoveredAsState()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (rowHovered) Ink.copy(alpha = 0.03f) else Color.Transparent)
                                .hoverable(rowInteraction)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = source.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = source.detail,
                                    fontSize = 13.sp,
                                    color = DesktopSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                SourceMoveIconButton(
                                    icon = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Move up",
                                    enabled = index > 0,
                                    onClick = {
                                        val next = order.toMutableList()
                                        val item = next.removeAt(index)
                                        next.add(index - 1, item)
                                        onReorder(next)
                                    },
                                )
                                SourceMoveIconButton(
                                    icon = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Move down",
                                    enabled = index < order.lastIndex,
                                    onClick = {
                                        val next = order.toMutableList()
                                        val item = next.removeAt(index)
                                        next.add(index + 1, item)
                                        onReorder(next)
                                    },
                                )
                            }
                            DesktopSettingsSwitch(
                                checked = isOn,
                                onCheckedChange = { if (canDisable) onToggle(name) },
                                modifier = Modifier.graphicsLayer { alpha = if (canDisable) 1f else 0.45f },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .desktopCardInset(RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = DesktopStrings["prioritize_syllable_lyrics", "Prioritize syllable lyrics"],
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = DesktopStrings[
                            "prioritize_syllable_lyrics_subtitle",
                            "Keep searching past a line-synced match for word-by-word lyrics",
                        ],
                        fontSize = 13.sp,
                        color = DesktopSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DesktopSettingsSwitch(
                    checked = prioritizeSyllables,
                    onCheckedChange = onPrioritizeSyllables,
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                val resetInteraction = remember { MutableInteractionSource() }
                val resetHovered by resetInteraction.collectIsHoveredAsState()
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (resetHovered) DesktopRowHover else Color.Transparent)
                        .hoverable(resetInteraction)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = resetInteraction,
                            indication = null,
                            onClick = onReset,
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = DesktopStrings["reset_to_default", "Restore Defaults"],
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DesktopKeyColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceMoveIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (hovered && enabled) DesktopRowHover else Color.Transparent)
            .hoverable(interaction, enabled = enabled)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                !enabled -> DesktopSecondary.copy(alpha = 0.30f)
                hovered -> Ink
                else -> DesktopSecondary
            },
            modifier = Modifier.size(14.dp),
        )
    }
}

/** Which lyric databases the player may ask, and in what order. */
@Composable
internal fun DesktopLyricsSourcesDialog(
    order: List<String>,
    enabled: Set<String>,
    prioritizeSyllables: Boolean,
    onReorder: (List<String>) -> Unit,
    onToggle: (String) -> Unit,
    onPrioritizeSyllables: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    DesktopDialogPanel(onDismiss = onDismiss, maxWidth = 420) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = panelInset(20.dp), vertical = 18.dp),
            // A card centres its heading; a page starts it on the gutter its rows start on.
            horizontalAlignment = if (LocalDesktopPanelIsPage.current) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            Text(
                DesktopStrings["lyrics_sources", "Lyrics sources"],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Ink,
            )
            Text(
                DesktopStrings[
                    "d_sources_are_tried_in_this_order",
                    "Sources are tried in this order. Drag to reorder them. The first source " +
                        "with lyrics wins unless syllable lyrics are prioritized.",
                ],
                style = MaterialTheme.typography.bodySmall,
                color = DesktopSecondary,
                textAlign = if (LocalDesktopPanelIsPage.current) TextAlign.Start else TextAlign.Center,
                modifier = Modifier.padding(top = 5.dp),
            )
        }
        // Scrolls: enough providers have been added that the card runs off both ends of a short
        // window, taking Reset and Done with it. A plain Column inside, not a lazy list — the
        // drag-reorder measures itself against the rows it has, and a lazy list would recycle one
        // out from under the pointer.
        Column(
            Modifier
                .fillMaxWidth()
                .then(desktopPanelBody(cardMax = 340.dp))
                .verticalScroll(rememberScrollState()),
        ) {
            ReorderableSourceList(order, enabled, onReorder, onToggle)
        }
        DesktopCardRule()
        // Not a source to ask or not: a rule about what to do once one has answered.
        CheckableRow(
            title = DesktopStrings["prioritize_syllable_lyrics", "Prioritize syllable lyrics"],
            subtitle = DesktopStrings["prioritize_syllable_lyrics_subtitle", "Keep searching past a line-synced match for word-by-word lyrics"],
            checked = prioritizeSyllables,
            onClick = { onPrioritizeSyllables(!prioritizeSyllables) },
        )
        DesktopCardRule()
        Row(Modifier.fillMaxWidth().padding(horizontal = panelInset(12.dp), vertical = 6.dp)) {
            TextButton(onClick = onReset) { Text(DesktopStrings["reset_to_default", "Reset to default"], color = DesktopSecondary) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text(DesktopStrings["done", "Done"], color = DesktopAccent) }
        }
    }
}

/** The checkable, drag-reorderable list. */
@Composable
private fun ReorderableSourceList(
    order: List<String>,
    enabled: Set<String>,
    onReorder: (List<String>) -> Unit,
    onToggle: (String) -> Unit,
) {
    var liveOrder by remember(order) { mutableStateOf(order) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var totalDrag by remember { mutableStateOf(0f) }
    var startIndex by remember { mutableStateOf(0) }
    // Each row's own height, by source.
    val heights = remember { mutableStateMapOf<String, Float>() }
    // The list as it stood when the drag began.
    var startOrder by remember { mutableStateOf<List<String>>(emptyList()) }

    fun topOf(list: List<String>, index: Int): Float {
        var top = 0f
        for (slot in 0 until index.coerceAtMost(list.size)) top += heights[list[slot]] ?: 0f
        return top
    }

    Column {
        liveOrder.forEachIndexed { slot, name ->
            // Keyed on the source rather than the slot, and keyed *here*, as the column's own
            // child.
            key(name) {
                val source = DesktopLyricsClient.sources.firstOrNull { it.name == name }
                if (source != null) {
                    val checked = name in enabled
                    val dragging = name == dragged
                    Column(
                        Modifier
                            .fillMaxWidth()
                            // The rule above the row is measured with it and travels with it.
                            .onSizeChanged { heights[name] = it.height.toFloat() }
                            .zIndex(if (dragging) 1f else 0f)
                            .graphicsLayer {
                                // Read in the draw phase, so a drag moves the row without
                                // recomposing the list at all.
                                translationY = if (dragging) {
                                    totalDrag - (
                                        topOf(liveOrder, liveOrder.indexOf(name)) -
                                            topOf(startOrder, startIndex)
                                        )
                                } else {
                                    0f
                                }
                            }
                            .background(
                                if (dragging) Ink.copy(alpha = 0.08f) else Color.Transparent,
                            ),
                    ) {
                        if (slot > 0) DesktopCardRule()
                        CheckableRow(
                            title = source.name,
                            subtitle = source.detail,
                            checked = checked,
                            // The last one ticked cannot be unticked: an empty list is
                            // indistinguishable from switching lyrics off, and there is already a
                            // switch for that.
                            enabled = !checked || enabled.size > 1,
                            onClick = { onToggle(name) },
                            leading = {
                                Icon(
                                    Icons.Rounded.DragHandle,
                                    DesktopStrings["drag_to_reorder", "Drag to reorder"],
                                    tint = DesktopSecondary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .pointerInput(name) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    dragged = name
                                                    totalDrag = 0f
                                                    startOrder = liveOrder
                                                    startIndex = liveOrder.indexOf(name)
                                                },
                                                onDragEnd = {
                                                    dragged = null
                                                    onReorder(liveOrder)
                                                },
                                                onDragCancel = {
                                                    dragged = null
                                                    liveOrder = order
                                                },
                                            ) { change, amount ->
                                                change.consume()
                                                totalDrag += amount.y
                                                val layout = startOrder.map { heights[it] ?: 0f }
                                                if (layout.all { it > 0f }) {
                                                    val target = reorderTargetSlot(layout, startIndex, totalDrag)
                                                    val at = liveOrder.indexOf(name)
                                                    if (target != at) {
                                                        liveOrder = liveOrder.toMutableList().apply {
                                                            removeAt(at)
                                                            add(target, name)
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Which slot a row dragged [dragPx] from slot [from] now belongs in, given the height of every row
 * in the layout it was grabbed out of.
 */
internal fun reorderTargetSlot(heights: List<Float>, from: Int, dragPx: Float): Int {
    if (heights.isEmpty()) return 0
    val start = from.coerceIn(0, heights.lastIndex)
    var target = start
    var nearest = abs(dragPx)
    var resting = 0f
    for (slot in start + 1..heights.lastIndex) {
        resting += heights[slot]
        val distance = abs(dragPx - resting)
        if (distance <= nearest) {
            nearest = distance
            target = slot
        }
    }
    resting = 0f
    for (slot in start - 1 downTo 0) {
        resting -= heights[slot]
        val distance = abs(dragPx - resting)
        if (distance < nearest) {
            nearest = distance
            target = slot
        }
    }
    return target
}

@Composable
private fun CheckableRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val washed = hovered && enabled && !LocalDesktopPanelIsPage.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(if (washed) DesktopRowHover else Color.Transparent)
            .hoverable(interaction, enabled = enabled)
            .desktopRowClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = panelInset(18.dp), vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.let {
            it()
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) Ink else DesktopSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = DesktopSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        // A checkmark rather than a checkbox.
        if (checked) {
            Icon(BitChordIcons.Check, DesktopStrings["enabled", "Enabled"], tint = DesktopAccent, modifier = Modifier.size(18.dp))
        } else {
            Spacer(Modifier.size(18.dp))
        }
    }
}

