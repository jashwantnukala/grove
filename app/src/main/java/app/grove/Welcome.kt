package app.grove

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun Welcome(refreshKey: Int, done: () -> Unit) {
    val c = LocalContext.current
    val serviceEnabled = remember(refreshKey) { PermissionChecks.accessibilityServiceEnabled(c) }
    val serviceConnected = BlockService.connected
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Grove", style = MaterialTheme.typography.displayMedium)
        Text("Make room for the things you came here to do.", style = MaterialTheme.typography.headlineSmall)
        Text("Every focus session grows a forest that stays yours.")

        GCard {
            Text("Your focus stays yours", style = MaterialTheme.typography.titleLarge)
            Text("The timer, sessions, and forest work without an account or internet connection.")
            Text("Blocking is optional. You can use Grove as a focus timer without enabling special access.")
        }

        GCard {
            Text("Set up app blocking", style = MaterialTheme.typography.titleLarge)
            Text(
                "To block the apps you choose, Grove needs Android Accessibility access. " +
                    "This is a Settings switch, not a pop-up permission. Android will show Grove in its " +
                    "Accessibility list."
            )
            Text(
                "Grove checks which app is open to match your blocklist. It does not read screen text " +
                    "or send app activity off this phone. Blocking is optional, and you can switch it off " +
                    "in Android Settings or uninstall Grove at any time."
            )
            when {
                serviceConnected -> Text("Protection is connected. Choose apps to block after setup.")
                serviceEnabled -> Text("Enabled in Android Settings; waiting for the service to connect.")
                else -> Text("Not enabled. You can set this up now or continue without blocking.")
            }
            OutlinedButton(
                onClick = {
                    if (ProtectionPreferences.accessibilityConsentAccepted(c)) {
                        c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    } else {
                        showAccessibilityDisclosure = true
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (serviceEnabled) "Open Accessibility settings" else "Review and set up blocking")
            }
            if (serviceEnabled) {
                Text("After enabling Grove, return here. Choose apps to block in your Study profile.")
            } else {
                Text("In Settings, tap Grove, turn on the service, and approve Android's confirmation. " +
                    "Android Advanced Protection may prevent this service from being enabled.")
            }
        }

        Button(done, Modifier.fillMaxWidth()) {
            Text(if (serviceConnected) "Continue to Grove" else "Use Grove without blocking")
        }
        TextButton(done, Modifier.fillMaxWidth()) {
            Text("You can set up protection later under You.")
        }
    }
    if (showAccessibilityDisclosure) AccessibilityDisclosureDialog(
        onDismissRequest = { showAccessibilityDisclosure = false },
        onAgree = {
            ProtectionPreferences.acceptAccessibilityDisclosure(c)
            showAccessibilityDisclosure = false
            c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    )
}
