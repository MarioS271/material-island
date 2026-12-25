package net.marios271.material_island

import net.marios271.material_island.core.BudPart
import net.marios271.material_island.core.BudsBattery
import net.marios271.material_island.core.readBudsBattery
import org.junit.Assert.assertEquals
import org.junit.Test

class BudsTest {
    private fun stream(hex: String) = hex.split(" ").map { it.toInt(16).toByte() }.toByteArray().inputStream()

    @Test
    fun batteryIsFoundAfterOtherMessages() {
        val battery = stream("03 01 00 03 f5 8d e7 07 10 00 00 03 03 00 03 e4 64 7f").readBudsBattery()
        assertEquals(BudsBattery(BudPart(100, true), BudPart(100, false), BudPart(null, false)), battery)
    }

    @Test
    fun caseKeepsItsLastKnownLevel() {
        val before = BudsBattery(BudPart(80, false), BudPart(70, false), BudPart(60, true))
        val now = BudsBattery(BudPart(79, false), BudPart(69, false), BudPart(null, false))
        assertEquals(BudPart(60, false), now.keepingCase(before).case)
        assertEquals(69, now.lowest)
    }
}
