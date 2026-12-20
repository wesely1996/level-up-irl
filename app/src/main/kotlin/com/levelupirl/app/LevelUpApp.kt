package com.levelupirl.app

import android.app.Application
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.levelupirl.app.work.DailyTickWorker
import com.levelupirl.data.backup.BackupManager
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.repo.GameRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** Manual dependency container: the app is small enough not to need a DI framework. */
class AppContainer(context: Context) {
    val database: LevelUpDatabase = LevelUpDatabase.create(context)
    val repository = GameRepository(database)
    val backup = BackupManager(database)

    /** Outlives screens, so a write started from the UI always finishes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun launch(block: suspend GameRepository.() -> Unit) {
        appScope.launch { repository.block() }
    }
}

open class LevelUpApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        scheduleBackgroundWork()
    }

    protected open fun scheduleBackgroundWork() {
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            DailyTickWorker.NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DailyTickWorker>(6, TimeUnit.HOURS).build(),
        )
    }
}

val Context.container: AppContainer get() = (applicationContext as LevelUpApp).container
