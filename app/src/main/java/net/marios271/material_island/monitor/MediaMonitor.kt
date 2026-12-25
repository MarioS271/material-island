package net.marios271.material_island.monitor

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.MediaCustomAction
import net.marios271.material_island.core.MediaItem
import net.marios271.material_island.core.accentColor
import net.marios271.material_island.core.toCover
import net.marios271.material_island.core.toImage

/**
 * Play services and Google Home offer remote controls for everything that is being cast in the
 * network. What the phone casts itself has its session in the app that sends it.
 */
private val CastRemoteControls = setOf("com.google.android.gms", "com.google.android.apps.chromecast.app")

/** Follows the media session that is playing. Requires notification access. */
class MediaMonitor(private val context: Context, private val listener: ComponentName, private val scope: CoroutineScope) {
    private val sessions = context.getSystemService(MediaSessionManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val callbacks = mutableMapOf<MediaController, MediaController.Callback>()
    private var current: MediaController? = null

    private var artJob: Job? = null
    private var artKey: Any? = null
    private var art: ImageBitmap? = null
    private var accent: Color? = null
    private val actionIcons = mutableMapOf<Pair<String, Int>, ImageBitmap?>()

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { attach(it.orEmpty()) }

    fun start() {
        sessions.addOnActiveSessionsChangedListener(sessionsChanged, listener, handler)
        attach(sessions.getActiveSessions(listener))
    }

    fun stop() {
        sessions.removeOnActiveSessionsChangedListener(sessionsChanged)
        attach(emptyList())
    }

    private fun attach(controllers: List<MediaController>) {
        callbacks.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        callbacks.clear()
        controllers.filterNot { it.packageName in CastRemoteControls }.forEach { controller ->
            val callback = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
                override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
            }
            controller.registerCallback(callback, handler)
            callbacks[controller] = callback
        }
        publish()
    }

    private fun publish() {
        val playing = callbacks.keys.firstOrNull { it.playbackState?.isActive == true }
        // A paused session keeps its place as long as it still exists and nothing else plays.
        val controller = playing ?: callbacks.keys.firstOrNull { it.sessionToken == current?.sessionToken }
        val metadata = controller?.metadata
        val state = controller?.playbackState
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        if (controller == null || metadata == null || state == null || title.isNullOrBlank() || state.isFinished) {
            current = null
            IslandController.setMedia(null)
            return
        }
        // Media that was already paused when the island first saw it is not worth showing.
        if (!state.isActive && IslandController.currentMedia == null) return
        current = controller
        loadArt(metadata, title)
        IslandController.setMedia(
            MediaItem(
                packageName = controller.packageName,
                title = title,
                artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
                    ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty(),
                art = art,
                accent = accent,
                isPlaying = state.isActive,
                positionMs = state.position,
                positionUpdatedAt = state.lastPositionUpdateTime,
                speed = state.playbackSpeed.takeIf { it > 0f } ?: 1f,
                durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION),
                canSeek = state.actions and PlaybackState.ACTION_SEEK_TO != 0L,
                customActions = state.customActions.take(2).map { action ->
                    val icon = actionIcons.getOrPut(controller.packageName to action.icon) {
                        loadIcon(controller.packageName, action.icon)
                    }
                    MediaCustomAction(action.action, action.name.toString(), icon)
                },
                controller = controller,
            ),
        )
    }

    private fun loadIcon(packageName: String, id: Int): ImageBitmap? = runCatching {
        context.packageManager.getResourcesForApplication(packageName).getDrawable(id, null).toImage()
    }.getOrNull()

    private fun loadArt(metadata: MediaMetadata, title: String) {
        val bitmap: Bitmap? = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        // Every metadata read returns a fresh bitmap, so its content identifies the cover.
        val key = bitmap?.let { listOf(title, it.width, it.height, it.generationId) }
        if (key == artKey) return
        artKey = key
        artJob?.cancel()
        if (bitmap == null) {
            art = null
            accent = null
            return
        }
        artJob = scope.launch {
            val (image, color) = withContext(Dispatchers.Default) {
                val cover = bitmap.toCover()
                cover?.asImageBitmap() to cover?.accentColor()
            }
            art = image
            accent = color
            IslandController.currentMedia?.let { IslandController.setMedia(it.copy(art = image, accent = color)) }
        }
    }

    private val PlaybackState.isFinished
        get() = state == PlaybackState.STATE_STOPPED || state == PlaybackState.STATE_NONE || state == PlaybackState.STATE_ERROR
}
