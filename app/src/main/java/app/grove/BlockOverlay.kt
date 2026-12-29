package app.grove

import android.content.Context
import android.graphics.Color
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.grove.rules.Mode

/** The block screen, shared by both detection methods. */
class BlockOverlay(private val c: Context, private val type: Int, private val goHome: () -> Unit) {
    private fun dp(value: Int) = (value * c.resources.displayMetrics.density).toInt()
    private val store = ProfileStore(c)
    private var front = ""
    private var screen: LinearLayout? = null
    private var shown = ""
    private var since = 0L
    private val waits = mutableListOf<Triple<Button, String, Int>>()

    fun check(pkg: String = front) {
        front = pkg
        val v = store.verdict(front) ?: return hide()
        val key = "$front ${v.mode} ${v.session}"
        if (key != shown) { hide(); show(v, key) }
        val secs = (SystemClock.elapsedRealtime() - since) / 1000
        waits.forEach { (b, label, wait) ->
            b.isEnabled = secs >= wait
            b.text = if (b.isEnabled) label else "$label (${wait - secs} s)"
        }
    }

    private fun LinearLayout.label(t: String) = addView(TextView(context).apply {
        text = t; textSize = 20f; gravity = Gravity.CENTER; setTextColor(Color.WHITE) })

    private fun LinearLayout.button(t: String, wait: Int = 0, act: () -> Unit) {
        val b = Button(context).apply {
            text = t; isAllCaps = false; textSize = 16f; minHeight = dp(48)
            setTextColor(Color.rgb(0x2F, 0x6B, 0x45))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(20).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
            setOnClickListener { act() }
        }
        if (wait > 0) waits.add(Triple(b, t, wait))
        addView(b)
    }

    private fun show(v: Verdict, key: String) {
        val app = front
        val view = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            setBackgroundColor(Color.rgb(0x2F, 0x6B, 0x45))
        }
        val until = v.profiles.filter { store.scheduleActive(it) || it.name == "Daily limit" }
            .joinToString { "until ${hhmm(it.end)}" }
        view.label("Blocked by ${v.profiles.joinToString { it.name }} (${v.mode}).\n" +
            listOfNotNull(if (v.session) "While your focus session runs" else null, until.ifEmpty { null }).joinToString(", "))
        view.button("Go to home screen") { goHome() }
        fun open(minutes: Int) { store.pass(app, minutes, v.mode); check() }
        when (v.mode) {
            Mode.Gentle -> {
                view.label("Take a breath. Why do you want this app?")
                listOf("I need it for a task", "To reply to someone", "Just checking").forEach { reason ->
                    view.button(reason, 5) {
                        view.removeViews(2, view.childCount - 2)
                        waits.clear()
                        view.label("Open for how long?")
                        listOf(5, 10, 15).forEach { m -> view.button("$m minutes") { open(m) } }
                    }
                }
                if (v.session) view.button("End session") { store.exit(v); check() }
            }
            Mode.Firm -> {
                val left = store.firmPassesLeft()
                if (left > 0) view.button("Use a 5-minute pass, $left left today", 60) { open(5) }
                if (v.session || v.profiles.any { store.scheduleActive(it) })
                    view.button(if (v.session) "End session" else "End this block", 60) { store.exit(v); check() }
            }
            Mode.Locked -> {
                view.button("Emergency exit", 120) { store.exit(v); check() }
                view.label("Accessibility can still be switched off in Settings.")
            }
        }
        c.getSystemService(WindowManager::class.java).addView(view, WindowManager.LayoutParams(
            -1, -1, type, 0, -3))
        screen = view
        shown = key
        since = SystemClock.elapsedRealtime()
    }

    fun hide() {
        screen?.let {
            try {
                c.getSystemService(WindowManager::class.java).removeView(it)
            } catch (e: IllegalArgumentException) {
                Log.w("Grove", "The block screen was already removed.", e)
            }
        }
        screen = null
        shown = ""
        waits.clear()
    }
}
