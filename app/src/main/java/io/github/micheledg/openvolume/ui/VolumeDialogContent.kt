// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.PRESET_STREAMS
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.TileApply
import io.github.micheledg.openvolume.audio.presetIndexes
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.VolumeModel
import io.github.micheledg.openvolume.audio.Preset
import io.github.micheledg.openvolume.audio.deviceKey
import io.github.micheledg.openvolume.audio.isHeadphones
import io.github.micheledg.openvolume.audio.matchingPreset
import io.github.micheledg.openvolume.audio.presetFromCurrent
import io.github.micheledg.openvolume.audio.without
import io.github.micheledg.openvolume.settings.PanelPosition
import io.github.micheledg.openvolume.settings.SettingsStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * The panel bound to the real audio state: it reads back every change, follows changes made
 * elsewhere while it is on screen, and closes by itself (see
 * adr/0007-volume-panel-position.md and adr/0008-real-volume-and-fresh-tile.md).
 * [shown] turns true once the window has focus, which is when the entrance starts.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VolumeDialogContent(
    model: VolumeModel,
    controller: VolumeController,
    store: PresetStore,
    position: PanelPosition,
    actions: PanelActions,
    shown: State<Boolean>,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var closing by remember { mutableStateOf(false) }
    // Unknown until the output is: the first lookup waits for the first frame.
    val output = model.output
    var saves by remember { mutableIntStateOf(0) }
    val presets = remember(output?.deviceKey, saves) { store.all(output) }
    // The last preset picked anywhere: the tile names it, and the panel highlights the same one
    // when two presets hold the same volumes.
    val settings = remember { SettingsStore(context) }
    var picked by remember { mutableStateOf(settings.lastTileApply?.preset) }

    DisposableEffect(controller) {
        val handle = controller.observe {
            model.refresh()
            model.refreshOutput()
        }
        onDispose { handle.close() }
    }
    // The output is looked up after the first frame, so it never delays it.
    LaunchedEffect(Unit) {
        withFrameNanos { }
        model.refreshOutput()
    }

    // The entrance waits for the window to have focus (the shade has collapsed by then); a
    // short timeout covers a host that never reports focus.
    var timedOut by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(400)
        timedOut = true
    }
    val appear = remember { Animatable(0f) }
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val fast = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(shown.value || timedOut) {
        if (shown.value || timedOut) appear.animateTo(1f, spring)
    }
    // How far a finger has pushed the panel towards its edge, and how fast it let go.
    val towardsEdge = if (position == PanelPosition.Right) 1f else -1f
    var swiped by remember { mutableFloatStateOf(0f) }
    var thrown by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf<Job?>(null) }
    var width by remember { mutableIntStateOf(1) }
    LaunchedEffect(closing) {
        if (closing) {
            appear.animateTo(0f, fast, initialVelocity = -thrown / width)
            actions.dismiss()
        }
    }
    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler { events ->
        try {
            events.collect { backProgress = it.progress }
            closing = true
        } catch (e: CancellationException) {
            backProgress = 0f
            throw e
        }
    }

    // The panel closes when nothing happens for a few seconds. While it offers to add the tile
    // it waits: that is a first launch, and Android's own question may be on top of it.
    val holding = snackbar.currentSnackbarData != null
    val offering = actions.addTile != null
    LaunchedEffect(holding, closing, offering) {
        if (holding || closing || offering) return@LaunchedEffect
        val timeout = autoDismissMillis(context)
        while (true) {
            if (withTimeoutOrNull(timeout) { model.activity.receive() } == null) {
                closing = true
                break
            }
        }
    }

    val presetVolumes = PRESET_STREAMS.associateWith { model.volume(it) }
    val active = matchingPreset(presets.map { it.without(model.blocked) }, model.volumes, model.ringer, picked)?.id
    val ui = PanelUi(
        selected = model.selected,
        volumes = model.volumes,
        output = model.output,
        blocked = model.blocked,
        presets = presets,
        activePreset = active,
        editedPreset = presets.firstOrNull { it.id == picked }.takeIf { active == null },
        fixed = model.volumeFixed,
        streams = model.streams,
        ringer = model.ringer,
        silentRefused = model.silentRefused,
    )
    val events = remember(model, presets, presetVolumes, model.ringer, output) {
        object : PanelEvents {
            override fun onStreamSelected(stream: AudioStream) {
                model.selected = stream
                model.touch()
            }

            override fun onVolumeChange(stream: AudioStream, index: Int): Int {
                model.selected = stream
                return model.set(stream, index)
            }

            override fun onToggleMute(stream: AudioStream) {
                model.selected = stream
                model.toggleMute(stream)
            }

            override fun onPreset(preset: Preset) {
                model.applyPreset(preset)
                remember(preset)
            }

            private fun remember(preset: Preset) {
                picked = preset.id
                val held = PRESET_STREAMS.associateWith { model.volume(it) }
                settings.lastTileApply = TileApply(preset.id, presetIndexes(held), output?.deviceKey)
            }

            override fun onSavePreset(preset: Preset) {
                val previous = store.snapshot()
                val pickedBefore = picked
                val tapBefore = settings.lastTileApply
                store.save(presetFromCurrent(preset.id, presetVolumes, model.ringer), output)
                saves++
                remember(preset)
                val tapSaved = settings.lastTileApply
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                model.touch()
                val name = resources.getString(preset.label)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        // Which device the media level is for does not show anywhere else.
                        message = output?.takeIf { it.isHeadphones }?.let { resources.getString(R.string.preset_saved_on, name, it.displayName(context)) }
                            ?: resources.getString(R.string.preset_saved, name),
                        actionLabel = resources.getString(R.string.preset_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        store.restore(previous)
                        saves++
                        // The phone was never at the preset either, unless another one was picked since.
                        if (settings.lastTileApply == tapSaved) {
                            settings.lastTileApply = tapBefore
                            picked = pickedBefore
                        }
                    }
                }
            }
        }
    }
    // Closing goes through the exit animation; every other action is the host's.
    val panelActions = remember(actions) {
        object : PanelActions by actions {
            override fun dismiss() {
                closing = true
            }
        }
    }

    val panelModifier = Modifier
        .onSizeChanged { width = it.width.coerceAtLeast(1) }
        // Outside the layer that moves the panel, so that the finger's movements are not moved too.
        .draggable(
            state = rememberDraggableState { delta -> swiped = (swiped + delta * towardsEdge).coerceAtLeast(0f) },
            orientation = Orientation.Horizontal,
            enabled = !closing,
            onDragStarted = { settling?.cancel() },
            onDragStopped = { velocity ->
                val speed = velocity * towardsEdge
                val fling = with(density) { SWIPE_SPEED.toPx() }
                if (speed > fling || swiped > width * SWIPE_PART && speed > -fling) {
                    thrown = speed.coerceAtLeast(0f)
                    closing = true
                } else {
                    settling = scope.launch { animate(swiped, 0f, speed, spring) { value, _ -> swiped = value.coerceAtLeast(0f) } }
                }
            },
        )
        .graphicsLayer {
            val a = appear.value
            translationX = towardsEdge * (swiped + (1f - a) * (size.width + 24.dp.toPx()) + backProgress * 48.dp.toPx())
            alpha = (a * 2f).coerceIn(0f, 1f)
        }
        // A tap on the panel itself is not a tap outside it.
        .pointerInput(Unit) { detectTapGestures { } }

    Box(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                // Any touch counts as interaction; a tap on the empty window closes the panel.
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        model.touch()
                    }
                }
            }
            .pointerInput(Unit) { detectTapGestures { closing = true } },
        contentAlignment = panelAlignment(position),
    ) {
        EdgeVolumePanel(
            ui, panelActions,
            panelModifier.padding(horizontal = 12.dp, vertical = 8.dp), events, snackbar, position,
        )
    }
}

/** The part of its width after which the panel, let go, leaves; and the speed that always does it. */
private const val SWIPE_PART = 0.3f
private val SWIPE_SPEED = 500.dp

/** The panel's place in its window: the physical edge, also on a right-to-left phone. */
internal fun panelAlignment(position: PanelPosition): Alignment = when (position) {
    PanelPosition.Right -> AbsoluteAlignment.CenterRight
    PanelPosition.Left -> AbsoluteAlignment.CenterLeft
}
