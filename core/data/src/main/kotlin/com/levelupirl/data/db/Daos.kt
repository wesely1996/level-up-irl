package com.levelupirl.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun get(): ProfileEntity?

    @Upsert
    suspend fun upsert(profile: ProfileEntity)

    @Query("SELECT * FROM profile")
    suspend fun all(): List<ProfileEntity>
}

@Dao
interface StatDao {
    @Query("SELECT * FROM sub_stat")
    fun observeSubStats(): Flow<List<SubStatEntity>>

    @Query("SELECT * FROM sub_stat")
    suspend fun subStats(): List<SubStatEntity>

    @Upsert
    suspend fun upsertSubStats(stats: List<SubStatEntity>)

    @Query("SELECT * FROM category_activity")
    fun observeCategoryActivity(): Flow<List<CategoryActivityEntity>>

    @Query("SELECT * FROM category_activity")
    suspend fun categoryActivity(): List<CategoryActivityEntity>

    @Upsert
    suspend fun upsertCategoryActivity(rows: List<CategoryActivityEntity>)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habit WHERE archived = 0 ORDER BY id")
    fun observeActive(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habit")
    suspend fun all(): List<HabitEntity>

    @Query("SELECT * FROM habit WHERE id = :id")
    suspend fun get(id: Long): HabitEntity?

    @Insert
    suspend fun insert(habit: HabitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(habits: List<HabitEntity>)

    @Update
    suspend fun update(habit: HabitEntity)

    @Update
    suspend fun updateAll(habits: List<HabitEntity>)
}

@Dao
interface AwardDao {
    @Insert
    suspend fun insert(award: AwardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(awards: List<AwardEntity>)

    @Query("DELETE FROM award WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM award WHERE id = :id")
    suspend fun get(id: Long): AwardEntity?

    @Query("SELECT * FROM award WHERE day = :day")
    suspend fun forDay(day: Long): List<AwardEntity>

    @Query("SELECT * FROM award WHERE day = :day ORDER BY at DESC")
    fun observeForDay(day: Long): Flow<List<AwardEntity>>

    @Query("SELECT * FROM award WHERE source = :source AND refId = :refId AND day = :day LIMIT 1")
    suspend fun find(source: String, refId: Long, day: Long): AwardEntity?

    @Query("SELECT * FROM award")
    suspend fun all(): List<AwardEntity>
}

@Dao
interface CoinDao {
    @Query("SELECT COALESCE(SUM(amount), 0) FROM coin_transaction")
    fun observeBalance(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM coin_transaction")
    suspend fun balance(): Long

    @Insert
    suspend fun insert(tx: CoinTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(txs: List<CoinTransactionEntity>)

    @Query("DELETE FROM coin_transaction WHERE awardId = :awardId")
    suspend fun deleteForAward(awardId: Long)

    @Query("SELECT * FROM coin_transaction")
    suspend fun all(): List<CoinTransactionEntity>
}

@Dao
interface RewardDao {
    @Query("SELECT * FROM reward WHERE archived = 0 ORDER BY price")
    fun observeActive(): Flow<List<RewardEntity>>

    @Query("SELECT * FROM reward WHERE id = :id")
    suspend fun get(id: Long): RewardEntity?

    @Query("SELECT * FROM reward")
    suspend fun all(): List<RewardEntity>

    @Insert
    suspend fun insert(reward: RewardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rewards: List<RewardEntity>)

    @Update
    suspend fun update(reward: RewardEntity)

    @Insert
    suspend fun insertRedemption(redemption: RedemptionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRedemptions(redemptions: List<RedemptionEntity>)

    @Query("SELECT * FROM redemption ORDER BY at DESC LIMIT :limit")
    fun observeRecentRedemptions(limit: Int): Flow<List<RedemptionEntity>>

    @Query("SELECT * FROM redemption")
    suspend fun allRedemptions(): List<RedemptionEntity>
}

@Dao
interface MaintenanceDao {
    @Query("DELETE FROM profile") suspend fun clearProfile()
    @Query("DELETE FROM sub_stat") suspend fun clearSubStats()
    @Query("DELETE FROM category_activity") suspend fun clearCategoryActivity()
    @Query("DELETE FROM habit") suspend fun clearHabits()
    @Query("DELETE FROM award") suspend fun clearAwards()
    @Query("DELETE FROM coin_transaction") suspend fun clearCoins()
    @Query("DELETE FROM reward") suspend fun clearRewards()
    @Query("DELETE FROM redemption") suspend fun clearRedemptions()
}

@Dao
interface AssessmentDao {
    @Insert
    suspend fun insertResult(result: TestResultEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResults(results: List<TestResultEntity>)

    /** Latest result per test. */
    @Query("SELECT * FROM test_result WHERE id IN (SELECT MAX(id) FROM test_result GROUP BY testId)")
    fun observeLatest(): Flow<List<TestResultEntity>>

    @Query("SELECT * FROM test_result WHERE testId = :testId ORDER BY id DESC LIMIT 1")
    suspend fun latest(testId: String): TestResultEntity?

    @Query("SELECT * FROM test_result")
    suspend fun allResults(): List<TestResultEntity>

    @Insert
    suspend fun insertPatienceEvent(event: PatienceEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPatienceEvents(events: List<PatienceEventEntity>)

    @Query("SELECT * FROM patience_event")
    suspend fun allPatienceEvents(): List<PatienceEventEntity>

    @Query("DELETE FROM test_result") suspend fun clearResults()
    @Query("DELETE FROM patience_event") suspend fun clearPatienceEvents()
}
