package net.marios271.material_island.core

val ClockApps = setOf("com.google.android.deskclock", "com.android.deskclock")

/** Whether an ongoing notification belongs to a timer or a screen recording. */
fun liveKind(
    packageName: String,
    channelId: String,
    category: String?,
    isOngoing: Boolean,
    countsDown: Boolean,
    showsChronometer: Boolean,
    hasActions: Boolean,
): LiveKind? {
    if (!isOngoing || category == "call") return null
    val channel = channelId.lowercase()
    return when {
        // The system also posts notifications while saving a recording, without a stop button.
        packageName == "com.android.systemui" ->
            LiveKind.Recording.takeIf { ("screen_record" in channel || "screenrecord" in channel) && hasActions }
        showsChronometer && countsDown -> LiveKind.Timer
        packageName in ClockApps && (showsChronometer || "timer" in channel || "stopwatch" in channel) -> LiveKind.Timer
        else -> null
    }
}
