package net.marios271.material_island.island

import android.os.Looper
import android.os.Handler
import android.accessibilityservice.AccessibilityService
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.UiModeManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.net.toUri
import net.marios271.material_island.MainActivity
import net.marios271.material_island.R
import net.marios271.material_island.core.DndLevel
import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.Ringer
import net.marios271.material_island.core.SettingsRepository
import net.marios271.material_island.core.Tile
import net.marios271.material_island.monitor.SystemMonitor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** [active] is null for tiles that only trigger something. */
data class TileState(val icon: Int, val active: Boolean? = null, val crossed: Boolean = false, val text: Int? = null)

/** Reads and changes the system state behind the menu. */
class TileControls(private val service: AccessibilityService, private val monitor: SystemMonitor) {
    private val audio = service.getSystemService(AudioManager::class.java)
    private val notifications = service.getSystemService(NotificationManager::class.java)
    private val resolver get() = service.contentResolver

    fun state(tile: Tile): TileState {
        fun toggle(on: Boolean) = TileState(tile.icon, on, crossed = !on)
        return when (tile) {
            Tile.Wifi -> service.getSystemService(WifiManager::class.java).isWifiEnabled.let {
                TileState(if (it) R.drawable.ic_wifi else R.drawable.ic_wifi_off, it)
            }
            Tile.Bluetooth -> toggle(
                runCatching { service.getSystemService(BluetoothManager::class.java).adapter?.isEnabled == true }.getOrDefault(false),
            )
            Tile.Ringer -> when (ringer()) {
                Ringer.Sound -> TileState(R.drawable.ic_notifications, true, text = R.string.ringer_sound)
                Ringer.Vibrate -> TileState(R.drawable.ic_vibration, true, text = R.string.ringer_vibrate)
                Ringer.Silent -> TileState(R.drawable.ic_volume_off, false, text = R.string.ringer_silent)
            }
            Tile.Dnd -> (notifications.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL)
                .let { TileState(tile.icon, it) }
            Tile.Flashlight -> monitor.isTorchOn.let {
                TileState(if (it) R.drawable.ic_flashlight_on else R.drawable.ic_flashlight_off, it)
            }
            Tile.Rotation -> (system(Settings.System.ACCELEROMETER_ROTATION) == 1).let {
                TileState(tile.icon, it, crossed = !it, text = if (it) R.string.rotation_auto else R.string.rotation_locked)
            }
            Tile.AutoBrightness -> toggle(autoBrightness())
            Tile.MobileData -> toggle(global("mobile_data") == 1)
            Tile.Airplane -> (global(Settings.Global.AIRPLANE_MODE_ON) == 1).let { TileState(tile.icon, it) }
            Tile.Location -> toggle(service.getSystemService(LocationManager::class.java).isLocationEnabled)
            Tile.Nfc -> toggle(NfcAdapter.getDefaultAdapter(service)?.isEnabled == true)
            Tile.BatterySaver -> TileState(tile.icon, service.getSystemService(PowerManager::class.java).isPowerSaveMode)
            Tile.DarkMode -> {
                val night = service.getSystemService(UiModeManager::class.java).nightMode == UiModeManager.MODE_NIGHT_YES
                val current = service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                TileState(tile.icon, night || current == Configuration.UI_MODE_NIGHT_YES)
            }
            else -> TileState(tile.icon)
        }
    }

    fun click(tile: Tile) {
        when (tile) {
            Tile.Wifi -> open(Intent(Settings.Panel.ACTION_WIFI))
            Tile.Bluetooth -> open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            Tile.Ringer -> cycleRinger()
            Tile.Dnd -> toggleDnd()
            Tile.Flashlight -> monitor.toggleTorch()
            Tile.Lock -> global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            Tile.Rotation -> writeSystem(Settings.System.ACCELEROMETER_ROTATION, 1 - system(Settings.System.ACCELEROMETER_ROTATION))
            Tile.AutoBrightness -> writeSystem(Settings.System.SCREEN_BRIGHTNESS_MODE, if (autoBrightness()) 0 else 1)
            Tile.MobileData -> open(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
            Tile.Airplane -> open(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
            Tile.Location -> open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            Tile.Nfc -> open(Intent(Settings.ACTION_NFC_SETTINGS))
            Tile.BatterySaver -> open(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            Tile.DarkMode -> open(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            Tile.Screenshot -> global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            Tile.PowerMenu -> global(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            Tile.Notifications -> global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            Tile.QuickSettings -> global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            Tile.Recents -> global(AccessibilityService.GLOBAL_ACTION_RECENTS)
            Tile.Camera -> open(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            Tile.Calculator -> open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
            Tile.Timer -> open(Intent(AlarmClock.ACTION_SHOW_TIMERS))
            Tile.Settings -> open(Intent(Settings.ACTION_SETTINGS))
            Tile.IslandSettings -> open(Intent(service, MainActivity::class.java))
        }
    }

    fun nextAlarm(): Long? = service.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime

    // region Sliders

    fun canWriteSettings() = Settings.System.canWrite(service)

    fun requestWriteSettings() = open(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, packageUri()))

    /** 0..1 on a curve, because the eye is much more sensitive to changes of a dim screen. */
    fun brightness(): Float = sqrt(system(Settings.System.SCREEN_BRIGHTNESS) / 255f).coerceIn(0f, 1f)

    /** Shows a brightness before the system applies it, or ends doing so with a negative value. */
    var previewBrightness: (Float) -> Unit = {}

    fun setBrightness(value: Float) {
        if (!canWriteSettings()) return requestWriteSettings()
        // Automatic brightness would override the chosen value.
        if (autoBrightness()) writeSystem(Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
        handler.removeCallbacks(restoreBrightness)
        previewBrightness((value * value).coerceAtLeast(1 / 255f))
        writeSystem(Settings.System.SCREEN_BRIGHTNESS, (value * value * 255).roundToInt().coerceIn(1, 255))
    }

    fun endBrightnessPreview() {
        handler.postDelayed(restoreBrightness, 800)
    }

    private val handler = Handler(Looper.getMainLooper())
    private val restoreBrightness = Runnable { previewBrightness(-1f) }

    fun volume(stream: Int): Float = audio.getStreamVolume(stream).toFloat() / audio.getStreamMaxVolume(stream)

    fun setVolume(stream: Int, value: Float) {
        // Refused while Do Not Disturb is on and the app has no access to it.
        runCatching { audio.setStreamVolume(stream, (value * audio.getStreamMaxVolume(stream)).roundToInt(), 0) }
    }

    // endregion

    private fun ringer() = when (audio.ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> Ringer.Silent
        AudioManager.RINGER_MODE_VIBRATE -> Ringer.Vibrate
        else -> Ringer.Sound
    }

    private fun cycleRinger() {
        val current = ringer()
        val next = SettingsRepository.settings.value.ringerCycle.next(current)
        // Entering and leaving silent mode needs access to Do Not Disturb.
        if ((next == Ringer.Silent || current == Ringer.Silent) && !notifications.isNotificationPolicyAccessGranted) {
            return requestPolicyAccess()
        }
        audio.ringerMode = when (next) {
            Ringer.Sound -> AudioManager.RINGER_MODE_NORMAL
            Ringer.Vibrate -> AudioManager.RINGER_MODE_VIBRATE
            Ringer.Silent -> AudioManager.RINGER_MODE_SILENT
        }
    }

    private fun toggleDnd() {
        if (!notifications.isNotificationPolicyAccessGranted) return requestPolicyAccess()
        val isOn = notifications.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        notifications.setInterruptionFilter(
            if (isOn) NotificationManager.INTERRUPTION_FILTER_ALL
            else when (SettingsRepository.settings.value.dndLevel) {
                DndLevel.Priority -> NotificationManager.INTERRUPTION_FILTER_PRIORITY
                DndLevel.Alarms -> NotificationManager.INTERRUPTION_FILTER_ALARMS
                DndLevel.Silence -> NotificationManager.INTERRUPTION_FILTER_NONE
            },
        )
    }

    private fun requestPolicyAccess() = open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))

    private fun autoBrightness() = system(Settings.System.SCREEN_BRIGHTNESS_MODE) == 1

    private fun system(name: String) = Settings.System.getInt(resolver, name, 0)

    private fun global(name: String) = Settings.Global.getInt(resolver, name, 0)

    private fun writeSystem(name: String, value: Int) {
        if (!canWriteSettings()) return requestWriteSettings()
        Settings.System.putInt(resolver, name, value)
    }

    private fun packageUri(): Uri = "package:${service.packageName}".toUri()

    private fun global(action: Int) {
        IslandController.collapse()
        service.performGlobalAction(action)
    }

    private fun open(intent: Intent) {
        IslandController.collapse()
        runCatching { service.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
