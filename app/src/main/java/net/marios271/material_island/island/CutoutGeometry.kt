package net.marios271.material_island.island

import android.content.Context
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.WindowManager

/** Where the front camera sits, in pixels of the current screen orientation. */
data class CutoutGeometry(val centerX: Float, val centerY: Float, val diameter: Float) {
    companion object {
        /**
         * [left] to [bottom] describe the cutout as reported by the system. Cutouts that are not a
         * centered or cornered hole at the top edge fall back to a virtual camera in the top center.
         */
        fun from(left: Float, top: Float, right: Float, bottom: Float, screenWidth: Float, density: Float): CutoutGeometry {
            val width = right - left
            val height = bottom - top
            val isTopHole = width > 0 && height > 0 && width < screenWidth * 0.3f && bottom < 80 * density
            if (!isTopHole) return CutoutGeometry(screenWidth / 2, 24 * density, 24 * density)
            // Some devices report the hole together with the area above it. The camera is at the bottom.
            val diameter = minOf(width, height)
            return CutoutGeometry((left + right) / 2, bottom - diameter / 2, diameter)
        }

        fun read(context: Context): CutoutGeometry {
            val density = context.resources.displayMetrics.density
            val screenWidth = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds.width().toFloat()
            val cutout = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)?.cutout
            val bounds = RectF()
            cutout?.cutoutPath?.computeBounds(bounds, true)
            val path = from(bounds.left, bounds.top, bounds.right, bounds.bottom, screenWidth, density)
            val rect = cutout?.boundingRectTop ?: return path
            val isPathUsable = !bounds.isEmpty && bounds.width() < screenWidth * 0.3f && bounds.bottom < 80 * density
            return if (isPathUsable) path
            else from(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat(), screenWidth, density)
        }
    }
}
