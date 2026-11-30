package com.music.bitchord.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.max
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.clear
import com.music.bitchord.sharedui.resources.search
import com.music.bitchord.sharedui.resources.search_hint
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import org.jetbrains.compose.resources.stringResource

/**
 * The bottom search pill: when the search tab is active, the navigation bar
 * folds into this continuous search bar of the exact same dimensions and styling.
 * It stays right above the keyboard using [floatingBarInsets] for maximum
 * one-handed thumb reachability.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun SearchBottomPill(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    focusRequester: FocusRequester,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val container = chromeSurface()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val useGlass = LocalLiquidGlassEnabled.current && isGlassSupported()
    val barTint = glassBarTint()
    val contentColor = if (useGlass) glassContentColor() else MaterialTheme.colorScheme.onSurface
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val submit: () -> Unit = {
        onSubmit()
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val dismiss: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
        onDismiss()
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val restingBottomPx = with(density) { (max(navBottom, 15.dp) + 2.dp).roundToPx() }
    val keyboardGapPx = with(density) { 10.dp.roundToPx() }

    Box(
        modifier = modifier
            .padding(horizontal = BAR_GUTTER)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val bottom = maxOf(restingBottomPx, imeInsets.getBottom(this) + keyboardGapPx)
                layout(placeable.width, placeable.height + bottom) { placeable.place(0, 0) }
            }
            .fillMaxWidth()
            .clip(pillShape)
            .then(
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
            .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, pillShape)
            .padding(horizontal = 14.dp, vertical = PILL_INSET),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val submitPress = remember { MutableInteractionSource() }
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(Res.string.search),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .touchTarget(28.dp) {
                        clickable(
                            interactionSource = submitPress,
                            indication = null,
                            enabled = query.isNotBlank(),
                            onClick = submit,
                        )
                    }
                    .clip(CircleShape)
                    .indication(submitPress, LocalIndication.current),
            )
            Spacer(Modifier.width(10.dp))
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
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = contentColor),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                )
            }
            // Clear and back stand 2dp apart: each reaches only half the gap
            // toward the other, so neither takes the other's taps.
            if (query.isNotEmpty()) {
                val clearPress = remember { MutableInteractionSource() }
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.clear),
                    tint = contentColor.copy(alpha = 0.7f),
                    modifier = Modifier
                        .touchTarget(32.dp, maxEnd = 1.dp) {
                            clickable(interactionSource = clearPress, indication = null) { onQueryChange("") }
                        }
                        .clip(CircleShape)
                        .indication(clearPress, LocalIndication.current)
                        .padding(6.dp),
                )
                Spacer(Modifier.width(2.dp))
            }
            val dismissPress = remember { MutableInteractionSource() }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Cerrar",
                tint = contentColor.copy(alpha = 0.85f),
                modifier = Modifier
                    .touchTarget(32.dp, maxStart = if (query.isNotEmpty()) 1.dp else Dp.Infinity) {
                        clickable(interactionSource = dismissPress, indication = null, onClick = dismiss)
                    }
                    .clip(CircleShape)
                    .indication(dismissPress, LocalIndication.current)
                    .padding(6.dp),
            )
        }
    }
}
