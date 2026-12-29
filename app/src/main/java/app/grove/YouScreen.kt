package app.grove

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun YouScreen() {
    val c = LocalContext.current
    var goal by remember { mutableIntStateOf(Goals(c).next) }
    fun change(by: Int) { goal = (goal + by).coerceIn(15, 480); Goals(c).change(goal) }
    fun open(action: String) = c.startActivity(Intent(action))
    var notificationsAllowed by remember { mutableStateOf(GroveNotifications.notificationsAllowed(c)) }
    var dailyReminder by remember { mutableStateOf(GroveNotifications.dailyReminderEnabled(c)) }
    val (savedHour, savedMinute) = GroveNotifications.dailyReminderTime(c)
    var reminderHour by remember { mutableIntStateOf(savedHour) }
    var reminderMinute by remember { mutableIntStateOf(savedMinute) }
    var pendingReminderEnable by remember { mutableStateOf(false) }
    var permissionMessage by remember { mutableStateOf("") }
    fun enableReminder() {
        GroveNotifications.setDailyReminderEnabled(c, true)
        dailyReminder = true
        pendingReminderEnable = false
        permissionMessage = ""
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsAllowed = GroveNotifications.notificationsAllowed(c)
        if (granted && notificationsAllowed && pendingReminderEnable) enableReminder()
        else if (pendingReminderEnable) {
            pendingReminderEnable = false
            permissionMessage = "Allow Grove notifications in Android settings to enable the reminder."
        }
    }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        notificationsAllowed = GroveNotifications.notificationsAllowed(c)
        if (notificationsAllowed && pendingReminderEnable) enableReminder()
        else if (pendingReminderEnable) {
            pendingReminderEnable = false
            permissionMessage = "Notifications are still off, so the reminder was not enabled."
        }
    }
    fun openNotificationSettings() {
        settingsLauncher.launch(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName))
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("You", style = MaterialTheme.typography.headlineLarge)
        GCard {
            Text("Daily focus goal", style = MaterialTheme.typography.titleLarge)
            Text("$goal minutes, from tomorrow")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ change(-15) }) { Text("15 less") }
                OutlinedButton({ change(15) }) { Text("15 more") }
            }
        }
        GCard {
            Text("Notifications", style = MaterialTheme.typography.titleLarge)
            Text(if (notificationsAllowed) "Focus and protection updates are enabled."
                else "Notifications are off. Focus sessions still work, but Grove cannot alert you while you’re away.")
            if (!notificationsAllowed) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    OutlinedButton({
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }) { Text("Allow notifications") }
                } else {
                    OutlinedButton(::openNotificationSettings) { Text("Notification settings") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Daily goal reminder")
                    Text("Off by default; gentle and only sent if your goal is unfinished.")
                }
                Switch(
                    checked = dailyReminder,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            GroveNotifications.setDailyReminderEnabled(c, false)
                            dailyReminder = false
                            permissionMessage = ""
                        } else if (notificationsAllowed) {
                            GroveNotifications.setDailyReminderEnabled(c, true)
                            dailyReminder = true
                            permissionMessage = ""
                        } else {
                            pendingReminderEnable = true
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else openNotificationSettings()
                        }
                    }
                )
            }
            OutlinedButton({
                TimePickerDialog(c, { _, hour, minute ->
                    reminderHour = hour
                    reminderMinute = minute
                    GroveNotifications.setDailyReminderTime(c, hour, minute)
                }, reminderHour, reminderMinute, true).show()
            }) { Text("Reminder time: %02d:%02d".format(reminderHour, reminderMinute)) }
            if (permissionMessage.isNotEmpty()) Text(permissionMessage)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && pendingReminderEnable.not() &&
                !notificationsAllowed && permissionMessage.isNotEmpty()) {
                OutlinedButton(::openNotificationSettings) { Text("Open notification settings") }
            }
        }
        GCard {
            Text("Protection", style = MaterialTheme.typography.titleLarge)
            when (Apps.advancedProtection(c)) {
                true -> Text("Android Advanced Protection is on, so accessibility blocking cannot run.")
                false -> Text("Android Advanced Protection is off.")
                null -> Text("Grove could not verify Android Advanced Protection. If it is on, Android may prevent accessibility blocking.")
            }
            Text(if (BlockService.connected) "Blocking service: running" else "Blocking service: not running")
            Button({ BlockService.instance?.test() }, enabled = BlockService.connected) { Text("Test blocking") }
            OutlinedButton({ open(Settings.ACTION_ACCESSIBILITY_SETTINGS) }) { Text("Accessibility settings") }
            Text(if (UsageSource(c).allowed()) "Usage access: on" else "Usage access: off")
            OutlinedButton({ open(Settings.ACTION_USAGE_ACCESS_SETTINGS) }) { Text("Usage access settings") }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Text("If Android restricts accessibility after a sideload, open Grove's App info menu and allow restricted settings, then try again.")
                OutlinedButton({
                    c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${c.packageName}")))
                }) { Text("Open Grove app info") }
            }
        }
        GCard {
            Text("Backup blocking", style = MaterialTheme.typography.titleLarge)
            Text("For phones where accessibility cannot be used. Needs usage access and display over other apps. " +
                "It reacts more slowly, uses more battery and must be reopened after a restart.")
            Text(if (FallbackService.running) "Running" else "Not running")
            OutlinedButton({ c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${c.packageName}"))) }) { Text("Display over other apps") }
        }
        GCard {
            Text("Keep Grove running", style = MaterialTheme.typography.titleLarge)
            Text(when (Build.MANUFACTURER.lowercase()) {
                "xiaomi", "redmi", "poco" -> "Allow Autostart for Grove and set its battery saver to No restrictions."
                "oppo", "realme", "oneplus" -> "Allow background activity and auto launch for Grove."
                "vivo", "iqoo" -> "Allow high background power use and autostart for Grove."
                "samsung" -> "Keep Grove out of Sleeping apps and set its battery use to Unrestricted."
                else -> "If blocking stops by itself, set Grove's battery use to Unrestricted."
            } + " Menu names can differ. Force stopping Grove ends protection.")
            OutlinedButton({ open(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }) { Text("Battery settings") }
        }
    }
}
