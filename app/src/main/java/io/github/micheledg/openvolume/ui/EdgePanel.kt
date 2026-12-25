// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
 *
 * Do Not Disturb disables the ring and notification sliders, so the expanded panel says why as
 * soon as one is out of reach. The narrow panel has no room to say it: it expands when the
 * stream it shows is out of reach, or Android refused silent.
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
    // Sliders beside the rest, where there is no height for one above the other.
    val wide = shortScreen && config.screenWidthDp >= 600
    // Only when it may not fit: inside a scroll container a slider waits for touch slop and lags
    // the finger. Side by side only the column without sliders scrolls.
    val extras = ui.blocked.isNotEmpty() || ui.silentRefused || actions.addTile != null
    val scrolls = !wide && (config.fontScale > 1.3f || shortScreen || config.screenHeightDp < 700 && extras)
    val scroll = if (scrolls) Modifier.heightIn(max = (config.screenHeightDp - 32).dp).verticalScroll(rememberScrollState()) else Modifier
    val attention = ui.selected in ui.blocked || ui.silentRefused && ui.selected == AudioStream.Ring
    LaunchedEffect(attention) {
        if (attention && !expanded) onExpandedChange(true)
    }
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
                    // Shorter where the notice or the tile's button need the height.
                    val sliderHeight = when {
                        shortScreen -> (config.screenHeightDp * 0.35f).coerceIn(96f, 160f)
                        config.screenHeightDp < 700 && extras -> 120f
                        else -> (config.screenHeightDp * 0.26f).coerceIn(120f, 200f)
                    }.dp
                    ExpandedContent(ui, actions, events, onExpandedChange, sliderHeight, wide = wide, position = position, modifier = scroll)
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
            onChange = { events.onVolumeChange(stream, it) },
            modifier = Modifier.height(sliderHeight).width(56.dp),
        )
        MuteButton(ui, stream, shown.index == shown.min, events, MaterialTheme.colorScheme.primaryContainer)
        IconButton(onClick = { onExpandedChange(true) }) {
            Icon(painterResource(R.drawable.ic_tune), contentDescription = stringResource(R.string.panel_expand))
        }
    }
}

/** Under each slider: its mute or ringer button; one that is never silent has only its icon. */
@Composable
private fun MuteButton(ui: PanelUi, stream: AudioStream, atMinimum: Boolean, events: PanelEvents, container: Color = Color.Transparent) {
    val content = if (container == Color.Transparent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer
    if (!stream.canMute(ui.volume(stream))) {
        // Not a button, so it must not look like one; the slider already names the stream.
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(stream.icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        return
    }
    val muted = atMinimum || stream == AudioStream.Ring && ui.ringer != RingerMode.Ring
    StreamIconButton(
        ui, stream, muted, events,
        IconButtonDefaults.filledTonalIconButtonColors(containerColor = container, contentColor = content, disabledContainerColor = Color.Transparent),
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
            DndNotice(ui.blocked.isNotEmpty() || ui.silentRefused, actions, silent = ui.blocked.isEmpty())
            OutputRow(ui.output, actions)
            actions.addTile?.let { add ->
                FilledTonalButton(
                    onClick = add,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = tinted(CONTAINER_TINT),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) { Text(stringResource(R.string.add_tile), textAlign = TextAlign.Center) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    ui.editedPreset?.let { preset ->
                        TextButton(onClick = { events.onSavePreset(preset) }) {
                            Text(stringResource(R.string.preset_save_to, stringResource(preset.label)))
                        }
                    }
                }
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
            val room = (LocalConfiguration.current.screenHeightDp - 76).dp
            rest(Modifier.width(300.dp).heightIn(max = room).verticalScroll(rememberScrollState()))
        }
    } else {
        val screenWidth = LocalConfiguration.current.screenWidthDp
        Column(modifier.width((screenWidth - 40).coerceAtMost(340).dp).padding(EXPANDED_PADDING), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            sliders(Modifier.fillMaxWidth())
            rest(Modifier.fillMaxWidth())
        }
    }
}
