// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Context
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalSlider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.DEFAULT_PRESETS
import io.github.micheledg.openvolume.audio.Output
import io.github.micheledg.openvolume.audio.OutputKind
import io.github.micheledg.openvolume.audio.Preset
import io.github.micheledg.openvolume.audio.StreamVolume
import kotlin.math.roundToInt

/** What the panel asks its host to do; the host knows how to leave the shade. */
interface PanelActions {
    fun openOutputSwitcher()
    fun openPolicyAccess()
    fun openSoundSettings()
    fun dismiss()

    /** The app's own settings screen (the position of the panel). */
    fun openAppSettings() {}

    /** Offered only where the host can ask Android to add the tile (the launcher). */
    val addTile: (() -> Unit)? get() = null
}

/** What happens when the user touches the panel; the dialog binds these to the real audio state. */
interface PanelEvents {
    fun onStreamSelected(stream: AudioStream) {}

    /** Sets a stream; returns the index Android holds afterwards. */
    fun onVolumeChange(stream: AudioStream, index: Int): Int = index
    fun onToggleMute(stream: AudioStream) {}
    fun onPreset(preset: Preset) {}
    fun onSavePreset(preset: Preset) {}
}

object NoEvents : PanelEvents

/** Everything the stateless panels draw. */
@Immutable
data class PanelUi(
    val selected: AudioStream,
    val volumes: Map<AudioStream, StreamVolume>,
    val output: Output? = null,
    val blocked: Set<AudioStream> = emptySet(),
    val dndNotice: Boolean = false,
    val presets: List<Preset> = DEFAULT_PRESETS,
    val activePreset: String? = null,
    val fixed: Boolean = false,
) {
    val volume: StreamVolume get() = volumes.getValue(selected)

    fun volume(stream: AudioStream): StreamVolume = volumes.getValue(stream)

    fun enabled(stream: AudioStream): Boolean {
        val v = volumes.getValue(stream)
        return stream !in blocked && !fixed && v.max > v.min
    }

    companion object {
        /** One stream at [volume], the others at a fixed level; for previews and screenshots. */
        fun of(selected: AudioStream, volume: StreamVolume, output: Output? = null, blocked: Boolean = false, activePreset: String? = null) = PanelUi(
            selected = selected,
            volumes = AudioStream.entries.associateWith { s ->
                if (s == selected) volume else StreamVolume((volume.max * 0.4f).roundToInt(), volume.min, volume.max)
            },
            output = output,
            blocked = if (blocked) setOf(selected) else emptySet(),
            dndNotice = blocked,
            activePreset = activePreset,
        )
    }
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

@get:DrawableRes
val OutputKind.icon: Int
    get() = when (this) {
        OutputKind.Phone -> R.drawable.ic_output_phone
        OutputKind.Wired -> R.drawable.ic_output_wired
        OutputKind.Bluetooth -> R.drawable.ic_output_bluetooth
        OutputKind.Usb -> R.drawable.ic_output_usb
        OutputKind.Other -> R.drawable.ic_output_other
    }

@get:StringRes
val OutputKind.label: Int
    get() = when (this) {
        OutputKind.Phone -> R.string.output_phone
        OutputKind.Wired -> R.string.output_wired
        OutputKind.Bluetooth -> R.string.output_bluetooth
        OutputKind.Usb -> R.string.output_usb
        OutputKind.Other -> R.string.output_other
    }

/** The name shown for an output: the device's own name, else its kind. */
fun Output.displayName(context: Context): String = name ?: context.getString(kind.label)

/** How long an edge panel waits without interaction, longer when an accessibility service asks. */
fun autoDismissMillis(context: Context, expanded: Boolean): Long {
    val base = if (expanded) 6_000 else 3_000
    val manager = context.getSystemService(AccessibilityManager::class.java) ?: return base.toLong()
    return manager.getRecommendedTimeoutMillis(
        base,
        AccessibilityManager.FLAG_CONTENT_CONTROLS or AccessibilityManager.FLAG_CONTENT_ICONS or AccessibilityManager.FLAG_CONTENT_TEXT,
    ).toLong()
}

/** One haptic tick per volume step, never continuous. */
internal fun tick(view: View) {
    val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    view.performHapticFeedback(effect)
}

/** The step a finger is on while it drags; null when no finger is down. */
class DragState {
    var index by mutableStateOf<Int?>(null)
}

/**
 * A slider with one position per volume step, horizontal or vertical. A drag or a tap sets the
 * stream through [onChange], which returns the index Android holds afterwards; the thumb shows
 * that index, so a request Android clamps or ignores is visible at once. One haptic tick per step.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StreamSlider(
    stream: AudioStream,
    volume: StreamVolume,
    drag: DragState,
    enabled: Boolean,
    vertical: Boolean,
    onChange: (Int) -> Int,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val latestVolume by rememberUpdatedState(volume)
    val latestChange by rememberUpdatedState(onChange)
    val steps = (volume.max - volume.min - 1).coerceAtLeast(0)
    val slider = remember(stream, volume.min, volume.max) {
        SliderState(volume.index.toFloat(), steps, volume.min.toFloat()..volume.max.toFloat())
    }
    val shown = drag.index ?: volume.index
    val label = stringResource(R.string.stream_volume, stringResource(stream.label))
    val percent = volume.copy(index = shown).percent
    val state = stringResource(R.string.percent_value, percent)

    // Follow changes made elsewhere (volume keys, a preset, another app) with a spring, unless a
    // finger is on the slider; touching cancels a spring still running, so it never fights the finger.
    val settle = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    var touching by remember(slider) { mutableStateOf(false) }
    LaunchedEffect(slider, volume.index, touching) {
        if (!touching && drag.index == null && slider.value != volume.index.toFloat()) {
            animate(slider.value, volume.index.toFloat(), animationSpec = settle) { v, _ -> slider.value = v }
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val onValueChange: (Float) -> Unit = { raw ->
        touching = true
        val index = latestVolume.clamp(raw.roundToInt())
        if (index != (drag.index ?: latestVolume.index)) {
            tick(view)
            val actual = latestChange(index)
            drag.index = actual
            slider.value = actual.toFloat()
        } else {
            slider.value = index.toFloat()
        }
    }
    val onFinished: () -> Unit = {
        touching = false
        drag.index = null
        slider.value = latestVolume.index.toFloat()
    }
    val semantic = Modifier.semantics {
        contentDescription = label
        stateDescription = state
    }
    if (vertical) {
        VerticalSlider(
            state = slider,
            onValueChange = onValueChange,
            onValueChangeFinished = onFinished,
            enabled = enabled,
            // Louder at the top, as on every volume panel (the default puts the minimum there).
            // Louder at the top, as on every volume panel.
            topToBottom = false,
            interactionSource = interaction,
            modifier = modifier.then(semantic),
            thumb = { SliderDefaults.Thumb(interactionSource = interaction, enabled = enabled, thumbSize = DpSize(52.dp, 4.dp)) },
            track = { s ->
                SliderDefaults.Track(
                    sliderState = s,
                    enabled = enabled,
                    modifier = Modifier.width(40.dp),
                    drawStopIndicator = null,
                    drawTick = { _, _ -> },
                    trackInsideCornerSize = 4.dp,
                )
            },
        )
    } else {
        Slider(
            state = slider,
            onValueChange = onValueChange,
            onValueChangeFinished = onFinished,
            enabled = enabled,
            interactionSource = interaction,
            modifier = modifier.then(semantic),
            thumb = { SliderDefaults.Thumb(interactionSource = interaction, enabled = enabled, thumbSize = DpSize(4.dp, 52.dp)) },
            track = { s ->
                SliderDefaults.Track(
                    sliderState = s,
                    enabled = enabled,
                    modifier = Modifier.height(40.dp),
                    drawStopIndicator = null,
                    drawTick = { _, _ -> },
                    trackInsideCornerSize = 4.dp,
                )
            },
        )
    }
}

/** One tap applies a preset; a long press saves the current volumes into it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PresetRow(
    presets: List<Preset>,
    active: String?,
    onPreset: (Preset) -> Unit,
    onSavePreset: (Preset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val saveLabel = stringResource(R.string.preset_save_action)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        role = Role.Button,
                        onLongClickLabel = saveLabel,
                        onLongClick = { onSavePreset(preset) },
                        onClick = { onPreset(preset) },
                    )
                    .semantics { this.selected = selected },
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)) {
                    FittingText(stringResource(preset.label), MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** The Do Not Disturb card with its Allow button; enters and leaves with expand and fade. */
@Composable
fun DndNotice(visible: Boolean, actions: PanelActions) {
    AnimatedVisibility(
        visible = visible,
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
}

/** "Playing on", with an icon for the kind of output, and the switcher button. */
@Composable
fun OutputRow(output: Output?, actions: PanelActions, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource((output?.kind ?: OutputKind.Phone).icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                FittingText(stringResource(R.string.output_title), MaterialTheme.typography.labelMedium, MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    output?.displayName(context) ?: stringResource(R.string.output_unknown),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalButton(onClick = actions::openOutputSwitcher, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.output_switch)) }
        }
    }
}

/** Opens Android's sound settings. */
@Composable
fun SoundSettingsButton(actions: PanelActions, modifier: Modifier = Modifier) {
    TextButton(onClick = actions::openSoundSettings, modifier = modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.sound_settings), style = MaterialTheme.typography.labelLarge)
    }
}

/** Opens the app's own settings. */
@Composable
fun AppSettingsButton(actions: PanelActions) {
    IconButton(onClick = actions::openAppSettings) {
        Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.app_settings))
    }
}

/** A percentage above a vertical slider: fixed width and tabular figures, so it never shifts. */
@Composable
fun PercentLabel(percent: Int) {
    Text(
        "$percent",
        style = MaterialTheme.typography.titleMedium.tabular(),
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.width(56.dp),
    )
}

/** One line that shrinks at large font sizes before it would be cut or wrap. */
@Composable
private fun FittingText(text: String, style: TextStyle, color: Color = Color.Unspecified) {
    Text(
        text,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
    )
}

internal fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")
