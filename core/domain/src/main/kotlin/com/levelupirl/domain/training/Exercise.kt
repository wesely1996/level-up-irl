package com.levelupirl.domain.training

import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.training.catalog.agilityExercises
import com.levelupirl.domain.training.catalog.balanceExercises
import com.levelupirl.domain.training.catalog.cardioExercises
import com.levelupirl.domain.training.catalog.coreExercises
import com.levelupirl.domain.training.catalog.hipExercises
import com.levelupirl.domain.training.catalog.legExercises
import com.levelupirl.domain.training.catalog.mobilityExercises
import com.levelupirl.domain.training.catalog.pullExercises
import com.levelupirl.domain.training.catalog.pushExercises
import kotlinx.serialization.Serializable

/**
 * The kind of movement. [subStat] decides the difficulty level; [gainPerMinute] matches the
 * calibration of ActivityCatalog. Names are persisted with own exercises, never rename them.
 */
enum class Pattern(val label: String, val subStat: SubStat, val gainPerMinute: Map<SubStat, Double>) {
    PUSH("Push", SubStat.UPPER_BODY, mapOf(SubStat.UPPER_BODY to 0.08, SubStat.MUSCULAR_ENDURANCE to 0.02)),
    PULL("Pull", SubStat.UPPER_BODY, mapOf(SubStat.UPPER_BODY to 0.08, SubStat.MUSCULAR_ENDURANCE to 0.02)),
    SQUAT("Legs", SubStat.LOWER_BODY, mapOf(SubStat.LOWER_BODY to 0.08, SubStat.MUSCULAR_ENDURANCE to 0.02)),
    HINGE("Hips and lower back", SubStat.LOWER_BODY, mapOf(SubStat.LOWER_BODY to 0.08, SubStat.MUSCULAR_ENDURANCE to 0.02)),
    CORE("Core", SubStat.CORE, mapOf(SubStat.CORE to 0.08, SubStat.MUSCULAR_ENDURANCE to 0.02)),
    CARDIO("Cardio", SubStat.CARDIO, mapOf(SubStat.CARDIO to 0.05, SubStat.LOWER_BODY to 0.01)),
    AGILITY("Agility", SubStat.AGILITY, mapOf(SubStat.AGILITY to 0.04, SubStat.CARDIO to 0.02)),
    BALANCE("Balance", SubStat.BALANCE, mapOf(SubStat.BALANCE to 0.05, SubStat.CORE to 0.01)),
    MOBILITY("Flexibility", SubStat.BALANCE, mapOf(SubStat.BALANCE to 0.05, SubStat.CORE to 0.01)),
    ;

    /** Trained with sets and rests, to get stronger. */
    val isStrength: Boolean get() = this in STRENGTH

    companion object {
        val STRENGTH = setOf(PUSH, PULL, SQUAT, HINGE, CORE)
    }
}

enum class DoseUnit { REPS, SECONDS, MINUTES }

/** How much of an exercise one set is, from an easy to a demanding amount. */
data class Dose(val unit: DoseUnit, val low: Int, val high: Int, val perSide: Boolean = false)

enum class ExerciseTag {
    /** Works in intervals: quick, simple and safe when tired. */
    HIIT,

    /** Kind to the joints: no jumps, little load. */
    LOW_IMPACT,

    /** A heavy barbell lift that needs safety bars or a spotter. */
    HEAVY,

    /** The weight helps instead of making it harder, so it isn't written down as progress. */
    ASSISTED,

    /** Uses a loaded backpack, which everybody has. */
    BACKPACK,
    FOOTWORK,
    JUMP,
    REACTION,
    STRETCH,
    MOBILITY_DRILL,
    YOGA,

    /** Relaxing, for the end of the day or of a session. */
    CALM,
    ROLL,
    SPLITS,
}

/** What cardio is done on. Names are persisted, never rename them. */
enum class CardioKind(val label: String, val icon: String, val places: Set<Place>, val needs: Equipment? = null) {
    WALK("Walk", "walking", setOf(Place.OUTDOORS)),
    RUN("Run", "running", setOf(Place.OUTDOORS)),
    RIDE("Ride", "cycling", setOf(Place.OUTDOORS)),
    TREADMILL("Treadmill", "eq_treadmill", setOf(Place.GYM, Place.HOME), Equipment.TREADMILL),
    BIKE("Exercise bike", "cycling", setOf(Place.GYM, Place.HOME), Equipment.BIKE),
    ROWER("Rower", "eq_rower", setOf(Place.GYM, Place.HOME), Equipment.ROWER),
    ELLIPTICAL("Elliptical", "eq_elliptical", setOf(Place.GYM, Place.HOME), Equipment.ELLIPTICAL),
    STAIRS("Stairs", "eq_stair_climber", setOf(Place.GYM, Place.HOME, Place.OUTDOORS)),
    ROPE("Jump rope", "jumping_jacks", setOf(Place.HOME, Place.GYM, Place.OUTDOORS), Equipment.JUMP_ROPE),
    STEP("Step", "eq_step_box", setOf(Place.HOME, Place.GYM), Equipment.STEP_BOX),
    BOXING("Boxing", "eq_punching_bag", setOf(Place.HOME, Place.GYM)),
    AT_HOME("March and dance", "music", setOf(Place.HOME)),
    SWIM("Swim", "swimming", setOf(Place.POOL)),
    ;

    /** The distance can be measured or read from the machine. */
    val hasDistance: Boolean get() = this in setOf(WALK, RUN, RIDE, TREADMILL, BIKE, ROWER, ELLIPTICAL, SWIM)

    /** Moves through the world, so GPS can measure it. */
    val hasRoute: Boolean get() = this == WALK || this == RUN || this == RIDE
}

enum class CardioFormat(val label: String) { STEADY("Steady"), INTERVALS("Intervals"), HILLS("Hills") }

/** Seconds of [work] followed by an [easy] part, repeated. */
@Serializable
data class Interval(val work: Int, val easy: Int)

data class CardioStyle(val kind: CardioKind, val format: CardioFormat, val interval: Interval? = null)

data class Exercise(
    val id: String,
    val name: String,
    val pattern: Pattern,
    /** 1 = beginner, 2 = average, 3 = strong. */
    val level: Int,
    val dose: Dose,
    val worked: Worked,
    /** One or two sentences, for the player during a set. */
    val how: String,
    val steps: List<String> = emptyList(),
    val mistakes: List<String> = emptyList(),
    /** The next easier variant's id. */
    val easier: String? = null,
    val tags: Set<ExerciseTag> = emptySet(),
    /** All of these are needed. */
    val needs: Set<Equipment> = emptySet(),
    /** Logged as this activity; only cardio differs from the workout's own activity. */
    val activityId: String? = null,
    val cardio: CardioStyle? = null,
    /** Made by the player. */
    val own: Boolean = false,
) {
    /** Lifted with a weight that can be written down. */
    val hasWeight: Boolean get() = needs.any { it in LOADED } && ExerciseTag.ASSISTED !in tags

    /** Two weights, one in each hand, so the weight is written per hand. */
    val perHand: Boolean get() = Equipment.DUMBBELLS in needs && !dose.perSide && id !in ONE_DUMBBELL

    /** Uses only the body, bars and rings. */
    val isCalisthenics: Boolean get() = pattern.isStrength && ExerciseTag.BACKPACK !in tags && needs.all { it in BODY_BARS }

    companion object {
        val LOADED = setOf(Equipment.DUMBBELLS, Equipment.KETTLEBELL, Equipment.BARBELL, Equipment.MACHINES, Equipment.CABLES)
        private val BODY_BARS = setOf(Equipment.PULL_UP_BAR, Equipment.DIP_BARS, Equipment.RINGS)
        private val ONE_DUMBBELL = setOf("db_goblet_squat", "db_sumo_squat", "overhead_triceps", "db_pullover")
    }
}

/**
 * Every exercise the player can use: the built-in ones and the player's [own].
 *
 * @param deleted own exercises that were deleted; only [find] still knows them, for old workouts
 */
class ExerciseBook(own: List<Exercise> = emptyList(), deleted: List<Exercise> = emptyList()) {
    val all: List<Exercise> = BUILT_IN + own
    private val byId = (deleted + all).associateBy { it.id }
    private val harderOf = all.filter { it.easier != null }.groupBy { it.easier }

    fun find(id: String): Exercise? = byId[id]

    fun easier(exercise: Exercise): Exercise? = exercise.easier?.let { byId[it] }

    fun harder(exercise: Exercise): List<Exercise> = harderOf[exercise.id].orEmpty()

    fun possibleWith(equipment: Set<Equipment>): List<Exercise> = all.filter { equipment.containsAll(it.needs) }

    companion object {
        val BUILT_IN: List<Exercise> = pushExercises + pullExercises + legExercises + hipExercises + coreExercises +
            cardioExercises + agilityExercises + balanceExercises + mobilityExercises

        /** Only the built-in exercises. */
        val DEFAULT = ExerciseBook()
    }
}

/** An exercise the player made, as it is stored. */
@Serializable
data class OwnExercise(
    val id: String,
    val name: String,
    val pattern: Pattern,
    val main: Set<Muscle>,
    val needs: Set<Equipment> = emptySet(),
    val unit: DoseUnit = DoseUnit.REPS,
    val perSide: Boolean = false,
    val note: String = "",
) {
    fun toExercise(): Exercise = Exercise(
        id = id,
        name = name,
        pattern = pattern,
        level = 1,
        dose = if (unit == DoseUnit.SECONDS) Dose(unit, 20, 60, perSide) else Dose(DoseUnit.REPS, 8, 15, perSide),
        worked = Worked(main),
        how = note.ifBlank { "Your own exercise." },
        needs = needs,
        own = true,
    )

    companion object {
        const val PREFIX = "own_"

        /** Cardio is built from intervals and distances, so it can't be made here. */
        val PATTERNS = Pattern.entries - Pattern.CARDIO
    }
}
