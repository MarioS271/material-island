package net.marios271.material_island.service

import net.marios271.material_island.core.localized
import net.marios271.material_island.core.liveKind
import net.marios271.material_island.core.LiveKind
import net.marios271.material_island.core.LiveItem
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import net.marios271.material_island.R
import net.marios271.material_island.core.EventItem
import net.marios271.material_island.core.EventType
import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.NotificationAction
import net.marios271.material_island.core.ProgressItem
import net.marios271.material_island.core.Tone
import net.marios271.material_island.core.Trailing
import net.marios271.material_island.core.toImage
import net.marios271.material_island.monitor.MediaMonitor

/** Feeds timers, recordings, downloads and media sessions into the island. Nothing is stored or sent anywhere. */
class IslandNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var media: MediaMonitor? = null
    private var filter = 0

    override fun onListenerConnected() {
        instance = this
        filter = currentInterruptionFilter
        media?.stop()
        media = MediaMonitor(this, ComponentName(this, javaClass), scope).also { it.start() }
        activeNotifications.orEmpty().forEach { sbn ->
            sbn.toLive()?.let(IslandController::setLive) ?: sbn.toProgress()?.let(IslandController::setProgress)
        }
    }

    override fun onListenerDisconnected() = release()

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    private fun release() {
        instance = null
        media?.stop()
        media = null
        scope.coroutineContext.cancelChildren()
        IslandController.clearListenerItems()
    }

    override fun onInterruptionFilterChanged(interruptionFilter: Int) {
        val wasOn = filter > NotificationManager.INTERRUPTION_FILTER_ALL
        val isOn = interruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        filter = interruptionFilter
        if (wasOn == isOn) return
        val trailing = Trailing.Icon(if (isOn) R.drawable.ic_check_circle else R.drawable.ic_close)
        IslandController.showEvent(
            EventItem(EventType.Dnd, R.drawable.ic_do_not_disturb_on, trailing, if (isOn) Tone.Negative else Tone.Accent),
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        sbn.toLive()?.let {
            IslandController.setLive(it)
            return
        }
        sbn.toProgress()?.let {
            IslandController.setProgress(it)
            return
        }
        // The same notification may have been an activity before and be finished by now.
        IslandController.removeNotification(sbn.key)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        IslandController.removeNotification(sbn.key)
    }

    private fun StatusBarNotification.toLive(): LiveItem? {
        val extras = notification.extras
        val chronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
        val countDown = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)
        val actions = actionItems()
        val kind = liveKind(
            packageName, notification.channelId.orEmpty(), notification.category, isOngoing,
            countDown, chronometer, actions.isNotEmpty(),
        ) ?: return null
        val metric = if (kind == LiveKind.Timer) notification.readMetric(applicationContext) else null
        val reading = when {
            metric != null -> metric
            chronometer -> ChronometerReading(notification.`when`, countDown)
            kind == LiveKind.Recording -> ChronometerReading(postTime, false)
            else -> notification.readChronometer(applicationContext)
                ?: notification.`when`.takeIf { it > System.currentTimeMillis() }?.let { ChronometerReading(it, true) }
        }
        // A paused chronometer keeps its base, so the time has to be frozen when the pause is posted.
        val isPaused = metric == null && kind == LiveKind.Timer && actions.any { it.title.lowercase() in ResumeTitles }
        val frozen = reading?.takeIf { isPaused }?.let {
            (if (it.countDown) it.base - postTime else postTime - it.base).coerceAtLeast(0) / 1_000
        }
        val isStopwatch = reading?.countDown == false
        val fallbackTitle = localized().getString(if (isStopwatch) R.string.live_stopwatch else R.string.tile_timer)
        return LiveItem(
            key = key,
            kind = kind,
            packageName = packageName,
            title = extras.text(Notification.EXTRA_TITLE).let { title ->
                val isGeneric = title.isBlank() || title == appName(packageName)
                if (isGeneric && kind == LiveKind.Timer) reading?.label?.ifBlank { null } ?: fallbackTitle
                else title.ifBlank { appName(packageName) }
            },
            text = extras.text(Notification.EXTRA_TEXT),
            base = reading?.base,
            countDown = reading?.countDown == true,
            pausedSeconds = metric?.pausedSeconds ?: frozen,
            contentIntent = notification.contentIntent,
            actions = actions,
        )
    }

    private fun StatusBarNotification.actionItems() = notification.actions.orEmpty().filter { it.remoteInputs.isNullOrEmpty() }.take(3).map { action ->
        NotificationAction(action.title?.toString().orEmpty(), action.actionIntent)
    }.filter { it.title.isNotBlank() }

    private fun StatusBarNotification.toProgress(): ProgressItem? {
        val extras = notification.extras
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)
        if (!isOngoing || (max <= 0 && !indeterminate)) return null
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return null
        val value = extras.getInt(Notification.EXTRA_PROGRESS)
        return ProgressItem(
            key = key,
            packageName = packageName,
            appName = appName(packageName),
            title = extras.text(Notification.EXTRA_TITLE),
            text = extras.text(Notification.EXTRA_TEXT),
            progress = if (indeterminate || max <= 0) null else (value / max.toFloat()).coerceIn(0f, 1f),
            icon = notification.smallIcon?.toImage(this@IslandNotificationListener),
            contentIntent = notification.contentIntent,
        )
    }

    private fun Bundle.text(key: String) = getCharSequence(key)?.toString().orEmpty()

    private fun appName(packageName: String): String = runCatching {
        packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString()
    }.getOrDefault(packageName)

    companion object {
        private val ResumeTitles = setOf("resume", "start", "continue", "fortsetzen", "weiter", "starten")

        private var instance: IslandNotificationListener? = null

        fun dismiss(key: String) {
            instance?.cancelNotification(key)
        }
    }
}
