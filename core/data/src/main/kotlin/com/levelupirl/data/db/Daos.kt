package com.levelupirl.data.db

import androidx.room.Dao
import androidx.room.Embedded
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

    /** Most logged activity ids since [from], most frequent first. */
    @Query("SELECT label FROM award WHERE source = 'activity' AND day >= :from GROUP BY label ORDER BY COUNT(*) DESC LIMIT :limit")
    suspend fun frequentActivities(from: Long, limit: Int): List<String>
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

    @Query("DELETE FROM coin_transaction WHERE claimId = :claimId")
    suspend fun deleteForClaim(claimId: Long)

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

@Dao
interface GoalDao {
    @Query("SELECT * FROM goal WHERE status = 'ACTIVE' OR periodEnd >= :today ORDER BY period DESC, id")
    fun observeCurrent(today: Long): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal WHERE status = 'ACTIVE'")
    suspend fun active(): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE period = :period AND periodStart = :periodStart")
    suspend fun forPeriod(period: String, periodStart: Long): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE period = :period AND periodStart = :periodStart")
    fun observeForPeriod(period: String, periodStart: Long): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal ORDER BY periodStart DESC LIMIT :limit")
    fun observeHistory(limit: Int): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal")
    suspend fun all(): List<GoalEntity>

    @Insert
    suspend fun insert(goal: GoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(goals: List<GoalEntity>)

    @Update
    suspend fun update(goal: GoalEntity)

    @Query("SELECT * FROM claim WHERE goalId IN (:goalIds)")
    suspend fun claimsFor(goalIds: List<Long>): List<ClaimEntity>

    @Query("SELECT * FROM claim")
    suspend fun allClaims(): List<ClaimEntity>

    @Insert
    suspend fun insertClaim(claim: ClaimEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClaims(claims: List<ClaimEntity>)

    @Query("DELETE FROM claim WHERE id = :id")
    suspend fun deleteClaim(id: Long)

    @Query("SELECT * FROM award WHERE day BETWEEN :from AND :to")
    suspend fun awardsBetween(from: Long, to: Long): List<AwardEntity>

    @Query("SELECT * FROM award WHERE day BETWEEN :from AND :to")
    fun observeAwardsBetween(from: Long, to: Long): Flow<List<AwardEntity>>

    @Upsert
    suspend fun upsertSnapshots(rows: List<StatSnapshotEntity>)

    @Query("SELECT * FROM stat_snapshot WHERE day >= :from ORDER BY day")
    fun observeSnapshotsSince(from: Long): Flow<List<StatSnapshotEntity>>

    @Query("SELECT * FROM stat_snapshot")
    suspend fun allSnapshots(): List<StatSnapshotEntity>

    @Query("DELETE FROM goal") suspend fun clearGoals()
    @Query("DELETE FROM claim") suspend fun clearClaims()
    @Query("DELETE FROM stat_snapshot") suspend fun clearSnapshots()
}

@Dao
interface CosmeticDao {
    @Query("SELECT * FROM inventory")
    fun observeInventory(): Flow<List<InventoryEntity>>

    @Query("SELECT * FROM inventory")
    suspend fun inventory(): List<InventoryEntity>

    @Upsert
    suspend fun upsertItems(items: List<InventoryEntity>)

    @Query("SELECT * FROM achievement")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievement")
    suspend fun achievements(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAchievements(rows: List<AchievementEntity>)

    @Query("SELECT COUNT(*) FROM award WHERE source = 'habit'")
    suspend fun habitChecks(): Int

    @Query("SELECT COUNT(*) FROM award WHERE source = 'activity'")
    suspend fun activitiesLogged(): Int

    @Query("SELECT COALESCE(MAX(bestStreak), 0) FROM habit")
    suspend fun bestStreak(): Int

    @Query("SELECT COUNT(DISTINCT testId) FROM test_result")
    suspend fun testsTaken(): Int

    @Query("SELECT COUNT(*) FROM claim WHERE kind = 'GOAL'")
    suspend fun goalsReached(): Int

    @Query("SELECT COUNT(*) FROM redemption")
    suspend fun rewardsClaimed(): Int

    @Query("SELECT COALESCE(SUM(amount), 0) FROM coin_transaction WHERE amount > 0")
    suspend fun coinsEarned(): Long

    @Query("DELETE FROM inventory") suspend fun clearInventory()
    @Query("DELETE FROM achievement") suspend fun clearAchievements()
}

@Dao
interface LessonDao {
    @Query("SELECT * FROM lesson ORDER BY lastViewedAt DESC")
    fun observeAll(): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lesson WHERE id = :id")
    suspend fun get(id: String): LessonEntity?

    @Query("SELECT * FROM lesson")
    suspend fun all(): List<LessonEntity>

    @Upsert
    suspend fun upsert(lesson: LessonEntity)

    @Upsert
    suspend fun upsertAll(lessons: List<LessonEntity>)

    @Query("UPDATE lesson SET lastViewedAt = :at WHERE id = :id")
    suspend fun markViewed(id: String, at: Long)

    @Query("UPDATE lesson SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("DELETE FROM lesson WHERE pinned = 0 AND source != 'AI' AND lastViewedAt < :before")
    suspend fun deleteUnviewedSince(before: Long): Int

    @Query("DELETE FROM lesson WHERE pinned = 0 AND source != 'AI'")
    suspend fun deleteUnpinned(): Int

    @Query("DELETE FROM lesson WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM lesson_progress")
    fun observeProgress(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress")
    suspend fun allProgress(): List<LessonProgressEntity>

    @Query("SELECT * FROM lesson_progress WHERE lessonId = :id")
    suspend fun progress(id: String): LessonProgressEntity?

    @Upsert
    suspend fun upsertProgress(progress: List<LessonProgressEntity>)

    @Query("DELETE FROM lesson_progress WHERE lessonId = :id")
    suspend fun deleteProgress(id: String)

    @Query("DELETE FROM lesson_progress")
    suspend fun clearProgress()

    @Query("SELECT COALESCE(SUM(LENGTH(markdown)), 0) FROM lesson")
    fun observeBytes(): Flow<Long>
}

/** A finished set with the day of its workout. */
data class DatedSet(@Embedded val set: WorkoutSetEntity, val day: Long, val startedAt: Long)

@Dao
interface WorkoutDao {
    // --- Workouts ---

    @Query("SELECT * FROM workout ORDER BY startedAt DESC, id DESC")
    fun observeAll(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workout")
    suspend fun all(): List<WorkoutEntity>

    @Query("SELECT * FROM workout WHERE id = :id")
    suspend fun get(id: Long): WorkoutEntity?

    @Query("SELECT * FROM workout WHERE id = :id")
    fun observe(id: Long): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workout WHERE day >= :from AND type != 'LOGGED' ORDER BY startedAt DESC")
    suspend fun since(from: Long): List<WorkoutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(workout: WorkoutEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(workouts: List<WorkoutEntity>)

    @Update
    suspend fun update(workout: WorkoutEntity)

    @Query("DELETE FROM workout WHERE id = :id")
    suspend fun delete(id: Long)

    // --- Sets ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(sets: List<WorkoutSetEntity>)

    @Query("SELECT * FROM workout_set WHERE workoutId = :workoutId ORDER BY position")
    suspend fun sets(workoutId: Long): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_set WHERE workoutId = :workoutId ORDER BY position")
    fun observeSets(workoutId: Long): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workout_set")
    suspend fun allSets(): List<WorkoutSetEntity>

    @Query("SELECT s.*, w.day AS day, w.startedAt AS startedAt FROM workout_set s JOIN workout w ON w.id = s.workoutId WHERE w.day >= :from ORDER BY w.startedAt DESC, s.position")
    suspend fun datedSetsSince(from: Long): List<DatedSet>

    @Query("SELECT s.*, w.day AS day, w.startedAt AS startedAt FROM workout_set s JOIN workout w ON w.id = s.workoutId WHERE s.exerciseId = :exerciseId ORDER BY w.startedAt DESC, s.position")
    fun observeSetsOf(exerciseId: String): Flow<List<DatedSet>>

    @Query("SELECT s.* FROM workout_set s JOIN workout w ON w.id = s.workoutId WHERE s.exerciseId IN (:exerciseIds) AND w.startedAt < :before")
    suspend fun setsBefore(exerciseIds: List<String>, before: Long): List<WorkoutSetEntity>

    @Query("DELETE FROM workout_set WHERE workoutId = :workoutId")
    suspend fun deleteSets(workoutId: Long)

    // --- Counts for badges ---

    @Query("SELECT COUNT(*) FROM workout WHERE seconds >= :seconds")
    suspend fun countLongerThan(seconds: Int): Int

    @Query("SELECT DISTINCT type FROM workout WHERE type != 'LOGGED'")
    suspend fun types(): List<String>

    @Query("SELECT COUNT(*) FROM workout WHERE records > 0")
    suspend fun withRecords(): Int

    @Query("SELECT COUNT(*) FROM program WHERE status = 'FINISHED'")
    suspend fun programsFinished(): Int

    // --- Weight ---

    @Query("SELECT * FROM body_weight ORDER BY day DESC")
    fun observeWeights(): Flow<List<BodyWeightEntity>>

    @Query("SELECT * FROM body_weight")
    suspend fun allWeights(): List<BodyWeightEntity>

    @Query("SELECT * FROM body_weight ORDER BY day DESC LIMIT 1")
    suspend fun latestWeight(): BodyWeightEntity?

    @Upsert
    suspend fun upsertWeights(rows: List<BodyWeightEntity>)

    @Query("DELETE FROM body_weight WHERE day = :day")
    suspend fun deleteWeight(day: Long)

    @Query("DELETE FROM body_weight")
    suspend fun clearWeights()

    // --- Equipment ---

    @Query("SELECT * FROM equipment")
    fun observeEquipment(): Flow<List<EquipmentEntity>>

    @Query("SELECT * FROM equipment")
    suspend fun equipment(): List<EquipmentEntity>

    @Upsert
    suspend fun upsertEquipment(rows: List<EquipmentEntity>)

    @Query("DELETE FROM equipment WHERE place = :place")
    suspend fun clearEquipment(place: String)

    // --- Own workouts and exercises, programs ---

    @Query("SELECT * FROM routine ORDER BY name COLLATE NOCASE")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routine")
    suspend fun allRoutines(): List<RoutineEntity>

    @Query("SELECT * FROM routine WHERE id = :id")
    suspend fun routine(id: Long): RoutineEntity?

    @Upsert
    suspend fun upsertRoutine(routine: RoutineEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutines(rows: List<RoutineEntity>)

    @Query("DELETE FROM routine WHERE id = :id")
    suspend fun deleteRoutine(id: Long)

    @Query("SELECT * FROM own_exercise")
    fun observeOwnExercises(): Flow<List<OwnExerciseEntity>>

    @Query("SELECT * FROM own_exercise")
    suspend fun allOwnExercises(): List<OwnExerciseEntity>

    @Upsert
    suspend fun upsertOwnExercises(rows: List<OwnExerciseEntity>)

    @Query("SELECT * FROM program WHERE status = 'ACTIVE' ORDER BY id DESC LIMIT 1")
    fun observeActiveProgram(): Flow<ProgramEntity?>

    @Query("SELECT * FROM program WHERE status = 'ACTIVE' ORDER BY id DESC LIMIT 1")
    suspend fun activeProgram(): ProgramEntity?

    @Query("SELECT * FROM program")
    fun observePrograms(): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM program")
    suspend fun allPrograms(): List<ProgramEntity>

    @Query("SELECT * FROM program WHERE id = :id")
    suspend fun program(id: Long): ProgramEntity?

    @Upsert
    suspend fun upsertProgram(program: ProgramEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(rows: List<ProgramEntity>)

    // --- Routes ---

    @Upsert
    suspend fun upsertPoints(points: List<RoutePointEntity>)

    @Query("SELECT * FROM route_point WHERE workoutId = :workoutId ORDER BY time")
    fun observeRoute(workoutId: Long): Flow<List<RoutePointEntity>>

    @Query("SELECT * FROM route_point WHERE workoutId = :workoutId ORDER BY time")
    suspend fun route(workoutId: Long): List<RoutePointEntity>

    @Query("SELECT * FROM route_point WHERE workoutId != 0")
    suspend fun allPoints(): List<RoutePointEntity>

    @Query("UPDATE route_point SET workoutId = :workoutId WHERE workoutId = 0")
    suspend fun keepRoute(workoutId: Long)

    @Query("DELETE FROM route_point WHERE workoutId = :workoutId")
    suspend fun deleteRoute(workoutId: Long)

    @Query("DELETE FROM route_point WHERE workoutId != 0")
    suspend fun deleteAllRoutes()

    @Query("SELECT COUNT(DISTINCT workoutId) FROM route_point WHERE workoutId != 0")
    fun observeRouteCount(): Flow<Int>

    // --- Running workout ---

    @Query("SELECT * FROM session WHERE id = 1")
    suspend fun session(): SessionEntity?

    @Upsert
    suspend fun upsertSession(session: SessionEntity)

    @Query("DELETE FROM session")
    suspend fun clearSession()

    // --- Restoring a backup ---

    @Query("DELETE FROM workout") suspend fun clearWorkouts()
    @Query("DELETE FROM workout_set") suspend fun clearSets()
    @Query("DELETE FROM routine") suspend fun clearRoutines()
    @Query("DELETE FROM own_exercise") suspend fun clearOwnExercises()
    @Query("DELETE FROM program") suspend fun clearPrograms()
    @Query("DELETE FROM route_point") suspend fun clearRoutes()
}

@Dao
interface HomeDao {
    @Query("SELECT * FROM home_thing ORDER BY rowid")
    fun observe(): Flow<List<HomeThingEntity>>

    @Query("SELECT * FROM home_thing ORDER BY rowid")
    suspend fun all(): List<HomeThingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(things: List<HomeThingEntity>)

    @Query("DELETE FROM home_thing WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM home_thing")
    suspend fun clear()
}
