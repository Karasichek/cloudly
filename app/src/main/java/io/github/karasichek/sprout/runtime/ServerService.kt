package io.github.karasichek.sprout.runtime

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import io.github.karasichek.sprout.Graph
import io.github.karasichek.sprout.MainActivity
import io.github.karasichek.sprout.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** Foreground service that hosts the `opencode serve` process. */
class ServerService : Service() {
    companion object {
        const val ACTION_START = "io.github.karasichek.sprout.START"
        const val ACTION_STOP = "io.github.karasichek.sprout.STOP"
        /** "Keep CPU awake" changed while the server runs: take or let go of the wakelock now (issue #25). */
        const val ACTION_WAKE = "io.github.karasichek.sprout.WAKE"
        /** Whether the CPU wakelock is held right now, for the Server screen. */
        var wakeHeld by androidx.compose.runtime.mutableStateOf(false)
            private set
        private const val CHANNEL = "server"
        private const val ID = 1
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main + kotlinx.coroutines.CoroutineExceptionHandler { _, e -> android.util.Log.e("sprout", "server service job failed", e) }) // i18n-ignore
    private var job: Job? = null
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        startForeground(ID, notification(io.github.karasichek.sprout.data.I18n.t("Starting server…")))
        if (intent?.action == ACTION_STOP) {
            Graph.runtime.stopServer()
            stopSelf()
            return START_NOT_STICKY
        }
        applyWake()
        val prev = job
        if (intent?.action == ACTION_WAKE && prev?.isActive == true) return START_STICKY
        if (prev?.isActive == true && !Graph.runtime.stopPending) return START_STICKY
        job = scope.launch {
            prev?.cancelAndJoin()
            launch {
                Graph.runtime.state.collect { s ->
                    val text = when (s) {
                        is RuntimeState.Running -> "OpenCode ${s.version} · localhost:${Graph.prefs.serverPort}"
                        is RuntimeState.Crashed -> io.github.karasichek.sprout.data.I18n.t("Server crashed")
                        else -> io.github.karasichek.sprout.data.I18n.t("Starting server…")
                    }
                    getSystemService(NotificationManager::class.java).notify(ID, notification(text))
                }
            }
            Graph.runtime.supervise()
            stopSelf(startId)
        }
        return START_STICKY
    }

    private var closing: Job? = null

    /**
     * Swiped away from the recent apps: the server used to stay until Force Stop and drain the battery (issue #56).
     * What is running is finished first; twenty quiet seconds, since a cut-off task goes on by itself after a moment.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!Graph.prefs.stopOnSwipe || closing?.isActive == true) return
        closing = scope.launch {
            var quiet = 0
            while (quiet < 4) {
                kotlinx.coroutines.delay(5_000)
                if (Graph.chats.foreground || !Graph.prefs.stopOnSwipe) return@launch
                quiet = if (Graph.runtime.needed()) 0 else quiet + 1
            }
            Graph.runtime.rest()
        }
    }

    override fun onDestroy() {
        Graph.runtime.requestStop()
        scope.cancel()
        wake?.let { if (it.isHeld) it.release() }
        wake = null; wakeHeld = false
        super.onDestroy()
    }

    /** Holds the CPU wakelock exactly when "Keep CPU awake" is on; called on start and whenever the switch moves. */
    private fun applyWake() {
        if (Graph.prefs.keepAwake && wake == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sprout:server").apply { setReferenceCounted(false); acquire() }
        } else if (!Graph.prefs.keepAwake) {
            wake?.let { if (it.isHeld) it.release() }
            wake = null
        }
        wakeHeld = wake?.isHeld == true
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, io.github.karasichek.sprout.data.I18n.t("OpenCode server"), NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun notification(text: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, ServerService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("OpenCode")
            .setContentText(io.github.karasichek.sprout.data.I18n.t(text))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, io.github.karasichek.sprout.data.I18n.t("Stop"), stop).build())
            .build()
    }
}
