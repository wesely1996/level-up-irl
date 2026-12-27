package com.levelupirl.data.backup

import androidx.room.withTransaction
import com.levelupirl.data.db.AwardEntity
import com.levelupirl.data.db.CategoryActivityEntity
import com.levelupirl.data.db.CoinTransactionEntity
import com.levelupirl.data.db.HabitEntity
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.db.ProfileEntity
import com.levelupirl.data.db.RedemptionEntity
import com.levelupirl.data.db.RewardEntity
import com.levelupirl.data.db.SubStatEntity
import com.levelupirl.data.db.PatienceEventEntity
import com.levelupirl.data.db.TestResultEntity
import com.levelupirl.data.db.GoalEntity
import com.levelupirl.data.db.ClaimEntity
import com.levelupirl.data.db.StatSnapshotEntity
import com.levelupirl.data.db.InventoryEntity
import com.levelupirl.data.db.AchievementEntity
import com.levelupirl.data.db.LessonEntity
import com.levelupirl.data.db.LessonProgressEntity
import com.levelupirl.data.db.BodyWeightEntity
import com.levelupirl.data.db.EquipmentEntity
import com.levelupirl.data.db.HomeThingEntity
import com.levelupirl.data.db.OwnExerciseEntity
import com.levelupirl.data.db.ProgramEntity
import com.levelupirl.data.db.RoutePointEntity
import com.levelupirl.data.db.RoutineEntity
import com.levelupirl.data.db.WorkoutEntity
import com.levelupirl.data.db.WorkoutSetEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupFile(
    val format: String = FORMAT,
    val formatVersion: Int = FORMAT_VERSION,
    val exportedAt: Long,
    val profile: List<ProfileEntity>,
    val subStats: List<SubStatEntity>,
    val categoryActivity: List<CategoryActivityEntity>,
    val habits: List<HabitEntity>,
    val awards: List<AwardEntity>,
    val coins: List<CoinTransactionEntity>,
    val rewards: List<RewardEntity>,
    val redemptions: List<RedemptionEntity>,
    val testResults: List<TestResultEntity> = emptyList(),
    val patienceEvents: List<PatienceEventEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val claims: List<ClaimEntity> = emptyList(),
    val statSnapshots: List<StatSnapshotEntity> = emptyList(),
    val inventory: List<InventoryEntity> = emptyList(),
    val achievements: List<AchievementEntity> = emptyList(),
    /** Only AI-generated and pinned lessons; library lessons can be downloaded again. */
    val lessons: List<LessonEntity> = emptyList(),
    val lessonProgress: List<LessonProgressEntity> = emptyList(),
    val bodyWeights: List<BodyWeightEntity> = emptyList(),
    /** Since format 7; null in older backups, where equipment was a setting. */
    val equipment: List<EquipmentEntity>? = null,
    val homeThings: List<HomeThingEntity> = emptyList(),
    val workouts: List<WorkoutEntity> = emptyList(),
    val workoutSets: List<WorkoutSetEntity> = emptyList(),
    val routines: List<RoutineEntity> = emptyList(),
    val ownExercises: List<OwnExerciseEntity> = emptyList(),
    val programs: List<ProgramEntity> = emptyList(),
    /** Only when the player wants routes in backups: they show where the player lives. */
    val routes: List<RoutePointEntity> = emptyList(),
) {
    companion object {
        const val FORMAT = "level-up-irl-backup"
        const val FORMAT_VERSION = 7
    }
}

/**
 * Exports and restores all player data as a single JSON document. There is no cloud.
 * [onRestored] gets the restored character just before the new data becomes visible.
 */
class BackupManager(private val db: LevelUpDatabase, private val onRestored: (ProfileEntity) -> Unit = {}) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun export(nowMillis: Long, withRoutes: Boolean = false): String = db.withTransaction {
        val file = BackupFile(
            exportedAt = nowMillis,
            profile = db.profileDao().all(),
            subStats = db.statDao().subStats(),
            categoryActivity = db.statDao().categoryActivity(),
            habits = db.habitDao().all(),
            awards = db.awardDao().all(),
            coins = db.coinDao().all(),
            rewards = db.rewardDao().all(),
            redemptions = db.rewardDao().allRedemptions(),
            testResults = db.assessmentDao().allResults(),
            patienceEvents = db.assessmentDao().allPatienceEvents(),
            goals = db.goalDao().all(),
            claims = db.goalDao().allClaims(),
            statSnapshots = db.goalDao().allSnapshots(),
            inventory = db.cosmeticDao().inventory(),
            achievements = db.cosmeticDao().achievements(),
            lessons = db.lessonDao().all().filter { it.source == LessonEntity.SOURCE_AI || it.pinned },
            lessonProgress = db.lessonDao().allProgress(),
            bodyWeights = db.workoutDao().allWeights(),
            equipment = db.workoutDao().equipment(),
            homeThings = db.homeDao().all(),
            workouts = db.workoutDao().all(),
            workoutSets = db.workoutDao().allSets(),
            routines = db.workoutDao().allRoutines(),
            ownExercises = db.workoutDao().allOwnExercises(),
            programs = db.workoutDao().allPrograms(),
            routes = if (withRoutes) db.workoutDao().allPoints() else emptyList(),
        )
        json.encodeToString(BackupFile.serializer(), file)
    }

    /** Replaces all data with the backup. Throws [IllegalArgumentException] if the file isn't a valid backup. */
    suspend fun import(text: String) {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: Exception) {
            throw IllegalArgumentException("Not a Level Up IRL backup", e)
        }
        require(file.format == BackupFile.FORMAT) { "Not a Level Up IRL backup" }
        require(file.formatVersion <= BackupFile.FORMAT_VERSION) { "Backup is from a newer app version" }
        require(file.profile.size == 1) { "Backup has no character" }

        db.withTransaction {
            val m = db.maintenanceDao()
            m.clearRedemptions(); m.clearRewards(); m.clearCoins(); m.clearAwards()
            m.clearHabits(); m.clearCategoryActivity(); m.clearSubStats(); m.clearProfile()
            db.assessmentDao().clearResults(); db.assessmentDao().clearPatienceEvents()
            db.goalDao().clearGoals(); db.goalDao().clearClaims(); db.goalDao().clearSnapshots()
            db.cosmeticDao().clearInventory(); db.cosmeticDao().clearAchievements()
            db.profileDao().upsert(file.profile.single())
            db.statDao().upsertSubStats(file.subStats)
            db.statDao().upsertCategoryActivity(file.categoryActivity)
            db.habitDao().insertAll(file.habits)
            db.awardDao().insertAll(file.awards)
            db.coinDao().insertAll(file.coins)
            db.rewardDao().insertAll(file.rewards)
            db.rewardDao().insertRedemptions(file.redemptions)
            db.assessmentDao().insertResults(file.testResults)
            db.assessmentDao().insertPatienceEvents(file.patienceEvents)
            db.goalDao().insertAll(file.goals)
            db.goalDao().insertClaims(file.claims)
            db.goalDao().upsertSnapshots(file.statSnapshots)
            db.cosmeticDao().upsertItems(file.inventory)
            db.cosmeticDao().insertAchievements(file.achievements)
            db.lessonDao().upsertAll(file.lessons)
            db.lessonDao().clearProgress()
            db.lessonDao().upsertProgress(file.lessonProgress)
            restoreWorkouts(file)
            db.homeDao().clear()
            db.homeDao().insertAll(file.homeThings)
            onRestored(file.profile.single())
        }
    }

    private suspend fun restoreWorkouts(file: BackupFile) {
        val dao = db.workoutDao()
        dao.clearWorkouts(); dao.clearSets(); dao.clearRoutines(); dao.clearOwnExercises(); dao.clearPrograms()
        dao.clearRoutes(); dao.clearWeights(); dao.clearSession()
        dao.upsertWeights(file.bodyWeights)
        file.equipment?.let { rows ->
            dao.equipment().map { it.place }.distinct().forEach { dao.clearEquipment(it) }
            dao.upsertEquipment(rows)
        }
        dao.insertAll(file.workouts)
        dao.insertSets(file.workoutSets)
        dao.insertRoutines(file.routines)
        dao.upsertOwnExercises(file.ownExercises)
        dao.insertPrograms(file.programs)
        dao.upsertPoints(file.routes)
    }
}
