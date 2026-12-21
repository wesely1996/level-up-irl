package com.levelupirl.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.levelupirl.app.container
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.domain.stats.Stat
import kotlinx.coroutines.flow.first
import java.time.LocalTime

/**
 * Runs about once an hour and sends each kind of reminder at most once a day,
 * respecting the player's notification settings and pause.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        val repo = c.repository
        val settings = c.settings.current()
        val today = repo.today()
        if (!settings.notificationsActive(today) || !Notifier.canPost(applicationContext)) return Result.success()
        val hour = LocalTime.now().hour
        val player = repo.player.first() ?: return Result.success()

        fun due(kind: NotificationKind, enabled: Boolean, fromHour: Int) =
            enabled && hour >= fromHour && c.settings.lastSentDay(kind.name) != today

        if (due(NotificationKind.GOALS, settings.goalPrompts, MORNING)) {
            repo.periodNeedingGoal().first()?.let { period ->
                val what = if (period == GoalPeriod.WEEK) "week" else "month"
                Notifier.post(applicationContext, NotificationKind.GOALS, "Plan your $what", "Pick a ${period.label.lowercase()} goal to get today's quests.")
                c.settings.markSent(NotificationKind.GOALS.name, today)
            }
        }
        if (due(NotificationKind.DECAY, settings.decayWarnings, MORNING) && player.decayWarnings.isNotEmpty()) {
            val text = player.decayWarnings.entries.joinToString("\n") { (category, daysLeft) ->
                val stats = Stat.entries.filter { it.category == category }.joinToString("/") { it.abbreviation }
                if (daysLeft == 0) "$stats are fading. Train today to stop it." else "$stats start fading tomorrow."
            }
            Notifier.post(applicationContext, NotificationKind.DECAY, "Your stats need you", text)
            c.settings.markSent(NotificationKind.DECAY.name, today)
        }
        if (due(NotificationKind.HABITS, settings.habitReminders, settings.habitReminderHour)) {
            val left = repo.habits.first().count { !repo.isDoneToday(it) }
            if (left > 0) {
                Notifier.post(
                    applicationContext, NotificationKind.HABITS,
                    "$left habit${if (left > 1) "s" else ""} left today",
                    "Keep your streaks alive. A few minutes is enough.",
                )
            }
            c.settings.markSent(NotificationKind.HABITS.name, today)
        }
        return Result.success()
    }

    companion object {
        const val NAME = "reminders"
        private const val MORNING = 9
    }
}
