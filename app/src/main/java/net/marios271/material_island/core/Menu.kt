package net.marios271.material_island.core

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import net.marios271.material_island.R

/** Building blocks of the menu that opens on a tap at the camera. */
enum class MenuElement(@StringRes val label: Int, @DrawableRes val icon: Int) {
    Clock(R.string.menu_clock, R.drawable.ic_history),
    Date(R.string.menu_date, R.drawable.ic_history),
    Battery(R.string.menu_battery, R.drawable.ic_bolt),
    NextAlarm(R.string.menu_alarm, R.drawable.ic_timer),
    Brightness(R.string.menu_brightness, R.drawable.ic_brightness),
    MediaVolume(R.string.menu_media_volume, R.drawable.ic_music_note),
    RingVolume(R.string.menu_ring_volume, R.drawable.ic_notifications),
    AlarmVolume(R.string.menu_alarm_volume, R.drawable.ic_timer),
    Tiles(R.string.menu_tiles, R.drawable.ic_grid),
    System(R.string.menu_system, R.drawable.ic_settings),
    Buds(R.string.menu_buds, R.drawable.ic_headphones),
}

/** What an element of the menu looks like. Decides the space to its neighbours. */
enum class Block { Text, Slider, Tiles }

val MenuElement.block: Block
    get() = when (this) {
        MenuElement.Brightness, MenuElement.MediaVolume, MenuElement.RingVolume, MenuElement.AlarmVolume -> Block.Slider
        MenuElement.Tiles, MenuElement.Buds -> Block.Tiles
        else -> Block.Text
    }

/**
 * Space in dp between two neighbouring elements. Sliders and text bring different amounts of empty
 * space of their own, so each pairing has its own value to look evenly spaced.
 */
fun menuGap(above: Block, below: Block): Int {
    val pair = setOf(above, below)
    return when {
        pair == setOf(Block.Text) -> 6
        pair == setOf(Block.Slider) -> 4
        pair == setOf(Block.Text, Block.Slider) -> 12
        else -> 16
    }
}

enum class Tile(@StringRes val label: Int, @DrawableRes val icon: Int) {
    Wifi(R.string.tile_wifi, R.drawable.ic_wifi),
    Bluetooth(R.string.tile_bluetooth, R.drawable.ic_bluetooth),
    Ringer(R.string.tile_ringer, R.drawable.ic_notifications),
    Dnd(R.string.tile_dnd, R.drawable.ic_do_not_disturb_on),
    Flashlight(R.string.tile_flashlight, R.drawable.ic_flashlight_on),
    Lock(R.string.tile_lock, R.drawable.ic_lock),
    Rotation(R.string.tile_rotation, R.drawable.ic_rotate),
    AutoBrightness(R.string.tile_auto_brightness, R.drawable.ic_brightness),
    MobileData(R.string.tile_data, R.drawable.ic_data),
    Airplane(R.string.tile_airplane, R.drawable.ic_airplane),
    Location(R.string.tile_location, R.drawable.ic_location),
    Nfc(R.string.tile_nfc, R.drawable.ic_nfc),
    BatterySaver(R.string.tile_saver, R.drawable.ic_battery_alert),
    DarkMode(R.string.tile_dark, R.drawable.ic_dark_mode),
    Screenshot(R.string.tile_screenshot, R.drawable.ic_screenshot_region),
    PowerMenu(R.string.tile_power, R.drawable.ic_power),
    Notifications(R.string.tile_notifications, R.drawable.ic_notifications),
    QuickSettings(R.string.tile_quick_settings, R.drawable.ic_tune),
    Recents(R.string.tile_recents, R.drawable.ic_history),
    Camera(R.string.tile_camera, R.drawable.ic_camera),
    Calculator(R.string.tile_calculator, R.drawable.ic_calculator),
    Timer(R.string.tile_timer, R.drawable.ic_timer),
    Settings(R.string.tile_settings, R.drawable.ic_settings),
    IslandSettings(R.string.tile_island, R.drawable.ic_home),
}

enum class Ringer { Sound, Vibrate, Silent }

/** Which ringer modes the ringer tile steps through. */
enum class RingerCycle(@StringRes val label: Int, val modes: List<Ringer>) {
    SoundVibrate(R.string.cycle_sound_vibrate, listOf(Ringer.Sound, Ringer.Vibrate)),
    SoundSilent(R.string.cycle_sound_silent, listOf(Ringer.Sound, Ringer.Silent)),
    VibrateSilent(R.string.cycle_vibrate_silent, listOf(Ringer.Vibrate, Ringer.Silent)),
    All(R.string.cycle_all, Ringer.entries);

    /** A mode outside of the cycle leads to its first entry. */
    fun next(current: Ringer): Ringer = modes[(modes.indexOf(current) + 1) % modes.size]
}

enum class DndLevel(@StringRes val label: Int) {
    Priority(R.string.dnd_priority),
    Alarms(R.string.dnd_alarms),
    Silence(R.string.dnd_silence),
}

/** Moves [element] by [offset] places, staying inside the list. */
fun <T> List<T>.moved(element: T, offset: Int): List<T> {
    val from = indexOf(element)
    if (from < 0) return this
    return toMutableList().apply {
        removeAt(from)
        add((from + offset).coerceIn(0, size), element)
    }
}
