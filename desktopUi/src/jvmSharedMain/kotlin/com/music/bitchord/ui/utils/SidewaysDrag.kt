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

private const val SIDEWAYS_DOMINANCE = 1.5f

suspend fun PointerInputScope.detectSidewaysDragGestures(
    startsHere: (Offset) -> Boolean = { true },
    dominance: Float = SIDEWAYS_DOMINANCE,
    onDragStart: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onHorizontalDrag: (change: PointerInputChange, dragAmount: Float) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!startsHere(down.position)) return@awaitEachGesture
        val slop = viewConfiguration.touchSlop
        var total = Offset.Zero
        var start: PointerInputChange
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            if (!change.pressed || change.isConsumed) return@awaitEachGesture
            total += change.positionChange()
            val x = abs(total.x)
            val y = abs(total.y)
            if (x < slop && y < slop) continue
            if (x < y * dominance) return@awaitEachGesture
            start = change
            break
        }
        start.consume()
        onDragStart(start.position)
        onHorizontalDrag(start, total.x - slop * sign(total.x))
        val ended = horizontalDrag(start.id) { change ->
            onHorizontalDrag(change, change.positionChange().x)
        }
        if (ended) onDragEnd() else onDragCancel()
    }
}
