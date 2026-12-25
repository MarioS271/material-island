package net.marios271.material_island.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Spacer
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.marios271.material_island.R
import net.marios271.material_island.core.SettingsRepository
import net.marios271.material_island.ui.Detail
import net.marios271.material_island.ui.GroupRow
import net.marios271.material_island.ui.IconTile
import net.marios271.material_island.ui.Page
import net.marios271.material_island.ui.SwitchRow
import net.marios271.material_island.ui.groupShape
import net.marios271.material_island.ui.openAccessibilitySettings
import net.marios271.material_island.ui.openNotificationAccess
import net.marios271.material_island.ui.rememberPermissions

/** Space between blocks that do not belong together. */
private val Gap = 8.dp

@Composable
fun HomeScreen(open: (Detail) -> Unit) {
    val context = LocalContext.current
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    val permissions = rememberPermissions()
    var bluetoothGranted by rememberSaveable { mutableStateOf(false) }
    val bluetoothRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { bluetoothGranted = it }
    var showDisclosure by rememberSaveable { mutableStateOf(false) }

    Page(stringResource(R.string.app_name)) {
        if (permissions.overlay) {
            item {
                SwitchRow(
                    title = stringResource(R.string.master_switch),
                    checked = settings.enabled,
                    shape = groupShape(0, 1),
                    container = MaterialTheme.colorScheme.primaryContainer,
                ) { on -> SettingsRepository.update { it.copy(enabled = on) } }
            }
        }
        val missing = buildList {
            if (!permissions.overlay) add(Setup.Overlay)
            if (!permissions.notifications) add(Setup.Notifications)
            if (!permissions.bluetooth && !bluetoothGranted) add(Setup.Bluetooth)
        }
        if (missing.isNotEmpty()) {
            item { Spacer(Modifier.height(Gap)) }
            missing.forEachIndexed { index, setup ->
                item(key = setup) {
                    GroupRow(
                        title = stringResource(setup.title),
                        subtitle = stringResource(setup.text),
                        shape = groupShape(index, missing.size),
                        leading = {
                            IconTile(setup.icon, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        },
                    ) {
                        Button(onClick = {
                            when (setup) {
                                Setup.Overlay -> showDisclosure = true
                                Setup.Notifications -> context.openNotificationAccess()
                                Setup.Bluetooth -> bluetoothRequest.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        }) { Text(stringResource(R.string.setup_allow)) }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(Gap)) }
        item {
            GroupRow(
                title = stringResource(R.string.menu_title),
                subtitle = stringResource(R.string.menu_summary),
                shape = groupShape(0, 3),
                leading = {
                    IconTile(R.drawable.ic_grid)
                },
                onClick = { open(Detail.Menu) },
            ) { More() }
        }
        item {
            GroupRow(
                title = stringResource(R.string.events_title),
                subtitle = stringResource(R.string.events_summary),
                shape = groupShape(1, 3),
                leading = {
                    IconTile(R.drawable.ic_bolt)
                },
                onClick = { open(Detail.Events) },
            ) { More() }
        }
        item {
            GroupRow(
                title = stringResource(R.string.cards_title),
                subtitle = stringResource(R.string.cards_summary),
                shape = groupShape(2, 3),
                leading = {
                    IconTile(R.drawable.ic_timer)
                },
                onClick = { open(Detail.Cards) },
            ) { More() }
        }
        item { Spacer(Modifier.height(Gap)) }
        item {
            GroupRow(
                title = stringResource(R.string.tab_look),
                subtitle = stringResource(R.string.look_summary),
                shape = groupShape(0, 2),
                leading = { IconTile(R.drawable.ic_tune) },
                onClick = { open(Detail.Look) },
            ) { More() }
        }
        item {
            GroupRow(
                title = stringResource(R.string.tab_behavior),
                subtitle = stringResource(R.string.behavior_summary),
                shape = groupShape(1, 2),
                leading = { IconTile(R.drawable.ic_settings) },
                onClick = { open(Detail.Behavior) },
            ) { More() }
        }
        item { Spacer(Modifier.height(Gap)) }
        val hasLanguage = Build.VERSION.SDK_INT >= 33
        if (Build.VERSION.SDK_INT >= 33) {
            item {
                GroupRow(
                    title = stringResource(R.string.language_title),
                    subtitle = context.appLanguage().label(),
                    shape = groupShape(0, 2),
                    leading = { IconTile(R.drawable.ic_language) },
                    onClick = { open(Detail.Language) },
                ) { More() }
            }
        }
        item {
            GroupRow(
                title = stringResource(R.string.units_title),
                subtitle = stringResource(R.string.units_summary),
                shape = if (hasLanguage) groupShape(1, 2) else groupShape(0, 1),
                leading = { IconTile(R.drawable.ic_schedule) },
                onClick = { open(Detail.Units) },
            ) { More() }
        }
    }

    if (showDisclosure) {
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            icon = { Icon(painterResource(R.drawable.ic_accessibility_new), null) },
            title = { Text(stringResource(R.string.disclosure_title)) },
            text = { Text(stringResource(R.string.disclosure_text)) },
            confirmButton = {
                Button(onClick = {
                    showDisclosure = false
                    context.openAccessibilitySettings()
                }) { Text(stringResource(R.string.disclosure_accept)) }
            },
            dismissButton = { TextButton(onClick = { showDisclosure = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private enum class Setup(val title: Int, val text: Int, val icon: Int) {
    Overlay(R.string.setup_overlay, R.string.setup_overlay_text, R.drawable.ic_accessibility_new),
    Notifications(R.string.setup_notifications, R.string.setup_notifications_text, R.drawable.ic_notifications),
    Bluetooth(R.string.setup_bluetooth, R.string.setup_bluetooth_text, R.drawable.ic_bluetooth),
}

@Composable
private fun More() = Icon(
    painterResource(R.drawable.ic_chevron_right), null, Modifier.size(24.dp), MaterialTheme.colorScheme.onSurfaceVariant,
)
