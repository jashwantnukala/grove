package app.grove

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.grove.rules.Done
import app.grove.rules.Forest
import app.grove.rules.Rules
import java.time.ZoneId
import kotlin.concurrent.thread

class GroveWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val result = goAsync()
        thread { refresh(context); result.finish() }
    }

    companion object {
        /** Reads the database, so call off the main thread. */
        fun refresh(c: Context) {
            val today = Rules.day(System.currentTimeMillis(), ZoneId.systemDefault())
            val all = Db.get(c).sessions().list().map { Done(it.day, it.minutes, it.completed) }
            val goals = Goals(c)
            val streak = Forest.streakOf(all, today) { goals.on(it) }.current
            val session = SessionStore(c)
            val views = RemoteViews(c.packageName, R.layout.widget)
            views.setTextViewText(R.id.text,
                "${all.filter { it.day == today }.sumOf { it.minutes}} of ${goals.on(today)} min today  •  $streak-day streak")
            val sessionExists = session.active
            val sessionStatus = when {
                session.finishing -> "Saving your session"
                !sessionExists -> "Ready when you are"
                session.paused -> "Session paused"
                session.pomodoro && app.grove.rules.Rules.pomodoro(session.focused()).onBreak ->
                    "Pomodoro break"
                session.pomodoro -> "Pomodoro focus"
                session.planned > 0 -> "${clock((session.planned - session.focused()).coerceAtLeast(0))} remaining"
                else -> "${clock(session.focused())} focused"
            }
            val quickStartMinutes = GroveQuickStartPreferences.minutes(c)
            views.setTextViewText(R.id.session, sessionStatus)
            views.setTextViewText(R.id.action, if (sessionExists) "Open Grove" else "Start $quickStartMinutes min")
            views.setContentDescription(
                R.id.action,
                if (sessionExists) "Open current Grove session" else "Plan a $quickStartMinutes-minute focus session"
            )
            views.setOnClickPendingIntent(R.id.text, launchPendingIntent(
                c, MainActivity.PAGE_TODAY, 81))
            views.setOnClickPendingIntent(R.id.action, launchPendingIntent(
                c, if (sessionExists) MainActivity.PAGE_TODAY else MainActivity.PAGE_START, 82))
            AppWidgetManager.getInstance(c).updateAppWidget(ComponentName(c, GroveWidget::class.java), views)
        }

        fun requestRefresh(c: Context) {
            val component = ComponentName(c, GroveWidget::class.java)
            val manager = AppWidgetManager.getInstance(c)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            c.sendBroadcast(
                Intent(c, GroveWidget::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            )
        }

        private fun launchPendingIntent(c: Context, destination: String, requestCode: Int) =
            PendingIntent.getActivity(
                c,
                requestCode,
                Intent(c, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_DESTINATION, destination)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}
