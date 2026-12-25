package net.marios271.material_island.service

import android.view.accessibility.AccessibilityWindowInfo
import android.view.WindowManager
import android.graphics.Rect
import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import net.marios271.material_island.island.IslandActions
import net.marios271.material_island.island.IslandOverlay
import net.marios271.material_island.monitor.SystemMonitor

/**
 * Hosts the overlay window. An accessibility service is the only app component that may draw
 * above the status bar. It only looks at the position and size of system windows, to notice when
 * the notification shade is open.
 */
class IslandAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var overlay: IslandOverlay? = null
    private var monitor: SystemMonitor? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            overlay?.setScreenOn(intent.action != Intent.ACTION_SCREEN_OFF)
        }
    }

    override fun onServiceConnected() {
        release()
        val monitor = SystemMonitor(this, scope).also { it.start() }
        this.monitor = monitor
        overlay = IslandOverlay(this, IslandActions(this, monitor)).also { it.show() }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        overlay?.setScreenOn(getSystemService(PowerManager::class.java).isInteractive)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlay?.onConfigurationChanged()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val screenHeight = getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds.height()
        val bounds = Rect()
        // The shade window is as small as the status bar until it gets pulled down.
        overlay?.setShadeOpen(
            windows.any {
                it.getBoundsInScreen(bounds)
                it.type == AccessibilityWindowInfo.TYPE_SYSTEM && bounds.top <= 0 && bounds.height() > screenHeight / 2
            },
        )
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        release()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        release()
        scope.cancel()
        super.onDestroy()
    }

    private fun release() {
        if (overlay == null) return
        unregisterReceiver(screenReceiver)
        overlay?.remove()
        overlay = null
        monitor?.stop()
        monitor = null
    }
}
