package com.music.bitchord.ui.utils

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs
import kotlin.math.sign

/**
 * How much more sideways than vertical a drag has to be, at the moment it
 * crosses the touch slop, to be taken as a sideways swipe.
 */
private const val SIDEWAYS_DOMINANCE = 2.0f

/**
 * Extra horizontal travel beyond the platform touch slop before a row claims
 * the gesture as a sideways swipe, giving natural curved thumb scrolls time to
 * register as vertical first.
 */
private const val HORIZONTAL_SLOP_FACTOR = 1.5f

/**
 * [androidx.compose.foundation.gestures.detectHorizontalDragGestures], except
 * that a drag only counts when it is clearly sideways. Same parameters, same
 * contract: the move that crosses the slop is consumed here, the rest are the
 * caller's to consume.
 *
 * The stock detector looks at the horizontal axis alone: whatever has moved
 * eight-odd dp sideways is a swipe, however far it has gone up or down. A thumb
 * rarely starts a scroll dead straight — it lands, rolls a little to one side,
 * then goes up — so on anything that sits in, or over, something that moves
 * vertically (a row in a list, a page that scrolls, a sheet dragged down) a
 * scroll that began like that went sideways instead: the row slid a few pixels
 * and back, or the tab changed, and the list never moved. A row also sees each
 * move before the list it sits in, so it wins every tie. Here the drag is judged
 * on both axes, yields immediately once vertical slop is crossed unless clearly
 * sideways, and ignores presses already consumed by a parent catching a fling.
 */
suspend fun PointerInputScope.detectSidewaysDragGestures(
    /** Where a press may begin a swipe; one that begins elsewhere is left to whatever is there. */
    startsHere: (Offset) -> Boolean = { true },
    /** How much more sideways than vertical the drag has to be; 1 is "any more sideways than not". */
    dominance: Float = SIDEWAYS_DOMINANCE,
    onDragStart: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onHorizontalDrag: (change: PointerInputChange, dragAmount: Float) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.isConsumed || !startsHere(down.position)) return@awaitEachGesture
        val verticalSlop = viewConfiguration.touchSlop
        val horizontalSlop = verticalSlop * HORIZONTAL_SLOP_FACTOR
        var total = Offset.Zero
        var start: PointerInputChange
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.size > 1) return@awaitEachGesture
            val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            // Lifted, or taken by something else: a list, a handle, a long press.
            if (!change.pressed || change.isConsumed) return@awaitEachGesture
            total += change.positionChange()
            val x = abs(total.x)
            val y = abs(total.y)
            if (y >= verticalSlop && x < y * dominance) return@awaitEachGesture
            if (x < horizontalSlop) continue
            if (x < y * dominance) return@awaitEachGesture
            start = change
            break
        }
        start.consume()
        onDragStart(start.position)
        // What lies past the slop, as the stock detector hands it over.
        onHorizontalDrag(start, total.x - horizontalSlop * sign(total.x))
        val ended = horizontalDrag(start.id) { change ->
            onHorizontalDrag(change, change.positionChange().x)
        }
        if (ended) onDragEnd() else onDragCancel()
    }
}
