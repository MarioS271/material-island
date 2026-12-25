package net.marios271.material_island.core

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import net.marios271.material_island.R

/** Short status events that appear in the capsule for a few seconds. */
enum class EventType(@StringRes val label: Int, @StringRes val description: Int, @DrawableRes val icon: Int) {
    Charging(R.string.event_charging, R.string.event_charging_desc, R.drawable.ic_bolt),
    LowBattery(R.string.event_low_battery, R.string.event_low_battery_desc, R.drawable.ic_battery_alert),
    Bluetooth(R.string.event_bluetooth, R.string.event_bluetooth_desc, R.drawable.ic_bluetooth),
    Headphones(R.string.event_headphones, R.string.event_headphones_desc, R.drawable.ic_headphones),
    Wifi(R.string.event_wifi, R.string.event_wifi_desc, R.drawable.ic_wifi),
    Ringer(R.string.event_ringer, R.string.event_ringer_desc, R.drawable.ic_vibration),
    Dnd(R.string.event_dnd, R.string.event_dnd_desc, R.drawable.ic_do_not_disturb_on),
    Flashlight(R.string.event_flashlight, R.string.event_flashlight_desc, R.drawable.ic_flashlight_on),
    Volume(R.string.event_volume, R.string.event_volume_desc, R.drawable.ic_volume_up),
}

/** The order of activities if the user has not chosen another one, most important first. */
val DefaultPriority
    get() = listOf(CardType.Timer, CardType.Media, CardType.Progress, CardType.Recording, CardType.Charging)

/** Ongoing activities that stay in the capsule and can be expanded into a card. */
enum class CardType(@StringRes val label: Int, @StringRes val description: Int, @DrawableRes val icon: Int) {
    Media(R.string.card_media, R.string.card_media_desc, R.drawable.ic_play_arrow),
    Progress(R.string.card_progress, R.string.card_progress_desc, R.drawable.ic_download),
    Charging(R.string.card_charging, R.string.card_charging_desc, R.drawable.ic_bolt),
    Timer(R.string.card_timer, R.string.card_timer_desc, R.drawable.ic_timer),
    Recording(R.string.card_recording, R.string.card_recording_desc, R.drawable.ic_screenshot_region),
}
