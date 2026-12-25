package net.marios271.material_island.ui.screens

import net.marios271.material_island.ui.ChoiceRow
import androidx.compose.foundation.lazy.rememberLazyListState
import net.marios271.material_island.ui.ReorderColumn
import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.marios271.material_island.R
import net.marios271.material_island.core.DndLevel
import net.marios271.material_island.core.MenuElement
import net.marios271.material_island.core.RingerCycle
import net.marios271.material_island.core.SettingsRepository
import net.marios271.material_island.core.Tile
import net.marios271.material_island.ui.GroupRow
import net.marios271.material_island.ui.IconTile
import net.marios271.material_island.ui.Page
import net.marios271.material_island.ui.SectionTitle
import net.marios271.material_island.ui.SliderRow
import net.marios271.material_island.ui.SwitchRow
import net.marios271.material_island.ui.groupShape

@Composable
fun MenuScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    var canWrite by remember { mutableStateOf(false) }
    var hasPolicy by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        canWrite = Settings.System.canWrite(context)
        hasPolicy = context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        onPauseOrDispose { }
    }
    // Switched on entries in their order, followed by the others.
    val elements = settings.menuElements + (MenuElement.entries - settings.menuElements.toSet())
    val tiles = settings.tiles + (Tile.entries - settings.tiles.toSet())

    val listState = rememberLazyListState()
    Page(stringResource(R.string.menu_title), onBack, listState) {
        if (!canWrite || !hasPolicy) {
            item { SectionTitle(stringResource(R.string.setup_title)) }
            if (!canWrite) item {
                GroupRow(
                    title = stringResource(R.string.menu_permission_write),
                    subtitle = stringResource(R.string.menu_permission_write_text),
                    leading = { IconTile(R.drawable.ic_brightness) },
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, "package:${context.packageName}".toUri()))
                    },
                )
            }
            if (!hasPolicy) item {
                GroupRow(
                    title = stringResource(R.string.menu_permission_dnd),
                    subtitle = stringResource(R.string.menu_permission_dnd_text),
                    leading = { IconTile(R.drawable.ic_do_not_disturb_on) },
                    onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
                )
            }
        }

        item { SectionTitle(stringResource(R.string.menu_elements)) }
        item {
            ReorderColumn(
                elements, settings.menuElements.size, listState,
                onReorder = { order -> SettingsRepository.update { it.copy(menuElements = order) } },
            ) { element, index, handle ->
                SwitchRow(
                    title = stringResource(element.label),
                    checked = element in settings.menuElements,
                    shape = groupShape(index, elements.size),
                    leading = handle,
                ) { checked ->
                    SettingsRepository.update {
                        it.copy(menuElements = if (checked) it.menuElements + element else it.menuElements - element)
                    }
                }
            }
        }
        item {
            SwitchRow(stringResource(R.string.menu_seconds), settings.menuSeconds, groupShape(0, 1)) { on ->
                SettingsRepository.update { it.copy(menuSeconds = on) }
            }
        }

        item { SectionTitle(stringResource(R.string.menu_tiles)) }
        item {
            SliderRow(
                stringResource(R.string.menu_columns), settings.tileColumns.toFloat(), 3f..6f, 1f,
                settings.tileColumns.toString(), groupShape(0, 2), R.drawable.ic_grid,
            ) { value -> SettingsRepository.update { it.copy(tileColumns = value.toInt()) } }
        }
        item {
            SwitchRow(stringResource(R.string.menu_labels), settings.tileLabels, groupShape(1, 2)) { on ->
                SettingsRepository.update { it.copy(tileLabels = on) }
            }
        }
        item { SectionTitle(stringResource(R.string.menu_tile_options)) }
        item {
            ChoiceRow(
                stringResource(R.string.tile_ringer), R.drawable.ic_vibration, settings.ringerCycle, RingerCycle.entries,
                { it.label }, groupShape(0, 2),
            ) { value -> SettingsRepository.update { it.copy(ringerCycle = value) } }
        }
        item {
            ChoiceRow(
                stringResource(R.string.tile_dnd), R.drawable.ic_do_not_disturb_on, settings.dndLevel, DndLevel.entries,
                { it.label }, groupShape(1, 2),
            ) { value -> SettingsRepository.update { it.copy(dndLevel = value) } }
        }
        item { SectionTitle(stringResource(R.string.menu_tile_order)) }
        item {
            ReorderColumn(
                tiles, settings.tiles.size, listState,
                onReorder = { order -> SettingsRepository.update { it.copy(tiles = order) } },
            ) { tile, index, handle ->
                SwitchRow(
                    title = stringResource(tile.label),
                    checked = tile in settings.tiles,
                    shape = groupShape(index, tiles.size),
                    leading = handle,
                ) { checked ->
                    SettingsRepository.update { it.copy(tiles = if (checked) it.tiles + tile else it.tiles - tile) }
                }
            }
        }
    }
}
