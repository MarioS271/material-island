package net.marios271.material_island.core

import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IslandState(
    val item: IslandItem? = null,
    val expanded: Boolean = false,
    val ongoing: List<OngoingItem> = emptyList(),
)

data class IslandUi(
    val transient: TransientItem? = null,
    val expanded: Boolean = false,
    val overview: Boolean = false,
    val selectedKey: String? = null,
)

/** Decides which item is on screen. Pure, so it can be tested without a device. */
fun resolveState(ongoing: List<OngoingItem>, ui: IslandUi): IslandState {
    val item: IslandItem? = when {
        ui.expanded && ui.overview -> OverviewItem
        ui.transient != null -> ui.transient
        else -> ongoing.find { it.key == ui.selectedKey } ?: ongoing.firstOrNull()
    }
    return IslandState(item, ui.expanded && item != null, ongoing)
}

/** Position of [item] among the pages that can be swiped through, or -1. */
fun pageOf(item: IslandItem?, ongoing: List<OngoingItem>): Int =
    if (item == OverviewItem) ongoing.size else ongoing.indexOfFirst { it.key == item?.key }

/** Sorted by [priority], the most important activity first. */
fun orderOngoing(
    media: MediaItem?,
    progress: List<ProgressItem>,
    charging: ChargingItem?,
    disabled: Set<CardType>,
    live: List<LiveItem> = emptyList(),
    priority: List<CardType> = DefaultPriority,
): List<OngoingItem> = (live + progress + listOfNotNull(media, charging))
    .filter { it.type !in disabled }
    .sortedBy { priority.indexOf(it.type) }

private val OngoingItem.type
    get() = when (this) {
        is MediaItem -> CardType.Media
        is ProgressItem -> CardType.Progress
        is ChargingItem -> CardType.Charging
        is LiveItem -> if (kind == LiveKind.Recording) CardType.Recording else CardType.Timer
    }

/**
 * What remains of the page chosen by the user. It is given up when that activity ends, or when a
 * more important one starts.
 */
fun keptSelection(selected: String?, before: List<String>, now: List<String>): String? {
    val index = now.indexOf(selected)
    if (index < 0) return null
    return selected.takeIf { now.take(index).all { it in before } }
}

/** Single source of truth for the island. All calls have to come from the main thread. */
object IslandController {
    private const val PAUSED_MEDIA_TIMEOUT_MS = 20_000L
    private const val BUDS_CARD_MS = 6_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settings get() = SettingsRepository.settings.value

    private val media = MutableStateFlow<MediaItem?>(null)
    private val progress = MutableStateFlow<List<ProgressItem>>(emptyList())
    private val charging = MutableStateFlow<ChargingItem?>(null)
    private val live = MutableStateFlow<List<LiveItem>>(emptyList())
    private val ui = MutableStateFlow(IslandUi())

    private var dismissJob: Job? = null
    private var mediaTimeoutJob: Job? = null
    private var knownKeys = emptyList<String>()

    lateinit var state: StateFlow<IslandState>
        private set

    val currentMedia: MediaItem? get() = media.value

    fun start() {
        val ongoing = combine(media, progress, charging, live, SettingsRepository.settings) { m, p, c, l, s ->
            orderOngoing(m, p, c, s.disabledCards, l, s.priority)
        }.onEach { list ->
            val keys = list.map { it.key }
            ui.update { it.copy(selectedKey = keptSelection(it.selectedKey, knownKeys, keys)) }
            knownKeys = keys
        }
        state = combine(ongoing, ui, ::resolveState).stateIn(scope, SharingStarted.Eagerly, IslandState())
    }

    // region Sources

    fun setMedia(item: MediaItem?) {
        mediaTimeoutJob?.cancel()
        media.value = item
        if (item != null && !item.isPlaying) {
            mediaTimeoutJob = scope.launch {
                delay(PAUSED_MEDIA_TIMEOUT_MS)
                while (ui.value.expanded) delay(1_000)
                media.value = null
            }
        }
    }

    fun setProgress(item: ProgressItem) = progress.update { list ->
        if (list.any { it.key == item.key }) list.map { if (it.key == item.key) item else it } else list + item
    }

    fun setLive(item: LiveItem) = live.update { list ->
        val old = list.find { it.key == item.key }
        // The recording notification has no chronometer, so keep the time it first appeared.
        var fresh = if (item.kind == LiveKind.Recording && old != null) item.copy(base = old.base) else item
        if (fresh.countDown) {
            // The longest remaining time seen is the length of the timer. It grows when time is added.
            val remaining = fresh.seconds(System.currentTimeMillis())
            fresh = fresh.copy(totalSeconds = listOfNotNull(old?.totalSeconds, remaining).maxOrNull())
        }
        if (old == null) list + fresh else list.map { if (it.key == item.key) fresh else it }
    }

    fun setCharging(item: ChargingItem?) {
        charging.value = item
    }

    fun removeNotification(key: String) {
        progress.update { list -> list.filterNot { it.key == key } }
        live.update { list -> list.filterNot { it.key == key } }
        if (ui.value.transient?.key == key) clearTransient()
    }

    fun clearListenerItems() {
        progress.value = emptyList()
        live.value = emptyList()
        setMedia(null)
    }

    fun showEvent(event: EventItem) {
        if (event.type !in settings.disabledEvents) show(event, settings.eventSeconds)
    }

    /** Shows an item regardless of which events are switched on. Used to preview look changes. */
    fun preview(item: TransientItem) = show(item, settings.eventSeconds)

    /** Opens the card of the earbuds for a moment, unless another card is open. */
    fun announceBuds(item: BudsItem) {
        if (!settings.enabled || ui.value.expanded) return
        ui.update { it.copy(transient = item, expanded = true, overview = false) }
        dismissJob?.cancel()
        dismissJob = scope.launch {
            delay(BUDS_CARD_MS)
            clearTransient()
        }
    }

    /** Opens the card of the earbuds until the user closes it. */
    fun openBuds(item: BudsItem) {
        dismissJob?.cancel()
        ui.update { it.copy(transient = item, expanded = true, overview = false) }
    }

    fun updateBuds(item: BudsItem) = ui.update { if (it.transient is BudsItem) it.copy(transient = item) else it }

    fun removeBuds() {
        if (ui.value.transient is BudsItem) clearTransient()
    }

    // endregion

    // region User input

    fun expand() {
        dismissJob?.cancel()
        val current = state.value.item
        val opensCharging = current is EventItem && current.type == EventType.Charging &&
            state.value.ongoing.any { it is ChargingItem }
        ui.update {
            when {
                opensCharging -> it.copy(transient = null, expanded = true, selectedKey = "charging", overview = false)
                current == null || current is EventItem -> it.copy(transient = null, expanded = true, overview = true)
                else -> it.copy(expanded = true, overview = false)
            }
        }
    }

    /** The menu only opens if there is no activity to show instead. */
    fun openMenu() {
        val hasActivity = state.value.ongoing.isNotEmpty()
        dismissJob?.cancel()
        // A status event in the capsule gives way to the card of the activity behind it.
        ui.update { it.copy(transient = null, expanded = true, overview = !hasActivity) }
    }

    fun collapse() {
        if (!ui.value.expanded) return
        dismissJob?.cancel()
        ui.update { it.copy(expanded = false, overview = false, transient = null, selectedKey = null) }
    }

    /** Keeps an automatically opened card on screen once the user touches it. */
    fun holdOpen() {
        if (ui.value.expanded) dismissJob?.cancel()
    }

    /** Direction of the latest swipe, for the animation. */
    var swipeDirection = 1
        private set

    /**
     * Steps to the neighbouring page, going round at both ends. The pages are the activities, and for
     * an open card also the menu behind them. Returns whether the page changed.
     */
    fun swipe(direction: Int): Boolean {
        val ongoing = state.value.ongoing
        val pages = ongoing.size + if (ui.value.expanded) 1 else 0
        // A status event only covers the page behind them for a moment.
        val shown = state.value.item.takeUnless { it is TransientItem }
            ?: ongoing.find { it.key == ui.value.selectedKey } ?: ongoing.firstOrNull()
        val index = pageOf(shown, ongoing)
        if (index < 0 || pages < 2) return false
        dismissJob?.cancel()
        swipeDirection = direction
        val key = ongoing.getOrNull((index + direction).mod(pages))?.key
        ui.update { it.copy(transient = null, selectedKey = key ?: it.selectedKey, overview = key == null) }
        return true
    }

    // endregion

    private fun show(item: TransientItem, seconds: Int) {
        if (!settings.enabled) return
        val current = ui.value
        // An open card stays as it is.
        if (current.expanded) return
        ui.update { it.copy(transient = item, overview = false) }
        dismissJob?.cancel()
        dismissJob = scope.launch {
            delay(seconds * 1_000L)
            clearTransient()
        }
    }

    private fun clearTransient() {
        dismissJob?.cancel()
        ui.update { it.copy(transient = null, expanded = false, overview = false) }
    }
}
