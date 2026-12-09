package com.music.bitchord.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.theme.cardSurfaceOrNull

/** The top corners every bottom modal has. */
val AppSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/** The dim behind every modal, floating or bottom — the app's MODAL_SCRIM_COLOR. */
val AppSheetScrim = Color.Black.copy(alpha = 0.5f)

/**
 * The one sheet the app puts up outside the player, in AnGor's bottom-modal
 * style: the dialog card's shade made opaque over the page, 28dp top corners,
 * Material's grab handle and the flat scrim every modal shares, opened straight
 * to full size. Everything that rises from the bottom edge — pickers, forms,
 * share sheets — goes up in this, so they read as one object. The player's
 * drawers are [com.music.bitchord.ui.player.PlayerDrawer].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = AppSheetShape,
        containerColor = appSheetContainer(),
        scrimColor = AppSheetScrim,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = contentWindowInsets,
        properties = properties,
        content = content,
    )
}

/**
 * The sheet's surface: the dialog card's shade — the page's card colour where
 * a theme sets one, the dialog grey otherwise — made opaque over the page, so a
 * see-through theme never lets the screen show through the sheet's own text.
 */
@Composable
fun appSheetContainer(): Color {
    val background = MaterialTheme.colorScheme.background
    val dark = background.luminance() < 0.5f
    val card = cardSurfaceOrNull()
    val fill = when {
        card == null -> if (dark) Color(0xFF141416) else Color(0xFFF6F6F7)
        card.alpha < 1f -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        else -> card
    }
    return fill.compositeOver(background)
}
