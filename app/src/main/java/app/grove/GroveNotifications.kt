package app.grove

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.SystemClock
import android.util.Log
import app.grove.rules.Rules
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import kotlin.concurrent.thread
import android.database.sqlite.SQLiteException

object GroveNotifications {
    private const val TAG = "GroveNotifications"
    private const val SESSION_CHANNEL = "focus_session"
    private const val ALERT_CHANNEL = "focus_alerts"
    private const val DAILY_CHANNEL = "daily_goal"
    private const val SESSION_NOTIFICATION = 41
    private const val PROTECTION_NOTIFICATION = 42
    private const val DAILY_NOTIFICATION = 43
    private const val SESSION_ALARM = 51
    private const val DAILY_ALARM = 52
    private const val PREFS = "grove_notifications"
    private const val DAILY_ENABLED = "daily_goal_enabled"
    private const val DAILY_HOUR = "daily_goal_hour"
    private const val DAILY_MINUTE = "daily_goal_minute"
    private const val SESSION_PERMISSION_PROMPTED = "session_permission_prompted"
    const val ACTION_PAUSE_SESSION = "app.grove.action.PAUSE_SESSION"
    const val ACTION_RESUME_SESSION = "app.grove.action.RESUME_SESSION"

    fun notificationsAllowed(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(SESSION_CHANNEL, "Focus sessions", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "Ongoing focus timer and Pomodoro phase" })
        manager.createNotificationChannel(
            NotificationChannel(ALERT_CHANNEL, "Focus updates", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Completed sessions and protection status" })
        manager.createNotificationChannel(
            NotificationChannel(DAILY_CHANNEL, "Daily goal reminder", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "An optional reminder about your daily focus goal" })
    }

    fun syncSession(context: Context, store: SessionStore) {
        val app = context.applicationContext
        ensureChannels(app)
        val manager = app.getSystemService(NotificationManager::class.java)
        GroveWidget.requestRefresh(app)
        GroveTileService.requestRefresh(app)
        if (!store.active || store.finishing) {
            manager.cancel(SESSION_NOTIFICATION)
            cancelSessionAlarm(app)
            return
        }

        val elapsed = store.focused()
        val phase = if (store.pomodoro) Rules.pomodoro(elapsed) else null
        val countdown = phase?.left ?: if (store.planned > 0) store.planned - elapsed else null
        if (!store.paused && countdown != null && countdown <= 0) {
            store.end()
            return
        }

        cancelSessionAlarm(app)
        val alarmDelay = if (store.paused) store.pauseLeft else countdown
        if (alarmDelay != null && alarmDelay > 0) scheduleSessionAlarm(app, alarmDelay)

        if (!notificationsAllowed(app)) {
            manager.cancel(SESSION_NOTIFICATION)
            return
        }

        val phaseName = when {
            phase?.onBreak == true -> "Pomodoro break"
            phase != null -> "Pomodoro focus"
            store.planned > 0 -> "Focus session"
            else -> "Stopwatch"
        }
        val title = store.subject.ifBlank { phaseName }
        val text = when {
            store.paused -> "Paused"
            phase?.onBreak == true -> "Break"
            phase != null -> "Focus"
            store.planned > 0 -> "Focus"
            else -> "Focus session in progress"
        }
        val builder = Notification.Builder(app, SESSION_CHANNEL)
            .setSmallIcon(R.drawable.ic_tree_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppPendingIntent(app))
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)

        if (!store.paused) {
            val remaining = countdown
            if (remaining != null) {
                builder.setWhen(SystemClock.elapsedRealtime() + remaining)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
            } else {
                builder.setWhen(SystemClock.elapsedRealtime() - elapsed)
                    .setUsesChronometer(true)
            }
        }

        if (store.paused) {
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(app, R.drawable.ic_notification_play),
                    "Resume",
                    sessionControlPendingIntent(app, ACTION_RESUME_SESSION)
                ).build()
            )
        } else if (store.pauseAllowed && store.pauseLeft > 0 && phase?.onBreak != true) {
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(app, R.drawable.ic_notification_pause),
                    "Pause",
                    sessionControlPendingIntent(app, ACTION_PAUSE_SESSION)
                ).build()
            )
        }

        try {
            manager.notify(SESSION_NOTIFICATION, builder.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission was revoked while updating the focus session.", e)
        }
    }

    fun cancelSession(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(SESSION_NOTIFICATION)
        cancelSessionAlarm(context)
    }

    fun sessionEnded(context: Context, sessionKey: String, session: Session) {
        GroveTileService.requestRefresh(context)
        if (!notificationsAllowed(context)) return
        ensureChannels(context)
        val title = if (session.completed) "Focus session finished" else "Session ended"
        val text = "${session.minutes} focus ${if (session.minutes == 1) "minute" else "minutes"} saved."
        val notification = Notification.Builder(context, ALERT_CHANNEL)
            .setSmallIcon(R.drawable.ic_tree_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppPendingIntent(context))
            .setCategory(Notification.CATEGORY_EVENT)
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java)
                .notify("session-$sessionKey", 0, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission was revoked before the session update could be shown.", e)
        }
    }

    fun protectionStopped(context: Context) {
        if (!notificationsAllowed(context)) return
        ensureChannels(context)
        val notification = Notification.Builder(context, ALERT_CHANNEL)
            .setSmallIcon(R.drawable.ic_tree_monochrome)
            .setContentTitle("Grove protection is disconnected")
            .setContentText("Grove cannot confirm app blocking. Open Grove to check protection.")
            .setContentIntent(openAppPendingIntent(context))
            .setCategory(Notification.CATEGORY_STATUS)
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java)
                .notify(PROTECTION_NOTIFICATION, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission was revoked before the protection alert could be shown.", e)
        }
    }

    fun protectionRestored(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(PROTECTION_NOTIFICATION)
    }

    fun dailyReminderEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(DAILY_ENABLED, false)

    fun sessionPermissionPrompted(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(SESSION_PERMISSION_PROMPTED, false)

    fun markSessionPermissionPrompted(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(SESSION_PERMISSION_PROMPTED, true).apply()
    }

    fun dailyReminderTime(context: Context): Pair<Int, Int> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getInt(DAILY_HOUR, 20) to prefs.getInt(DAILY_MINUTE, 0)
    }

    fun setDailyReminderEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(DAILY_ENABLED, enabled).apply()
        if (enabled) scheduleDailyReminder(context) else cancelDailyReminder(context)
    }

    fun setDailyReminderTime(context: Context, hour: Int, minute: Int) {
        require(hour in 0..23 && minute in 0..59)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(DAILY_HOUR, hour).putInt(DAILY_MINUTE, minute).apply()
        if (dailyReminderEnabled(context)) scheduleDailyReminder(context)
    }

    fun scheduleDailyReminder(context: Context) {
        if (!dailyReminderEnabled(context)) return cancelDailyReminder(context)
        val (hour, minute) = dailyReminderTime(context)
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        var scheduled = LocalDate.now(zone).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
        if (scheduled <= now) {
            scheduled = LocalDate.now(zone).plusDays(1).atTime(hour, minute)
                .atZone(zone).toInstant().toEpochMilli()
        }
        val alarm = context.getSystemService(AlarmManager::class.java)
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, scheduled, dailyPendingIntent(context))
    }

    fun cancelDailyReminder(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(dailyPendingIntent(context))
        context.getSystemService(NotificationManager::class.java).cancel(DAILY_NOTIFICATION)
    }

    fun handleSessionAlarm(context: Context) {
        val store = SessionStore(context)
        if (!store.active || store.finishing) {
            cancelSession(context)
            return
        }
        if (!store.running()) return
        syncSession(context, store)
    }

    fun handleDailyReminder(context: Context, finish: () -> Unit) {
        if (!dailyReminderEnabled(context)) return finish()
        thread(name = "grove-daily-goal-notification") {
            try {
                val today = Rules.day(System.currentTimeMillis(), ZoneId.systemDefault())
                val focused = Db.get(context).sessions().list()
                    .filter { it.day == today }.sumOf { it.minutes }
                val goal = Goals(context).on(today)
                if (focused < goal && !SessionStore(context).active) {
                    postDailyReminder(context, focused, goal)
                }
            } catch (e: SQLiteException) {
                Log.e(TAG, "Could not read today's focus total for the daily reminder.", e)
            } catch (e: IOException) {
                Log.e(TAG, "Could not read the daily focus goal for the reminder.", e)
            } finally {
                scheduleDailyReminder(context)
                finish()
            }
        }
    }

    fun rescheduleAfterRestart(context: Context) {
        val store = SessionStore(context)
        store.recoverPendingFinish()
        if (store.active && !store.finishing) syncSession(context, store)
        scheduleDailyReminder(context)
    }

    private fun postDailyReminder(context: Context, focused: Int, goal: Int) {
        if (!notificationsAllowed(context)) return
        ensureChannels(context)
        val text = if (focused == 0) {
            "Your focus goal is still open today. Start whenever you’re ready."
        } else {
            "$focused of $goal focus minutes today. A short session can bring you closer."
        }
        val notification = Notification.Builder(context, DAILY_CHANNEL)
            .setSmallIcon(R.drawable.ic_tree_monochrome)
            .setContentTitle("A gentle Grove reminder")
            .setContentText(text)
            .setContentIntent(openAppPendingIntent(context))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java).notify(DAILY_NOTIFICATION, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission was revoked before the daily reminder could be shown.", e)
        }
    }

    private fun scheduleSessionAlarm(context: Context, delay: Long) {
        val at = SystemClock.elapsedRealtime() + delay.coerceAtLeast(1_000L)
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP, at, sessionPendingIntent(context))
    }

    private fun cancelSessionAlarm(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(sessionPendingIntent(context))
    }

    private fun sessionPendingIntent(context: Context) = PendingIntent.getBroadcast(
        context, SESSION_ALARM, Intent(context, SessionNotificationReceiver::class.java)
            .setAction("app.grove.SESSION_NOTIFICATION_ALARM"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun dailyPendingIntent(context: Context) = PendingIntent.getBroadcast(
        context, DAILY_ALARM, Intent(context, DailyGoalReminderReceiver::class.java)
            .setAction("app.grove.DAILY_GOAL_ALARM"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun sessionControlPendingIntent(context: Context, action: String) = PendingIntent.getBroadcast(
        context,
        if (action == ACTION_PAUSE_SESSION) 61 else 62,
        Intent(context, SessionNotificationReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun openAppPendingIntent(context: Context) = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

class SessionNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            GroveNotifications.ACTION_PAUSE_SESSION -> SessionStore(context).pause()
            GroveNotifications.ACTION_RESUME_SESSION -> SessionStore(context).resume()
            else -> GroveNotifications.handleSessionAlarm(context.applicationContext)
        }
    }
}

class DailyGoalReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        GroveNotifications.handleDailyReminder(context.applicationContext) { pending.finish() }
    }
}

class GroveScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        GroveNotifications.rescheduleAfterRestart(context.applicationContext)
    }
}
