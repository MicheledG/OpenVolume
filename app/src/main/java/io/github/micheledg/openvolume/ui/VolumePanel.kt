// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.RingerMode

/**
 * The centred card: stateless content used by the dialog and the screenshot tests. The panel at
 * an edge is [EdgeVolumePanel].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VolumePanel(
    ui: PanelUi,
    actions: PanelActions,
    modifier: Modifier = Modifier,
    events: PanelEvents = NoEvents,
    snackbar: SnackbarHostState? = null,
) {
    val stream = ui.selected
    val drag = remember(stream) { DragState() }
    val volume = ui.volume
    val shown = volume.copy(index = drag.index ?: volume.index)
    // The call volume's minimum is audible; a ringer that does not ring is muted at any index.
    val muted = when (stream) {
        AudioStream.Call -> false
        AudioStream.Ring -> ui.ringer != RingerMode.Ring || shown.index == shown.min
        else -> shown.index == shown.min
    }
    // Past a 1.3 font scale the card can outgrow the screen; it scrolls then. At normal sizes it
    // does not, because inside a scroll container the slider waits for touch slop and lags the finger.
    val config = LocalConfiguration.current
    val scrolls = config.fontScale > 1.3f
    val scroll = if (scrolls) Modifier.heightIn(max = (config.screenHeightDp - 48).dp).verticalScroll(rememberScrollState()) else Modifier

    Surface(modifier = modifier, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Box {
            val primary: @Composable () -> Unit = {
                val title: @Composable (Modifier) -> Unit = { m ->
                    Crossfade(stream, m, label = "stream") { s ->
                        Text(stringResource(s.volumeLabel), style = MaterialTheme.typography.titleLarge)
                    }
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Only a control earns a place beside the title: the call volume has no mute.
                        if (stream != AudioStream.Call) {
                            StreamIconButton(
                                ui, stream, muted, events,
                                IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        // At large font sizes the title takes its own line: beside the icon and the
                        // percentage a long word is broken in two.
                        if (scrolls) Spacer(Modifier.weight(1f)) else title(Modifier.weight(1f))
                        Text("${stream.percentOf(shown)}%", style = MaterialTheme.typography.titleLarge.tabular(), color = MaterialTheme.colorScheme.primary)
                    }
                    if (scrolls) title(Modifier.fillMaxWidth())
                }

                StreamSlider(
                    stream = stream,
                    volume = volume,
                    drag = drag,
                    enabled = ui.enabled(stream),
                    vertical = false,
                    onChange = { events.onVolumeChange(stream, it) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                    val all = ui.streams
                    all.forEachIndexed { i, s ->
                        val label = stringResource(s.label)
                        ToggleButton(
                            checked = s == stream,
                            onCheckedChange = { events.onStreamSelected(s) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = label },
                            shapes = when (i) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                all.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                            colors = ToggleButtonDefaults.colors(
                                containerColor = tinted(CONTAINER_TINT),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        ) {
                            Icon(painterResource(ui.icon(s)), contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                PresetRow(ui.presets, ui.activePreset, events::onPreset, events::onSavePreset)
            }
            val secondary: @Composable () -> Unit = {
                DndNotice(ui.dndNotice || ui.silentRefused && stream == AudioStream.Ring, actions, silent = !ui.dndNotice)
                OutputRow(ui.output, actions)
                actions.addTile?.let { add ->
                    FilledTonalButton(
                        onClick = add,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = tinted(CONTAINER_TINT),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) { Text(stringResource(R.string.add_tile)) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    AppSettingsButton(actions)
                    Spacer(Modifier.width(4.dp))
                    Button(onClick = actions::dismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.done)) }
                }
            }
            BoxWithConstraints(Modifier.then(scroll).padding(24.dp)) {
                val spacing = Arrangement.spacedBy(16.dp)
                // Landscape and tablets get two columns; phones in portrait one column.
                if (maxWidth >= 560.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = spacing) { primary() }
                        Column(Modifier.weight(1f), verticalArrangement = spacing) { secondary() }
                    }
                } else {
                    Column(verticalArrangement = spacing) {
                        primary()
                        secondary()
                    }
                }
            }
            if (snackbar != null) {
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(8.dp))
            }
        }
    }
}
