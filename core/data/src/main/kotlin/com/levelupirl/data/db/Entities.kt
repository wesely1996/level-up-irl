package com.levelupirl.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** The player. There is exactly one row, with [id] = [ProfileEntity.ID]. */
@Serializable
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = ID,
    val name: String,
    val birthYear: Int,
    val sex: String,
    val hairStyle: String,
    val hairColor: Int,
    val skinTone: Int,
    val outfitColor: Int,
    val pantsColor: Int,
    val totalXp: Long = 0,
    /** Highest level whose coin bonus was paid, so the bonus can't be farmed. */
    val highestLevelRewarded: Int = 1,
    /** Hidden stat; never shown in the UI. */
    val willpower: Double = 100.0,
    val createdDay: Long,
    /** Last epoch day processed by the daily tick (decay, streaks). */
    val lastTickDay: Long,
    /** For the calorie counter; null when the player didn't say. Weights are in [BodyWeightEntity]. */
    val heightCm: Double? = null,
) {
    companion object {
        const val ID = 1
    }
}

/** Current value of one sub-stat. [baseline] is the last assessed value (100 until assessed). */
@Serializable
@Entity(tableName = "sub_stat")
data class SubStatEntity(
    @PrimaryKey val subStat: String,
    val value: Double,
    val baseline: Double,
)

/** Last day the player trained anything in a stat category. Drives decay. */
@Serializable
@Entity(tableName = "category_activity")
data class CategoryActivityEntity(
    @PrimaryKey val category: String,
    val lastActiveDay: Long,
)

@Serializable
@Entity(tableName = "habit")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subStat: String,
    val difficulty: String,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val lastCompletedDay: Long? = null,
    val archived: Boolean = false,
    val createdDay: Long,
)

/**
 * Everything one action (habit check, activity log) awarded, so it can be undone exactly.
 * [gains] is the effective sub-stat gain, encoded as "SUB_STAT=amount;…".
 */
@Serializable
@Entity(
    tableName = "award",
    indices = [Index("day"), Index(value = ["source", "refId", "day"])],
)
data class AwardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: String,
    /** Habit id for habit awards; [WorkoutEntity] id for physical training; null for other activity logs. */
    val refId: Long?,
    /** Activity id for activity logs; habit name for habit awards (display only). */
    val label: String,
    val amount: Int,
    val day: Long,
    val at: Long,
    val xp: Long,
    val coins: Long,
    val gains: String,
    /** Raw (pre-diminishing) training points per sub-stat, for the daily diminishing-returns budget. */
    val rawGains: String,
    /** Habit state before this completion, restored on undo. */
    val prevStreak: Int? = null,
    val prevLastCompletedDay: Long? = null,
    val prevBestStreak: Int? = null,
) {
    companion object {
        const val SOURCE_HABIT = "habit"
        const val SOURCE_ACTIVITY = "activity"
    }
}

/** Coin ledger. The balance is always the sum of this table. */
@Serializable
@Entity(tableName = "coin_transaction", indices = [Index("awardId")])
data class CoinTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val reason: String,
    val at: Long,
    val awardId: Long? = null,
    /** Set for quest and goal rewards. */
    val claimId: Long? = null,
)

/** A real-life reward the player defined, e.g. "1 h gaming" for 200 coins. */
@Serializable
@Entity(tableName = "reward")
data class RewardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val price: Long,
    val repeatable: Boolean = true,
    val archived: Boolean = false,
)

@Serializable
@Entity(tableName = "redemption", indices = [Index("rewardId")])
data class RedemptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rewardId: Long,
    val title: String,
    val price: Long,
    val at: Long,
)

/** One completed assessment test. The latest result per test drives cooldowns and the battery screen. */
@Serializable
@Entity(tableName = "test_result", indices = [Index("testId")])
data class TestResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val testId: String,
    val subStat: String,
    val raw: Double,
    val score: Double,
    /** Sub-stat value before this result, shown as the change. */
    val previousValue: Double,
    val day: Long,
    val at: Long,
)

/** The player quit in the middle of a test. Lowers hidden willpower. */
@Serializable
@Entity(tableName = "patience_event")
data class PatienceEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val testId: String,
    val at: Long,
)

/** A weekly or monthly goal. Its spec mirrors domain GoalSpec. */
@Serializable
@Entity(tableName = "goal", indices = [Index("periodStart")])
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val period: String,
    val periodStart: Long,
    val periodEnd: Long,
    val title: String,
    val metric: String,
    val target: Int,
    /** Comma-separated activity ids. */
    val activityIds: String = "",
    val category: String? = null,
    val stat: String? = null,
    /** ACTIVE, COMPLETED or FAILED. */
    val status: String = STATUS_ACTIVE,
) {
    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_FAILED = "FAILED"
    }
}

/** A reward paid for a quest (per goal per day) or a reached goal. Reconciled after every change. */
@Serializable
@Entity(tableName = "claim", indices = [Index(value = ["goalId", "kind", "day"], unique = true)])
data class ClaimEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    /** QUEST, GOAL or BEAT. */
    val kind: String,
    val day: Long,
    val coins: Long,
) {
    companion object {
        const val KIND_QUEST = "QUEST"
        const val KIND_GOAL = "GOAL"

        /** A daily quest was clearly beaten: raises hidden willpower, pays nothing. At most one per day. */
        const val KIND_BEAT = "BEAT"
    }
}

/** Core stat values at the end of a day, for trend charts. */
@Serializable
@Entity(tableName = "stat_snapshot", primaryKeys = ["day", "stat"])
data class StatSnapshotEntity(
    val day: Long,
    val stat: String,
    val value: Double,
)

/** An owned cosmetic. At most one equipped per slot. */
@Serializable
@Entity(tableName = "inventory")
data class InventoryEntity(
    @PrimaryKey val itemId: String,
    val slot: String,
    val equipped: Boolean,
    val ownedAt: Long,
)

/** An unlocked badge. */
@Serializable
@Entity(tableName = "achievement")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val day: Long,
)

/**
 * A lesson stored on the device: downloaded from the library or generated by AI.
 * Unpinned lessons are removed after the configured days without being viewed.
 */
@Serializable
@Entity(tableName = "lesson")
data class LessonEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subStat: String,
    /** LIBRARY or AI. */
    val source: String,
    val markdown: String,
    val savedAt: Long,
    val lastViewedAt: Long,
    val pinned: Boolean = false,
) {
    companion object {
        const val SOURCE_LIBRARY = "LIBRARY"
        const val SOURCE_AI = "AI"
    }
}

/** Which practice tasks of a lesson are ticked. Kept when the lesson itself is cleaned up. */
@Serializable
@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    /** Ticked tasks, one per line. Stored as text, so ticks survive a rewritten lesson as far as they still fit. */
    val doneTasks: String,
    /** When all tasks were done, or null. */
    val finishedAt: Long? = null,
)

/** The player's weight on a day, for calories. The newest one counts. */
@Serializable
@Entity(tableName = "body_weight")
data class BodyWeightEntity(
    @PrimaryKey val day: Long,
    val kg: Double,
)

/** What the player can train with at a place, by domain names. */
@Serializable
@Entity(tableName = "equipment", primaryKeys = ["place", "name"])
data class EquipmentEntity(
    val place: String,
    val name: String,
)

/** Something else the player has at home, for ideas and lessons. */
@Serializable
@Entity(tableName = "home_thing")
data class HomeThingEntity(
    /** Domain HomeThing, or a made-up id for the player's own things. */
    @PrimaryKey val id: String,
    /** Only for own things: domain HomeSection, and what the player calls it. */
    val section: String? = null,
    val name: String? = null,
)

/** A finished workout, or training that was only logged by hand. */
@Serializable
@Entity(tableName = "workout", indices = [Index("day")])
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val startedAt: Long,
    val endedAt: Long,
    val title: String,
    /** Domain TrainingType, or [TYPE_LOGGED]. */
    val type: String,
    val activityId: String,
    val place: String? = null,
    val intensity: String? = null,
    /** The plan as JSON, to repeat it; null when it was only logged. */
    val plan: String? = null,
    /** Training time without pauses. */
    val seconds: Int,
    /** Active calories, or null without a weight. */
    val kcal: Double? = null,
    /** The weight the calories were worked out with, so they don't change later. */
    val bodyKg: Double? = null,
    val meters: Double? = null,
    val liftedKg: Double = 0.0,
    /** Main muscles, comma-separated domain names. */
    val muscles: String = "",
    /** 1 easy, 2 right, 3 hard; null when not answered. */
    val feeling: Int? = null,
    /** Number of personal bests beaten. */
    val records: Int = 0,
    /** [ProgramEntity] id and which of its workouts, counted from 0. */
    val programRow: Long? = null,
    val programStep: Int? = null,
    /** Seconds per kilometer or mile from GPS, comma-separated. */
    val splits: String = "",
) {
    companion object {
        const val TYPE_LOGGED = "LOGGED"
    }
}

@Serializable
@Entity(tableName = "workout_set", indices = [Index("workoutId"), Index("exerciseId")])
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val position: Int,
    val exerciseId: String,
    /** Index of the exercise in the plan. */
    val item: Int,
    val reps: Int? = null,
    val seconds: Int? = null,
    val weightKg: Double? = null,
    val meters: Double? = null,
    val warmUp: Boolean = false,
)

/** A workout the player built or saved. */
@Serializable
@Entity(tableName = "routine")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Domain WorkoutPlan as JSON. */
    val plan: String,
    val createdAt: Long,
)

/** An exercise the player made. Deleted ones stay, because old workouts still name them. */
@Serializable
@Entity(tableName = "own_exercise")
data class OwnExerciseEntity(
    @PrimaryKey val id: String,
    /** Domain OwnExercise as JSON. */
    val data: String,
    val deleted: Boolean = false,
)

/** A training program the player started. At most one is ACTIVE. */
@Serializable
@Entity(tableName = "program")
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: String,
    /** Domain ProgramProgress as JSON. */
    val progress: String,
    /** ACTIVE, FINISHED or STOPPED. */
    val status: String = STATUS_ACTIVE,
) {
    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_FINISHED = "FINISHED"
        const val STATUS_STOPPED = "STOPPED"
    }
}

/** A GPS position. Belongs to the running workout while [workoutId] is [RUNNING]. */
@Serializable
@Entity(tableName = "route_point", primaryKeys = ["workoutId", "time"])
data class RoutePointEntity(
    val workoutId: Long,
    val time: Long,
    val lat: Double,
    val lon: Double,
    val accuracy: Float,
    /** First position after a pause. */
    val start: Boolean = false,
) {
    companion object {
        const val RUNNING = 0L
    }
}

/** The workout that is running right now, as JSON. Not part of backups. */
@Entity(tableName = "session")
data class SessionEntity(
    @PrimaryKey val id: Int = ID,
    val data: String,
) {
    companion object {
        const val ID = 1
    }
}
