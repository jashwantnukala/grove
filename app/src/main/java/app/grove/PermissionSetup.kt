package app.grove

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val PROTECTION_PREFERENCES = "grove_protection"
private const val ACCESSIBILITY_CONSENT = "accessibility_disclosure_accepted"
private const val BACKUP_BLOCKING_ENABLED = "backup_blocking_enabled"

object ProtectionPreferences {
    fun accessibilityConsentAccepted(context: Context): Boolean =
        context.getSharedPreferences(PROTECTION_PREFERENCES, Context.MODE_PRIVATE)
            .getBoolean(ACCESSIBILITY_CONSENT, false)

    fun acceptAccessibilityDisclosure(context: Context) {
        context.getSharedPreferences(PROTECTION_PREFERENCES, Context.MODE_PRIVATE)
            .edit().putBoolean(ACCESSIBILITY_CONSENT, true).apply()
    }

    fun backupBlockingEnabled(context: Context): Boolean =
        context.getSharedPreferences(PROTECTION_PREFERENCES, Context.MODE_PRIVATE)
            .getBoolean(BACKUP_BLOCKING_ENABLED, false)

    fun setBackupBlockingEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PROTECTION_PREFERENCES, Context.MODE_PRIVATE)
            .edit().putBoolean(BACKUP_BLOCKING_ENABLED, enabled).apply()
    }
}

object PermissionChecks {
    fun accessibilityServiceEnabled(context: Context): Boolean {
        val component = ComponentName(context, BlockService::class.java)
        return context.getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { service ->
                val enabledService = service.resolveInfo?.serviceInfo
                enabledService != null && enabledService.packageName == component.packageName &&
                    enabledService.name == component.className
            }
    }

    fun usageAccessGranted(context: Context): Boolean = UsageSource(context).allowed()

    fun overlayAccessGranted(context: Context): Boolean = Settings.canDrawOverlays(context)
}

@Composable
fun AccessibilityDisclosureDialog(
    onDismissRequest: () -> Unit,
    onAgree: () -> Unit
) {
    var acknowledged by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Before enabling app blocking") },
        text = {
            Column(
                Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Grove receives app-switch events to identify which app is open and compare it " +
                        "with the apps you selected to block."
                )
                Text(
                    "Grove does not retrieve screen text or read what you do inside other apps. " +
                        "The app identity is processed on this phone and is not uploaded or shared."
                )
                Text(
                    "This service is only for the app-blocking feature; Grove is not an accessibility " +
                        "tool. You can switch it off in Android Settings or uninstall Grove at any time."
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(acknowledged, { acknowledged = it })
                    Spacer(Modifier.width(8.dp))
                    Text("I understand and agree to let Grove use app-switch events to block the apps I choose.")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAgree, enabled = acknowledged) {
                Text("Agree and continue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) { Text("Not now") }
        }
    )
}
