package app.grove

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.grove.rules.Rules
import app.grove.rules.SessionVerification
import app.grove.rules.SessionRewards
import app.grove.rules.Species
import java.time.ZoneId
import java.util.UUID
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.Flow

@Entity data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long, val subject: String, val minutes: Int, val completed: Boolean, val verified: Boolean)

/** Append-only: rows are never changed or removed. */
@Entity data class Leaf(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val day: Long, val amount: Int, val reason: String)

@Entity data class Tree(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val day: Long, val minutes: Int, val species: String?)

@Entity data class ProfileRow(@PrimaryKey val id: String, val name: String, val apps: String, val mode: String,
    val scheduled: Boolean, val start: Int, val end: Int, val allow: Boolean, val days: Int)

@Entity(indices = [Index(value = ["sessionKey", "type"], unique = true)])
data class SessionEvent(
    @PrimaryKey val eventId: String,
    val sessionKey: String,
    val sessionId: Long,
    val type: String,
    val wallTime: Long)

@Entity data class AppLimit(
    @PrimaryKey val packageName: String,
    val minutes: Int,
    val setOnDay: Long,
    val raisedOnDay: Long?)

@Entity(primaryKeys = ["day", "packageName"])
data class DailyUsage(val day: Long, val packageName: String, val millis: Long)

@Dao interface ProfileDao {
    @Query("SELECT * FROM ProfileRow") fun all(): List<ProfileRow>
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun put(row: ProfileRow)
}

@Dao interface UsageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putLimit(limit: AppLimit)
    @Query("SELECT * FROM AppLimit WHERE packageName = :packageName") fun limit(packageName: String): AppLimit?
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putDailyUsage(rows: List<DailyUsage>)
    @Query("SELECT * FROM DailyUsage WHERE day = :day") fun dailyUsage(day: Long): List<DailyUsage>
}

@Dao interface SessionDao {
    @Insert fun insertTree(t: Tree)
    @Query("SELECT * FROM Tree ORDER BY id") fun trees(): Flow<List<Tree>>
    @Query("SELECT COALESCE(SUM(amount), 0) FROM Leaf") fun total(): Int
    @Insert fun insertSession(s: Session): Long
    @Insert fun insertLeaf(l: Leaf)
    @Insert(onConflict = OnConflictStrategy.IGNORE) fun insertEvent(e: SessionEvent): Long
    @Query("UPDATE SessionEvent SET sessionId = :sessionId WHERE eventId = :eventId")
    fun linkEvent(eventId: String, sessionId: Long)
    @Query("SELECT * FROM Leaf") fun leaves(): Flow<List<Leaf>>
    @Query("SELECT COALESCE(SUM(amount), 0) FROM Leaf WHERE day = :day") fun earned(day: Long): Int
    @Query("SELECT COUNT(*) FROM Leaf WHERE day = :day AND reason = :reason") fun count(day: Long, reason: String): Int
    @Transaction fun award(day: Long, amount: Int, reason: String) {
        val amountToAdd = minOf(amount, (Rules.DAILY_CAP - earned(day)).coerceAtLeast(0))
        if (amountToAdd > 0) insertLeaf(Leaf(day = day, amount = amountToAdd, reason = reason))
    }
    @Transaction fun awardOnce(day: Long, amount: Int, reason: String) {
        if (count(day, reason) == 0) award(day, amount, reason)
    }
    @Transaction fun finishSession(s: Session, sessionKey: String, wallTime: Long) {
        val eventId = UUID.randomUUID().toString()
        if (insertEvent(SessionEvent(eventId, sessionKey, 0, "finished", wallTime)) == -1L) return
        val sessionId = insertSession(s)
        linkEvent(eventId, sessionId)

        val reward = SessionRewards.forSession(s.minutes, s.completed, earned(s.day))
        if (reward.leaves > 0) award(s.day, reward.leaves, "session")
        if (reward.growsTree) insertTree(Tree(day = s.day, minutes = s.minutes,
            species = if (reward.wilted) null else Species.entries.last { it.cost <= total() }.name))
    }
    @Query("SELECT * FROM Session") fun list(): List<Session>
    @Query("SELECT * FROM Session ORDER BY id DESC") fun all(): Flow<List<Session>>
}

@Database(
    entities = [Session::class, Leaf::class, Tree::class, ProfileRow::class,
        SessionEvent::class, AppLimit::class, DailyUsage::class],
    version = 2,
    exportSchema = false
)
abstract class Db : RoomDatabase() {
    abstract fun sessions(): SessionDao
    abstract fun profiles(): ProfileDao
    abstract fun usage(): UsageDao
    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ProfileRow` RENAME TO `ProfileRow_old`")
                db.execSQL(
                    "CREATE TABLE `ProfileRow` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`apps` TEXT NOT NULL, `mode` TEXT NOT NULL, `scheduled` INTEGER NOT NULL, " +
                        "`start` INTEGER NOT NULL, `end` INTEGER NOT NULL, `allow` INTEGER NOT NULL, " +
                        "`days` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "INSERT INTO `ProfileRow` (`id`, `name`, `apps`, `mode`, `scheduled`, `start`, `end`, `allow`, `days`) " +
                        "SELECT `name`, `name`, `apps`, `mode`, `scheduled`, `start`, `end`, `allow`, `days` " +
                        "FROM `ProfileRow_old`"
                )
                db.execSQL("DROP TABLE `ProfileRow_old`")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `SessionEvent` (`eventId` TEXT NOT NULL, " +
                        "`sessionKey` TEXT NOT NULL, `sessionId` INTEGER NOT NULL, `type` TEXT NOT NULL, " +
                        "`wallTime` INTEGER NOT NULL, PRIMARY KEY(`eventId`))"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_SessionEvent_sessionKey_type` " +
                        "ON `SessionEvent` (`sessionKey`, `type`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `AppLimit` (`packageName` TEXT NOT NULL, " +
                        "`minutes` INTEGER NOT NULL, `setOnDay` INTEGER NOT NULL, `raisedOnDay` INTEGER, " +
                        "PRIMARY KEY(`packageName`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `DailyUsage` (`day` INTEGER NOT NULL, " +
                        "`packageName` TEXT NOT NULL, `millis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`day`, `packageName`))"
                )
            }
        }

        @Volatile private var db: Db? = null
        fun get(c: Context) = db ?: synchronized(this) {
            db ?: Room.databaseBuilder(c.applicationContext, Db::class.java, "grove.db")
                .addMigrations(MIGRATION_1_2)
                .build()
                .also { db = it }
        }
    }
}

/** The one running session. Survives app kill and reboot. */
class SessionStore(private val c: Context) {
    companion object {
        private val startLock = Any()
    }

    private val p = c.getSharedPreferences("active", Context.MODE_PRIVATE)
    private fun boot() = Settings.Global.getInt(c.contentResolver, Settings.Global.BOOT_COUNT, 0)
    private val checkpointIntervalMs = 10_000L

    val active get() = p.contains("start")
    val finishing get() = p.getBoolean("finishing", false)
    val finishFailed get() = p.getBoolean("finishFailed", false)
    val profile: String? get() = p.getString("profile", null)
    val subject get() = p.getString("subject", "") ?: ""
    val planned get() = p.getLong("planned", 0)
    val hasBlockingTargets get() = p.getBoolean("hasBlockingTargets", false)
    val pauseAllowed get() = p.getBoolean("pauseAllowed", false)

    fun start(
        profile: String,
        minutes: Int,
        subject: String,
        pomo: Boolean = false,
        hasBlockingTargets: Boolean = false,
        pauseAllowed: Boolean = false
    ) {
        check(startIfInactive(profile, minutes, subject, pomo, hasBlockingTargets, pauseAllowed)) {
            "A focus session is already active."
        }
    }

    fun startIfInactive(
        profile: String,
        minutes: Int,
        subject: String,
        pomo: Boolean = false,
        hasBlockingTargets: Boolean = false,
        pauseAllowed: Boolean = false
    ): Boolean {
        synchronized(startLock) {
            if (active) return false
            val now = SystemClock.elapsedRealtime()
            p.edit().clear()
                .putBoolean("pomo", pomo)
                .putBoolean("hasBlockingTargets", hasBlockingTargets)
                .putBoolean("pauseAllowed", pauseAllowed)
                .putString("sessionKey", UUID.randomUUID().toString())
                .putString("profile", profile).putString("subject", subject).putLong("planned", minutes * 60_000L)
                .putLong("start", now).putLong("began", now).putLong("saved", 0).putLong("savedAt", now)
                .putInt("boot", boot())
                .putLong("day", Rules.day(System.currentTimeMillis(), ZoneId.systemDefault())).apply()
        }
        GroveNotifications.syncSession(c, this)
        return true
    }

    fun recoverPendingFinish() {
        if (finishing) persistPendingFinish()
    }

    fun retryFinish() {
        if (finishing) persistPendingFinish() else end()
    }

    val pomodoro get() = p.getBoolean("pomo", false)
    val paused get() = p.contains("pauseAt")
    val pauseLeft get() = Rules.PAUSE_ALLOWANCE - p.getLong("pauseUsed", 0) -
        if (paused) SystemClock.elapsedRealtime() - p.getLong("pauseAt", 0) else 0

    @Synchronized fun pause() {
        if (!active || !pauseAllowed || paused || !running()) return
        val f = focused()
        if (pomodoro && Rules.pomodoro(f).onBreak) return
        if (pauseLeft > 0) {
            val now = SystemClock.elapsedRealtime()
            p.edit().putLong("before", f).putLong("saved", f).putLong("savedAt", now).putLong("pauseAt", now).apply()
            GroveNotifications.syncSession(c, this)
        }
    }

    @Synchronized fun resume() {
        if (!paused) return
        val now = SystemClock.elapsedRealtime()
        val at = p.getLong("pauseAt", now)
        val used = p.getLong("pauseUsed", 0)
        val pause = (now - at).coerceAtMost(Rules.PAUSE_ALLOWANCE - used)
        // Time beyond the allowance counts as running again.
        p.edit().putLong("start", at + pause).putLong("saved", p.getLong("before", 0))
            .putLong("savedAt", now).putLong("pauseUsed", used + pause).remove("pauseAt").apply()
        GroveNotifications.syncSession(c, this)
    }

    fun blocking() = running() && !(pomodoro && Rules.pomodoro(focused()).onBreak)

    fun focused(): Long {
        if (!active || finishing) return 0
        val now = SystemClock.elapsedRealtime()
        // After a reboot, resume from the last saved total. The gap is never counted.
        if (p.getInt("boot", -1) != boot()) p.edit().putLong("before", p.getLong("saved", 0))
            .putLong("start", now).putInt("boot", boot()).remove("pauseAt").putLong("began", -1)
            .putLong("savedAt", 0).apply()
        if (paused) { if (pauseLeft > 0) return p.getLong("before", 0) else resume() }
        val f = Rules.focused(p.getLong("before", 0), p.getLong("start", now), now, planned)
        if (now - p.getLong("savedAt", 0) >= checkpointIntervalMs || (planned > 0 && f >= planned))
            p.edit().putLong("saved", f).putLong("savedAt", now).apply()
        return f
    }

    /** True while blocking should apply. Records a countdown that has finished. */
    @Synchronized fun running(): Boolean {
        if (!active || finishing) return false
        val f = focused()
        if (planned > 0 && f >= planned) { end(); return false }
        return true
    }

    @Synchronized fun end() {
        if (!active || finishing) return
        val f = focused()
        val s = Session(day = p.getLong("day", 0), subject = p.getString("subject", "")!!,
            minutes = ((if (pomodoro) Rules.pomodoro(f).focus else f) / 60_000).toInt(), completed = planned == 0L || f >= planned,
            verified = SessionVerification.isVerified(
                protectionActive = protectedNow(),
                hasBlockingTargets = p.getBoolean("hasBlockingTargets", false),
                sameBoot = p.getInt("boot", -1) == boot(),
                serviceConnectedAt = BlockService.connectedAt,
                sessionStartedAt = p.getLong("began", -1)
            ))
        val key = p.getString("sessionKey", null) ?: UUID.randomUUID().toString()
        GroveNotifications.cancelSession(c)
        val saved = p.edit()
            .putBoolean("finishing", true)
            .putBoolean("finishFailed", false)
            .putString("finish.key", key)
            .putLong("finish.day", s.day)
            .putString("finish.subject", s.subject)
            .putInt("finish.minutes", s.minutes)
            .putBoolean("finish.completed", s.completed)
            .putBoolean("finish.verified", s.verified)
            .putLong("finish.wallTime", System.currentTimeMillis())
            .commit()
        if (!saved) {
            Log.e("Grove", "Unable to persist pending session completion")
            p.edit().putBoolean("finishFailed", true).apply()
            return
        }
        persistPendingFinish()
    }

    private fun persistPendingFinish() {
        if (!finishing) return
        val s = Session(
            day = p.getLong("finish.day", 0),
            subject = p.getString("finish.subject", "") ?: "",
            minutes = p.getInt("finish.minutes", 0),
            completed = p.getBoolean("finish.completed", false),
            verified = p.getBoolean("finish.verified", false)
        )
        val key = p.getString("finish.key", null) ?: return
        val wallTime = p.getLong("finish.wallTime", System.currentTimeMillis())
        val app = c.applicationContext
        thread(name = "grove-session-finish") {
            try {
                Db.get(app).sessions().finishSession(s, key, wallTime)
                if (!p.edit().clear().commit()) {
                    throw IllegalStateException("Could not clear the saved active-session state")
                }
            } catch (e: Exception) {
                Log.e("Grove", "Could not save the completed session; it can be retried.", e)
                p.edit().putBoolean("finishFailed", true).apply()
                return@thread
            }
            GroveNotifications.sessionEnded(app, key, s)
            try {
                GroveWidget.refresh(app)
            } catch (e: Exception) {
                Log.e("Grove", "Could not refresh the Grove widget after saving a session.", e)
            }
        }
    }
}

fun clock(ms: Long) = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)
