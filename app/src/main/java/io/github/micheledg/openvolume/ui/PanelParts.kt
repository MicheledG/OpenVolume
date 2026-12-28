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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.DEFAULT_PRESETS
import io.github.micheledg.openvolume.audio.Output
import io.github.micheledg.openvolume.audio.OutputKind
import io.github.micheledg.openvolume.audio.Preset
import io.github.micheledg.openvolume.audio.RingerMode
import io.github.micheledg.openvolume.audio.StreamVolume
import io.github.micheledg.openvolume.audio.streamsFor
import kotlin.math.abs
import kotlin.math.roundToInt

/** How much primary the inactive slider track carries over the panel. */
internal const val TRACK_TINT = 0.24f

/** The same for buttons and rows that sit on the panel. */
internal const val CONTAINER_TINT = 0.12f

/**
 * [primary] at [alpha] over [surface]. The wallpaper's secondary colours can be another hue
 * altogether (navy on a brown panel); a tint of primary is visible on every palette.
 */
internal fun tint(primary: Color, alpha: Float, surface: Color): Color = primary.copy(alpha = alpha).compositeOver(surface)

@Composable
internal fun tinted(alpha: Float, surface: Color = MaterialTheme.colorScheme.surfaceContainerHigh): Color =
    tint(MaterialTheme.colorScheme.primary, alpha, surface)

/** What the panel asks its host to do; the host knows how to leave the shade. */
interface PanelActions {
    fun openOutputSwitcher()
    fun openPolicyAccess()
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
    val presets: List<Preset> = DEFAULT_PRESETS,
    val activePreset: String? = null,
    /** The preset last picked, once the volumes have moved away from it: the one to save to. */
    val editedPreset: Preset? = null,
    val fixed: Boolean = false,
    val streams: List<AudioStream> = streamsFor(inCall = false),
    val ringer: RingerMode = RingerMode.Ring,
    val silentRefused: Boolean = false,
) {
    val volume: StreamVolume get() = volumes.getValue(selected)

    fun volume(stream: AudioStream): StreamVolume = volumes.getValue(stream)

    /** The icon of a stream's button: for ring it shows the ringer mode. */
    @DrawableRes
    fun icon(stream: AudioStream): Int = when {
        stream != AudioStream.Ring -> stream.icon
        ringer == RingerMode.Vibrate -> R.drawable.ic_vibrate
        ringer == RingerMode.Silent -> R.drawable.ic_ring_silent
        else -> stream.icon
    }

    fun enabled(stream: AudioStream): Boolean {
        val v = volumes.getValue(stream)
        return stream !in blocked && !fixed && v.max > v.min
    }

    companion object {
        /** One stream at [volume], the others at a fixed level; for previews and screenshots. */
        fun of(selected: AudioStream, volume: StreamVolume, output: Output? = null, blocked: Boolean = false, activePreset: String? = null) = PanelUi(
            selected = selected,
            streams = streamsFor(inCall = selected == AudioStream.Call),
            volumes = AudioStream.entries.associateWith { s ->
                if (s == selected) volume else StreamVolume((volume.max * 0.4f).roundToInt(), volume.min, volume.max)
            },
            output = output,
            blocked = if (blocked) setOf(selected) else emptySet(),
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
        AudioStream.Call -> R.drawable.ic_call
    }

/** The crossed-out form of [icon]. Ring shows its ringer mode instead, and a call has no mute. */
@get:DrawableRes
val AudioStream.mutedIcon: Int
    get() = when (this) {
        AudioStream.Media -> R.drawable.ic_volume_off
        AudioStream.Notification -> R.drawable.ic_notifications_off
        AudioStream.Alarm -> R.drawable.ic_alarm_off
        AudioStream.Ring, AudioStream.Call -> icon
    }

@get:StringRes
val AudioStream.label: Int
    get() = when (this) {
        AudioStream.Media -> R.string.stream_media
        AudioStream.Ring -> R.string.stream_ring
        AudioStream.Notification -> R.string.stream_notification
        AudioStream.Alarm -> R.string.stream_alarm
        AudioStream.Call -> R.string.stream_call
    }

/** "Media volume": whole phrases, because other languages do not put the words in this order. */
@get:StringRes
val AudioStream.volumeLabel: Int
    get() = when (this) {
        AudioStream.Media -> R.string.volume_media
        AudioStream.Ring -> R.string.volume_ring
        AudioStream.Notification -> R.string.volume_notification
        AudioStream.Alarm -> R.string.volume_alarm
        AudioStream.Call -> R.string.volume_call
    }

@get:StringRes
val RingerMode.label: Int
    get() = when (this) {
        RingerMode.Ring -> R.string.ringer_ring
        RingerMode.Vibrate -> R.string.ringer_vibrate
        RingerMode.Silent -> R.string.ringer_silent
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

/**
 * How long the panel waits without interaction, longer when an accessibility service asks. For
 * ever with a screen reader: moving from one control to the next does not reach the app.
 */
fun autoDismissMillis(context: Context): Long {
    val base = 6_000
    val manager = context.getSystemService(AccessibilityManager::class.java) ?: return base.toLong()
    if (manager.isTouchExplorationEnabled) return Long.MAX_VALUE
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
 * A vertical slider with one position per volume step. A drag or a tap sets the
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
    val label = stringResource(stream.volumeLabel)
    val percent = stream.percentOf(volume.copy(index = shown))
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
    val colors = SliderDefaults.colors(inactiveTrackColor = tinted(TRACK_TINT))
    val semantic = Modifier.semantics {
        contentDescription = label
        stateDescription = state
    }
    Box(modifier, propagateMinConstraints = true) {
        VerticalSlider(
            state = slider,
            onValueChange = onValueChange,
            onValueChangeFinished = onFinished,
            enabled = enabled,
            // Louder at the top, as on every volume panel (the default puts the minimum there).
            topToBottom = false,
            interactionSource = interaction,
            modifier = semantic,
            thumb = { SliderDefaults.Thumb(interactionSource = interaction, enabled = enabled, thumbSize = SLIDER_THUMB) },
            track = { s ->
                SliderDefaults.Track(
                    sliderState = s,
                    enabled = enabled,
                    colors = colors,
                    modifier = Modifier.width(40.dp),
                    drawStopIndicator = null,
                    drawTick = { _, _ -> },
                    trackInsideCornerSize = 4.dp,
                )
            },
        )
        // Over the slider and not around it: a swipe that is not quite level would still reach the
        // slider's own drag, which takes it before the panel can.
        if (enabled) {
            Box(
                Modifier.matchParentSize().followFinger(
                    interaction = interaction,
                    thumb = SLIDER_THUMB.height,
                    onFraction = { f -> onValueChange(latestVolume.min + f * (latestVolume.max - latestVolume.min)) },
                    onEnd = onFinished,
                ),
            )
        }
    }
}

private val SLIDER_THUMB = DpSize(52.dp, 4.dp)

/**
 * The touch handling of a vertical slider: the level is where the finger is, so a quick flick ends
 * where the finger left the glass. The slider's own handling adds up movements and loses the part
 * before the drag starts, and most of a fast one. A tap sets the level when the finger lifts. A
 * finger that leaves sideways swipes the panel away and sets nothing.
 */
private fun Modifier.followFinger(
    interaction: MutableInteractionSource,
    thumb: Dp,
    onFraction: (Float) -> Unit,
    onEnd: () -> Unit,
): Modifier = composed {
    val move by rememberUpdatedState(onFraction)
    val end by rememberUpdatedState(onEnd)
    pointerInput(interaction) {
        val half = thumb.toPx() / 2
        fun follow(y: Float) = move((1f - (y - half) / (size.height - 2 * half)).coerceIn(0f, 1f))
        awaitEachGesture {
            // Before the panel sees them: what is consumed here does not swipe it.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            down.consume()
            val press = PressInteraction.Press(down.position)
            interaction.tryEmit(press)
            var dragging = false
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    val across = abs(change.position.x - down.position.x)
                    val along = abs(change.position.y - down.position.y)
                    if (!dragging && across > viewConfiguration.touchSlop && across > along) break
                    dragging = dragging || along > viewConfiguration.touchSlop
                    val lifted = change.changedToUpIgnoreConsumed()
                    if (dragging || lifted) {
                        follow(change.position.y)
                        change.consume()
                    }
                    if (lifted) break
                }
            } finally {
                interaction.tryEmit(PressInteraction.Release(press))
                end()
            }
        }
    }
}

/**
 * The panel's message, over its bottom edge. It takes the panel's size and never gives it
 * one: a panel must not grow when a message appears.
 */
@Composable
internal fun BoxScope.PanelSnackbar(state: SnackbarHostState?) {
    if (state == null) return
    Box(Modifier.matchParentSize(), contentAlignment = Alignment.BottomCenter) {
        SnackbarHost(state, Modifier.padding(8.dp)) { data ->
            Snackbar(
                // Follows the panel's own corners, 8 dp further in.
                shape = RoundedCornerShape(20.dp),
                action = data.visuals.actionLabel?.let { label ->
                    {
                        TextButton(data::performAction, colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor)) { Text(label) }
                    }
                },
            ) {
                // The name of a device has no limit, and the message must leave the presets in sight.
                Text(data.visuals.message, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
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
    BoxWithConstraints(modifier.fillMaxWidth()) {
    // One size for the three names, so that the buttons stay alike.
    val names = presets.map { stringResource(it.label) }
    val style = sharedStyle(names, (maxWidth - 16.dp) / presets.size - 12.dp, MaterialTheme.typography.labelLarge)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEachIndexed { i, preset ->
            val selected = preset.id == active
            val container by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primary else tinted(CONTAINER_TINT),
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
                    Text(names[i], style = style, maxLines = 1, softWrap = false)
                }
            }
        }
    }
    }
}

/**
 * The button on a stream's icon: it mutes, or for ring cycles the ringer mode. TalkBack
 * reads the state the icon shows.
 */
@Composable
fun StreamIconButton(
    ui: PanelUi,
    stream: AudioStream,
    muted: Boolean,
    events: PanelEvents,
    colors: IconButtonColors,
) {
    val ring = stream == AudioStream.Ring
    val state = stringResource(
        when {
            ring -> ui.ringer.label
            muted -> R.string.state_muted
            else -> R.string.state_sound_on
        },
    )
    val description = when {
        ring -> stringResource(R.string.ringer_mode)
        else -> stringResource(if (muted) R.string.unmute_stream else R.string.mute_stream, stringResource(stream.label))
    }
    FilledTonalIconButton(
        onClick = { events.onToggleMute(stream) },
        // In silent the ring volume may be out of reach; the icon is the way back.
        enabled = if (ring) stream !in ui.blocked && !ui.fixed else ui.enabled(stream),
        colors = colors,
        modifier = Modifier.semantics { stateDescription = state },
    ) {
        Icon(
            painterResource(if (muted && !ring) stream.mutedIcon else ui.icon(stream)),
            contentDescription = description,
        )
    }
}

/**
 * The Do Not Disturb card with its Allow button; enters and leaves with expand and fade.
 * [silent] is the case where Do Not Disturb is off but silent needs the same access.
 */
@Composable
fun DndNotice(visible: Boolean, actions: PanelActions, silent: Boolean = false) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
        exit = fadeOut() + shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
            // At large font sizes the button goes under the text, which would otherwise be left a
            // column too narrow for its words.
            val stacked = LocalConfiguration.current.fontScale > 1.3f
            val allow: @Composable (Modifier) -> Unit = { m ->
                TextButton(
                    onClick = actions::openPolicyAccess,
                    modifier = m,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
                ) { Text(stringResource(R.string.dnd_allow)) }
            }
            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_dnd), contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(if (silent) R.string.silent_needs_access else R.string.dnd_blocked),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    if (!stacked) allow(Modifier)
                }
                if (stacked) allow(Modifier.align(Alignment.End))
            }
        }
    }
}

/**
 * "Playing on", with an icon for the kind of output. The whole row opens the system's
 * output switcher.
 */
@Composable
fun OutputRow(output: Output?, actions: PanelActions, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(
                onClickLabel = stringResource(R.string.output_switch_description),
                role = Role.Button,
                onClick = actions::openOutputSwitcher,
            ),
        shape = shape,
        color = tinted(CONTAINER_TINT),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Opens the app's own settings. */
@Composable
fun AppSettingsButton(actions: PanelActions) {
    IconButton(onClick = actions::openAppSettings) {
        Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.app_settings))
    }
}

/** One line that shrinks at large font sizes before it would be cut or wrap. */
@Composable
internal fun FittingText(text: String, style: TextStyle, color: Color = Color.Unspecified) {
    Text(
        text,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
    )
}
