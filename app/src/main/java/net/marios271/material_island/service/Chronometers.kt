package net.marios271.material_island.service

import android.os.Build
import android.annotation.SuppressLint
import android.app.Notification
import android.content.Context
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout

/** [base] is a wall clock time, see [net.marios271.material_island.core.LiveItem.base]. */
data class ChronometerReading(
    val base: Long,
    val countDown: Boolean,
    val pausedSeconds: Long? = null,
    val label: String? = null,
)

/** Android's own format for timers and stopwatches. */
@SuppressLint("NewApi")
fun Notification.readMetric(context: Context): ChronometerReading? {
    if (Build.VERSION.SDK_INT < 36) return null
    // Not every release of Android 16 has this class, hence the catch.
    return runCatching {
        val style = Notification.Builder.recoverBuilder(context, this).style as? Notification.MetricStyle
            ?: return@runCatching null
        val metric = (listOfNotNull(style.criticalMetric) + style.metrics)
            .firstOrNull { it.value is Notification.Metric.TimeDifference } ?: return@runCatching null
        val time = metric.value as Notification.Metric.TimeDifference
        val base = time.zeroTime?.toEpochMilli()
            ?: time.zeroElapsedRealtime?.let { System.currentTimeMillis() + (it - SystemClock.elapsedRealtime()) }
        val paused = time.pausedDuration?.seconds
        ChronometerReading(base ?: System.currentTimeMillis(), time.isTimer, paused, metric.label?.toString())
    }.getOrNull()
}

/**
 * Clock apps draw their own notification layout, where the time only exists inside a view. This
 * builds that layout off screen and reads the chronometer in it.
 */
@Suppress("DEPRECATION")
fun Notification.readChronometer(context: Context): ChronometerReading? =
    listOfNotNull(bigContentView, contentView, headsUpContentView).firstNotNullOfOrNull { remote ->
        runCatching { remote.apply(context, FrameLayout(context)).findChronometer() }.getOrNull()?.let {
            ChronometerReading(System.currentTimeMillis() + (it.base - SystemClock.elapsedRealtime()), it.isCountDown)
        }
    }

private fun View.findChronometer(): Chronometer? = when {
    visibility != View.VISIBLE -> null
    this is Chronometer -> this
    this is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { getChildAt(it).findChronometer() }
    else -> null
}
