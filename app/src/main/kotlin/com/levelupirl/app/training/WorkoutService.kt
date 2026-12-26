package com.levelupirl.app.training

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.levelupirl.app.MainActivity
import com.levelupirl.app.R
import com.levelupirl.app.container
import com.levelupirl.app.notify.Notifier
import com.levelupirl.domain.training.CardioKind
import com.levelupirl.domain.training.DoseUnit
import com.levelupirl.domain.training.StepKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Keeps a running workout alive while the phone is locked, and shows it as a notification. */
class WorkoutService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watching = false
    private var withGps = false
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LevelUpIrl:workout").apply { setReferenceCounted(false) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = container.player
        val running = player.running.value
        if (running == null) {
            // Android wants to see a notification right away, even if there is nothing left to show.
            if (show(WorkoutNotification.empty(this))) scope.launch {
                // Tapped in the notification of a workout from before Android closed the app.
                player.restore()
                player.running.value?.let { handle(player, it, intent) } ?: stop()
            }
        } else {
            handle(player, running, intent)
        }
        return START_NOT_STICKY
    }

    private fun handle(player: WorkoutPlayer, running: RunningWorkout, intent: Intent?) {
        when (intent?.action) {
            ACTION_PAUSE -> player.togglePause()
            ACTION_NEXT -> player.next(intent.getIntExtra(EXTRA_INDEX, -1), WorkoutNotification.result(running))
        }
        if (!show(WorkoutNotification.of(this, player.running.value ?: running))) return
        if (!watching) {
            watching = true
            scope.launch { watch(player) }
        }
    }

    /** False when Android doesn't allow the service; the workout then only runs while the app is open. */
    private fun show(notification: Notification): Boolean = try {
        ServiceCompat.startForeground(this, WorkoutNotification.ID, notification, type())
        true
    } catch (_: SecurityException) {
        stop()
        false
    } catch (e: IllegalStateException) { // ForegroundServiceStartNotAllowedException
        stop()
        false
    }

    private fun type(): Int {
        withGps = withGps || (container.player.running.value?.session?.gps == true && container.gps.isAllowed())
        val health = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0
        val location = if (withGps && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        return health or location
    }

    private suspend fun watch(player: WorkoutPlayer): Nothing = player.running.collectLatest { r ->
        if (r == null || r.session.simple) {
            stop()
            return@collectLatest
        }
        Notifier.update(this, WorkoutNotification.ID, WorkoutNotification.of(this, r))
        if (r.session.isPaused && !(r.session.gps && r.session.pausedByApp)) {
            release()
            delay(PAUSE_LIMIT_MS)
            // Forgotten: the notification stays, but the app can sleep.
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            stopSelf()
        } else {
            while (true) {
                wakeLock.acquire(WAKE_MS)
                delay(WAKE_MS / 2)
            }
        }
    }

    private fun release() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    private fun stop() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        release()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PAUSE = "pause"
        const val ACTION_NEXT = "next"
        const val EXTRA_INDEX = "index"
        private const val PAUSE_LIMIT_MS = 30 * 60_000L
        private const val WAKE_MS = 10 * 60_000L

        /** Works only while the app is visible, which it is when a workout starts or goes on. */
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, WorkoutService::class.java))
            } catch (_: IllegalStateException) {
                // Called from the background: the workout goes on without the notification.
            }
        }
    }
}

/** The notification of a running workout. The phone counts the time in it by itself. */
internal object WorkoutNotification {
    const val ID = 10

    fun empty(context: Context): Notification = builder(context).setContentTitle("Workout").build()

    fun of(context: Context, r: RunningWorkout): Notification {
        val s = r.session
        val step = r.step
        val b = builder(context).setContentTitle(if (s.isPaused) "Paused: ${StepText.title(r)}" else StepText.title(r)).setContentText(route(context, r) ?: StepText.detail(r))
        if (!s.isPaused && step != null) {
            val length = s.length(step)
            b.setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(length != null).setWhen(s.stepAt + (length ?: 0) * 1_000L)
        }
        b.addAction(0, if (s.isPaused) "Go on" else "Pause", service(context, WorkoutService.ACTION_PAUSE, 0))
        if (step != null && !s.isPaused && step.kind != StepKind.ROUNDS && !(step.kind == StepKind.CARDIO)) {
            val label = if (step.kind == StepKind.SET) "Done" else "Skip"
            b.addAction(0, label, service(context, WorkoutService.ACTION_NEXT, s.index))
        }
        return b.build()
    }

    private fun route(context: Context, r: RunningWorkout): String? {
        val route = r.route ?: return null
        val units = context.container.settings.current().units
        val pace = if (r.cardio == CardioKind.RIDE) units.speed(route.meters, route.movingSeconds) else units.pace(route.meters, route.movingSeconds)
        return listOfNotNull(units.distance(route.meters), pace).joinToString(" · ")
    }

    /** What "Done" in the notification saves: the planned set, or what the last one was. */
    fun result(r: RunningWorkout) = r.step?.takeIf { it.kind == StepKind.SET && r.exercise?.dose?.unit == DoseUnit.REPS }?.let { SetInput.of(r).toSet(r) }

    private fun builder(context: Context) = NotificationCompat.Builder(context, Notifier.WORKOUT_CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setCategory(NotificationCompat.CATEGORY_WORKOUT)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setContentIntent(
            PendingIntent.getActivity(
                context, ID,
                Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_WORKOUT, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )

    private fun service(context: Context, action: String, index: Int) = PendingIntent.getService(
        context, 0,
        Intent(context, WorkoutService::class.java).setAction(action).putExtra(WorkoutService.EXTRA_INDEX, index),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
