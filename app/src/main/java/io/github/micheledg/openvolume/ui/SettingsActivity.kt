// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import io.github.micheledg.openvolume.tile.TapLog
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.micheledg.openvolume.update.Failure
import io.github.micheledg.openvolume.update.InstallStatusReceiver
import io.github.micheledg.openvolume.update.SystemUpdates
import io.github.micheledg.openvolume.update.UpdateState
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.DEFAULT_PRESETS
import io.github.micheledg.openvolume.audio.DEFAULT_STREAM_ORDER
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.settings.PanelPosition
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.tile.VolumeTileService
import io.github.micheledg.openvolume.tile.OwnTile
import io.github.micheledg.openvolume.tile.requestAddTile
import kotlinx.coroutines.launch

/** What the settings screen shows that can change while it is away. */
data class SettingsUi(
    val position: PanelPosition,
    val dndAllowed: Boolean,
    val presetsChanged: Boolean,
    val canAddTile: Boolean,
    val version: String,
    val update: UpdateState = UpdateState.Idle,
    val streamOrder: List<AudioStream> = DEFAULT_STREAM_ORDER,
    val tilePresets: Set<String> = DEFAULT_PRESETS.map { it.id }.toSet(),
    /** Quick Settings often answers the first tap on the tile late. */
    val tileWaits: Boolean = false,
    /** The tile that opens the panel; [canAddTile] is the one of the presets. */
    val canAddPanelTile: Boolean = false,
)

interface SettingsActions {
    fun back() {}
    fun setPosition(position: PanelPosition) {}
    fun setStreamOrder(order: List<AudioStream>) {}
    fun setTilePresets(presets: Set<String>) {}
    fun tryPanel() {}
    fun addTile(tile: OwnTile) {}
    fun openDndAccess() {}
    fun openSoundSettings() {}
    fun checkForUpdates() {}
    fun installUpdate() {}
    fun retryUpdate() {}
    fun allowInstalls() {}

    /** Copies how long the last taps on the tile took, to report a slow one. */
    fun copyTapTimes() {}

    /** Resets every preset and returns how to undo it. */
    fun resetPresets(): () -> Unit = {}
}

/** The app's settings (see adr/0007-volume-panel-position.md). */
class SettingsActivity : ComponentActivity() {
    private val settings by lazy { SettingsStore(this) }
    private val presets by lazy { PresetStore(this) }
    private var ui by mutableStateOf<SettingsUi?>(null)
    private val updates: UpdatesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ui = read()
        setContent {
            val update by updates.updater.state.collectAsStateWithLifecycle()
            val failure by InstallStatusReceiver.failure.collectAsStateWithLifecycle()
            LaunchedEffect(failure) {
                failure?.let {
                    updates.updater.installFailed(it)
                    InstallStatusReceiver.failure.value = null
                }
            }
            OpenVolumeTheme {
                ui?.let { SettingsScreen(it.copy(update = update), actions) }
            }
        }
    }

    // The tile can be added or removed from Quick Settings pulled over this screen.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ui = read()
    }

    // Access granted on the system page, or a preset saved from the panel, shows on return.
    override fun onResume() {
        super.onResume()
        ui = read()
        updates.updater.resume()
    }

    private fun read() = SettingsUi(
        position = settings.position(),
        dndAllowed = getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted,
        presetsChanged = presets.changed(),
        canAddTile = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !settings.tileAdded,
        version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty(),
        streamOrder = settings.streamOrder(),
        tilePresets = settings.tilePresets(),
        tileWaits = settings.tileWaits,
        canAddPanelTile = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !settings.panelTileAdded,
    )

    private val actions = object : SettingsActions {
        override fun back() = finish()

        override fun setPosition(position: PanelPosition) {
            settings.setPosition(position)
            ui = read()
        }

        override fun setStreamOrder(order: List<AudioStream>) {
            settings.setStreamOrder(order)
            ui = read()
        }

        override fun setTilePresets(presets: Set<String>) {
            settings.setTilePresets(presets)
            ui = read()
            VolumeTileService.requestUpdate(this@SettingsActivity)
        }

        override fun tryPanel() = startActivity(VolumeDialogActivity.intent(this@SettingsActivity))

        override fun addTile(tile: OwnTile) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) requestAddTile(tile, onAdded = { ui = read() })
        }

        override fun openDndAccess() = startActivity(VolumeController.policyAccessIntent(this@SettingsActivity))

        override fun openSoundSettings() {
            runCatching { startActivity(VolumeController.soundSettingsIntent()) }
        }

        override fun checkForUpdates() {
            updates.updater.check()
        }

        override fun installUpdate() {
            updates.updater.install()
            if (updates.updater.state.value == UpdateState.NeedsPermission) allowInstalls()
        }

        override fun retryUpdate() {
            updates.updater.retry()
            if (updates.updater.state.value == UpdateState.NeedsPermission) allowInstalls()
        }

        override fun allowInstalls() {
            runCatching { startActivity(SystemUpdates.permissionIntent(this@SettingsActivity)) }
        }

        override fun copyTapTimes() {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("OpenVolume", TapLog.read(this@SettingsActivity)))
        }

        override fun resetPresets(): () -> Unit {
            val before = presets.resetAll()
            presetsReplaced()
            return {
                presets.restore(before)
                presetsReplaced()
            }
        }
    }

    // The tile may name another preset now.
    private fun presetsReplaced() {
        ui = read()
        VolumeTileService.requestUpdate(this)
    }

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(ui: SettingsUi, actions: SettingsActions) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resetDone = stringResource(R.string.presets_reset_done)
    val undoLabel = stringResource(R.string.preset_undo)
    val background = MaterialTheme.colorScheme.surfaceContainer
    Scaffold(
        containerColor = background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = actions::back) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = background),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Rows as wide as a tablet would put a label a hand's width from its value.
            val width = Modifier.widthIn(max = 600.dp)
            Group(2, width) {
                PositionRow(ui.position, actions, it)
                StreamOrderRow(ui.streamOrder, actions::setStreamOrder, ListItemDefaults.segmentedShapes(1, 2), rowColors())
            }
            // The tiles: adding them, and once the one of the presets is there which it goes through.
            val late = ui.tileWaits && !ui.canAddTile
            val presetsRow = if (ui.canAddPanelTile) 1 else 0
            val tileRows = presetsRow + if (late) 3 else 2
            Group(tileRows, width) { first ->
                if (ui.canAddPanelTile) AddTileRow(R.string.settings_panel_tile, { actions.addTile(OwnTile.Panel) }, first)
                val shapes = ListItemDefaults.segmentedShapes(presetsRow, tileRows)
                if (ui.canAddTile) {
                    AddTileRow(R.string.settings_presets_tile, { actions.addTile(OwnTile.Presets) }, shapes)
                } else {
                    TilePresetsRow(ui.tilePresets, actions, shapes)
                }
                if (late) {
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(tileRows - 2, tileRows),
                        colors = rowColors(),
                        supportingContent = { Text(stringResource(R.string.tile_late_fix)) },
                    ) { Text(stringResource(R.string.tile_late)) }
                }
                SegmentedListItem(
                    onClick = {
                        val undo = actions.resetPresets()
                        scope.launch {
                            val result = snackbar.showSnackbar(resetDone, undoLabel, duration = SnackbarDuration.Short)
                            if (result == SnackbarResult.ActionPerformed) undo()
                        }
                    },
                    enabled = ui.presetsChanged,
                    shapes = ListItemDefaults.segmentedShapes(tileRows - 1, tileRows),
                    colors = rowColors(),
                ) { Text(stringResource(R.string.settings_reset_presets)) }
            }
            Group(2, width) { shapes ->
                SegmentedListItem(
                    onClick = actions::openDndAccess,
                    shapes = shapes,
                    colors = rowColors(),
                    supportingContent = { Text(stringResource(if (ui.dndAllowed) R.string.dnd_access_allowed else R.string.dnd_access_not_allowed)) },
                ) { Text(stringResource(R.string.settings_dnd)) }
                SegmentedListItem(
                    onClick = actions::openSoundSettings,
                    shapes = ListItemDefaults.segmentedShapes(1, 2),
                    colors = rowColors(),
                ) { Text(stringResource(R.string.sound_settings)) }
            }
            Group(1, width) { VersionRow(ui.version, ui.update, actions, it) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddTileRow(@StringRes name: Int, onAdd: () -> Unit, shapes: androidx.compose.material3.ListItemShapes) {
    SegmentedListItem(
        onClick = onAdd,
        shapes = shapes,
        colors = rowColors(),
        trailingContent = { Text(stringResource(R.string.settings_add), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) },
    ) { Text(stringResource(name)) }
}

/** One group of segmented rows; [content] gets the shapes of the first of [count] rows. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Group(count: Int, modifier: Modifier, content: @Composable (androidx.compose.material3.ListItemShapes) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        content(ListItemDefaults.segmentedShapes(0, count))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rowColors() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PositionRow(position: PanelPosition, actions: SettingsActions, shapes: androidx.compose.material3.ListItemShapes) {
    val options = listOf(
        PanelPosition.Left to R.string.position_left,
        PanelPosition.Right to R.string.position_right,
    )
    SegmentedListItem(shapes = shapes, colors = rowColors()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_position), Modifier.weight(1f))
                val tryDescription = stringResource(R.string.settings_try_description)
                EndButton(
                    stringResource(R.string.settings_try),
                    actions::tryPanel,
                    Modifier.semantics { contentDescription = tryDescription },
                )
            }
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(CHOICE_GAP)) {
                options.forEach { (option, label) ->
                    ChoiceButton(
                        checked = position == option,
                        onCheckedChange = { actions.setPosition(option) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                    ) { FittingText(stringResource(label), MaterialTheme.typography.labelLarge) }
                }
            }
        }
    }
}

/**
 * A choice in a row of the settings. Every one has the shape of the tiles that order the volumes,
 * chosen or not, first or last: the colour alone tells the chosen one.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChoiceButton(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    ToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        shapes = ToggleButtonShapes(CHOICE_SHAPE, CHOICE_SHAPE, CHOICE_SHAPE),
        colors = ToggleButtonDefaults.colors(
            containerColor = tinted(CONTAINER_TINT, MaterialTheme.colorScheme.surfaceBright),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
    ) { content() }
}

internal val CHOICE_SHAPE = RoundedCornerShape(16.dp)
internal val CHOICE_GAP = 4.dp

/** The presets a tap on the tile goes through (see adr/0014-tile-tap-cycles-presets.md). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TilePresetsRow(chosen: Set<String>, actions: SettingsActions, shapes: androidx.compose.material3.ListItemShapes) {
    SegmentedListItem(shapes = shapes, colors = rowColors()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.settings_presets_tile))
            // Each preset with the icon the tile shows for it.
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val names = DEFAULT_PRESETS.map { stringResource(it.label) }
                // What a button leaves its label, which is less than its padding alone takes.
                val room = (maxWidth - CHOICE_GAP * 2) / DEFAULT_PRESETS.size - 18.dp
                val style = sharedStyle(names, room, MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CHOICE_GAP)) {
                    DEFAULT_PRESETS.forEachIndexed { i, preset ->
                        ChoiceButton(
                            checked = preset.id in chosen,
                            // One stays: the tile has nothing to do without.
                            onCheckedChange = { on -> (if (on) chosen + preset.id else chosen - preset.id).takeIf { it.isNotEmpty() }?.let(actions::setTilePresets) },
                            modifier = Modifier.weight(1f).heightIn(min = 64.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(painterResource(preset.icon), contentDescription = null, modifier = Modifier.size(24.dp))
                                Text(names[i], style = style, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A text button whose label ends where the trailing labels of the rows end ("Add"): its own
 * padding hangs into the row's, and it stays at least 48 dp wide.
 */
@Composable
private fun EndButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier.offset(x = 16.dp).widthIn(min = 48.dp).then(modifier),
    ) { Text(label, textAlign = TextAlign.End) }
}

/** The version, and checking for a newer one and installing it (see adr/0013-update-by-hand.md). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VersionRow(version: String, update: UpdateState, actions: SettingsActions, shapes: androidx.compose.material3.ListItemShapes) {
    val status = when (update) {
        UpdateState.Idle -> null
        UpdateState.Checking -> stringResource(R.string.update_checking)
        UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
        is UpdateState.Available -> stringResource(R.string.update_available, update.version)
        is UpdateState.Downloading ->
            update.percent?.let { stringResource(R.string.update_downloading_percent, it) } ?: stringResource(R.string.update_downloading)
        UpdateState.Verifying -> stringResource(R.string.update_verifying)
        UpdateState.Installing -> stringResource(R.string.update_installing)
        UpdateState.NeedsPermission -> stringResource(R.string.update_needs_permission)
        is UpdateState.Failed -> stringResource(update.reason.message)
    }
    val action: Pair<Int, () -> Unit>? = when (update) {
        UpdateState.Idle, UpdateState.UpToDate -> R.string.update_check to actions::checkForUpdates
        is UpdateState.Available -> null
        UpdateState.NeedsPermission -> R.string.update_allow to actions::allowInstalls
        is UpdateState.Failed -> R.string.update_retry to actions::retryUpdate
        else -> null
    }
    SegmentedListItem(shapes = shapes, colors = rowColors()) {
        Column(Modifier.pointerInput(actions) { detectTapGestures(onLongPress = { actions.copyTapTimes() }) }) {
            val button: @Composable () -> Unit = {
                if (update is UpdateState.Available) {
                    EndButton(stringResource(R.string.update_to, update.version), actions::installUpdate)
                } else if (action != null) {
                    EndButton(stringResource(action.first), action.second)
                }
            }
            // Beside the version, or under it where large text leaves them no room.
            val stacked = LocalConfiguration.current.fontScale > 1.3f
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_version))
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        val quiet = MaterialTheme.colorScheme.onSurfaceVariant
                        Text(version, style = MaterialTheme.typography.bodyMedium, color = quiet)
                        if (status != null) Text(status, style = MaterialTheme.typography.bodyMedium, color = quiet)
                    }
                }
                if (!stacked) button()
            }
            if (update is UpdateState.Downloading) {
                val bar = Modifier.fillMaxWidth().padding(top = 8.dp)
                val percent = update.percent
                if (percent == null) LinearProgressIndicator(bar) else LinearProgressIndicator({ percent / 100f }, bar)
            }
            if (stacked) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { button() }
        }
    }
}

private val Failure.message: Int
    get() = when (this) {
        Failure.Offline -> R.string.update_offline
        Failure.RateLimited -> R.string.update_rate_limited
        Failure.Download -> R.string.update_failed_download
        Failure.Checksum -> R.string.update_failed_checksum
        Failure.Unavailable -> R.string.update_failed_unavailable
        Failure.Mismatch -> R.string.update_failed_mismatch
        Failure.Install -> R.string.update_failed_install
        Failure.Cancelled -> R.string.update_cancelled
    }
