package net.marios271.material_island

import net.marios271.material_island.core.Ringer
import net.marios271.material_island.core.RingerCycle
import net.marios271.material_island.core.moved
import org.junit.Assert.assertEquals
import org.junit.Test

class MenuTest {
    @Test
    fun ringerCyclesThroughSelectedModes() {
        assertEquals(Ringer.Silent, RingerCycle.SoundSilent.next(Ringer.Sound))
        assertEquals(Ringer.Sound, RingerCycle.SoundSilent.next(Ringer.Silent))
        assertEquals(Ringer.Sound, RingerCycle.SoundSilent.next(Ringer.Vibrate))
        assertEquals(Ringer.Sound, RingerCycle.All.next(Ringer.Silent))
    }

    @Test
    fun movingStaysInsideTheList() {
        assertEquals(listOf(2, 1, 3), listOf(1, 2, 3).moved(2, -1))
        assertEquals(listOf(1, 2, 3), listOf(1, 2, 3).moved(1, -1))
        assertEquals(listOf(1, 2, 3), listOf(1, 2, 3).moved(3, 1))
    }
}
