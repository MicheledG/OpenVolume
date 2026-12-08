// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.SetResult
import io.github.micheledg.openvolume.audio.StreamVolume
import io.github.micheledg.openvolume.audio.VolumeController
import kotlin.math.roundToInt

/** What the dialog asks its host to do; the host knows how to leave the shade. */
interface PanelActions {
    fun openOutputSwitcher()
    fun openPolicyAccess()
    fun openSoundSettings()
    fun dismiss()

    /** Offered only where the host can ask Android to add the tile (the launcher). */
    val addTile: (() -> Unit)? get() = null
}

@get:DrawableRes
val AudioStream.icon: Int
    get() = when (this) {
        AudioStream.Media -> R.drawable.ic_volume
        AudioStream.Ring -> R.drawable.ic_ring
        AudioStream.Notification -> R.drawable.ic_notification
        AudioStream.Alarm -> R.drawable.ic_alarm
    }

@get:StringRes
val AudioStream.label: Int
    get() = when (this) {
        AudioStream.Media -> R.string.stream_media
        AudioStream.Ring -> R.string.stream_ring
        AudioStream.Notification -> R.string.stream_notification
        AudioStream.Alarm -> R.string.stream_alarm
    }

/** The dialog bound to the real audio state; refreshes while it is on screen. */
@Composable
fun VolumeDialogContent(controller: VolumeController, actions: PanelActions) {
    var stream by remember { mutableStateOf(AudioStream.Media) }
    // Bumped by every system change; reading it re-reads AudioManager.
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(controller) {
        val handle = controller.observe { revision++ }
        onDispose { handle.close() }
    }
    val volume = remember(stream, revision) { controller.volume(stream) }
    val output = remember(revision) { controller.activeOutputName() }
    var blocked by remember(stream, revision) { mutableStateOf(controller.isDndBlocking(stream)) }

    VolumePanel(
        stream = stream,
        volume = volume,
        output = output,
        dndBlocked = blocked,
        onStreamChange = { stream = it },
        onVolumeChange = { index ->
            if (controller.setVolume(stream, index) == SetResult.NeedsPolicyAccess) blocked = true
        },
        actions = actions,
    )
}

/** Stateless dialog content, used by the hosts and the screenshot tests. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun VolumePanel(
    stream: AudioStream,
    volume: StreamVolume,
    output: String?,
    dndBlocked: Boolean,
    onStreamChange: (AudioStream) -> Unit,
    onVolumeChange: (Int) -> Unit,
    actions: PanelActions,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    // While dragging, the slider shows the finger's position rounded to a volume step;
    // the system value takes over again when the drag ends.
    var dragIndex by remember(stream) { mutableStateOf<Int?>(null) }
    val shownIndex = dragIndex ?: volume.index
    // The slider keeps its first callbacks; read the latest values through these.
    val latestVolume by rememberUpdatedState(volume)
    val latestOnVolumeChange by rememberUpdatedState(onVolumeChange)
    val shown = volume.copy(index = shownIndex)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(if (shown.percent == 0) R.drawable.ic_volume_off else stream.icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(R.string.stream_volume, stringResource(stream.label)),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                Text("${shown.percent}%", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }

            val streamLabel = stringResource(R.string.stream_volume, stringResource(stream.label))
            val range = volume.min.toFloat()..volume.max.toFloat()
            val slider = remember(stream, range) { SliderState(volume.index.toFloat(), 0, range) }
            // Follow changes made elsewhere (volume keys, another app) unless a finger is on it.
            LaunchedEffect(slider, volume.index) { if (dragIndex == null) slider.value = volume.index.toFloat() }
            val interaction = remember { MutableInteractionSource() }
            val enabled = !dndBlocked && volume.max > volume.min
            Slider(
                state = slider,
                onValueChange = { raw ->
                    slider.value = raw
                    val index = latestVolume.clamp(raw.roundToInt())
                    if (index != (dragIndex ?: latestVolume.index)) {
                        tick(view)
                        dragIndex = index
                        latestOnVolumeChange(index)
                    }
                },
                onValueChangeFinished = {
                    dragIndex = null
                    slider.value = latestVolume.clamp(slider.value.roundToInt()).toFloat()
                },
                enabled = enabled,
                interactionSource = interaction,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = streamLabel
                        stateDescription = "${shown.percent}%"
                    },
                thumb = {
                    SliderDefaults.Thumb(
                        interactionSource = interaction,
                        enabled = enabled,
                        thumbSize = DpSize(4.dp, 52.dp),
                    )
                },
                track = { state ->
                    SliderDefaults.Track(
                        sliderState = state,
                        enabled = enabled,
                        modifier = Modifier.height(40.dp),
                        drawStopIndicator = null,
                        drawTick = { _, _ -> },
                        trackInsideCornerSize = 4.dp,
                    )
                },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                val all = AudioStream.entries
                all.forEachIndexed { i, s ->
                    val label = stringResource(s.label)
                    ToggleButton(
                        checked = s == stream,
                        onCheckedChange = { onStreamChange(s) },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = label },
                        shapes = when (i) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            all.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                    ) {
                        Icon(painterResource(s.icon), contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }

            if (dndBlocked) {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_dnd), contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            stringResource(R.string.dnd_blocked),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = actions::openPolicyAccess,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
                        ) { Text(stringResource(R.string.dnd_allow)) }
                    }
                }
            }

            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_output), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.output_title), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            output ?: stringResource(R.string.output_unknown),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilledTonalButton(onClick = actions::openOutputSwitcher) { Text(stringResource(R.string.output_switch)) }
                }
            }

            actions.addTile?.let { add ->
                FilledTonalButton(onClick = add, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_tile)) }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = actions::openSoundSettings) { Text(stringResource(R.string.sound_settings)) }
                Spacer(Modifier.weight(1f))
                Button(onClick = actions::dismiss) { Text(stringResource(R.string.done)) }
            }
        }
    }
}

/** One haptic tick per volume step (criterion 4). */
private fun tick(view: android.view.View) {
    val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    view.performHapticFeedback(effect)
}
