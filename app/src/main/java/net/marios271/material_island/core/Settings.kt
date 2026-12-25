package net.marios271.material_island.core

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class IslandSettings(
    val enabled: Boolean = true,
    // Behaviour
    val alwaysVisible: Boolean = false,
    val hideInLandscape: Boolean = true,
    val hideInFullscreen: Boolean = true,
    val showOnLockscreen: Boolean = true,
    val haptics: Boolean = true,
    val eventSeconds: Int = 3,
    val disabledEvents: Set<EventType> = setOf(EventType.Volume),
    val disabledCards: Set<CardType> = emptySet(),
    val priority: List<CardType> = DefaultPriority,
    /** Whether a card with the battery of the earbuds opens when they connect. */
    val budsCard: Boolean = true,
    val budsColor: BudsColor = BudsColor.Coral,
    // Units and time
    val timeFormat: TimeFormat = TimeFormat.System,
    val showAmPm: Boolean = true,
    /** Zone id for the clock and date of the menu, empty for the one of the phone. */
    val timeZone: String = "",
    val temperatureUnit: TemperatureUnit = TemperatureUnit.Celsius,
    val dataUnit: DataUnit = DataUnit.Decimal,
    // Tap menu
    val menuElements: List<MenuElement> = listOf(
        MenuElement.Clock, MenuElement.Date, MenuElement.Battery, MenuElement.Buds,
        MenuElement.Brightness, MenuElement.MediaVolume, MenuElement.Tiles,
    ),
    val tiles: List<Tile> = listOf(
        Tile.Wifi, Tile.Bluetooth, Tile.Ringer, Tile.Flashlight,
        Tile.Dnd, Tile.Rotation, Tile.Screenshot, Tile.Lock,
    ),
    val tileColumns: Int = 4,
    val tileLabels: Boolean = true,
    val menuSeconds: Boolean = false,
    val ringerCycle: RingerCycle = RingerCycle.SoundVibrate,
    val dndLevel: DndLevel = DndLevel.Priority,
    // Look. All sizes are in dp and relative to the detected camera cutout.
    val widthAdjust: Float = 0f,
    val heightAdjust: Float = 0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val opacity: Float = 1f,
    val borderWidth: Float = 0f,
    val cornerRadius: Float = 40f,
    val contentColors: Boolean = false,
)

object SettingsRepository {
    private val Context.store by preferencesDataStore("island")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val writeLock = Mutex()
    private lateinit var context: Context

    private val _settings = MutableStateFlow(IslandSettings())
    val settings: StateFlow<IslandSettings> = _settings.asStateFlow()

    fun init(appContext: Context) {
        context = appContext
        scope.launch {
            // Only the initial load comes from disk. After that, memory is the source of truth,
            // so that dragging a slider never gets overwritten by an older write.
            var loaded = false
            appContext.store.data.catch { emit(emptyPreferences()) }.map(::read).collect {
                if (!loaded) {
                    loaded = true
                    _settings.value = it
                }
            }
        }
    }

    fun update(transform: (IslandSettings) -> IslandSettings) {
        _settings.value = transform(_settings.value)
        scope.launch {
            writeLock.withLock {
                val latest = _settings.value
                context.store.edit { prefs ->
                    prefs[ENABLED] = latest.enabled
                    prefs[ALWAYS_VISIBLE] = latest.alwaysVisible
                    prefs[HIDE_LANDSCAPE] = latest.hideInLandscape
                    prefs[HIDE_FULLSCREEN] = latest.hideInFullscreen
                    prefs[LOCKSCREEN] = latest.showOnLockscreen
                    prefs[HAPTICS] = latest.haptics
                    prefs[EVENT_SECONDS] = latest.eventSeconds
                    prefs[DISABLED_EVENTS] = latest.disabledEvents.map { it.name }.toSet()
                    prefs[DISABLED_CARDS] = latest.disabledCards.map { it.name }.toSet()
                    prefs[PRIORITY] = latest.priority.joinToString(",") { it.name }
                    prefs[BUDS_CARD] = latest.budsCard
                    prefs[BUDS_COLOR] = latest.budsColor.name
                    prefs[TIME_FORMAT] = latest.timeFormat.name
                    prefs[AM_PM] = latest.showAmPm
                    prefs[TIME_ZONE] = latest.timeZone
                    prefs[TEMPERATURE_UNIT] = latest.temperatureUnit.name
                    prefs[DATA_UNIT] = latest.dataUnit.name
                    prefs[MENU_ELEMENTS] = latest.menuElements.joinToString(",") { it.name }
                    prefs[TILES] = latest.tiles.joinToString(",") { it.name }
                    prefs[TILE_COLUMNS] = latest.tileColumns
                    prefs[TILE_LABELS] = latest.tileLabels
                    prefs[MENU_SECONDS] = latest.menuSeconds
                    prefs[RINGER_CYCLE] = latest.ringerCycle.name
                    prefs[DND_LEVEL] = latest.dndLevel.name
                    prefs[WIDTH] = latest.widthAdjust
                    prefs[HEIGHT] = latest.heightAdjust
                    prefs[OFFSET_X] = latest.offsetX
                    prefs[OFFSET_Y] = latest.offsetY
                    prefs[OPACITY] = latest.opacity
                    prefs[BORDER] = latest.borderWidth
                    prefs[CORNER] = latest.cornerRadius
                    prefs[CONTENT_COLORS] = latest.contentColors
                }
            }
        }
    }

    private fun read(p: Preferences): IslandSettings {
        val d = IslandSettings()
        return IslandSettings(
            enabled = p[ENABLED] ?: d.enabled,
            alwaysVisible = p[ALWAYS_VISIBLE] ?: d.alwaysVisible,
            hideInLandscape = p[HIDE_LANDSCAPE] ?: d.hideInLandscape,
            hideInFullscreen = p[HIDE_FULLSCREEN] ?: d.hideInFullscreen,
            showOnLockscreen = p[LOCKSCREEN] ?: d.showOnLockscreen,
            haptics = p[HAPTICS] ?: d.haptics,
            eventSeconds = p[EVENT_SECONDS] ?: d.eventSeconds,
            disabledEvents = p[DISABLED_EVENTS]?.let { names -> EventType.entries.filter { it.name in names }.toSet() }
                ?: d.disabledEvents,
            disabledCards = p[DISABLED_CARDS]?.let { names -> CardType.entries.filter { it.name in names }.toSet() }
                ?: d.disabledCards,
            priority = (p[PRIORITY] ?: p[SAVED_PRIORITY]?.takeIf { it != SAVED_DEFAULT_PRIORITY })
                ?.split(",")?.mapNotNull { name -> CardType.entries.find { it.name == name } }
                ?.let { it + (d.priority - it.toSet()) } ?: d.priority,
            budsCard = p[BUDS_CARD] ?: d.budsCard,
            budsColor = BudsColor.entries.find { it.name == p[BUDS_COLOR] } ?: d.budsColor,
            timeFormat = TimeFormat.entries.find { it.name == p[TIME_FORMAT] } ?: d.timeFormat,
            showAmPm = p[AM_PM] ?: d.showAmPm,
            timeZone = p[TIME_ZONE] ?: d.timeZone,
            temperatureUnit = TemperatureUnit.entries.find { it.name == p[TEMPERATURE_UNIT] } ?: d.temperatureUnit,
            dataUnit = DataUnit.entries.find { it.name == p[DATA_UNIT] } ?: d.dataUnit,
            menuElements = p[MENU_ELEMENTS]?.elements()
                ?: p[SAVED_MENU_ELEMENTS]?.elements()?.withBuds()
                ?: d.menuElements,
            tiles = p[TILES]?.split(",")?.mapNotNull { name -> Tile.entries.find { it.name == name } } ?: d.tiles,
            tileColumns = p[TILE_COLUMNS] ?: d.tileColumns,
            tileLabels = p[TILE_LABELS] ?: d.tileLabels,
            menuSeconds = p[MENU_SECONDS] ?: d.menuSeconds,
            ringerCycle = RingerCycle.entries.find { it.name == p[RINGER_CYCLE] } ?: d.ringerCycle,
            dndLevel = DndLevel.entries.find { it.name == p[DND_LEVEL] } ?: d.dndLevel,
            widthAdjust = p[WIDTH] ?: d.widthAdjust,
            heightAdjust = p[HEIGHT] ?: d.heightAdjust,
            offsetX = p[OFFSET_X] ?: d.offsetX,
            offsetY = p[OFFSET_Y] ?: d.offsetY,
            opacity = p[OPACITY] ?: d.opacity,
            borderWidth = p[BORDER] ?: d.borderWidth,
            cornerRadius = p[CORNER] ?: d.cornerRadius,
            contentColors = p[CONTENT_COLORS] ?: d.contentColors,
        )
    }

    private val ENABLED = booleanPreferencesKey("enabled")
    private val ALWAYS_VISIBLE = booleanPreferencesKey("always_visible")
    private val HIDE_LANDSCAPE = booleanPreferencesKey("hide_landscape")
    private val HIDE_FULLSCREEN = booleanPreferencesKey("hide_fullscreen")
    private val LOCKSCREEN = booleanPreferencesKey("lockscreen")
    private val HAPTICS = booleanPreferencesKey("haptics")
    private val EVENT_SECONDS = intPreferencesKey("event_seconds")
    private val DISABLED_EVENTS = stringSetPreferencesKey("disabled_events")
    private val DISABLED_CARDS = stringSetPreferencesKey("disabled_cards")
    private fun String.elements() = split(",").mapNotNull { name -> MenuElement.entries.find { it.name == name } }

    /** The earbuds go above the first control, or to the end if there is none. */
    private fun List<MenuElement>.withBuds(): List<MenuElement> {
        val index = indexOfFirst { it.block != Block.Text }.takeIf { it >= 0 } ?: size
        return take(index) + MenuElement.Buds + drop(index)
    }

    private val TIME_FORMAT = stringPreferencesKey("time_format")
    private val AM_PM = booleanPreferencesKey("am_pm")
    private val TIME_ZONE = stringPreferencesKey("time_zone")
    private val TEMPERATURE_UNIT = stringPreferencesKey("temperature_unit")
    private val DATA_UNIT = stringPreferencesKey("data_unit")
    private val MENU_ELEMENTS = stringPreferencesKey("menu")

    // A list saved under this key cannot contain the earbuds, so they are added to it.
    private val SAVED_MENU_ELEMENTS = stringPreferencesKey("menu_elements")
    private val BUDS_CARD = booleanPreferencesKey("buds_card")
    private val BUDS_COLOR = stringPreferencesKey("buds_color")
    private val TILES = stringPreferencesKey("tiles")
    private val TILE_COLUMNS = intPreferencesKey("tile_columns")
    private val TILE_LABELS = booleanPreferencesKey("tile_labels")
    private val MENU_SECONDS = booleanPreferencesKey("menu_seconds")
    private val RINGER_CYCLE = stringPreferencesKey("ringer_cycle")
    private val DND_LEVEL = stringPreferencesKey("dnd_level")
    private val PRIORITY = stringPreferencesKey("priority_order")

    // Saving writes every setting, so this key usually holds a default rather than a choice of the
    // user. It only counts if it differs from that default.
    private val SAVED_PRIORITY = stringPreferencesKey("priority")
    private const val SAVED_DEFAULT_PRIORITY = "Recording,Timer,Media,Progress,Charging"
    private val WIDTH = floatPreferencesKey("width")
    private val HEIGHT = floatPreferencesKey("height")
    private val OFFSET_X = floatPreferencesKey("offset_x")
    private val OFFSET_Y = floatPreferencesKey("offset_y")
    private val OPACITY = floatPreferencesKey("opacity")
    private val BORDER = floatPreferencesKey("border")
    private val CORNER = floatPreferencesKey("corner")
    private val CONTENT_COLORS = booleanPreferencesKey("content_colors")
}
