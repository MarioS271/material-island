package net.marios271.material_island.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.marios271.material_island.R
import net.marios271.material_island.core.DataUnit
import net.marios271.material_island.core.SettingsRepository
import net.marios271.material_island.core.TemperatureUnit
import net.marios271.material_island.core.TimeFormat
import net.marios271.material_island.ui.ChoiceRow
import net.marios271.material_island.ui.GroupRow
import net.marios271.material_island.ui.IconTile
import net.marios271.material_island.ui.Page
import net.marios271.material_island.ui.SwitchRow
import net.marios271.material_island.ui.groupShape
import java.time.Instant
import java.time.ZoneId

@Composable
fun UnitsScreen(onBack: () -> Unit, chooseTimeZone: () -> Unit) {
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    Page(stringResource(R.string.units_title), onBack) {
        item {
            ChoiceRow(
                stringResource(R.string.time_format), R.drawable.ic_schedule, settings.timeFormat, TimeFormat.entries,
                { it.label }, groupShape(0, 3),
            ) { value -> SettingsRepository.update { it.copy(timeFormat = value) } }
        }
        item {
            SwitchRow(
                title = stringResource(R.string.am_pm),
                subtitle = stringResource(R.string.am_pm_text),
                checked = settings.showAmPm,
                shape = groupShape(1, 3),
                leading = { IconTile(R.drawable.ic_history) },
            ) { on -> SettingsRepository.update { it.copy(showAmPm = on) } }
        }
        item {
            GroupRow(
                title = stringResource(R.string.time_zone),
                subtitle = settings.timeZone.ifEmpty { null }?.replace('_', ' ') ?: stringResource(R.string.time_system),
                shape = groupShape(2, 3),
                leading = { IconTile(R.drawable.ic_language) },
                onClick = chooseTimeZone,
            ) { Icon(painterResource(R.drawable.ic_chevron_right), null) }
        }
        item { Spacer(Modifier.height(8.dp)) }
        item {
            ChoiceRow(
                stringResource(R.string.temperature), R.drawable.ic_thermostat, settings.temperatureUnit,
                TemperatureUnit.entries, { it.label }, groupShape(0, 2),
            ) { value -> SettingsRepository.update { it.copy(temperatureUnit = value) } }
        }
        item {
            ChoiceRow(
                stringResource(R.string.data_unit), R.drawable.ic_memory, settings.dataUnit, DataUnit.entries,
                { it.label }, groupShape(1, 2),
            ) { value -> SettingsRepository.update { it.copy(dataUnit = value) } }
        }
    }
}

private class Zone(val id: String, val city: String, val detail: String)

private val Regions = setOf(
    "Africa", "America", "Antarctica", "Arctic", "Asia", "Atlantic", "Australia", "Europe", "Indian", "Pacific",
)

private fun timeZones(): List<Zone> {
    val now = Instant.now()
    return ZoneId.getAvailableZoneIds()
        // The other ids are old aliases of these, such as US/Alaska or Australia/ACT.
        .filter { '/' in it && it.substringBefore('/') in Regions && it.substringAfterLast('/').any(Char::isLowerCase) }
        .map { id ->
            val offset = ZoneId.of(id).rules.getOffset(now).id.replace("Z", "+00:00")
            Zone(id, id.substringAfterLast('/').replace('_', ' '), "${id.substringBefore('/')} · UTC$offset")
        }
        .sortedBy { it.city }
}

@Composable
fun TimeZoneScreen(onBack: () -> Unit) {
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val zones = remember { timeZones() }
    val shown = zones.filter { it.id.replace('_', ' ').contains(query.trim(), ignoreCase = true) }

    fun choose(id: String) {
        SettingsRepository.update { it.copy(timeZone = id) }
        onBack()
    }

    Page(stringResource(R.string.time_zone), onBack) {
        item {
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                placeholder = { Text(stringResource(R.string.time_zone_search)) },
                singleLine = true,
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
        }
        if (query.isBlank()) {
            item {
                GroupRow(title = stringResource(R.string.time_system), onClick = { choose("") }) {
                    if (settings.timeZone.isEmpty()) Check()
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
        itemsIndexed(shown, key = { _, zone -> zone.id }) { index, zone ->
            GroupRow(
                title = zone.city,
                subtitle = zone.detail,
                shape = groupShape(index, shown.size),
                onClick = { choose(zone.id) },
            ) {
                if (settings.timeZone == zone.id) Check()
            }
        }
    }
}

@Composable
private fun Check() = Icon(
    painterResource(R.drawable.ic_check), stringResource(R.string.language_selected), tint = MaterialTheme.colorScheme.primary,
)
