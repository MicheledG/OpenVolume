// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animate
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import io.github.micheledg.openvolume.audio.DEFAULT_PRESETS
import io.github.micheledg.openvolume.audio.PRESET_STREAMS
import io.github.micheledg.openvolume.audio.Preset
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.apply
import io.github.micheledg.openvolume.audio.indexFor
import io.github.micheledg.openvolume.audio.matches
import io.github.micheledg.openvolume.audio.presetFromCurrent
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

    /** The stream shown in the dialog changed; the host points the volume keys at it. */
    fun onStreamSelected(stream: AudioStream) {}
}

@get:StringRes
val Preset.label: Int
    get() = when (id) {
        "quiet" -> R.string.preset_quiet
        "loud" -> R.string.preset_loud
        else -> R.string.preset_normal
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
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VolumeDialogContent(controller: VolumeController, actions: PanelActions) {
    val context = LocalContext.current
    val view = LocalView.current
    val store = remember { PresetStore(context) }
    var stream by remember { mutableStateOf(AudioStream.Media) }
    // Bumped by every system change; reading it re-reads AudioManager.
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(controller) {
        val handle = controller.observe { revision++ }
        onDispose { handle.close() }
    }
    LaunchedEffect(stream) { actions.onStreamSelected(stream) }
    val volume = remember(stream, revision) { controller.volume(stream) }
    val output = remember(revision) { controller.activeOutputName() }
    var blocked by remember(stream, revision) { mutableStateOf(controller.isDndBlocking(stream)) }
    // Set when a preset could not change ring or notification because of Do Not Disturb.
    var presetBlocked by remember { mutableStateOf(false) }
    val ringBlocked = remember(revision) { controller.isDndBlocking(AudioStream.Ring) }
    var presets by remember { mutableStateOf(store.all()) }
    val presetVolumes = remember(revision) { PRESET_STREAMS.associateWith { controller.volume(it) } }
    // Where unmuting returns to, per stream, while the dialog is open.
    val unmuteTo = remember { mutableMapOf<AudioStream, Int>() }

    // Expressive entrance: the card grows in on a spring; a predictive back gesture shrinks
    // it with the finger before it closes.
    val appear = remember { Animatable(0f) }
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(Unit) { appear.animateTo(1f, spring) }
    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler { events ->
        try {
            events.collect { backProgress = it.progress }
            actions.dismiss()
        } catch (e: CancellationException) {
            backProgress = 0f
            throw e
        }
    }

    VolumePanel(
        modifier = Modifier.graphicsLayer {
            val scale = (0.9f + 0.1f * appear.value) * (1f - 0.1f * backProgress)
            scaleX = scale
            scaleY = scale
            alpha = appear.value.coerceIn(0f, 1f)
        },
        stream = stream,
        volume = volume,
        output = output,
        dndBlocked = blocked,
        onStreamChange = { stream = it },
        onVolumeChange = { index ->
            if (controller.setVolume(stream, index) == SetResult.NeedsPolicyAccess) blocked = true
        },
        actions = actions,
        // A blocked preset keeps the prompt only while Do Not Disturb still blocks ring.
        dndNotice = blocked || (presetBlocked && ringBlocked),
        presets = presets,
        activePreset = presets.firstOrNull { it.matches(presetVolumes) }?.id,
        onPreset = { preset -> presetBlocked = controller.apply(preset).blocked.isNotEmpty() },
        onSavePreset = { preset ->
            store.save(presetFromCurrent(preset.id, presetVolumes))
            presets = store.all()
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            Toast.makeText(context, context.getString(R.string.preset_saved, context.getString(preset.label)), Toast.LENGTH_SHORT).show()
        },
        onToggleMute = {
            val now = controller.volume(stream)
            val target = if (now.index > now.min) {
                unmuteTo[stream] = now.index
                now.min
            } else {
                unmuteTo[stream] ?: now.indexFor(50)
            }
            if (controller.setVolume(stream, target) == SetResult.NeedsPolicyAccess) blocked = true
        },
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
    dndNotice: Boolean = dndBlocked,
    presets: List<Preset> = DEFAULT_PRESETS,
    activePreset: String? = null,
    onPreset: (Preset) -> Unit = {},
    onSavePreset: (Preset) -> Unit = {},
    onToggleMute: () -> Unit = {},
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
        val primary: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val muted = shown.index == shown.min
                IconButton(onClick = onToggleMute, enabled = !dndBlocked) {
                    Icon(
                        painterResource(if (muted) R.drawable.ic_volume_off else stream.icon),
                        contentDescription = stringResource(if (muted) R.string.unmute else R.string.mute),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Crossfade(stream, Modifier.weight(1f), label = "stream") { s ->
                    Text(stringResource(R.string.stream_volume, stringResource(s.label)), style = MaterialTheme.typography.titleLarge)
                }
                Text("${shown.percent}%", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }

            val streamLabel = stringResource(R.string.stream_volume, stringResource(stream.label))
            val range = volume.min.toFloat()..volume.max.toFloat()
            val slider = remember(stream, range) { SliderState(volume.index.toFloat(), 0, range) }
            // Follow changes made elsewhere (volume keys, another app) unless a finger is on it.
            // A preset or the volume keys move it with a spring rather than a jump.
            // Touching the slider cancels a spring still running, so it never fights the finger.
            val settle = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            var touching by remember(slider) { mutableStateOf(false) }
            LaunchedEffect(slider, volume.index, touching) {
                if (!touching && dragIndex == null && slider.value != volume.index.toFloat()) {
                    animate(slider.value, volume.index.toFloat(), animationSpec = settle) { v, _ -> slider.value = v }
                }
            }
            val interaction = remember { MutableInteractionSource() }
            val enabled = !dndBlocked && volume.max > volume.min
            Slider(
                state = slider,
                onValueChange = { raw ->
                    touching = true
                    slider.value = raw
                    val index = latestVolume.clamp(raw.roundToInt())
                    if (index != (dragIndex ?: latestVolume.index)) {
                        tick(view)
                        dragIndex = index
                        latestOnVolumeChange(index)
                    }
                },
                onValueChangeFinished = {
                    touching = false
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

            PresetRow(presets, activePreset, onPreset, onSavePreset)
        }
        val secondary: @Composable () -> Unit = {

            AnimatedVisibility(
                visible = dndNotice,
                enter = fadeIn() + expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                exit = fadeOut() + shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
            ) {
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
        BoxWithConstraints(Modifier.padding(24.dp)) {
            val spacing = Arrangement.spacedBy(16.dp)
            // No scroll container: inside one the slider waits for touch slop and lags the
            // finger. Both layouts fit a phone in either orientation.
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
    }
}

/** One tap applies a preset; a long-press saves the current volumes into it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PresetRow(
    presets: List<Preset>,
    active: String?,
    onPreset: (Preset) -> Unit,
    onSavePreset: (Preset) -> Unit,
) {
    val saveLabel = stringResource(R.string.preset_save_action)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { preset ->
                val selected = preset.id == active
                val container by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    label = "preset",
                )
                Surface(
                    shape = CircleShape,
                    color = container,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            role = Role.Button,
                            onLongClickLabel = saveLabel,
                            onLongClick = { onSavePreset(preset) },
                            onClick = { onPreset(preset) },
                        )
                        .semantics { this.selected = selected },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(stringResource(preset.label), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
        Text(
            stringResource(R.string.preset_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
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
