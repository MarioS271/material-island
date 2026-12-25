package net.marios271.material_island

import net.marios271.material_island.core.keptSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriorityTest {
    @Test
    fun moreImportantActivityReplacesTheChosenOne() {
        assertNull(keptSelection("charging", listOf("charging"), listOf("timer", "charging")))
    }

    @Test
    fun choiceStaysWhileNothingMoreImportantStarts() {
        val both = listOf("timer", "charging")
        assertEquals("charging", keptSelection("charging", both, both))
        assertEquals("timer", keptSelection("timer", listOf("timer"), both))
    }

    @Test
    fun choiceEndsWithItsActivity() {
        assertNull(keptSelection("charging", listOf("timer", "charging"), listOf("timer")))
    }
}
