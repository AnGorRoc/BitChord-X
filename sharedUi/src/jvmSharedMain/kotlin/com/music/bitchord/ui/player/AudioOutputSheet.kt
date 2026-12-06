package com.music.bitchord.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay

/**
 * Where the music is coming out, and how loud.
 *
 * Replaces two things that did not work. On Android 14 and up the headphones
 * glyph opened the *system* output switcher — a panel this app does not control,
 * styled like nothing else here, and one that routes the whole phone rather than
 * this player. Below that it opened a stock [android.app.AlertDialog] driven by
 * [android.media.MediaRouter], whose `selectRoute` is a request the framework is
 * free to ignore, and usually did.
 *
 * This one switches by telling our own player which sink to render into, which
 * is the only routing decision the app owns and the one that actually takes
 * effect — see [AudioRouting].
 *
 * A [PlayerDrawer] off the bottom edge, as the rest of the app's sheets are.
 * Outputs come first and volume follows. Every available device stays visible:
 * on a phone there are usually two, so a disclosure would cost a tap merely to
 * reveal a single row.
 */
@Composable
internal fun AudioOutputSheet(
    hazeState: HazeState,
    accountName: String?,
    onDismiss: () -> Unit,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    // Cast and the pipeline open inside this same panel, which grows to hold
    // them, rather than as a second popup stacked over it.
    var page by remember { mutableStateOf(OutputPage.Menu) }
    val width by animateDpAsState(
        targetValue = if (page == OutputPage.Menu) POPOVER_WIDTH else POPOVER_PAGE_WIDTH,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 500f),
        label = "outputPanelWidth",
    )

    // Hung over the button and drawn as the ⋯ menu is: one menu, not a sheet.
    PlayerPopover(
        hazeState = hazeState,
        anchor = OutputPill.anchor.value,
        open = OutputPill.outputOpen,
        onDismiss = onDismiss,
        width = width,
    ) {
        // Back steps out of a page before it closes the panel.
        PlayerBackHandler(enabled = page != OutputPage.Menu) { page = OutputPage.Menu }
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                fadeIn(tween(durationMillis = 200, delayMillis = 90)) togetherWith
                    fadeOut(tween(durationMillis = 90)) using
                    SizeTransform(clip = true) { _, _ -> spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 500f) }
            },
            label = "outputPanelPage",
        ) { shown ->
            Column(Modifier.fillMaxWidth()) {
                when (shown) {
                    OutputPage.Menu -> OutputMenu(
                        accountName = accountName,
                        onOpenCast = { page = OutputPage.Cast },
                        onOpenPipeline = { page = OutputPage.Pipeline },
                    )
                    OutputPage.Cast -> {
                        val dismiss = LocalPlayerDrawerDismiss.current
                        PageHeader(stringResource(Res.string.cast)) { page = OutputPage.Menu }
                        PlayerPlatform.host.CastPanel(
                            ink = LocalPopoverColors.current.label,
                            onClose = { dismiss(null) },
                        )
                    }
                    OutputPage.Pipeline -> {
                        val colors = LocalPopoverColors.current
                        // The readout opens on a rule of its own.
                        PageHeader(stringResource(Res.string.audio_pipeline), separator = false) { page = OutputPage.Menu }
                        PlayerPlatform.host.AudioPipelinePanel(
                            isPlaying = isPlaying,
                            ink = colors.label,
                            backing = colors.fill,
                        )
                    }
                }
            }
        }
    }
}

private enum class OutputPage { Menu, Cast, Pipeline }

/** A page's title, with the way back to the menu it came from. */
@Composable
private fun PageHeader(title: String, separator: Boolean = true, onBack: () -> Unit) {
    val haptics = rememberHaptics()
    PopoverRow(
        label = title,
        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
        bold = true,
        onClick = {
            haptics.play(Haptic.Select)
            onBack()
        },
    )
    if (separator) PopoverSeparator()
}

/** The panel's first page: outputs, volume, and the two rows that open pages of their own. */
@Composable
private fun OutputMenu(accountName: String?, onOpenCast: () -> Unit, onOpenPipeline: () -> Unit) {
    val outputs = rememberAudioOutputs()
    val cast by PlayerPlatform.host.castState.collectAsStateWithLifecycle()
    val watch by PlayerPlatform.host.watchOutput.collectAsStateWithLifecycle()
    // A watch comes and goes; ask again each time the panel opens.
    LaunchedEffect(Unit) { PlayerPlatform.host.refreshWatchOutput() }
    run {
        // Flat, with the playing one marked, rather than folded behind a
        // chevron. There are two outputs on a phone most of the time; one
        // of them is the answer and the other is the only alternative, so a
        // disclosure control costs a tap to reveal a single row.
        outputs.forEach { device ->
            OutputRow(
                device = device,
                accountName = accountName,
                onSelect = { PlayerPlatform.host.selectAudioOutput(device.id) },
            )
        }
        // One more place to send the music, listed with the others. The
        // receivers behind it are chosen in a popup of their own — there
        // can be any number of them, and they come and go while it is open.
        // The watch, when one with BitChord on it is in reach: picked
        // directly, since there is only ever the one.
        if (watch.available || watch.active) {
            WatchRow(watch = watch, onClick = { PlayerPlatform.host.selectWatchOutput() })
        }
        if (cast.supported) CastRow(cast = cast, onClick = onOpenCast)

        PopoverSeparator()
        VolumeRow(routeKey = outputs)
        PopoverSeparator()
        AudioPipelineRow(onClick = onOpenPipeline)
    }
}

/** The tick the playing output carries, as the ⋯ menu's chosen rows do. */
@Composable
private fun ChosenMark() {
    Icon(
        imageVector = Icons.Rounded.Check,
        contentDescription = null,
        tint = LocalPopoverColors.current.label,
        modifier = Modifier.size(18.dp),
    )
}

/** Says a row opens something further. */
@Composable
private fun Chevron() {
    Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = LocalPopoverColors.current.secondaryLabel,
        modifier = Modifier.size(20.dp),
    )
}

/**
 * Drills into [com.music.bitchord.ui.components.AudioPipelineDialog] — the
 * subtitle is the negotiated output itself, read live off
 * [AudioOutputStatus], so the row states what's actually leaving the phone
 * before anyone taps in for the rest of the chain.
 */
@Composable
private fun AudioPipelineRow(onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val outputFormat by PlayerPlatform.host.outputFormat.collectAsStateWithLifecycle()
    PopoverRow(
        label = stringResource(Res.string.audio_pipeline),
        icon = Icons.Rounded.GraphicEq,
        description = outputFormat.summary,
        onClick = {
            haptics.play(Haptic.Select)
            onClick()
        },
        trailing = { Chevron() },
    )
}

/**
 * Opens the receiver picker. Bold like the playing output while the music is on
 * a receiver, with that receiver's name in place of the generic title — at that
 * point it *is* the output, and the rows above it are the way back.
 */
@Composable
private fun CastRow(cast: CastUi, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val casting = cast.connectedName != null
    PopoverRow(
        label = cast.connectedName ?: stringResource(Res.string.cast),
        icon = if (casting) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
        description = stringResource(
            when {
                cast.connecting -> Res.string.cast_connecting
                casting -> Res.string.cast_casting
                else -> Res.string.cast_row_subtitle
            },
        ),
        bold = casting,
        onClick = {
            haptics.play(Haptic.Select)
            onClick()
        },
        trailing = { Chevron() },
    )
}

/**
 * The BitChord watch app as the speaker. Drawn like an output of this phone —
 * bold, with a check, while it is the one playing — because to the listener that
 * is what it is.
 */
@Composable
private fun WatchRow(watch: WatchOutputUi, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val active = watch.active
    PopoverRow(
        label = watch.name?.takeIf(String::isNotBlank) ?: stringResource(Res.string.watch_output),
        icon = Icons.Rounded.Watch,
        description = stringResource(if (active) Res.string.audio_output_playing else Res.string.watch_output_subtitle),
        bold = active,
        onClick = if (active) null else ({
            haptics.play(Haptic.Select)
            onClick()
        }),
        trailing = if (active) ({ ChosenMark() }) else null,
    )
}

/**
 * One output. The playing one is bold and ticked; the rest are there to be
 * tapped.
 */
@Composable
private fun OutputRow(
    device: AudioOutputDevice,
    accountName: String?,
    onSelect: () -> Unit,
) {
    val haptics = rememberHaptics()
    val active = device.isActive
    PopoverRow(
        label = outputLabel(device, accountName),
        icon = iconFor(device),
        description = if (active) stringResource(Res.string.audio_output_playing) else null,
        bold = active,
        onClick = if (active) null else ({
            haptics.play(Haptic.Select)
            onSelect()
        }),
        trailing = if (active) ({ ChosenMark() }) else null,
    )
}

/**
 * The phone's media volume, on the player's own slider rather than Material's.
 *
 * Two things move it, and only one of them announces itself. The hardware keys
 * broadcast `VOLUME_CHANGED_ACTION`, which is easy. A *route* change does not:
 * Android keeps one media volume index per output and silently swaps which one
 * is in force, so the number behind this bar changes with no event at all. Read
 * once at composition, as this was, the bar went on showing the level of the
 * device the listener had just moved away from.
 *
 * So [routeKey] — the outputs and the current choice — re-reads it, and re-reads
 * it again a beat later, because the framework swaps the index a moment after
 * the device list changes rather than in the same breath.
 */
@Composable
private fun VolumeRow(routeKey: Any) {
    val colors = LocalPopoverColors.current
    val system = PlayerPlatform.host.volume
    val systemLevel by system.level.collectAsStateWithLifecycle()
    var level by remember(system) { mutableFloatStateOf(systemLevel) }
    var dragging by remember { mutableStateOf(false) }

    // The hardware keys move the system level; follow it, but never over a
    // finger: the listener's own drag is the one source of truth this must
    // not fight.
    LaunchedEffect(systemLevel) {
        if (!dragging) level = systemLevel
    }

    LaunchedEffect(routeKey) {
        repeat(VOLUME_REREADS) {
            if (!dragging) system.refresh()
            delay(VOLUME_REREAD_GAP_MS)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 22.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (level > 0f) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                contentDescription = null,
                tint = colors.label,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        ThinSlider(
            value = level,
            onValueChange = {
                dragging = true
                level = it
                system.set(it)
            },
            onValueChangeFinished = { dragging = false },
            idleHeight = 6.dp,
            activeHeight = 10.dp,
            activeColor = colors.label.copy(alpha = 0.92f),
            inactiveColor = colors.label.copy(alpha = if (colors.dark) 0.26f else 0.16f),
            modifier = Modifier.weight(1f),
        )
    }
}

private fun iconFor(device: AudioOutputDevice): ImageVector = when (device.kind) {
    AudioOutputKind.PHONE -> Icons.Rounded.PhoneAndroid
    AudioOutputKind.WIRED -> Icons.Rounded.Headphones
    AudioOutputKind.USB -> Icons.Rounded.Usb
    // The same reading the output pill draws — see AudioOutputDevice.form.
    AudioOutputKind.BLUETOOTH -> when (device.form) {
        BluetoothForm.BUDS -> Icons.Rounded.Earbuds
        BluetoothForm.HEADPHONES -> Icons.Rounded.Headphones
        BluetoothForm.SPEAKER -> Icons.Rounded.Speaker
        BluetoothForm.CAR -> Icons.Rounded.DirectionsCar
        BluetoothForm.UNKNOWN -> Icons.Rounded.Bluetooth
    }
    AudioOutputKind.HDMI -> Icons.Rounded.Tv
    AudioOutputKind.OTHER -> Icons.Rounded.Speaker
}

/** How many times the level is re-read after a route change, and how far apart. */
private const val VOLUME_REREADS = 4
private const val VOLUME_REREAD_GAP_MS = 250L
