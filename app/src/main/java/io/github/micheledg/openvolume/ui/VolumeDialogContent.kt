// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.DEFAULT_PRESETS
import io.github.micheledg.openvolume.audio.PRESET_STREAMS
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.VolumeModel
import io.github.micheledg.openvolume.audio.Preset
import io.github.micheledg.openvolume.audio.indexFor
import io.github.micheledg.openvolume.audio.presetFromCurrent
import io.github.micheledg.openvolume.settings.PanelPosition
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * The panel bound to the real audio state: it reads back every change, follows changes made
 * elsewhere while it is on screen, and closes by itself at an edge (see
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
    expandedState: MutableState<Boolean> = remember { mutableStateOf(false) },
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var expanded by expandedState
    var closing by remember { mutableStateOf(false) }
    var presets by remember { mutableStateOf(store.all()) }
    // Set when a preset could not change ring or notification because of Do Not Disturb.
    var presetBlocked by remember { mutableStateOf(false) }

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
    LaunchedEffect(closing) {
        if (closing) {
            appear.animateTo(0f, fast)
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

    // Edge panels close when nothing happens for a few seconds; the card never does.
    val holding = snackbar.currentSnackbarData != null
    if (position.isEdge) {
        LaunchedEffect(expanded, holding, closing) {
            if (holding || closing) return@LaunchedEffect
            val timeout = autoDismissMillis(context, expanded)
            while (true) {
                if (withTimeoutOrNull(timeout) { model.activity.receive() } == null) {
                    closing = true
                    break
                }
            }
        }
    }

    val presetVolumes = PRESET_STREAMS.associateWith { model.volume(it) }
    val ui = PanelUi(
        selected = model.selected,
        volumes = model.volumes,
        output = model.output,
        blocked = model.blocked,
        dndNotice = model.selected in model.blocked || (presetBlocked && AudioStream.Ring in model.blocked),
        presets = presets,
        activePreset = presets.firstOrNull { p -> p.levels.all { (s, pct) -> model.volume(s).let { it.index == it.indexFor(pct) } } }?.id,
        fixed = model.volumeFixed,
        streams = model.streams,
        ringer = model.ringer,
        silentRefused = model.silentRefused,
    )
    val events = remember(model, presets, presetVolumes) {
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
                presetBlocked = model.applyPreset(preset)
            }

            override fun onSavePreset(preset: Preset) {
                val previous = presets.first { it.id == preset.id }
                store.save(presetFromCurrent(preset.id, presetVolumes))
                presets = store.all()
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                model.touch()
                val name = resources.getString(preset.label)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        message = resources.getString(R.string.preset_saved, name),
                        actionLabel = resources.getString(R.string.preset_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        if (previous == DEFAULT_PRESETS.first { it.id == preset.id }) store.reset(preset.id) else store.save(previous)
                        presets = store.all()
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
        .graphicsLayer {
            val a = appear.value
            if (position == PanelPosition.Center) {
                val scale = (0.9f + 0.1f * a) * (1f - 0.1f * backProgress)
                scaleX = scale
                scaleY = scale
                alpha = a.coerceIn(0f, 1f)
            } else {
                val dir = if (position == PanelPosition.Right) 1f else -1f
                translationX = dir * ((1f - a) * (size.width + 24.dp.toPx()) + backProgress * 48.dp.toPx())
                alpha = (a * 2f).coerceIn(0f, 1f)
            }
        }
        // A tap on the panel itself is not a tap outside it.
        .pointerInput(Unit) { detectTapGestures { } }

    Box(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                // Any touch counts as interaction; a tap on the empty window closes an edge panel.
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        model.touch()
                    }
                }
            }
            .pointerInput(position) { if (position.isEdge) detectTapGestures { closing = true } },
        contentAlignment = panelAlignment(position),
    ) {
        if (position == PanelPosition.Center) {
            VolumePanel(ui, panelActions, panelModifier, events, snackbar)
        } else {
            EdgeVolumePanel(
                ui, panelActions, expanded, { expanded = it },
                panelModifier.padding(horizontal = 12.dp, vertical = 8.dp), events, snackbar, position,
            )
        }
    }
}

/** The panel's place in its window: the physical edge, also on a right-to-left phone. */
internal fun panelAlignment(position: PanelPosition): Alignment = when (position) {
    PanelPosition.Right -> AbsoluteAlignment.CenterRight
    PanelPosition.Left -> AbsoluteAlignment.CenterLeft
    PanelPosition.Center -> Alignment.Center
}

/** Applies [preset] through the model so the shown volumes follow; true if Do Not Disturb kept a stream. */
private fun VolumeModel.applyPreset(preset: Preset): Boolean {
    val blocked = preset.levels.mapNotNull { (stream, percent) ->
        val target = volume(stream).indexFor(percent)
        set(stream, target)
        stream.takeIf { it in this.blocked }
    }
    return blocked.isNotEmpty()
}
