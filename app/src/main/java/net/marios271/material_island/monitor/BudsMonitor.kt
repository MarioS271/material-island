package net.marios271.material_island.monitor

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelUuid
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.marios271.material_island.core.BudsBattery
import net.marios271.material_island.core.BudsItem
import net.marios271.material_island.core.BudsRepository
import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.MenuElement
import net.marios271.material_island.core.SettingsRepository
import net.marios271.material_island.core.readBudsBattery
import java.util.UUID

private val MessageStream = UUID.fromString("df21fe2c-2515-4fdb-8886-f12c4d67927c")
private const val READ_TIMEOUT_MS = 6_000L
private const val ATTEMPTS = 3
private const val RETRY_MS = 500L
private const val FRESH_MS = 120_000L

/**
 * Asks Fast Pair earbuds for the battery of each part.
 *
 * Google Play services use the same channel, and only one connection to it can exist. Asking for it
 * drops theirs, and they reconnect a few seconds later. So the earbuds are asked rarely, and the
 * connection is closed as soon as the answer is there.
 */
class BudsMonitor(private val context: Context, private val scope: CoroutineScope) {
    private var job: Job? = null
    private var readAt = 0L

    private fun allowed() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /** The earbuds are left alone if neither the card nor the menu would show them. */
    private fun wanted() = SettingsRepository.settings.value.let { it.budsCard || MenuElement.Buds in it.menuElements }

    /** Reads the earbuds that are connected at the moment, if any. */
    fun refresh() {
        if (job?.isActive == true || !wanted()) return
        if (BudsRepository.state.value != null && SystemClock.elapsedRealtime() - readAt < FRESH_MS) return
        val device = connectedBuds() ?: return
        job = scope.launch { read(device)?.let { publish(device, it) } }
    }

    fun onConnected(device: BluetoothDevice) {
        if (!wanted() || !allowed() || !hasMessageStream(device)) return
        job?.cancel()
        job = scope.launch {
            for (attempt in 1..ATTEMPTS) {
                // Right after connecting the earbuds are still busy setting up their profiles.
                delay(1_500L * attempt)
                val battery = read(device) ?: continue
                val item = publish(device, battery)
                if (SettingsRepository.settings.value.budsCard) IslandController.announceBuds(item)
                break
            }
        }
    }

    fun onDisconnected(device: BluetoothDevice) {
        if (!allowed() || !hasMessageStream(device)) return
        job?.cancel()
        BudsRepository.state.value = null
        IslandController.removeBuds()
    }

    private fun publish(device: BluetoothDevice, battery: BudsBattery): BudsItem {
        val name = runCatching { device.alias ?: device.name }.getOrNull().orEmpty()
        val previous = BudsRepository.state.value?.takeIf { it.name == name }?.battery
        val item = BudsItem(name, battery.keepingCase(previous))
        readAt = SystemClock.elapsedRealtime()
        BudsRepository.state.value = item
        IslandController.updateBuds(item)
        return item
    }

    private fun hasMessageStream(device: BluetoothDevice) =
        runCatching { device.uuids?.contains(ParcelUuid(MessageStream)) == true }.getOrDefault(false)

    private fun connectedBuds(): BluetoothDevice? {
        if (!allowed()) return null
        val adapter = context.getSystemService(BluetoothManager::class.java).adapter ?: return null
        return runCatching {
            adapter.bondedDevices.firstOrNull { hasMessageStream(it) && isConnected(it) }
        }.getOrNull()
    }

    // There is no public way to ask a bonded device whether it is connected without waiting for a
    // profile proxy.
    private fun isConnected(device: BluetoothDevice) = runCatching {
        BluetoothDevice::class.java.getMethod("isConnected").invoke(device) as Boolean
    }.getOrDefault(false)

    private suspend fun read(device: BluetoothDevice): BudsBattery? {
        // While someone else is connected, the first attempt only ends that connection.
        readOnce(device)?.let { return it }
        delay(RETRY_MS)
        return readOnce(device)
    }

    private suspend fun readOnce(device: BluetoothDevice): BudsBattery? = withContext(Dispatchers.IO) {
        runCatching {
            device.createInsecureRfcommSocketToServiceRecord(MessageStream).use { socket ->
                // Reading blocks, only closing the socket ends it.
                val timeout = launch {
                    delay(READ_TIMEOUT_MS)
                    socket.close()
                }
                try {
                    socket.connect()
                    socket.inputStream.readBudsBattery()
                } finally {
                    timeout.cancel()
                }
            }
        }.getOrNull()
    }
}
