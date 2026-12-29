package app.grove

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.grove.rules.Rules
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

private val Context.settings by preferencesDataStore("settings")
private val welcomedKey = booleanPreferencesKey("welcomed")

// DataStore keeps values in memory after the first read, so these short blocking reads are cheap.
private fun Context.read() = runBlocking { settings.data.first() }
fun welcomed(c: Context) = c.read()[welcomedKey] ?: false
fun setWelcomed(c: Context) { runBlocking { c.settings.edit { it[welcomedKey] = true } } }

/** A change applies from tomorrow, so it cannot rewrite past days or rescue today. */
class Goals(private val c: Context) {
    private val p = c.read()
    private fun today() = Rules.day(System.currentTimeMillis(), ZoneId.systemDefault())
    fun on(day: Long): Int = goalOn(p.asMap().entries.mapNotNull { (k, v) ->
        k.name.toLongOrNull()?.let { it to v as Int } }.toMap(), day)
    val next get() = Goals(c).on(today() + 1)
    fun change(minutes: Int) { runBlocking { c.settings.edit { it[intPreferencesKey("${today() + 1}")] = minutes } } }
    private fun goalOn(changes: Map<Long, Int>, day: Long) =
        changes.filterKeys { it <= day }.maxByOrNull { it.key }?.value ?: Rules.GOAL
}
