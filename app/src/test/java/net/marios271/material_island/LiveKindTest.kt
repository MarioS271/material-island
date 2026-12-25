package net.marios271.material_island

import net.marios271.material_island.core.LiveKind
import net.marios271.material_island.core.liveKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveKindTest {
    @Test
    fun detectsScreenRecordingOnlyWithStopButton() {
        assertEquals(LiveKind.Recording, liveKind("com.android.systemui", "screen_record", null, true, false, false, true))
        assertNull(liveKind("com.android.systemui", "screen_record", null, true, false, false, false))
    }

    @Test
    fun detectsTimers() {
        assertEquals(LiveKind.Timer, liveKind("com.google.android.deskclock", "Timers", null, true, false, false, true))
        assertEquals(LiveKind.Timer, liveKind("some.app", "x", null, true, true, true, false))
    }

    @Test
    fun ignoresCallsAndOtherNotifications() {
        assertNull(liveKind("some.app", "x", "call", true, false, true, true))
        assertNull(liveKind("some.app", "x", null, true, false, true, true))
        assertNull(liveKind("com.google.android.deskclock", "Timers", null, false, false, false, true))
    }
}
