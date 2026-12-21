// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.settings.PanelPosition
import io.github.micheledg.openvolume.settings.SettingsStore

/** The app's settings: where the volume panel appears (see adr/0007-volume-panel-position.md). */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = SettingsStore(this)
        setContent {
            OpenVolumeTheme {
                SettingsScreen(
                    position = store.position(),
                    onPosition = store::setPosition,
                    onTry = { startActivity(VolumeDialogActivity.intent(this)) },
                )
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
fun SettingsScreen(position: PanelPosition, onPosition: (PanelPosition) -> Unit, onTry: () -> Unit) {
    var selected by remember { mutableStateOf(position) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.app_settings), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.settings_position), style = MaterialTheme.typography.titleMedium)
            val options = listOf(
                PanelPosition.Left to R.string.position_left,
                PanelPosition.Center to R.string.position_center,
                PanelPosition.Right to R.string.position_right,
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { i, (option, label) ->
                    SegmentedButton(
                        selected = selected == option,
                        onClick = {
                            selected = option
                            onPosition(option)
                        },
                        shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    ) { Text(stringResource(label)) }
                }
            }
            FilledTonalButton(onClick = onTry, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_try)) }
        }
    }
}
