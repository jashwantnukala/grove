package app.grove

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import app.grove.rules.Mode
import app.grove.rules.Windows
import kotlinx.coroutines.launch

@Composable
fun BlockingScreen(store: ProfileStore, session: SessionStore, apps: List<Pair<String, String>>) {
    var selectedId by remember { mutableStateOf("Study") }
    var version by remember { mutableIntStateOf(0) }
    var editingStart by remember { mutableStateOf<Boolean?>(null) }
    var timeText by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val all = remember(version) { store.all() }
    val x = all.first { it.id == selectedId }
    var editedName by remember(x.id, x.name) { mutableStateOf(x.name) }
    val duplicateName = all.any {
        it.id != x.id && it.name.equals(editedName.trim(), ignoreCase = true)
    }
    val locked = store.scheduleActive(x) || (session.active && session.profile == x.id)
    fun save(n: Profile) {
        if (saving) return
        saving = true
        saveError = null
        scope.launch {
            try {
                store.save(n)
                version++
            } catch (e: IllegalArgumentException) {
                saveError = e.message ?: "Check the profile settings."
            } catch (e: ProfileSaveException) {
                saveError = "Grove could not save this profile. Check storage and try again."
            } finally {
                saving = false
            }
        }
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp)) {
        item {
            Text("Blocking", style = MaterialTheme.typography.headlineLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                all.forEach { FilterChip(it.id == selectedId, { selectedId = it.id }, { Text(it.name) }) }
            }
        }
        if (saving || saveError != null) item {
            Text(
                if (saving) "Saving profile..." else saveError.orEmpty(),
                color = if (saveError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
        if (locked) item { GCard { Text("${x.name} is active, so it can be edited after it ends.") } }
        else {
            item {
                GCard {
                    Text("Profile name", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        editedName,
                        { editedName = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !saving,
                        singleLine = true,
                        label = { Text("Name") },
                        isError = editedName.isBlank() || editedName.length > 32 || duplicateName
                    )
                    if (duplicateName) Text("Each profile needs a different name.")
                    Button(
                        onClick = { save(x.copy(name = editedName.trim())) },
                        enabled = editedName.isNotBlank() && editedName.length <= 32 &&
                            !duplicateName && editedName.trim() != x.name && !saving
                    ) { Text("Save name") }
                }
            }
            item {
                GCard {
                    Text("Strictness", style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Mode.entries.forEach {
                            FilterChip(x.mode == it, { save(x.copy(mode = it)) }, { Text(it.name) }, enabled = !saving)
                        }
                    }
                    Text(when (x.mode) {
                        Mode.Gentle -> "A short pause and a reason, then 5 to 15 minutes."
                        Mode.Firm -> "Three short passes a day, each after a wait."
                        Mode.Locked -> "No passes. Emergency exit after 2 minutes."
                    })
                }
            }
            item {
                GCard {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Schedule", style = MaterialTheme.typography.titleLarge)
                        Switch(x.scheduled, { save(x.copy(scheduled = it)) }, enabled = !saving)
                    }
                    if (x.scheduled) {
                        Row {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                                val on = x.days and (1 shl i) != 0
                                Box(Modifier.weight(1f).height(48.dp).padding(2.dp)
                                    .background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, CircleShape)
                                    .toggleable(value = on, enabled = !saving) {
                                        save(x.copy(days = x.days xor (1 shl i)))
                                    }, Alignment.Center) { Text(d) }
                            }
                        }
                        OutlinedButton(onClick = {
                            timeText = hhmm(x.start)
                            editingStart = true
                        }, enabled = !saving) { Text("Starts ${hhmm(x.start)}") }
                        OutlinedButton(onClick = {
                            timeText = hhmm(x.end)
                            editingStart = false
                        }, enabled = !saving) { Text("Ends ${hhmm(x.end)}") }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Allow only ticked apps")
                    Switch(x.allow, { save(x.copy(allow = it, apps = emptySet())) }, enabled = !saving)
                }
                Text(if (x.allow) "Apps to allow (payment apps are always allowed)" else "Apps to block",
                    style = MaterialTheme.typography.titleLarge)
                if (x.allow && x.apps.isEmpty())
                    Text("No apps are allowed yet, so all blockable apps will be blocked.")
            }
            items(apps, key = { it.first }) { (pkg, label) ->
                fun set(on: Boolean) = save(x.copy(apps = if (on) x.apps + pkg else x.apps - pkg))
                Row(
                    Modifier.fillMaxWidth().toggleable(value = pkg in x.apps, enabled = !saving) { set(it) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(pkg in x.apps, { set(it) }, enabled = !saving)
                    Text(label)
                }
            }
        }
    }
    editingStart?.let { isStart ->
        val parsedTime = Windows.parseTime(timeText)
        AlertDialog(
            onDismissRequest = { editingStart = null },
            title = { Text(if (isStart) "Schedule start" else "Schedule end") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        timeText,
                        { timeText = it },
                        enabled = !saving,
                        singleLine = true,
                        label = { Text("24-hour time, HH:mm") },
                        isError = parsedTime == null
                    )
                    if (parsedTime == null) Text("Enter a time from 00:00 to 23:59.")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val minute = parsedTime ?: return@TextButton
                        save(if (isStart) x.copy(start = minute) else x.copy(end = minute))
                        editingStart = null
                    },
                    enabled = parsedTime != null && !saving
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton({ editingStart = null }) { Text("Cancel") }
            }
        )
    }
}
