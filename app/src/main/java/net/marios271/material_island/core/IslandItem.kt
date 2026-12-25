package net.marios271.material_island.core

import android.app.PendingIntent
import android.media.session.MediaController
import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

/** Anything the island can display. Items with the same [key] update in place. */
sealed interface IslandItem {
    val key: String
}

/** Items that stay until their source ends. */
sealed interface OngoingItem : IslandItem

/** Items that disappear by themselves after a few seconds. */
sealed interface TransientItem : IslandItem

data class MediaItem(
    val packageName: String,
    val title: String,
    val artist: String,
    val art: ImageBitmap?,
    val accent: Color?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val positionUpdatedAt: Long,
    val speed: Float,
    val durationMs: Long,
    val canSeek: Boolean,
    val customActions: List<MediaCustomAction>,
    val controller: MediaController?,
) : OngoingItem {
    override val key = "media"

    fun currentPosition(now: Long = SystemClock.elapsedRealtime()): Long {
        val advanced = if (isPlaying) ((now - positionUpdatedAt) * speed).toLong() else 0L
        val position = (positionMs + advanced).coerceAtLeast(0)
        return if (durationMs > 0) position.coerceAtMost(durationMs) else position
    }
}

data class MediaCustomAction(val id: String, val name: String, val icon: ImageBitmap?)

data class ProgressItem(
    override val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    /** 0..1, or null while the total is unknown. */
    val progress: Float?,
    val icon: ImageBitmap?,
    val contentIntent: PendingIntent?,
) : OngoingItem

data class ChargingItem(
    val level: Int,
    val volts: Float,
    val temperature: Float,
    val amps: Float,
    val remainingMs: Long?,
) : OngoingItem {
    override val key = "charging"
    val watts get() = volts * amps
}

enum class LiveKind { Recording, Timer }

/** A running timer, stopwatch or screen recording. */
data class LiveItem(
    override val key: String,
    val kind: LiveKind,
    val packageName: String,
    val title: String,
    val text: String,
    /** Wall clock time the chronometer counts from, or towards if [countDown]. Null if unknown. */
    val base: Long?,
    val countDown: Boolean,
    val contentIntent: PendingIntent?,
    val actions: List<NotificationAction>,
    /** Remaining or elapsed time of a paused chronometer. */
    val pausedSeconds: Long? = null,
    /** Length of a countdown, as far as the island has seen it. */
    val totalSeconds: Long? = null,
) : OngoingItem {
    fun seconds(now: Long): Long? =
        pausedSeconds ?: base?.let { ((if (countDown) it - now else now - it).coerceAtLeast(0) + 999 * (if (countDown) 1 else 0)) / 1_000 }
}

/** A button of a running activity. */
data class NotificationAction(val title: String, val intent: PendingIntent?)

enum class Tone { Accent, Positive, Warning, Negative }

sealed interface Trailing {
    data class Icon(@DrawableRes val icon: Int) : Trailing
    data class Percent(val value: Int) : Trailing
    data class Battery(val level: Int) : Trailing
}

data class EventItem(
    val type: EventType,
    @DrawableRes val icon: Int,
    val trailing: Trailing,
    val tone: Tone,
    @StringRes val label: Int = type.label,
) : TransientItem {
    override val key = "event_${type.name}"
}

/** The battery of each part of the connected earbuds. */
data class BudsItem(val name: String, val battery: BudsBattery) : TransientItem {
    override val key = "buds"
}

/** Shown when the capsule is opened while nothing is going on. */
data object OverviewItem : IslandItem {
    override val key = "overview"
}
