// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.ButtonGroupDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.settings.PanelPosition
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.tile.requestAddVolumeTile
import kotlinx.coroutines.launch

/** What the settings screen shows that can change while it is away. */
data class SettingsUi(
    val position: PanelPosition,
    val dndAllowed: Boolean,
    val presetsChanged: Boolean,
    val canAddTile: Boolean,
    val version: String,
)

interface SettingsActions {
    fun back() {}
    fun setPosition(position: PanelPosition) {}
    fun tryPanel() {}
    fun addTile() {}
    fun openDndAccess() {}
    fun openSoundSettings() {}

    /** Resets every preset and returns how to undo it. */
    fun resetPresets(): () -> Unit = {}
}

/** The app's settings (see adr/0007-volume-panel-position.md). */
class SettingsActivity : ComponentActivity() {
    private val settings by lazy { SettingsStore(this) }
    private val presets by lazy { PresetStore(this) }
    private var ui by mutableStateOf<SettingsUi?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ui = read()
        setContent {
            OpenVolumeTheme {
                ui?.let { SettingsScreen(it, actions) }
            }
        }
    }

    // Access granted on the system page, or a preset saved from the panel, shows on return.
    override fun onResume() {
        super.onResume()
        ui = read()
    }

    private fun read() = SettingsUi(
        position = settings.position(),
        dndAllowed = getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted,
        presetsChanged = presets.changed(),
        canAddTile = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !settings.tileAdded,
        version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty(),
    )

    private val actions = object : SettingsActions {
        override fun back() = finish()

        override fun setPosition(position: PanelPosition) {
            settings.setPosition(position)
            ui = read()
        }

        override fun tryPanel() = startActivity(VolumeDialogActivity.intent(this@SettingsActivity))

        override fun addTile() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) requestAddVolumeTile(onAdded = { ui = read() })
        }

        override fun openDndAccess() = startActivity(VolumeController.policyAccessIntent())

        override fun openSoundSettings() {
            runCatching { startActivity(VolumeController.soundSettingsIntent()) }
        }

        override fun resetPresets(): () -> Unit {
            val before = presets.resetAll()
            ui = read()
            return {
                presets.restore(before)
                ui = read()
            }
        }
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
        ) {
            Group(1) { PositionRow(ui.position, actions, it) }
            Group(if (ui.canAddTile) 3 else 2) { shapes ->
                if (ui.canAddTile) {
                    SegmentedListItem(
                        onClick = actions::addTile,
                        shapes = shapes,
                        colors = rowColors(),
                        trailingContent = { Text(stringResource(R.string.settings_add), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) },
                    ) { Text(stringResource(R.string.settings_tile)) }
                }
                SegmentedListItem(
                    onClick = actions::openDndAccess,
                    shapes = if (ui.canAddTile) ListItemDefaults.segmentedShapes(1, 3) else shapes,
                    colors = rowColors(),
                    supportingContent = { Text(stringResource(if (ui.dndAllowed) R.string.dnd_access_allowed else R.string.dnd_access_not_allowed)) },
                ) { Text(stringResource(R.string.settings_dnd)) }
                SegmentedListItem(
                    onClick = actions::openSoundSettings,
                    shapes = if (ui.canAddTile) ListItemDefaults.segmentedShapes(2, 3) else ListItemDefaults.segmentedShapes(1, 2),
                    colors = rowColors(),
                ) { Text(stringResource(R.string.sound_settings)) }
            }
            Group(2) { shapes ->
                SegmentedListItem(
                    onClick = {
                        val undo = actions.resetPresets()
                        scope.launch {
                            val result = snackbar.showSnackbar(resetDone, undoLabel, duration = SnackbarDuration.Long)
                            if (result == SnackbarResult.ActionPerformed) undo()
                        }
                    },
                    enabled = ui.presetsChanged,
                    shapes = shapes,
                    colors = rowColors(),
                ) { Text(stringResource(R.string.settings_reset_presets)) }
                SegmentedListItem(
                    shapes = ListItemDefaults.segmentedShapes(1, 2),
                    colors = rowColors(),
                    supportingContent = { Text(ui.version) },
                ) { Text(stringResource(R.string.settings_version)) }
            }
        }
    }
}

/** One group of segmented rows; [content] gets the shapes of the first of [count] rows. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Group(count: Int, content: @Composable (androidx.compose.material3.ListItemShapes) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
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
        PanelPosition.Center to R.string.position_center,
        PanelPosition.Right to R.string.position_right,
    )
    SegmentedListItem(shapes = shapes, colors = rowColors()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_position), Modifier.weight(1f))
                val tryDescription = stringResource(R.string.settings_try_description)
                // Its label ends where the trailing labels of the rows below end ("Add"): the
                // button's own padding hangs into the row's, and it stays at least 48 dp wide.
                TextButton(
                    onClick = actions::tryPanel,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier
                        .offset(x = 16.dp)
                        .widthIn(min = 48.dp)
                        .semantics { contentDescription = tryDescription },
                ) {
                    Text(stringResource(R.string.settings_try))
                }
            }
            // The same connected group as in the centred card.
            Row(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                val unchecked = tinted(CONTAINER_TINT, MaterialTheme.colorScheme.surfaceBright)
                options.forEachIndexed { i, (option, label) ->
                    ToggleButton(
                        checked = position == option,
                        onCheckedChange = { actions.setPosition(option) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                        shapes = when (i) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        colors = ToggleButtonDefaults.colors(
                            containerColor = unchecked,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    ) { FittingText(stringResource(label), MaterialTheme.typography.labelLarge) }
                }
            }
        }
    }
}
