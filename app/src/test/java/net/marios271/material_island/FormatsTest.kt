package net.marios271.material_island

import net.marios271.material_island.core.DataUnit
import net.marios271.material_island.core.TemperatureUnit
import net.marios271.material_island.core.clockPattern
import net.marios271.material_island.core.formatSize
import net.marios271.material_island.core.formatTemperature
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class FormatsTest {
    @Test
    fun amPmOnlyAppearsOnTheTwelveHourClock() {
        assertEquals("HH:mm", clockPattern(is24Hours = true, seconds = false, amPm = true))
        assertEquals("h:mm:ss a", clockPattern(is24Hours = false, seconds = true, amPm = true))
        assertEquals("h:mm", clockPattern(is24Hours = false, seconds = false, amPm = false))
    }

    @Test
    fun unitsAreConverted() {
        assertEquals("86.0 °F", formatTemperature(30f, TemperatureUnit.Fahrenheit, Locale.US))
        assertEquals("1.5 GB", formatSize(1_500_000_000, DataUnit.Decimal, Locale.US))
        assertEquals("50 GiB", formatSize(50L shl 30, DataUnit.Binary, Locale.US))
        assertEquals("500 MB", formatSize(500_000_000, DataUnit.Decimal, Locale.US))
    }
}
