package net.marios271.material_island.island

import net.marios271.material_island.core.BudsItem
import net.marios271.material_island.core.LiveItem
import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import net.marios271.material_island.MainActivity
import net.marios271.material_island.core.ChargingItem
import net.marios271.material_island.core.EventItem
import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.IslandItem
import net.marios271.material_island.core.MediaItem
import net.marios271.material_island.core.NotificationAction
import net.marios271.material_island.core.OverviewItem
import net.marios271.material_island.core.ProgressItem
import net.marios271.material_island.monitor.SystemMonitor

/** Everything the user can trigger from the island. */
class IslandActions(private val service: AccessibilityService, private val monitor: SystemMonitor) {

    val controls = TileControls(service, monitor)

    fun refreshBuds() = monitor.buds.refresh()

    fun nextTrack() {
        transport()?.skipToNext()
    }

    fun previousTrack() {
        transport()?.skipToPrevious()
    }

    fun playPause() {
        val media = IslandController.currentMedia ?: return
        if (media.isPlaying) transport()?.pause() else transport()?.play()
    }

    fun seekTo(positionMs: Long) {
        transport()?.seekTo(positionMs)
    }

    fun customMediaAction(id: String) {
        transport()?.sendCustomAction(id, null)
    }

    fun open(item: IslandItem?) {
        IslandController.collapse()
        when (item) {
            is ProgressItem -> if (item.contentIntent != null) send(item.contentIntent) else launch(item.packageName)
            is LiveItem -> if (item.contentIntent != null) send(item.contentIntent) else launch(item.packageName)
            is MediaItem -> item.controller?.sessionActivity?.let(::send) ?: launch(item.packageName)
            is ChargingItem -> start(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
            is EventItem -> start(Intent(Settings.ACTION_SETTINGS))
            is BudsItem -> start(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            OverviewItem, null -> start(Intent(service, MainActivity::class.java))
        }
    }

    fun run(action: NotificationAction) {
        val intent = action.intent ?: return
        send(intent)
        // The card stays open, unless it would cover what the button opens.
        if (intent.isActivity) IslandController.collapse() else IslandController.holdOpen()
    }

    private fun transport() = IslandController.currentMedia?.controller?.transportControls

    private fun launch(packageName: String) {
        service.packageManager.getLaunchIntentForPackage(packageName)?.let(::start)
    }

    private fun start(intent: Intent) {
        runCatching { service.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun send(intent: PendingIntent) {
        val options = ActivityOptions.makeBasic()
        // The tap happened in our window, so the target may open its activity on our behalf.
        when {
            Build.VERSION.SDK_INT >= 36 -> options.setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS,
            )
            Build.VERSION.SDK_INT >= 34 -> @Suppress("DEPRECATION") options.setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
            )
        }
        runCatching { intent.send(service, 0, null, null, null, null, options.toBundle()) }
    }
}
