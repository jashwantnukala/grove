package app.grove

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import app.grove.rules.Bonus
import kotlin.concurrent.thread

class BlockService : AccessibilityService() {
    companion object {
        @Volatile var connected = false
        @Volatile var connectedAt = Long.MAX_VALUE
        var instance: BlockService? = null
    }
    private var checkedBonus = 0L

    /** Shows the block overlay for a few seconds, to prove it can appear. */
    fun test() {
        val view = TextView(this).apply {
            text = "Blocking works."; textSize = 24f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(0x2F, 0x6B, 0x45))
        }
        val windows = getSystemService(WindowManager::class.java)
        windows.addView(view, WindowManager.LayoutParams(
            -1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, 0, -3))
        handler.postDelayed({
            try {
                windows.removeView(view)
            } catch (e: IllegalArgumentException) {
                Log.w("Grove", "The blocking test overlay was already removed.", e)
            }
        }, 3000)
    }

    private fun bonus() {
        val now = SystemClock.elapsedRealtime()
        if (now - checkedBonus < 600_000) return
        checkedBonus = now
        thread {
            val day = UsageSource(this).bonusDay(now - connectedAt) ?: return@thread
            val dao = Db.get(this).sessions()
            dao.awardOnce(day, Bonus.LEAVES, "limits")
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val overlay by lazy {
        BlockOverlay(this, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) { performGlobalAction(GLOBAL_ACTION_HOME) }
    }
    private var front = ""

    /** Rechecks every second, so expired passes and new windows apply to an open app. */
    private val tick = object : Runnable {
        override fun run() { overlay.check(front); bonus(); handler.postDelayed(this, 1000) }
    }

    override fun onServiceConnected() {
        connected = true; connectedAt = SystemClock.elapsedRealtime(); instance = this
        GroveNotifications.protectionRestored(this)
        handler.removeCallbacks(tick); tick.run()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        val keyboards = getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }
        if (pkg == "com.android.systemui" || pkg in keyboards ||
            (pkg == packageName && e.className?.toString() != MainActivity::class.java.name)) {
            front = pkg
            overlay.check(front)
            return
        }
        front = pkg
        overlay.check(front)
    }

    override fun onInterrupt() {}
    private fun disconnect() {
        val wasConnected = connected
        connected = false
        instance = null
        handler.removeCallbacks(tick)
        overlay.hide()
        if (wasConnected && !FallbackService.running) GroveNotifications.protectionStopped(this)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }
}
