package com.levelupirl.data.db

import android.content.Context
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
    ],
    version = 1,
    exportSchema = true,
)
abstract class LevelUpDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun statDao(): StatDao
    abstract fun habitDao(): HabitDao
    abstract fun awardDao(): AwardDao
    abstract fun coinDao(): CoinDao
    abstract fun rewardDao(): RewardDao
    abstract fun maintenanceDao(): MaintenanceDao

    companion object {
        fun create(context: Context): LevelUpDatabase =
            Room.databaseBuilder(context, LevelUpDatabase::class.java, "level-up.db").build()
    }
}
