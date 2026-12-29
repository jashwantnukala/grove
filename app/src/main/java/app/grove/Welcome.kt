package app.grove

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun Welcome(done: () -> Unit) {
    val c = LocalContext.current
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(16.dp, androidx.compose.ui.Alignment.CenterVertically)) {
        Text("Grove", style = MaterialTheme.typography.displayMedium)
        Text("Focus and your forest grows.")
        Text("To block apps, Grove needs accessibility access. It sees which app is in front, " +
            "not what is on your screen, and nothing leaves your phone.")
        OutlinedButton({ c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Turn on protection") }
        Button(done, Modifier.fillMaxWidth()) { Text("Start using Grove") }
    }
}
