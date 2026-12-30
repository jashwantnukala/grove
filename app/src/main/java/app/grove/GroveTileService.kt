package app.grove

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.database.SQLException
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import android.widget.Toast
import app.grove.rules.Rules
import kotlin.concurrent.thread
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

class GroveTileService : TileService() {
    companion object {
        private val actionInProgress = AtomicBoolean(false)

        fun requestRefresh(context: Context) {
            TileService.requestListeningState(
                context,
                ComponentName(context, GroveTileService::class.java)
            )
        }
    }

    private val main = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        unlockAndRun { performTileAction() }
    }

    private fun performTileAction() {
        if (!actionInProgress.compareAndSet(false, true)) return
        val app = applicationContext
        thread(name = "grove-quick-settings-action") {
            var needsSetup = false
            try {
                if (!welcomed(app) ||
                    (!GroveNotifications.notificationsAllowed(app) &&
                        !GroveNotifications.sessionPermissionPrompted(app))) {
                    needsSetup = true
                } else {
                    val store = SessionStore(app)
                    if (store.active) {
                        when {
                            store.paused -> store.resume()
                            store.pauseAllowed && store.pauseLeft > 0 -> store.pause()
                        }
                    } else {
                        val profiles = ProfileStore(app)
                        val profileId = GroveQuickStartPreferences.profileId(app)
                        val profile = profiles.all().firstOrNull { it.id == profileId }
                            ?: profiles.all().first()
                        store.startIfInactive(
                            profile.id,
                            GroveQuickStartPreferences.minutes(app),
                            "",
                            hasBlockingTargets = profiles.hasTargets(profile),
                            pauseAllowed = Rules.canPause(profile.mode)
                        )
                    }
                }
            } catch (e: SQLException) {
                Log.e("GroveTile", "Could not read the profile needed for Quick Settings focus.", e)
                main.post {
                    Toast.makeText(this, "Grove couldn't start focus. Open Grove to check your profiles.", Toast.LENGTH_LONG).show()
                }
            } catch (e: IOException) {
                Log.e("GroveTile", "Could not read Grove's setup state for Quick Settings focus.", e)
                main.post {
                    Toast.makeText(this, "Grove couldn't check setup. Open Grove and try again.", Toast.LENGTH_LONG).show()
                }
            } finally {
                actionInProgress.set(false)
                main.post {
                    if (needsSetup) openStartSetup()
                    updateTileState()
                }
            }
        }
    }

    private fun openStartSetup() {
        val launch = Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_DESTINATION, MainActivity.PAGE_START)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(
                this,
                71,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launch)
        }
    }

    private fun updateTileState() {
        val store = SessionStore(this)
        val active = store.active
        val protection = if (store.hasBlockingTargets && protectedNow()) "blocking connected" else "unprotected"
        val subtitle = when {
            store.finishing -> "Saving session"
            !active -> "Start ${GroveQuickStartPreferences.minutes(this)} min focus"
            store.paused -> "Paused · $protection · tap to resume"
            store.pomodoro && Rules.pomodoro(store.focused()).onBreak -> "Pomodoro break"
            !store.pauseAllowed -> "Locked · $protection"
            store.pauseLeft <= 0 -> "Focus $protection · pause used"
            else -> "Focus $protection · tap to pause"
        }
        val description = if (active) subtitle else
            "Start a ${GroveQuickStartPreferences.minutes(this)}-minute focus using your last-used profile. " +
                "Blocking depends on your profile and protection status."
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "Grove focus"
            this.subtitle = subtitle
            contentDescription = description
            updateTile()
        }
    }
}
