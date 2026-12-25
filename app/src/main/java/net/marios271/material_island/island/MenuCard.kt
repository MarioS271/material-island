package net.marios271.material_island.island

import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.BudsRepository
import net.marios271.material_island.core.formatSize
import net.marios271.material_island.core.clockPattern
import net.marios271.material_island.core.menuGap
import net.marios271.material_island.core.block
import net.marios271.material_island.core.TimeFormat
import net.marios271.material_island.core.DataUnit
import java.util.TimeZone
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import android.app.ActivityManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import net.marios271.material_island.R
import net.marios271.material_island.core.IslandSettings
import net.marios271.material_island.core.MenuElement
import net.marios271.material_island.core.SettingsRepository
import net.marios271.material_island.core.Tile
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun MenuCard(accent: Color, padding: PaddingValues, actions: IslandActions) {
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    // Changes of the system state have no common callback, so the menu reads them again regularly.
    var tick by remember { mutableIntStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(150)
            now = System.currentTimeMillis()
            tick++
        }
    }
    val controls = actions.controls
    val scroll = rememberScrollState()
    val maxHeight = (LocalConfiguration.current.screenHeightDp - 80).coerceAtMost(660).dp
    val nextAlarm = remember(tick) { controls.nextAlarm() }
    val buds by BudsRepository.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { actions.refreshBuds() }
    // Elements without content must not leave their spacing behind.
    val elements = settings.menuElements.filter {
        (it != MenuElement.NextAlarm || nextAlarm != null) && (it != MenuElement.Tiles || settings.tiles.isNotEmpty()) &&
            (it != MenuElement.Buds || buds != null)
    }
    Column(
        Modifier.fillMaxWidth().heightIn(max = maxHeight).verticalScroll(scroll, enabled = scroll.maxValue > 0).padding(padding),
    ) {
        elements.forEachIndexed { index, element ->
            if (index > 0) Spacer(Modifier.height(menuGap(elements[index - 1].block, element.block).dp))
            key(element) { when (element) {
                MenuElement.Clock -> Clock(now, accent, settings)
                MenuElement.Date -> {
                    val locale = LocalConfiguration.current.locales[0]
                    val pattern = DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
                    Info(SimpleDateFormat(pattern, locale).apply { timeZone = settings.zone() }.format(Date(now)))
                }
                MenuElement.Battery -> Battery(tick)
                // Alarms ring in the time zone of the phone, whichever one the clock shows.
                MenuElement.NextAlarm -> nextAlarm?.let {
                    val locale = LocalConfiguration.current.locales[0]
                    val pattern = clockPattern(uses24Hours(settings), seconds = false, settings.showAmPm)
                    val day = SimpleDateFormat("EEE", locale).format(Date(it))
                    Info(stringResource(R.string.menu_alarm_at, day, SimpleDateFormat(pattern, locale).format(Date(it))))
                }
                MenuElement.Brightness ->
                    if (controls.canWriteSettings()) {
                        MenuSlider(
                            R.drawable.ic_brightness, R.string.menu_brightness, accent, tick,
                            controls::brightness, controls::setBrightness, controls::endBrightnessPreview,
                        )
                    } else {
                        TextButton(onClick = controls::requestWriteSettings) {
                            Text(stringResource(R.string.menu_brightness_allow), color = accent)
                        }
                    }
                MenuElement.MediaVolume -> VolumeSlider(MenuElement.MediaVolume, AudioManager.STREAM_MUSIC, accent, tick, controls)
                MenuElement.RingVolume -> VolumeSlider(MenuElement.RingVolume, AudioManager.STREAM_RING, accent, tick, controls)
                MenuElement.AlarmVolume -> VolumeSlider(MenuElement.AlarmVolume, AudioManager.STREAM_ALARM, accent, tick, controls)
                MenuElement.Tiles -> Tiles(settings, accent, tick, controls) { tick++ }
                MenuElement.System -> SystemInfo(tick, settings.dataUnit)
                MenuElement.Buds -> buds?.let { item ->
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp)).clickable { IslandController.openBuds(item) }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        BudsSummary(item)
                    }
                }
            } }
        }
    }
}

@Composable
private fun uses24Hours(settings: IslandSettings): Boolean = when (settings.timeFormat) {
    TimeFormat.System -> DateFormat.is24HourFormat(LocalContext.current)
    TimeFormat.Hours24 -> true
    TimeFormat.Hours12 -> false
}

private fun IslandSettings.zone(): TimeZone =
    if (timeZone.isEmpty()) TimeZone.getDefault() else TimeZone.getTimeZone(timeZone)

@Composable
private fun Clock(now: Long, accent: Color, settings: IslandSettings) {
    val pattern = clockPattern(uses24Hours(settings), settings.menuSeconds, settings.showAmPm)
    val format = SimpleDateFormat(pattern, LocalConfiguration.current.locales[0]).apply { timeZone = settings.zone() }
    Text(format.format(Date(now)), color = accent, style = MaterialTheme.typography.displayMediumEmphasized, maxLines = 1)
}

@Composable
private fun Info(text: String) =
    Text(text, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.titleSmall)

@Composable
private fun Battery(tick: Int) {
    val context = LocalContext.current
    val battery = remember { context.getSystemService(BatteryManager::class.java) }
    val level = remember(tick) { battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) }
    val charging = remember(tick) { battery.isCharging }
    Info(stringResource(if (charging) R.string.menu_battery_charging else R.string.menu_battery_level, level))
}

@Composable
private fun SystemInfo(tick: Int, unit: DataUnit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val text = remember(tick / 30, unit, locale) {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        val storage = StatFs(Environment.getDataDirectory().path).availableBytes
        formatSize(memory.availMem, unit, locale) to formatSize(storage, unit, locale)
    }
    Info(stringResource(R.string.menu_system_text, text.first, text.second))
}

@Composable
private fun VolumeSlider(element: MenuElement, stream: Int, accent: Color, tick: Int, controls: TileControls) =
    MenuSlider(element.icon, element.label, accent, tick, { controls.volume(stream) }, { controls.setVolume(stream, it) })

@Composable
private fun MenuSlider(
    icon: Int,
    label: Int,
    accent: Color,
    tick: Int,
    read: () -> Float,
    write: (Float) -> Unit,
    onFinished: () -> Unit = {},
) {
    // The system applies and reports values with a delay. Showing its value right away would make the
    // thumb jump, so the chosen one stays until the system has had time to catch up.
    var chosen by remember { mutableFloatStateOf(-1f) }
    var releasedAt by remember { mutableLongStateOf(0L) }
    val actual = remember(tick) { read() }
    if (releasedAt != 0L && System.currentTimeMillis() - releasedAt > 1_500) {
        chosen = -1f
        releasedAt = 0L
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TintedIcon(icon, accent, 22.dp, stringResource(label))
        Slider(
            value = if (chosen >= 0) chosen else actual,
            onValueChange = {
                chosen = it
                releasedAt = 0L
                write(it)
            },
            onValueChangeFinished = {
                releasedAt = System.currentTimeMillis()
                onFinished()
            },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Tiles(settings: IslandSettings, accent: Color, tick: Int, controls: TileControls, refresh: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        settings.tiles.chunked(settings.tileColumns).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { tile -> Box(Modifier.weight(1f), Alignment.TopCenter) { TileButton(tile, settings, accent, tick, controls, refresh) } }
                repeat(settings.tileColumns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TileButton(
    tile: Tile,
    settings: IslandSettings,
    accent: Color,
    tick: Int,
    controls: TileControls,
    refresh: () -> Unit,
) {
    val state = remember(tile, tick) { controls.state(tile) }
    val active = state.active == true
    val content = if (active) Color.Black else accent
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(52.dp).clip(if (active) RoundedCornerShape(18.dp) else CircleShape)
                .background(if (active) accent else accent.copy(alpha = 0.22f))
                .clickable {
                    controls.click(tile)
                    refresh()
                },
            Alignment.Center,
        ) {
            Box(
                Modifier.drawWithContent {
                    drawContent()
                    if (state.crossed) drawLine(content, Offset(0f, 0f), Offset(size.width, size.height), 2.dp.toPx(), StrokeCap.Round)
                },
            ) { TintedIcon(state.icon, content, 24.dp, stringResource(tile.label)) }
        }
        if (settings.tileLabels) {
            Text(
                tileText(tile, state), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
        }
    }
}

/** The label says which state a tile is in. */
@Composable
private fun tileText(tile: Tile, state: TileState): String {
    state.text?.let { return stringResource(it) }
    val name = stringResource(tile.label)
    return state.active?.let { stringResource(if (it) R.string.tile_on else R.string.tile_off, name) } ?: name
}
