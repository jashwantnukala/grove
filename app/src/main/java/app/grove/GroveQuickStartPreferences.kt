package app.grove

import android.content.Context

object GroveQuickStartPreferences {
    private const val PREFS = "grove_quick_start"
    private const val PROFILE = "profile"
    private const val MINUTES = "minutes"

    fun profileId(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PROFILE, "Study") ?: "Study"

    fun minutes(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(MINUTES, 25).coerceIn(10, 180)

    fun save(context: Context, profileId: String, minutes: Int) {
        require(minutes in 10..180 && minutes % 5 == 0)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(PROFILE, profileId)
            .putInt(MINUTES, minutes)
            .apply()
    }
}
