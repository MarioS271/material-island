package net.marios271.material_island

import net.marios271.material_island.core.CardType
import net.marios271.material_island.core.ChargingItem
import net.marios271.material_island.core.EventItem
import net.marios271.material_island.core.EventType
import net.marios271.material_island.core.IslandUi
import net.marios271.material_island.core.MediaItem
import net.marios271.material_island.core.OverviewItem
import net.marios271.material_island.core.ProgressItem
import net.marios271.material_island.core.Tone
import net.marios271.material_island.core.Trailing
import net.marios271.material_island.core.orderOngoing
import net.marios271.material_island.core.resolveState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandStateTest {
    private val media = MediaItem("player", "Song", "Artist", null, null, true, 10_000, 1_000, 1f, 60_000, true, emptyList(), null)
    private val charging = ChargingItem(50, 4f, 30f, 1f, null)
    private val download = ProgressItem("download", "store", "Store", "File", "", 0.5f, null, null)
    private val event = EventItem(EventType.Wifi, 0, Trailing.Percent(1), Tone.Accent, 0)

    @Test
    fun `nothing to show`() {
        assertNull(resolveState(emptyList(), IslandUi()).item)
        assertFalse(resolveState(emptyList(), IslandUi(expanded = true)).expanded)
    }

    @Test
    fun `event covers ongoing activity`() {
        assertEquals(event, resolveState(listOf(media), IslandUi(transient = event)).item)
        assertEquals(media, resolveState(listOf(media), IslandUi()).item)
    }

    @Test
    fun `selected activity wins until it ends`() {
        val ui = IslandUi(selectedKey = "charging")
        assertEquals(charging, resolveState(listOf(media, charging), ui).item)
        assertEquals(media, resolveState(listOf(media), ui).item)
    }

    @Test
    fun `overview opens without activity`() {
        val state = resolveState(emptyList(), IslandUi(expanded = true, overview = true))
        assertEquals(OverviewItem, state.item)
        assertTrue(state.expanded)
    }

    @Test
    fun `order and disabled cards`() {
        assertEquals(listOf(media, download, charging), orderOngoing(media, listOf(download), charging, emptySet()))
        assertEquals(listOf(download, charging), orderOngoing(media, listOf(download), charging, setOf(CardType.Media)))
    }

    @Test
    fun `media position advances only while playing`() {
        assertEquals(15_000, media.currentPosition(now = 6_000))
        assertEquals(60_000, media.currentPosition(now = 600_000))
        assertEquals(10_000, media.copy(isPlaying = false).currentPosition(now = 6_000))
    }
}
