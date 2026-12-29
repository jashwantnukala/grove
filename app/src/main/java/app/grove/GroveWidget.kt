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
            val views = RemoteViews(c.packageName, R.layout.widget)
            views.setTextViewText(R.id.text,
                "${all.filter { it.day == today }.sumOf { it.minutes }} of ${goals.on(today)} min\n$streak-day streak")
            views.setOnClickPendingIntent(R.id.text, PendingIntent.getActivity(
                c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            AppWidgetManager.getInstance(c).updateAppWidget(ComponentName(c, GroveWidget::class.java), views)
        }
    }
}
