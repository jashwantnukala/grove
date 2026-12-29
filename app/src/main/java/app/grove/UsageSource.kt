package app.grove

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.util.Log
import app.grove.rules.AppEvent
import app.grove.rules.Bonus
import app.grove.rules.Usage
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.Executors

class UsageSource(private val c: Context) {
    private val p = c.getSharedPreferences("usage", Context.MODE_PRIVATE)

    fun allowed() = c.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED

    private fun today() = LocalDateTime.now().minusHours(4).toLocalDate()
    private fun startOf(d: LocalDate) = d.atTime(4, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun read(from: Long, to: Long): Map<String, Long> {
        val lookback = 24 * 60 * 60 * 1000L
        val events = c.getSystemService(UsageStatsManager::class.java)
            .queryEvents((from - lookback).coerceAtLeast(0), to)
        val e = UsageEvents.Event()
        val list = mutableListOf<AppEvent>()
        while (events.getNextEvent(e)) {
            val resumed = e.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            if (resumed || e.eventType == UsageEvents.Event.ACTIVITY_PAUSED)
                list.add(AppEvent(e.packageName, e.className ?: "", e.timeStamp, resumed))
        }
        val home = c.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
        return Usage.totals(list, to, from) - setOfNotNull(home, "com.android.systemui")
    }

    /** Today's use per app. Also saves daily totals, because Android drops old events. */
    fun today_(): Map<String, Long> {
        if (!allowed()) return emptyMap()
        val now = System.currentTimeMillis()
        if (now - at in 0..15_000) return cache
        val d = today()
        cache = read(startOf(d), now)
        at = now
        val current = cache
        val currentTotal = current.values.sum()
        val currentKey = "d${d.toEpochDay()}"
        val edit = p.edit()
        if (currentTotal > p.getLong(currentKey, 0)) edit.putLong(currentKey, currentTotal)
        val previousDay = d.minusDays(1)
        val previous = read(startOf(previousDay), startOf(d))
        val y = previous.values.sum()
        // Keep the larger figure: a later read may have lost older events.
        val key = "d${d.toEpochDay() - 1}"
        if (y > p.getLong(key, 0)) edit.putLong(key, y)
        edit.apply()
        persistUsage(d.toEpochDay(), current)
        persistUsage(previousDay.toEpochDay(), previous)
        return cache
    }

    /** Only days that were actually recorded. */
    fun week(): List<Pair<LocalDate, Long>> = (6 downTo 0).map { today().minusDays(it.toLong()) }
        .filter { p.contains("d${it.toEpochDay()}") }.map { it to p.getLong("d${it.toEpochDay()}", 0) }

    fun limit(pkg: String) = p.getInt("limit.$pkg", 0)
    fun setLimit(pkg: String, minutes: Int) {
        require(minutes in 0..1440) { "A daily app limit must be between 0 and 1440 minutes." }
        val day = today().toEpochDay()
        val old = limit(pkg)
        val setOnDay = if (old == 0) day else p.getLong("set.$pkg", day)
        val raisedOnDay = if (old > 0 && (minutes == 0 || minutes > old)) day
            else p.getLong("raised.$pkg", Long.MIN_VALUE).takeUnless { it == Long.MIN_VALUE }
        val edit = p.edit().putInt("limit.$pkg", minutes)
        if (old == 0) edit.putLong("set.$pkg", day)
        if (old > 0 && (minutes == 0 || minutes > old)) {
            edit.putLong("raised", day).putLong("raised.$pkg", day)
        }
        edit.apply()
        persist { it.putLimit(AppLimit(pkg, minutes, setOnDay, raisedOnDay)) }
    }

    /** Yesterday's day number if its bonus was earned. */
    fun bonusDay(connectedMs: Long): Long? {
        if (!allowed()) return null
        val d = today().minusDays(1)
        val day = d.toEpochDay()
        val limits = p.all.keys.filter { it.startsWith("limit.") }.map { it.removePrefix("limit.") }
            .associateWith { limit(it) }.filterValues { it > 0 }
        val ok = Bonus.earned(day, limits, limits.keys.associateWith { p.getLong("set.$it", day) },
            p.getLong("raised", 0), read(startOf(d), startOf(d.plusDays(1))),
            connectedMs >= System.currentTimeMillis() - startOf(d))
        return if (ok) day else null
    }
    fun reached(pkg: String) = limit(pkg) > 0 && (today_()[pkg] ?: 0L) >= limit(pkg) * 60_000L

    private fun persistUsage(day: Long, usage: Map<String, Long>) {
        if (usage.isEmpty()) return
        persist { dao ->
            val merged = dao.dailyUsage(day).associate { it.packageName to it.millis }.toMutableMap()
            usage.forEach { (pkg, millis) -> merged[pkg] = maxOf(millis, merged[pkg] ?: 0L) }
            dao.putDailyUsage(merged.map { (pkg, millis) -> DailyUsage(day, pkg, millis) })
        }
    }

    private fun persist(write: (UsageDao) -> Unit) {
        writer.execute {
            try {
                write(Db.get(c).usage())
            } catch (e: Exception) {
                Log.e("Grove", "Could not persist usage data to Room.", e)
            }
        }
    }

    private companion object {
        @Volatile var at = 0L
        @Volatile var cache = emptyMap<String, Long>()
        val writer = Executors.newSingleThreadExecutor()
    }
}
