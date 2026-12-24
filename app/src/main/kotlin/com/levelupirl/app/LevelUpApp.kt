package com.levelupirl.app

import android.app.Application
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.levelupirl.app.work.DailyTickWorker
import com.levelupirl.app.notify.Notifier
import com.levelupirl.app.sound.Sfx
import com.levelupirl.app.sound.Sound
import com.levelupirl.app.notify.ReminderWorker
import com.levelupirl.app.widget.Widgets
import com.levelupirl.data.backup.BackupManager
import com.levelupirl.data.settings.SettingsStore
import com.levelupirl.data.coach.KeystoreApiKeyStore
import com.levelupirl.data.coach.LessonLibrary
import com.levelupirl.data.coach.LessonReporter
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.repo.GameRepository
import com.levelupirl.domain.progression.XpCurve
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** Manual dependency container: the app is small enough not to need a DI framework. */
class AppContainer(private val context: Context) {
    val database: LevelUpDatabase = LevelUpDatabase.create(context)
    val repository = GameRepository(database)
    val settings = SettingsStore(context)
    // Levels reached before the backup were celebrated back then.
    val backup = BackupManager(database, onRestored = { settings.seenLevel = XpCurve.levelFor(it.totalXp) })
    val apiKeys = KeystoreApiKeyStore(context)
    val lessons = LessonLibrary(database, BuildConfig.LESSONS_URL, context.filesDir)

    /** Null until the report form is set up; then the report button is hidden. */
    val lessonReporter: LessonReporter? = LessonReporter.of(BuildConfig.REPORT_FORM)

    /** Outlives screens, so a write started from the UI always finishes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun sound(sound: Sound) {
        if (settings.current().soundEffects) Sfx.play(sound)
    }

    /** Runs a game action and then refreshes the home-screen widgets. */
    fun launch(block: suspend GameRepository.() -> Unit) {
        appScope.launch {
            repository.block()
            Widgets.updateAll(context)
        }
    }
}

open class LevelUpApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifier.createChannels(this)
        scheduleBackgroundWork()
    }

    protected open fun scheduleBackgroundWork() {
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            DailyTickWorker.NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DailyTickWorker>(6, TimeUnit.HOURS).build(),
        )
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            ReminderWorker.NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.HOURS).build(),
        )
    }
}

val Context.container: AppContainer get() = (applicationContext as LevelUpApp).container
