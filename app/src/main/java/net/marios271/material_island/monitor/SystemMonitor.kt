package net.marios271.material_island.monitor

import android.Manifest
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import net.marios271.material_island.R
import net.marios271.material_island.core.ChargingItem
import net.marios271.material_island.core.EventItem
import net.marios271.material_island.core.EventType
import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.Tone
import net.marios271.material_island.core.Trailing
import kotlin.math.abs

/** Watches battery, radios, audio and torch, and turns changes into island events. */
class SystemMonitor(private val context: Context, private val scope: CoroutineScope) {
    val buds = BudsMonitor(context, scope)
    private val handler = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private val battery = context.getSystemService(BatteryManager::class.java)
    private val cameras = context.getSystemService(CameraManager::class.java)
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    private val startedAt = SystemClock.elapsedRealtime()
    private var plugged: Boolean? = null
    private var chargingJob: Job? = null
    private var lastBattery: Intent? = null
    private var knownHeadphones: Set<Int>? = null
    private var ringerMode = audio.ringerMode
    private val wifiNetworks = mutableSetOf<Network>()

    /** Id of the back camera's torch, and whether it is on. */
    private var torchCamera: String? = null
    private var torchOn = false

    /** System callbacks report the current state right after registration. That is not news. */
    private val settled get() = SystemClock.elapsedRealtime() - startedAt > 1_500

    fun start() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(ACTION_VOLUME_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(ACTION_BLUETOOTH_BATTERY)
        }
        // Bluetooth broadcasts are sent by a separate system app, so the receiver has to be exported.
        // Every action in the filter is protected or only read for its state.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        audio.registerAudioDeviceCallback(headphoneCallback, handler)
        torchCamera = runCatching {
            cameras.cameraIdList.firstOrNull { id ->
                val c = cameras.getCameraCharacteristics(id)
                c[CameraCharacteristics.FLASH_INFO_AVAILABLE] == true &&
                    c[CameraCharacteristics.LENS_FACING] == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
        cameras.registerTorchCallback(torchCallback, handler)
        val wifi = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        connectivity.registerNetworkCallback(wifi, wifiCallback, handler)
        buds.refresh()
    }

    fun stop() {
        chargingJob?.cancel()
        context.unregisterReceiver(receiver)
        audio.unregisterAudioDeviceCallback(headphoneCallback)
        cameras.unregisterTorchCallback(torchCallback)
        connectivity.unregisterNetworkCallback(wifiCallback)
        IslandController.setCharging(null)
    }

    val isTorchOn get() = torchOn

    fun toggleTorch() {
        val id = torchCamera ?: return
        runCatching { cameras.setTorchMode(id, !torchOn) }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> onBattery(intent)
                Intent.ACTION_BATTERY_LOW -> IslandController.showEvent(
                    EventItem(EventType.LowBattery, R.drawable.ic_battery_alert, Trailing.Percent(batteryLevel()), Tone.Negative),
                )
                AudioManager.RINGER_MODE_CHANGED_ACTION -> if (!isInitialStickyBroadcast) onRinger()
                ACTION_VOLUME_CHANGED -> onVolume(intent)
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    onBluetooth(intent, connected = true)
                    device(intent)?.let(buds::onConnected)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    onBluetooth(intent, connected = false)
                    device(intent)?.let(buds::onDisconnected)
                }
                ACTION_BLUETOOTH_BATTERY -> onBluetoothBattery(intent)
            }
        }
    }

    // region Battery

    private fun batteryLevel() = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

    private fun onBattery(intent: Intent) {
        lastBattery = intent
        val isPlugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val before = plugged
        plugged = isPlugged
        if (before == isPlugged) {
            if (isPlugged) publishCharging()
            return
        }
        if (isPlugged) {
            publishCharging()
            // The current changes faster than the system broadcasts it.
            chargingJob = scope.launch {
                while (isActive) {
                    delay(2_000)
                    if (IslandController.state.value.expanded) publishCharging()
                }
            }
        } else {
            chargingJob?.cancel()
            IslandController.setCharging(null)
        }
        if (before != null && isPlugged) {
            val icon = R.drawable.ic_bolt
            IslandController.showEvent(EventItem(EventType.Charging, icon, Trailing.Battery(batteryLevel()), Tone.Positive))
        }
    }

    private fun publishCharging() {
        val intent = lastBattery ?: return
        val raw = battery.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        // The API is specified in microampere, but some vendors report milliampere.
        val amps = when {
            raw == Long.MIN_VALUE -> 0f
            abs(raw) < 10_000 -> abs(raw) / 1_000f
            else -> abs(raw) / 1_000_000f
        }
        IslandController.setCharging(
            ChargingItem(
                level = batteryLevel(),
                volts = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1_000f,
                temperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
                amps = amps,
                remainingMs = battery.computeChargeTimeRemaining().takeIf { it > 0 },
            ),
        )
    }

    // endregion

    // region Audio

    private fun onRinger() {
        if (audio.ringerMode == ringerMode) return
        ringerMode = audio.ringerMode
        val (icon, tone) = when (ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> R.drawable.ic_volume_off to Tone.Negative
            AudioManager.RINGER_MODE_VIBRATE -> R.drawable.ic_vibration to Tone.Warning
            else -> R.drawable.ic_notifications to Tone.Positive
        }
        IslandController.showEvent(EventItem(EventType.Ringer, icon, Trailing.Icon(R.drawable.ic_check_circle), tone))
    }

    private fun onVolume(intent: Intent) {
        val stream = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
        if (stream != AudioManager.STREAM_MUSIC) return
        val value = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", -1)
        val previous = intent.getIntExtra("android.media.EXTRA_PREV_VOLUME_STREAM_VALUE", -1)
        if (value < 0 || value == previous) return
        val percent = value * 100 / audio.getStreamMaxVolume(stream)
        val icon = if (value == 0) R.drawable.ic_volume_off else R.drawable.ic_volume_up
        IslandController.showEvent(EventItem(EventType.Volume, icon, Trailing.Percent(percent), Tone.Accent))
    }

    private val headphoneCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<AudioDeviceInfo>) = update()
        override fun onAudioDevicesRemoved(removed: Array<AudioDeviceInfo>) = update()

        private fun update() {
            val now = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.type in WIRED }.map { it.id }.toSet()
            val before = knownHeadphones
            knownHeadphones = now
            if (before == null || before.isEmpty() == now.isEmpty()) return
            val event =
                if (now.isNotEmpty()) connected(EventType.Headphones, R.drawable.ic_headphones)
                else disconnected(EventType.Headphones, R.drawable.ic_headset_off)
            IslandController.showEvent(event)
        }
    }

    // endregion

    // region Bluetooth

    private fun canReadBluetooth() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun device(intent: Intent) =
        IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)

    private fun bluetoothIcon(intent: Intent): Int {
        val device = device(intent)
        val isAudio = try {
            canReadBluetooth() && device?.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO
        } catch (_: SecurityException) {
            false
        }
        return if (isAudio) R.drawable.ic_headphones else R.drawable.ic_bluetooth
    }

    private fun onBluetooth(intent: Intent, connected: Boolean) {
        val icon = bluetoothIcon(intent)
        IslandController.showEvent(
            if (connected) connected(EventType.Bluetooth, icon) else disconnected(EventType.Bluetooth, icon),
        )
    }

    private var lastBluetoothBattery = 0L

    private fun onBluetoothBattery(intent: Intent) {
        val level = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
        // Headphones repeat their level all the time. Only the first report after a while is interesting.
        val now = SystemClock.elapsedRealtime()
        if (level !in 0..100 || now - lastBluetoothBattery < 10 * 60_000) return
        lastBluetoothBattery = now
        val tone = if (level <= 20) Tone.Negative else Tone.Positive
        IslandController.showEvent(EventItem(EventType.Bluetooth, bluetoothIcon(intent), Trailing.Percent(level), tone))
    }

    // endregion

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val wasOffline = wifiNetworks.isEmpty()
            wifiNetworks += network
            if (settled && wasOffline) IslandController.showEvent(connected(EventType.Wifi, R.drawable.ic_wifi))
        }

        override fun onLost(network: Network) {
            wifiNetworks -= network
            if (settled && wifiNetworks.isEmpty()) {
                IslandController.showEvent(disconnected(EventType.Wifi, R.drawable.ic_wifi_off))
            }
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId != torchCamera || enabled == torchOn) return
            torchOn = enabled
            if (!settled) return
            IslandController.showEvent(
                if (enabled) connected(EventType.Flashlight, R.drawable.ic_flashlight_on)
                else disconnected(EventType.Flashlight, R.drawable.ic_flashlight_off),
            )
        }
    }

    private fun connected(type: EventType, icon: Int) =
        EventItem(type, icon, Trailing.Icon(R.drawable.ic_check_circle), Tone.Positive)

    private fun disconnected(type: EventType, icon: Int) =
        EventItem(type, icon, Trailing.Icon(R.drawable.ic_close), Tone.Negative)

    private companion object {
        // Both broadcasts are sent by the platform but have no public constant.
        const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        const val ACTION_BLUETOOTH_BATTERY = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        val WIRED = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )
    }
}
