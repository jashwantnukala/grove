package app.grove

import android.content.Context
import android.database.SQLException
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import app.grove.rules.Mode
import app.grove.rules.ProfileRules
import app.grove.rules.Rules
import app.grove.rules.Windows
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class Profile(val name: String, val apps: Set<String>, val mode: Mode,
    val scheduled: Boolean, val start: Int, val end: Int,
    val allow: Boolean = false, val days: Int = 127, val id: String = name)

data class Verdict(val mode: Mode, val profiles: List<Profile>, val session: Boolean)

class ProfileSaveException(cause: Exception) : Exception("Could not save the blocking profile.", cause)

fun hhmm(m: Int) = "%02d:%02d".format(m / 60, m % 60)
fun minuteNow() = LocalTime.now().let { it.hour * 60 + it.minute }

class ProfileStore(private val c: Context) {
    private val p = c.getSharedPreferences("profiles", Context.MODE_PRIVATE)
    private val session = SessionStore(c)
    private fun boot() = Settings.Global.getInt(c.contentResolver, Settings.Global.BOOT_COUNT, 0)

    fun all(): List<Profile> = synchronized(Companion) {
        cache ?: runBlocking(Dispatchers.IO) {
            val saved = Db.get(c).profiles().all().associateBy { it.id }
            listOf("Study" to (540 to 720), "Work" to (600 to 1020),
                "Sleep" to (1320 to 420), "Digital Detox" to (1080 to 1200)).map { (n, t) ->
                saved[n]?.let { r ->
                    Profile(r.name, r.apps.split(",").filter { it.isNotEmpty() }.toSet(), Mode.valueOf(r.mode),
                        r.scheduled, r.start, r.end, r.allow, r.days, r.id)
                } ?: Profile(n, emptySet(), Mode.Gentle, false, t.first, t.second)
            }
        }.also { cache = it }
    }

    suspend fun save(x: Profile) = withContext(NonCancellable) {
        saveMutex.withLock {
            val profile = x.copy(name = x.name.trim())
            require(profile.name.isNotEmpty() && profile.name.length <= 32) { "Profile names must be 1 to 32 characters." }
            val profiles = try {
                withContext(Dispatchers.IO) {
                    val current = all()
                    require(current.any { it.id == profile.id }) { "Unknown profile." }
                    require(current.none {
                        it.id != profile.id && it.name.equals(profile.name, ignoreCase = true)
                    }) { "Profile names must be unique." }
                    Db.get(c).profiles().put(ProfileRow(profile.id, profile.name, profile.apps.joinToString(","),
                        profile.mode.name, profile.scheduled, profile.start, profile.end, profile.allow, profile.days))
                    current
                }
            } catch (e: SQLException) {
                throw saveFailure(e)
            } catch (e: IllegalStateException) {
                throw saveFailure(e)
            }
            synchronized(Companion) {
                cache = (cache ?: profiles).map { if (it.id == profile.id) profile else it }
            }
        }
    }

    private fun saveFailure(e: Exception): ProfileSaveException {
        Log.e("Grove", "Could not persist a blocking profile.", e)
        return ProfileSaveException(e)
    }

    fun hasTargets(x: Profile): Boolean {
        val candidates = Apps.blockable(c)
        val payments = if (x.allow) Apps.payments(c) else emptySet()
        return candidates.any { (pkg, _) ->
            ProfileRules.shouldBlock(true, pkg in x.apps, x.allow, pkg in payments)
        }
    }

    private companion object {
        var cache: List<Profile>? = null
        val saveMutex = Mutex()
    }

    /** Timed flags use the monotonic clock and lapse on reboot. */
    private fun live(key: String) = p.getInt("$key.boot", -1) == boot() && SystemClock.elapsedRealtime() < p.getLong(key, 0)
    private fun set(key: String, ms: Long) =
        p.edit().putLong(key, SystemClock.elapsedRealtime() + ms).putInt("$key.boot", boot()).apply()

    fun scheduleActive(x: Profile) = x.scheduled &&
        Windows.active(LocalDate.now().dayOfWeek.value - 1, minuteNow(), x.start, x.end, x.days) &&
        !live("skip.${x.id}")

    fun blocks(x: Profile, pkg: String): Boolean {
        val blockable = Apps.blockable(c).any { it.first == pkg }
        return blocks(x, pkg, blockable)
    }

    private fun blocks(x: Profile, pkg: String, blockable: Boolean): Boolean {
        val payment = x.allow && pkg in Apps.payments(c)
        return ProfileRules.shouldBlock(blockable, pkg in x.apps, x.allow, payment)
    }

    fun verdict(pkg: String): Verdict? {
        val blockable = Apps.blockable(c).any { it.first == pkg }
        val inSession = if (session.blocking()) session.profile else null
        val limit = if (blockable && UsageSource(c).reached(pkg))
            listOf(Profile("Daily limit", setOf(pkg), Mode.Firm, false, 0, 240)) else emptyList()
        val hits = if (blockable)
            all().filter { (it.id == inSession || scheduleActive(it)) && blocks(it, pkg, true) } + limit
        else emptyList()
        val mode = hits.maxOfOrNull { it.mode } ?: return null
        // A pass granted under a milder mode does not open a stricter block.
        if (live("pass.$pkg") && p.getInt("pass.$pkg.mode", 0) >= mode.ordinal) return null
        return Verdict(mode, hits, hits.any { it.id == inSession })
    }

    private fun day() = "passes." + Rules.day(System.currentTimeMillis(), ZoneId.systemDefault())
    fun firmPassesLeft() = 3 - p.getInt(day(), 0)

    fun pass(pkg: String, minutes: Int, mode: Mode) {
        set("pass.$pkg", minutes * 60_000L)
        p.edit().putInt("pass.$pkg.mode", mode.ordinal).apply()
        if (mode == Mode.Firm) p.edit().putInt(day(), p.getInt(day(), 0) + 1).apply()
    }

    /** Ends the session, or only the current window of a schedule. */
    fun exit(v: Verdict) {
        if (v.session) session.end()
        v.profiles.filter { scheduleActive(it) }
            .forEach { set("skip.${it.id}", Windows.minutesLeft(minuteNow(), it.end) * 60_000L) }
    }
}
