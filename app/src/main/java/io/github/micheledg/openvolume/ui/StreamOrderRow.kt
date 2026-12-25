// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import kotlin.math.abs
import kotlin.math.sign

internal const val STREAM_ORDER_TAG = "streamOrder"

/** [this] with the element at [from] moved to [to]; unchanged when [to] is outside the list. */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    if (from !in indices || to !in indices) this else toMutableList().apply { add(to, removeAt(from)) }

/** The name under an icon in the settings, where "Media" has no room to be spelled out. */
private val AudioStream.shortLabel: Int
    get() = if (this == AudioStream.Media) R.string.stream_media_short else label

/**
 * One size for every name in a row: the largest, up to the font setting, at which the longest
 * fits in [room] on one line.
 */
@Composable
internal fun sharedStyle(names: List<String>, room: Dp, style: TextStyle): TextStyle {
    val measurer = rememberTextMeasurer()
    val pixels = with(LocalDensity.current) { room.toPx() }
    var fitted = style
    // Width does not follow the font size exactly, so the result is measured again.
    repeat(3) {
        val widest = names.maxOf { measurer.measure(it, fitted, maxLines = 1, softWrap = false).size.width }
        if (widest <= pixels) return fitted
        val fit = pixels / widest * 0.98f
        // The letter spacing shrinks too.
        fitted = fitted.copy(fontSize = fitted.fontSize * fit, letterSpacing = fitted.letterSpacing * fit)
    }
    return fitted
}

/**
 * The volumes side by side as in the expanded panel, put in order by dragging one sideways, or
 * with the accessibility actions "Move left" and "Move right"; a list in large text (see adr/0015-order-of-the-volumes.md).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StreamOrderRow(
    order: List<AudioStream>,
    onOrder: (List<AudioStream>) -> Unit,
    shapes: ListItemShapes,
    colors: ListItemColors,
) {
    // The order while a finger drags; null otherwise.
    var preview by remember { mutableStateOf<List<AudioStream>?>(null) }
    var dragged by remember { mutableStateOf<AudioStream?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val saved by rememberUpdatedState(order)
    val save by rememberUpdatedState(onOrder)
    val shown = preview ?: order
    // Four names do not fit side by side in large text: they go one under the other, the first
    // on the left of the panel.
    val vertical = LocalConfiguration.current.fontScale > 1.3f
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (rtl && !vertical) -1 else 1
    val back = stringResource(if (vertical) R.string.move_up else R.string.move_left)
    val on = stringResource(if (vertical) R.string.move_down else R.string.move_right)

    SegmentedListItem(shapes = shapes, colors = colors) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.settings_order))
            val gestures = Modifier.fillMaxWidth().testTag(STREAM_ORDER_TAG).pointerInput(direction, vertical) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // A list is dragged by its handles, so that the screen still scrolls.
                    if (vertical && (if (rtl) down.position.x else size.width - down.position.x) > HANDLE.toPx()) return@awaitEachGesture
                    fun along(offset: Offset) = if (vertical) offset.y else offset.x
                    val step = (if (vertical) size.height else size.width).toFloat() / saved.size
                    val place = (along(down.position) / step).toInt().coerceIn(0, saved.lastIndex)
                    val stream = saved[if (direction > 0) place else saved.lastIndex - place]
                    fun follow(delta: Float) {
                        offset += delta
                        val now = preview ?: saved
                        val from = now.indexOf(stream)
                        val to = from + offset.sign.toInt() * direction
                        if (abs(offset) > step / 2 && to in now.indices) {
                            preview = now.moved(from, to)
                            offset -= offset.sign * step
                        }
                    }
                    val begin = { change: PointerInputChange, over: Float ->
                        change.consume()
                        dragged = stream
                        follow(over)
                    }
                    // Side by side, only a sideways movement starts a drag.
                    val start = (if (vertical) awaitVerticalTouchSlopOrCancellation(down.id, begin) else awaitHorizontalTouchSlopOrCancellation(down.id, begin))
                        ?: return@awaitEachGesture
                    val move = { change: PointerInputChange ->
                        follow(along(change.positionChange()))
                        change.consume()
                    }
                    val completed = if (vertical) verticalDrag(start.id, move) else horizontalDrag(start.id, move)
                    if (completed) preview?.let(save)
                    preview = null
                    dragged = null
                    offset = 0f
                }
            }
            val tile: @Composable (Int, AudioStream, Modifier, @Composable () -> Unit) -> Unit = { i, stream, modifier, content ->
                val moving = stream == dragged
                val position = stringResource(R.string.position_of, i + 1, shown.size)
                Surface(
                    shape = CHOICE_SHAPE,
                    color = if (moving) MaterialTheme.colorScheme.primaryContainer else tinted(CONTAINER_TINT, MaterialTheme.colorScheme.surfaceBright),
                    contentColor = if (moving) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    shadowElevation = if (moving) 4.dp else 0.dp,
                    modifier = modifier
                        .zIndex(if (moving) 1f else 0f)
                        .graphicsLayer {
                            val by = if (moving) offset else 0f
                            if (vertical) translationY = by else translationX = by
                        }
                        .semantics(mergeDescendants = true) {
                            stateDescription = position
                            customActions = listOfNotNull(
                                CustomAccessibilityAction(back) { save(saved.moved(i, i - direction)); true }
                                    .takeIf { i - direction in shown.indices },
                                CustomAccessibilityAction(on) { save(saved.moved(i, i + direction)); true }
                                    .takeIf { i + direction in shown.indices },
                            )
                        },
                    content = content,
                )
            }
            val handle: @Composable (Int) -> Unit = { size ->
                Icon(
                    painterResource(R.drawable.ic_drag_handle),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(size.dp),
                )
            }
            if (vertical) {
                Column(gestures, verticalArrangement = Arrangement.spacedBy(CHOICE_GAP)) {
                    shown.forEachIndexed { i, stream ->
                        key(stream) {
                            tile(i, stream, Modifier.fillMaxWidth()) {
                                Row(
                                    Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(painterResource(stream.icon), contentDescription = null)
                                    Box(Modifier.weight(1f)) { FittingText(stringResource(stream.shortLabel), MaterialTheme.typography.labelLarge) }
                                    handle(24)
                                }
                            }
                        }
                    }
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val names = shown.map { stringResource(it.shortLabel) }
                    val fitted = sharedStyle(names, maxWidth / shown.size - 8.dp, MaterialTheme.typography.labelMedium)
                    Row(gestures, horizontalArrangement = Arrangement.spacedBy(CHOICE_GAP)) {
                        shown.forEachIndexed { i, stream ->
                            key(stream) {
                                tile(i, stream, Modifier.weight(1f)) {
                                    Column(
                                        Modifier.heightIn(min = 64.dp).padding(horizontal = 2.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                                    ) {
                                        handle(16)
                                        Icon(painterResource(stream.icon), contentDescription = null)
                                        Text(names[i], style = fitted, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The end of a list's row that drags it. */
private val HANDLE = 64.dp
