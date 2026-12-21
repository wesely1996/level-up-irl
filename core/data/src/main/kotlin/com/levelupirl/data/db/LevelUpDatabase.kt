package com.levelupirl.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        SubStatEntity::class,
        CategoryActivityEntity::class,
        HabitEntity::class,
        AwardEntity::class,
        CoinTransactionEntity::class,
        RewardEntity::class,
        RedemptionEntity::class,
        TestResultEntity::class,
        PatienceEventEntity::class,
        GoalEntity::class,
        ClaimEntity::class,
        StatSnapshotEntity::class,
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class LevelUpDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun statDao(): StatDao
    abstract fun habitDao(): HabitDao
    abstract fun awardDao(): AwardDao
    abstract fun coinDao(): CoinDao
    abstract fun rewardDao(): RewardDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun assessmentDao(): AssessmentDao
    abstract fun goalDao(): GoalDao

    companion object {
        fun create(context: Context): LevelUpDatabase =
            Room.databaseBuilder(context, LevelUpDatabase::class.java, "level-up.db").build()
    }
}
