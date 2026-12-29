package app.grove

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager

object Apps {
    private var cached = emptyList<Pair<String, String>>()
    private var at = 0L
    private var cachedPayments = emptySet<String>()
    private var paymentsAt = 0L
    private var paymentsLoaded = false

    /** Launchable apps that may be blocked, as package to name. */
    @Synchronized fun blockable(c: Context): List<Pair<String, String>> {
        if (cached.isNotEmpty() && SystemClock.elapsedRealtime() - at < 60_000) return cached
        val pm = c.packageManager
        fun handler(i: Intent) = pm.resolveActivity(i, 0)?.activityInfo?.packageName
        val protected = setOfNotNull(c.packageName,
            c.getSystemService(TelecomManager::class.java).defaultDialerPackage,
            handler(Intent(Settings.ACTION_SETTINGS)),
            handler(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))) +
            pm.queryIntentActivities(Intent(Intent.ACTION_DIAL), 0).map { it.activityInfo.packageName } +
            c.getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName } +
            c.getSystemService(AccessibilityManager::class.java).installedAccessibilityServiceList
                .filter { Build.VERSION.SDK_INT < 31 || it.isAccessibilityTool }
                .map { it.resolveInfo.serviceInfo.packageName }
        cached = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }.filter { it.first !in protected }.sortedBy { it.second.lowercase() }
        at = SystemClock.elapsedRealtime()
        return cached
    }

    /** UPI apps stay open in allowlist profiles. */
    @Synchronized fun payments(c: Context): Set<String> {
        if (paymentsLoaded && SystemClock.elapsedRealtime() - paymentsAt < 60_000) return cachedPayments
        cachedPayments = c.packageManager
            .queryIntentActivities(Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay")), 0)
            .map { it.activityInfo.packageName }.toSet()
        paymentsAt = SystemClock.elapsedRealtime()
        paymentsLoaded = true
        return cachedPayments
    }

    /** Android 16+ only; read by name because this build targets an older SDK. */
    fun advancedProtection(c: Context): Boolean? {
        val manager = c.getSystemService("advanced_protection") ?: return null
        return try {
            manager.javaClass.getMethod("isAdvancedProtectionEnabled").invoke(manager) as? Boolean
        } catch (e: ReflectiveOperationException) {
            Log.w("Grove", "Unable to read Android Advanced Protection status", e)
            null
        } catch (e: SecurityException) {
            Log.w("Grove", "Unable to read Android Advanced Protection status", e)
            null
        }
    }
}
