package com.music.bitchord.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.theme.pageBackground

/** The top corners every sheet has: the player's drawers' and the dialogs' 26dp. */
val AppSheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

/**
 * The one sheet the app puts up outside the player: the page's own background,
 * 26dp top corners, the player drawers' grab handle and an even scrim, opened
 * straight to full size. Everything that rises from the bottom edge — pickers,
 * forms, share sheets — goes up in this rather than in a Material sheet of its
 * own colours, so they read as one object. The player's drawers are
 * [com.music.bitchord.ui.player.PlayerDrawer], the same shape in the player's
 * dark frost.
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
        containerColor = pageBackground(),
        scrimColor = Color.Black.copy(alpha = 0.4f),
        dragHandle = { AppSheetHandle() },
        contentWindowInsets = contentWindowInsets,
        properties = properties,
        content = content,
    )
}

/** The player drawers' handle, in the page's ink. */
@Composable
fun AppSheetHandle() {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Box(
        Modifier
            .padding(top = 10.dp, bottom = 8.dp)
            .size(width = 36.dp, height = 4.dp)
            .clip(CircleShape)
            .background((if (dark) Color.White else Color.Black).copy(alpha = 0.25f)),
    )
}
