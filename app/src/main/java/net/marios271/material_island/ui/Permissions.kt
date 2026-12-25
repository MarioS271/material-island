package net.marios271.material_island.ui

import androidx.annotation.RequiresApi
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import net.marios271.material_island.service.IslandAccessibilityService
import net.marios271.material_island.service.IslandNotificationListener

data class PermissionState(val overlay: Boolean, val notifications: Boolean, val bluetooth: Boolean)

private fun Context.readPermissions(): PermissionState {
    val service = ComponentName(this, IslandAccessibilityService::class.java)
    val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
    return PermissionState(
        overlay = enabled.split(':').any { ComponentName.unflattenFromString(it) == service },
        notifications = packageName in NotificationManagerCompat.getEnabledListenerPackages(this),
        bluetooth = ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED,
    )
}

/** Refreshes whenever the user returns from the system settings. */
@Composable
fun rememberPermissions(): PermissionState {
    val context = LocalContext.current
    var state by remember { mutableStateOf(context.readPermissions()) }
    LifecycleResumeEffect(Unit) {
        state = context.readPermissions()
        onPauseOrDispose { }
    }
    return state
}

fun Context.openAccessibilitySettings() = startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

fun Context.openNotificationAccess() {
    val component = ComponentName(this, IslandNotificationListener::class.java).flattenToString()
    try {
        startActivity(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component),
        )
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}

/** Opens the system page where live updates (status bar chips) of an app are switched on or off. */
@RequiresApi(36)
fun Context.openLiveUpdateSettings(packageName: String) {
    fun intent(action: String) = Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    try {
        startActivity(intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        startActivity(intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS))
    }
}
