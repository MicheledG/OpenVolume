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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
            if (snackbar != null) {
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(8.dp))
            }
        }
    }
}

@Composable
private fun CompactContent(ui: PanelUi, events: PanelEvents, onExpandedChange: (Boolean) -> Unit, sliderHeight: Dp) {
    val stream = ui.selected
    val drag = remember(stream) { DragState() }
    val volume = ui.volume
    val shown = volume.copy(index = drag.index ?: volume.index)
    Column(
        Modifier.width(72.dp).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PercentLabel(shown.percent)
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

@Composable
private fun MuteButton(ui: PanelUi, stream: AudioStream, muted: Boolean, events: PanelEvents) {
    val name = stringResource(stream.label)
    val selected = stream == ui.selected
    val state = stringResource(if (muted) R.string.state_muted else R.string.state_sound_on)
    IconButton(
        onClick = { events.onToggleMute(stream) },
        enabled = ui.enabled(stream),
        modifier = Modifier.semantics { stateDescription = state },
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
        ),
    ) {
        Icon(
            painterResource(if (muted) R.drawable.ic_volume_off else stream.icon),
            contentDescription = stringResource(if (muted) R.string.unmute_stream else R.string.mute_stream, name),
        )
    }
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
            AudioStream.entries.forEach { stream ->
                val drag = remember(stream) { DragState() }
                val volume = ui.volume(stream)
                val shown = volume.copy(index = drag.index ?: volume.index)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PercentLabel(shown.percent)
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
    val rest: @Composable (Modifier) -> Unit = { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PresetRow(ui.presets, ui.activePreset, events::onPreset, events::onSavePreset)
            DndNotice(ui.dndNotice, actions)
            OutputRow(ui.output, actions)
            Row(verticalAlignment = Alignment.CenterVertically) {
                SoundSettingsButton(actions)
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
        Row(modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            sliders(Modifier.width(248.dp))
            rest(Modifier.width(300.dp))
        }
    } else {
        val screenWidth = LocalConfiguration.current.screenWidthDp
        Column(modifier.width((screenWidth - 40).coerceAtMost(340).dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            sliders(Modifier.fillMaxWidth())
            rest(Modifier.fillMaxWidth())
        }
    }
}
