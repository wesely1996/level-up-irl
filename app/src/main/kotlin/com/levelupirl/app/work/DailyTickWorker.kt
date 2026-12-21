package com.levelupirl.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.levelupirl.app.container

/**
 * Applies stat decay and breaks lapsed streaks. Runs every few hours (the tick itself
 * is idempotent per day) and also whenever the app comes to the foreground.
 */
class DailyTickWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        c.repository.runDailyTick()
        c.lessons.cleanup(c.settings.current().lessonCleanupDays)
        com.levelupirl.app.widget.Widgets.updateAll(applicationContext)
        return Result.success()
    }

    companion object {
        const val NAME = "daily-tick"
    }
}
