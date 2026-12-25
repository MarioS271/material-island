package net.marios271.material_island.ui.screens

import net.marios271.material_island.core.BudsColor
import net.marios271.material_island.ui.ChoiceRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.lazy.rememberLazyListState
import net.marios271.material_island.ui.ReorderColumn
import net.marios271.material_island.ui.openLiveUpdateSettings
import net.marios271.material_island.core.ClockApps
import androidx.compose.material3.Button
import android.os.Build
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.marios271.material_island.R
import net.marios271.material_island.core.CardType
import net.marios271.material_island.core.EventType
import net.marios271.material_island.core.SettingsRepository
import net.marios271.material_island.ui.GroupRow
import net.marios271.material_island.ui.IconTile
import net.marios271.material_island.ui.Page
import net.marios271.material_island.ui.SectionTitle
import net.marios271.material_island.ui.SliderRow
import net.marios271.material_island.ui.SwitchRow
import net.marios271.material_island.ui.groupShape

private fun <T> Set<T>.with(item: T, present: Boolean) = if (present) this + item else this - item

@Composable
fun EventsScreen(onBack: () -> Unit) {
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    Page(stringResource(R.string.events_title), onBack) {
        itemsIndexed(EventType.entries) { index, type ->
            SwitchRow(
                title = stringResource(type.label),
                subtitle = stringResource(type.description),
                checked = type !in settings.disabledEvents,
                shape = groupShape(index, EventType.entries.size),
                leading = { IconTile(type.icon) },
            ) { on -> SettingsRepository.update { it.copy(disabledEvents = it.disabledEvents.with(type, !on)) } }
        }
        item { Spacer(Modifier.height(8.dp)) }
        item {
            SwitchRow(
                title = stringResource(R.string.buds_card),
                subtitle = stringResource(R.string.buds_card_text),
                checked = settings.budsCard,
                shape = groupShape(0, 2),
                leading = { IconTile(R.drawable.ic_headphones) },
            ) { on -> SettingsRepository.update { it.copy(budsCard = on) } }
        }
        item {
            ChoiceRow(
                stringResource(R.string.buds_color), R.drawable.ic_palette, settings.budsColor, BudsColor.entries,
                { it.label }, groupShape(1, 2),
            ) { value -> SettingsRepository.update { it.copy(budsColor = value) } }
        }
        item { SectionTitle(stringResource(R.string.duration_title)) }
        item {
            SliderRow(
                stringResource(R.string.duration_visible), settings.eventSeconds.toFloat(), 1f..10f, 1f,
                stringResource(R.string.seconds, settings.eventSeconds), groupShape(0, 1), R.drawable.ic_timer,
            ) { value -> SettingsRepository.update { it.copy(eventSeconds = value.toInt()) } }
        }
    }
}

@Composable
fun CardsScreen(onBack: () -> Unit) {
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    Page(stringResource(R.string.cards_title), onBack, listState) {
        item {
            Text(
                stringResource(R.string.priority_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding8(),
            )
        }
        item {
            ReorderColumn(
                settings.priority, settings.priority.size, listState,
                onReorder = { order -> SettingsRepository.update { it.copy(priority = order) } },
            ) { type, index, handle ->
                SwitchRow(
                    title = stringResource(type.label),
                    subtitle = stringResource(type.description),
                    checked = type !in settings.disabledCards,
                    shape = groupShape(index, settings.priority.size),
                    leading = handle,
                ) { on -> SettingsRepository.update { it.copy(disabledCards = it.disabledCards.with(type, !on)) } }
            }
        }
        if (Build.VERSION.SDK_INT >= 36) {
            val clocks = ClockApps.mapNotNull { packageName ->
                runCatching {
                    val label = context.packageManager.getApplicationInfo(packageName, 0)
                        .loadLabel(context.packageManager).toString()
                    Chip(packageName, label)
                }.getOrNull()
            }
            if (clocks.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.live_updates_title)) }
                itemsIndexed(clocks) { index, chip ->
                    GroupRow(
                        title = chip.label,
                        subtitle = stringResource(R.string.live_updates_text),
                        shape = groupShape(index, clocks.size),
                        leading = { IconTile(R.drawable.ic_timer) },
                    ) {
                        Button(onClick = { context.openLiveUpdateSettings(chip.packageName) }) {
                            Text(stringResource(R.string.live_updates_open))
                        }
                    }
                }
            }
        }
    }
}

private data class Chip(val packageName: String, val label: String)
