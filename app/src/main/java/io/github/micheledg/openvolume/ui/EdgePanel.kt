// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.RingerMode
import io.github.micheledg.openvolume.settings.PanelPosition

/**
 * The panel at the right or left edge (see adr/0007-volume-panel-position.md): a vertical slider
 * for the selected stream, a mute button and an expand button; expanded, one vertical slider per
 * stream beside each other, the presets, the output and the actions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EdgeVolumePanel(
    ui: PanelUi,
    actions: PanelActions,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    events: PanelEvents = NoEvents,
    snackbar: SnackbarHostState? = null,
    position: PanelPosition = PanelPosition.Right,
) {
    val config = LocalConfiguration.current
    val shortScreen = config.screenHeightDp < 560
    val scrolls = config.fontScale > 1.3f
    val scroll = if (scrolls) Modifier.heightIn(max = (config.screenHeightDp - 32).dp).verticalScroll(rememberScrollState()) else Modifier
    // Presets are saved in the expanded panel only; its message does not fit the narrow one.
    LaunchedEffect(expanded) {
        if (!expanded) snackbar?.currentSnackbarData?.dismiss()
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Box {
            AnimatedContent(
                targetState = expanded,
                transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
                label = "expanded",
            ) { isExpanded ->
                if (isExpanded) {
                    val sliderHeight = if (shortScreen) 96.dp else (config.screenHeightDp * 0.26f).coerceIn(120f, 200f).dp
                    ExpandedContent(ui, actions, events, onExpandedChange, sliderHeight, wide = shortScreen, position = position, modifier = scroll)
                } else {
                    CompactContent(ui, events, onExpandedChange, (config.screenHeightDp * 0.34f).coerceIn(120f, 260f).dp)
                }
            }
            PanelSnackbar(snackbar)
        }
    }
}

/** A little more above than around, so the sliders do not crowd the top edge. */
private val EXPANDED_PADDING = PaddingValues(start = 20.dp, top = 24.dp, end = 20.dp, bottom = 20.dp)

@Composable
private fun CompactContent(ui: PanelUi, events: PanelEvents, onExpandedChange: (Boolean) -> Unit, sliderHeight: Dp) {
    val stream = ui.selected
    val drag = remember(stream) { DragState() }
    val volume = ui.volume
    val shown = volume.copy(index = drag.index ?: volume.index)
    Column(
        // More room above: the slider has no padding of its own, the buttons below do.
        Modifier.width(72.dp).padding(top = 20.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StreamSlider(
            stream = stream,
            volume = volume,
            drag = drag,
            enabled = ui.enabled(stream),
            vertical = true,
            onChange = { events.onVolumeChange(stream, it) },
            modifier = Modifier.height(sliderHeight).width(56.dp),
        )
        MuteButton(ui, stream, shown.index == shown.min, events)
        IconButton(onClick = { onExpandedChange(true) }) {
            Icon(painterResource(R.drawable.ic_tune), contentDescription = stringResource(R.string.panel_expand))
        }
    }
}

/** Under each slider: its mute or ringer button; the call volume has only its icon. */
@Composable
private fun MuteButton(ui: PanelUi, stream: AudioStream, atMinimum: Boolean, events: PanelEvents) {
    val selected = stream == ui.selected
    val container = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val content = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
    if (stream == AudioStream.Call) {
        // Not a button, so it must not look like one; the slider already names the stream.
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(stream.icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        return
    }
    val muted = atMinimum || stream == AudioStream.Ring && ui.ringer != RingerMode.Ring
    StreamIconButton(
        ui, stream, muted, events,
        IconButtonDefaults.filledTonalIconButtonColors(containerColor = container, contentColor = content),
    )
}

@Composable
private fun ExpandedContent(
    ui: PanelUi,
    actions: PanelActions,
    events: PanelEvents,
    onExpandedChange: (Boolean) -> Unit,
    sliderHeight: Dp,
    wide: Boolean,
    position: PanelPosition,
    modifier: Modifier = Modifier,
) {
    val sliders: @Composable (Modifier) -> Unit = { m ->
        Row(m, horizontalArrangement = Arrangement.SpaceBetween) {
            ui.streams.forEach { stream ->
                key(stream) {
                val drag = remember(stream) { DragState() }
                val volume = ui.volume(stream)
                val shown = volume.copy(index = drag.index ?: volume.index)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StreamSlider(
                        stream = stream,
                        volume = volume,
                        drag = drag,
                        enabled = ui.enabled(stream),
                        vertical = true,
                        onChange = { events.onVolumeChange(stream, it) },
                        modifier = Modifier.height(sliderHeight).width(56.dp),
                    )
                    MuteButton(ui, stream, shown.index == shown.min, events)
                }
                }
            }
        }
    }
    val rest: @Composable (Modifier) -> Unit = { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PresetRow(ui.presets, ui.activePreset, events::onPreset, events::onSavePreset)
            DndNotice(ui.dndNotice || ui.silentRefused && ui.selected == AudioStream.Ring, actions, silent = !ui.dndNotice)
            OutputRow(ui.output, actions)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                AppSettingsButton(actions)
                IconButton(onClick = { onExpandedChange(false) }) {
                    // Points at the edge the panel sits on.
                    val chevron = if (position == PanelPosition.Left) R.drawable.ic_chevron_left else R.drawable.ic_chevron_right
                    Icon(painterResource(chevron), contentDescription = stringResource(R.string.panel_collapse))
                }
            }
        }
    }
    if (wide) {
        Row(modifier.padding(EXPANDED_PADDING), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            sliders(Modifier.width((ui.streams.size * 58).coerceAtLeast(248).dp))
            rest(Modifier.width(300.dp))
        }
    } else {
        val screenWidth = LocalConfiguration.current.screenWidthDp
        Column(modifier.width((screenWidth - 40).coerceAtMost(340).dp).padding(EXPANDED_PADDING), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            sliders(Modifier.fillMaxWidth())
            rest(Modifier.fillMaxWidth())
        }
    }
}
