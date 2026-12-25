package net.marios271.material_island

import net.marios271.material_island.island.CutoutGeometry
import org.junit.Assert.assertEquals
import org.junit.Test

class CutoutGeometryTest {
    @Test
    fun `centered hole`() {
        assertEquals(CutoutGeometry(540f, 70f, 60f), CutoutGeometry.from(510f, 40f, 570f, 100f, 1080f, 2.6f))
    }

    @Test
    fun `hole reported together with the area above`() {
        assertEquals(CutoutGeometry(540f, 70f, 60f), CutoutGeometry.from(510f, 0f, 570f, 100f, 1080f, 2.6f))
    }

    @Test
    fun `missing cutout and wide notch use the top center`() {
        val fallback = CutoutGeometry(540f, 48f, 48f)
        assertEquals(fallback, CutoutGeometry.from(0f, 0f, 0f, 0f, 1080f, 2f))
        assertEquals(fallback, CutoutGeometry.from(240f, 0f, 840f, 90f, 1080f, 2f))
    }
}
