package net.marios271.material_island.core

import androidx.annotation.StringRes
import net.marios271.material_island.R
import java.util.Locale

enum class TimeFormat(@StringRes val label: Int) {
    System(R.string.time_system),
    Hours24(R.string.time_24),
    Hours12(R.string.time_12),
}

enum class TemperatureUnit(@StringRes val label: Int) {
    Celsius(R.string.celsius),
    Fahrenheit(R.string.fahrenheit),
}

/** How sizes of memory and storage are counted. */
enum class DataUnit(@StringRes val label: Int, val base: Double) {
    Decimal(R.string.data_decimal, 1000.0),
    Binary(R.string.data_binary, 1024.0),
}

fun clockPattern(is24Hours: Boolean, seconds: Boolean, amPm: Boolean): String {
    val time = (if (is24Hours) "HH:mm" else "h:mm") + if (seconds) ":ss" else ""
    return if (!is24Hours && amPm) "$time a" else time
}

fun formatTemperature(celsius: Float, unit: TemperatureUnit, locale: Locale): String = when (unit) {
    TemperatureUnit.Celsius -> String.format(locale, "%.1f °C", celsius)
    TemperatureUnit.Fahrenheit -> String.format(locale, "%.1f °F", celsius * 9 / 5 + 32)
}

fun formatSize(bytes: Long, unit: DataUnit, locale: Locale): String {
    val giga = bytes / (unit.base * unit.base * unit.base)
    val isSmall = giga < 1
    val value = if (isSmall) giga * unit.base else giga
    val prefix = if (isSmall) "M" else "G"
    val name = if (unit == DataUnit.Binary) "${prefix}iB" else "${prefix}B"
    return String.format(locale, if (value < 10) "%.1f %s" else "%.0f %s", value, name)
}
