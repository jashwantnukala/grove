package app.grove

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private fun dur(ms: Long) = "${ms / 3_600_000} h ${ms / 60_000 % 60} min"

@Composable
fun ScreenTimeScreen(apps: List<Pair<String, String>>, permissionRefresh: Int) {
    val c = LocalContext.current
    val source = remember { UsageSource(c) }
    val usageAllowed = remember(permissionRefresh) { source.allowed() }
    var version by remember { mutableIntStateOf(0) }
    var editingApp by remember { mutableStateOf<Pair<String, String>?>(null) }
    var limitText by remember { mutableStateOf("") }
    val used = remember(version, permissionRefresh) { source.today_() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            version++
        }
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Screen time", style = MaterialTheme.typography.headlineLarge) }
        if (!usageAllowed) item {
            Text("Grove needs usage access to count screen time and apply daily limits. The data stays on this phone.")
            Button({ c.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text("Turn on usage access") }
            Text("After turning it on, open this tab again.")
        } else {
            item { Text("${dur(used.values.sum())} today") }
            val week = source.week()
            val max = week.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
            items(week) { (day, ms) ->
                Text("$day: ${dur(ms)}")
                Box(Modifier.fillMaxWidth(ms / max.toFloat()).height(8.dp).background(MaterialTheme.colorScheme.primary))
            }
            item {
                Text("Daily limits", style = MaterialTheme.typography.titleLarge)
                Text("When reached, Firm mode applies until 4:00 local time; available timed passes can still open the app.")
            }
            items(apps.sortedByDescending { used[it.first] ?: 0L }, key = { it.first }) { (pkg, name) ->
                val limit = source.limit(pkg)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name)
                        Text("${dur(used[pkg] ?: 0L)} today")
                    }
                    OutlinedButton({
                        limitText = if (limit > 0) limit.toString() else ""
                        editingApp = pkg to name
                    }) { Text(if (limit == 0) "Set limit" else "$limit min") }
                }
            }
        }
    }
    editingApp?.let { (pkg, name) ->
        val parsedLimit = limitText.toIntOrNull()?.takeIf { it in 1..1440 }
        AlertDialog(
            onDismissRequest = { editingApp = null },
            title = { Text("Daily limit for $name") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        limitText,
                        { limitText = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text("Minutes per day") },
                        isError = parsedLimit == null
                    )
                    if (parsedLimit == null) Text("Enter a whole number from 1 to 1440.")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val minutes = parsedLimit ?: return@TextButton
                        source.setLimit(pkg, minutes)
                        version++
                        editingApp = null
                    },
                    enabled = parsedLimit != null
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (source.limit(pkg) > 0) {
                        TextButton({
                            source.setLimit(pkg, 0)
                            version++
                            editingApp = null
                        }) { Text("Remove") }
                    }
                    TextButton({ editingApp = null }) { Text("Cancel") }
                }
            }
        )
    }
}
