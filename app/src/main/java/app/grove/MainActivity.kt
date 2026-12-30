package app.grove

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.grove.rules.*
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay

private data class PendingFocusStart(val minutes: Int, val pomodoro: Boolean)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_DESTINATION = "app.grove.extra.DESTINATION"
        const val PAGE_TODAY = "Today"
        const val PAGE_START = "Start"
        const val PAGE_FOREST = "Forest"
    }

    @Inject lateinit var dao: SessionDao
    private var now by mutableIntStateOf(0)
    private var page by mutableStateOf("Today")
    private var subject by mutableStateOf("")
    private var chosen by mutableStateOf("Study")
    private var minutes by mutableIntStateOf(25)
    private var screenTime by mutableStateOf(false)
    private var giveUpAt by mutableLongStateOf(0)
    private var permissionRefresh by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        chosen = GroveQuickStartPreferences.profileId(this)
        minutes = GroveQuickStartPreferences.minutes(this)
        page = requestedPage(intent)
        val store = SessionStore(this)
        store.recoverPendingFinish()
        GroveNotifications.syncSession(this, store)
        GroveNotifications.scheduleDailyReminder(this)
        val apps = Apps.blockable(this)
        setContent {
            GroveTheme {
                val history by remember { dao.all() }.collectAsState(emptyList())
                val ledger by remember { dao.leaves() }.collectAsState(emptyList())
                val trees by remember { dao.trees() }.collectAsState(emptyList())
                var welcomed by remember { mutableStateOf(welcomed(this)) }
                LaunchedEffect(store.active, page) {
                    while (true) {
                        delay(
                            when {
                                store.active && page == "Today" -> 1_000
                                store.active -> 5_000
                                else -> 60_000
                            }
                        )
                        now++
                    }
                }
                var lastBackPress by remember { mutableLongStateOf(0L) }
                BackHandler(enabled = welcomed) {
                    if (page != "Today") {
                        page = "Today"
                        lastBackPress = 0
                    } else {
                        val pressedAt = SystemClock.elapsedRealtime()
                        if (lastBackPress != 0L && pressedAt - lastBackPress <= 2_000L) {
                            finish()
                        } else {
                            lastBackPress = pressedAt
                            Toast.makeText(this@MainActivity, "Press back again to exit Grove", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                if (!welcomed) Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Welcome(permissionRefresh) {
                        setWelcomed(this)
                        welcomed = true
                        if (BlockService.connected) page = "Blocking"
                    }
                } else {
                    now // the Start button follows the session state
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                listOf("Today" to Icons.Filled.Home, "Forest" to Icons.Filled.Star,
                                    "Stats" to Icons.Filled.DateRange, "You" to Icons.Filled.Person).forEach { (name, icon) ->
                                    NavigationBarItem(page == name, { page = name },
                                        icon = { Icon(icon, null) }, label = { Text(name) })
                                }
                            }
                        },
                        floatingActionButton = {
                            if (!store.active && page in listOf("Today", "Forest"))
                                ExtendedFloatingActionButton(
                                    onClick = { page = "Start" },
                                    icon = { Icon(Icons.Filled.PlayArrow, null) },
                                    text = { Text("Start") }
                                )
                        }) { pad ->
                        Box(Modifier.padding(pad).padding(horizontal = 20.dp)) {
                            when (page) {
                                "Today" -> Today(store, history, ledger.filter { it.day == today() }.sumOf { it.amount })
                                "Forest" -> ForestScreen(done(history), today(), ledger.sumOf { it.amount },
                                    trees.map { t -> Grown(t.day, t.minutes, t.species?.let { Species.valueOf(it) }) })
                                "Stats" -> Stats(history, apps, permissionRefresh)
                                "Start" -> Start(store)
                                "Blocking" -> BlockingScreen(ProfileStore(this@MainActivity), store, apps)
                                else -> Column {
                                    Button({ page = "Blocking" }, Modifier.fillMaxWidth()) { Text("Blocking profiles") }
                                    YouScreen(permissionRefresh) { page = "Blocking" }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        page = requestedPage(intent)
    }

    private fun requestedPage(intent: Intent): String = when (intent.getStringExtra(EXTRA_DESTINATION)) {
        PAGE_START -> if (SessionStore(this).active) PAGE_TODAY else PAGE_START
        PAGE_FOREST -> PAGE_FOREST
        else -> PAGE_TODAY
    }

    override fun onResume() {
        super.onResume()
        permissionRefresh++
        SessionStore(this).takeIf { it.active }?.let { GroveNotifications.syncSession(this, it) }
        if (ProtectionPreferences.backupBlockingEnabled(this) &&
            !BlockService.connected && Settings.canDrawOverlays(this) && UsageSource(this).allowed())
            startForegroundService(Intent(this, FallbackService::class.java))
        else if (!ProtectionPreferences.backupBlockingEnabled(this) && FallbackService.running)
            stopService(Intent(this, FallbackService::class.java))
    }

    private fun today() = Rules.day(System.currentTimeMillis(), ZoneId.systemDefault())
    private fun done(history: List<Session>) =
        history.asReversed().map { Done(it.day, it.minutes, it.completed) }

    private fun nextBlock(profiles: List<Profile>, store: ProfileStore): String {
        profiles.firstOrNull { store.scheduleActive(it) }?.let { return "${it.name} until ${hhmm(it.end)}" }
        val weekday = LocalDate.now().dayOfWeek.value - 1
        val minute = minuteNow()
        val next = profiles.filter { it.scheduled }.flatMap { p ->
            (0..7).filter { p.days and (1 shl (weekday + it) % 7) != 0 && (it > 0 || p.start > minute) }
                .map { Triple(it * 1440 + p.start, it, p) }
        }.minByOrNull { it.first } ?: return "No block scheduled"
        val day = when (next.second) { 0 -> "today"; 1 -> "tomorrow"; else -> "in ${next.second} days" }
        return "${next.third.name} $day at ${hhmm(next.third.start)}"
    }

    @Composable
    private fun Today(store: SessionStore, history: List<Session>, earned: Int) {
        now
        if (store.finishing || store.finishFailed) return SessionSaveStatus(store)
        if (store.running()) return Focus(store)
        val goals = Goals(this)
        val goal = goals.on(today())
        val mins = history.filter { it.day == today() }.sumOf { it.minutes }
        val streak = Forest.streakOf(done(history), today()) { goals.on(it) }
        val profiles = ProfileStore(this)
        val allProfiles = profiles.all()
        val hasBlockingTargets = remember(allProfiles) {
            allProfiles.any(profiles::hasTargets)
        }
        val protectionConnected = protectedNow()
        val usage = UsageSource(this)
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)) {
            item { Text("Today", style = MaterialTheme.typography.headlineLarge) }
            item {
                GCard {
                    Ring(mins / goal.toFloat(), "$mins/$goal")
                    Text("Focus minutes")
                    Text("${streak.current}-day streak, ${streak.freezes} freezes. $earned Leaves today.", color = AmberInk)
                }
            }
            item {
                GCard {
                    Text(
                        when {
                            !protectionConnected -> "Blocking service is not connected"
                            hasBlockingTargets -> "Blocking service is connected"
                            else -> "Blocking is connected, but no apps are selected"
                        },
                        style = MaterialTheme.typography.titleLarge)
                    if (!hasBlockingTargets) Text("Choose apps in a profile before expecting Grove to block them.")
                    Text(nextBlock(allProfiles, profiles))
                    if (!protectionConnected || !hasBlockingTargets) OutlinedButton({
                        page = if (protectionConnected) "Blocking" else "You"
                    }) {
                        Text(if (protectionConnected) "Choose apps to block" else "Set up protection")
                    }
                }
            }
            if (usage.allowed()) item {
                val used = usage.today_().values.sum()
                GCard {
                    Text("Screen time today", style = MaterialTheme.typography.titleLarge)
                    Text("${used / 3_600_000} h ${used / 60_000 % 60} min")
                }
            }
        }
    }

    @Composable
    private fun Start(store: SessionStore) {
        val context = this@MainActivity
        val profileStore = remember { ProfileStore(this) }
        val profiles = profileStore.all()
        val selectedProfile = profiles.firstOrNull { it.id == chosen }
        val hasTargets = remember(selectedProfile) {
            selectedProfile?.let(profileStore::hasTargets) == true
        }
        val protectionAvailable = protectedNow() && hasTargets
        var notificationsAllowed by remember { mutableStateOf(GroveNotifications.notificationsAllowed(context)) }
        var permissionDenied by remember { mutableStateOf(false) }
        var pendingStart by remember { mutableStateOf<PendingFocusStart?>(null) }
        var showNotificationRationale by remember { mutableStateOf(false) }
        fun go(length: Int, pomo: Boolean = false) {
            giveUpAt = 0
            val canPause = selectedProfile?.let { Rules.canPause(it.mode) } == true
            if (store.startIfInactive(chosen, length, subject.trim(), pomo, hasTargets, canPause)) {
                GroveQuickStartPreferences.save(context, chosen, if (length > 0) length else minutes)
            }
            page = "Today"
        }
        fun startPendingWithoutNotifications() {
            GroveNotifications.markSessionPermissionPrompted(context)
            showNotificationRationale = false
            pendingStart?.let { go(it.minutes, it.pomodoro) }
            pendingStart = null
        }
        val notificationPermission = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            notificationsAllowed = GroveNotifications.notificationsAllowed(context)
            permissionDenied = !granted && !notificationsAllowed
            pendingStart?.let { go(it.minutes, it.pomodoro) }
            pendingStart = null
        }
        val notificationSettings = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) {
            notificationsAllowed = GroveNotifications.notificationsAllowed(context)
            pendingStart?.let { go(it.minutes, it.pomodoro) }
            pendingStart = null
        }
        fun begin(length: Int, pomo: Boolean = false) {
            if (notificationsAllowed || GroveNotifications.sessionPermissionPrompted(context)) {
                go(length, pomo)
            } else {
                pendingStart = PendingFocusStart(length, pomo)
                showNotificationRationale = true
            }
        }
        fun openNotificationSettings() {
            notificationSettings.launch(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)) {
            item { Text("Start focusing", style = MaterialTheme.typography.headlineLarge) }
            item { OutlinedTextField(subject, { subject = it }, Modifier.fillMaxWidth(), label = { Text("Subject (optional)") }) }
            item {
                GCard {
                    Text("Block with")
                    profiles.forEach { FilterChip(it.id == chosen, { chosen = it.id }, { Text(it.name) }) }
                    TextButton({ page = "Blocking" }) { Text("Choose blocked apps") }
                }
            }
            if (!protectionAvailable) item {
                GCard {
                    Text("This session will start without app blocking.")
                    Text("You can still focus, but Grove has not confirmed protection for this profile.")
                    OutlinedButton({ page = "You" }) { Text("Set up protection") }
                }
            }
            if (!notificationsAllowed) item {
                GCard {
                    Text("Focus notifications are off", style = MaterialTheme.typography.titleLarge)
                    Text("Your session still works, but Grove cannot notify you about session changes while you’re away.")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OutlinedButton({
                            GroveNotifications.markSessionPermissionPrompted(context)
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }) { Text("Allow notifications") }
                    } else {
                        OutlinedButton(::openNotificationSettings) { Text("Notification settings") }
                    }
                    if (permissionDenied) OutlinedButton(::openNotificationSettings) {
                        Text("Open notification settings")
                    }
                }
            }
            item {
                GCard {
                    Text("$minutes minutes", style = MaterialTheme.typography.displayMedium)
                    Slider(minutes.toFloat(), { minutes = (it / 5).toInt() * 5 }, valueRange = 10f..180f)
                    Button({ begin(minutes) }, Modifier.fillMaxWidth()) { Text("Start countdown") }
                    OutlinedButton({ begin(0, true) }, Modifier.fillMaxWidth()) { Text("Start Pomodoro") }
                    OutlinedButton({ begin(0) }, Modifier.fillMaxWidth()) { Text("Start stopwatch") }
                }
            }
        }
        if (showNotificationRationale) AlertDialog(
            onDismissRequest = ::startPendingWithoutNotifications,
            title = { Text("Stay up to date during focus?") },
            text = {
                Text(
                    "Grove can show your running timer, Pomodoro breaks, and when a session ends. " +
                        "Android will ask to allow notifications. This is optional; your session can start without alerts."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    GroveNotifications.markSessionPermissionPrompted(context)
                    showNotificationRationale = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openNotificationSettings()
                    }
                }) { Text("Continue to permission") }
            },
            dismissButton = {
                TextButton(::startPendingWithoutNotifications) { Text("Start without alerts") }
            }
        )
    }

    @Composable
    private fun Focus(store: SessionStore) {
        if (store.finishing || store.finishFailed) return SessionSaveStatus(store)
        now
        val f = store.focused()
        val phase = if (store.pomodoro) Rules.pomodoro(f) else null
        val profileStore = remember { ProfileStore(this) }
        val profile = profileStore.all().first { it.id == (store.profile ?: chosen) }
        val hasTargets = remember(profile) { profileStore.hasTargets(profile) }
        val protecting = protectedNow() && hasTargets
        val onBreak = phase?.onBreak == true
        Column(Modifier.fillMaxSize(), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            GrowingTree((phase?.focus ?: f) / 60_000f)
            Text(clock(phase?.left ?: if (store.planned > 0) store.planned - f else f),
                style = MaterialTheme.typography.displayLarge)
            Text(if (store.paused) "Paused, ${clock(store.pauseLeft.coerceAtLeast(0))} of pause left"
                else if (onBreak) "Break. Apps are open." else "Focus")
            Text(if (protecting) "Blocking service connected for ${profile.name} (${profile.mode})"
                else "Not blocking any app")
            if (!protecting) {
                Text("This session is unprotected.")
                OutlinedButton({ page = "You" }) { Text("Set up protection") }
            }
            if (protecting && profile.mode == Mode.Locked && !onBreak)
                Text("To leave early, open a blocked app and use Emergency exit.")
            else {
                if (store.paused) Button({ store.resume() }) { Text("Resume") }
                else if (!onBreak && store.pauseAllowed && store.pauseLeft > 0)
                    OutlinedButton({ store.pause() }) { Text("Pause") }
                val firm = protecting && profile.mode == Mode.Firm
                val wait = (giveUpAt - SystemClock.elapsedRealtime() + 999) / 1000
                TextButton({
                    if (firm && giveUpAt == 0L) giveUpAt = SystemClock.elapsedRealtime() + 60_000
                    else { store.end(); giveUpAt = 0 }
                }, enabled = !firm || giveUpAt == 0L || wait <= 0) {
                    Text(
                        if (firm && giveUpAt != 0L && wait > 0) "Give up in $wait s"
                        else if (store.planned == 0L) "Finish session" else "Give up session"
                    )
                }
            }
        }
    }

    @Composable
    private fun SessionSaveStatus(store: SessionStore) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (store.finishFailed) "Grove could not save this session yet."
                else "Saving your session...",
                style = MaterialTheme.typography.titleLarge
            )
            if (store.finishFailed) {
                Text("Keep Grove open and retry. Your session is still saved on this phone.")
                Button({ store.retryFinish() }) { Text("Retry saving") }
            }
        }
    }

    @Composable
    private fun Stats(history: List<Session>, apps: List<Pair<String, String>>, permissionRefresh: Int) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!screenTime, { screenTime = false }, { Text("Focus") })
                FilterChip(screenTime, { screenTime = true }, { Text("Screen time") })
            }
            if (screenTime) ScreenTimeScreen(apps, permissionRefresh) else {
            val week = (6 downTo 0).map { today() - it }
                .map { d -> d to history.filter { it.day == d }.sumOf { it.minutes } }
            val max = week.maxOf { it.second }.coerceAtLeast(1)
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    GCard {
                        Text("Last 7 days", style = MaterialTheme.typography.titleLarge)
                        week.forEach { (d, m) ->
                            Text("${LocalDate.ofEpochDay(d).dayOfWeek.name.take(3)}  $m min")
                            Box(Modifier.fillMaxWidth(m / max.toFloat()).height(10.dp)
                                .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small))
                        }
                    }
                }
                if (history.isEmpty()) item { Text("Finished sessions appear here.") }
                items(history, key = { it.id }) {
                    Text("${LocalDate.ofEpochDay(it.day)}  ${it.subject.ifEmpty { "Focus" }}: ${it.minutes} min" +
                        (if (it.completed) "" else " (given up)") + if (it.verified) "" else " (unverified)")
                }
            }
            }
        }
    }
}
