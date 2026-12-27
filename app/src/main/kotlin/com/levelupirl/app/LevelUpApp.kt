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
import com.levelupirl.app.training.Cues
import com.levelupirl.app.training.GpsSource
import com.levelupirl.app.training.PhoneCues
import com.levelupirl.app.training.PhoneGps
import com.levelupirl.app.training.WorkoutPlayer
import com.levelupirl.app.training.WorkoutService
import com.levelupirl.app.notify.ReminderWorker
import com.levelupirl.app.widget.Widgets
import com.levelupirl.data.backup.BackupManager
import com.levelupirl.data.settings.SettingsStore
import com.levelupirl.data.coach.KeystoreApiKeyStore
import com.levelupirl.data.coach.LessonLibrary
import com.levelupirl.data.coach.LessonReporter
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.repo.GameRepository
import com.levelupirl.data.repo.HomeRepository
import com.levelupirl.data.repo.TimeProvider
import com.levelupirl.data.repo.WorkoutRepository
import com.levelupirl.domain.progression.XpCurve
import com.levelupirl.domain.training.WorkoutPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** Manual dependency container: the app is small enough not to need a DI framework. */
class AppContainer(private val context: Context, val time: TimeProvider = TimeProvider.System, cues: Cues? = null, gps: GpsSource? = null) {
    val database: LevelUpDatabase = LevelUpDatabase.create(context)
    val repository = GameRepository(database, time)
    val settings = SettingsStore(context)
    val workouts = WorkoutRepository(database, repository, settings, time)
    val home = HomeRepository(database)
    val apiKeys = KeystoreApiKeyStore(context)
    val lessons = LessonLibrary(database, BuildConfig.LESSONS_URL, context.filesDir)

    /** Null until the report form is set up; then the report button is hidden. */
    val lessonReporter: LessonReporter? = LessonReporter.of(BuildConfig.REPORT_FORM)

    /** Outlives screens, so a write started from the UI always finishes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val gps: GpsSource = gps ?: PhoneGps(context, time::nowMillis)
    val player = WorkoutPlayer(
        workouts, settings, time, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        cues ?: PhoneCues(context, settings), this.gps,
        keepAlive = { WorkoutService.start(context) },
        onSaved = { Widgets.updateAll(context) },
    )

    val backup = BackupManager(database, onRestored = {
        // Levels reached before the backup were celebrated back then.
        settings.seenLevel = XpCurve.levelFor(it.totalXp)
        player.forget()
    })

    /** The workout on the preview screen, before it starts. */
    val draft = MutableStateFlow<WorkoutPlan?>(null)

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
        container = createContainer()
        Notifier.createChannels(this)
        scheduleBackgroundWork()
    }

    protected open fun createContainer() = AppContainer(this)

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
