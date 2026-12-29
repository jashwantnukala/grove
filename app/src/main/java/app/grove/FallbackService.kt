package app.grove

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager

fun protectedNow() = BlockService.connected || FallbackService.running

/** Used only while the accessibility service is off: polls which app is in front. */
class FallbackService : Service() {
    companion object { @Volatile var running = false }

    private val handler = Handler(Looper.getMainLooper())
    private val overlay by lazy {
        BlockOverlay(this, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    private var front = ""
    private var from = 0L

    private val tick = object : Runnable {
        override fun run() {
            if (BlockService.connected || !UsageSource(this@FallbackService).allowed() ||
                !Settings.canDrawOverlays(this@FallbackService)) return stopSelf()
            val now = System.currentTimeMillis()
            val events = getSystemService(UsageStatsManager::class.java).queryEvents(from, now)
            val e = UsageEvents.Event()
            while (events.getNextEvent(e))
                if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
                    front = e.packageName
            from = now - 2000
            overlay.check(front)
            handler.postDelayed(this, 1000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("backup", "Backup blocking", NotificationManager.IMPORTANCE_LOW))
        val note = Notification.Builder(this, "backup")
            .setSmallIcon(R.drawable.ic_tree_monochrome)
            .setContentTitle("Grove backup blocking is on")
            .setContentText("Tap to check your blocking profiles and protection status.")
            .setContentIntent(GroveNotifications.openAppPendingIntent(this))
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, note)
        GroveNotifications.protectionRestored(this)
        if (!running) {
            running = true
            BlockService.connectedAt = SystemClock.elapsedRealtime()
            from = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            tick.run()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        overlay.hide()
        val profiles = ProfileStore(this)
        if (!BlockService.connected && profiles.all().any(profiles::hasTargets))
            GroveNotifications.protectionStopped(this)
        super.onDestroy()
    }
}
