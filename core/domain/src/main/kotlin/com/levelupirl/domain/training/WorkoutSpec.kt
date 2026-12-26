package com.levelupirl.domain.training

import com.levelupirl.domain.training.Muscle.*
import kotlinx.serialization.Serializable

// Names of all enums in this file are persisted: never rename them.

enum class TrainingType(val label: String, val icon: String) {
    STRENGTH("Strength", "eq_barbell"),
    CALISTHENICS("Calisthenics", "eq_pull_up_bar"),
    CARDIO("Cardio", "running"),
    HIIT("HIIT & circuits", "jumping_jacks"),
    FLEXIBILITY("Flexibility", "yoga"),
    BALANCE("Balance & agility", "stat_dex"),
}

enum class Place(val label: String) { HOME("Home"), GYM("Gym"), OUTDOORS("Outdoors"), POOL("Pool") }

enum class Intensity(val label: String) { LIGHT("Light"), MODERATE("Moderate"), HARD("Hard") }

/** What the muscles are trained for; shifts repetitions, weight and rest. */
enum class TrainingGoal(val label: String) { STRENGTH("Strength"), MUSCLE("Muscle"), ENDURANCE("Endurance") }

/** Which part of the body. [slots] are the muscles to cover, most important first. */
enum class Target(val label: String, val slots: List<Set<Muscle>>) {
    FULL_BODY(
        "Full body",
        listOf(setOf(FRONT_THIGHS), setOf(CHEST), setOf(GLUTES, BACK_THIGHS), setOf(LATS, UPPER_BACK), setOf(ABS), setOf(SHOULDERS), setOf(SIDE_ABS, LOWER_BACK), setOf(BICEPS), setOf(TRICEPS), setOf(CALVES)),
    ),
    UPPER_BODY("Upper body", listOf(setOf(CHEST), setOf(LATS), setOf(SHOULDERS), setOf(UPPER_BACK), setOf(TRICEPS), setOf(BICEPS), setOf(ABS))),
    LOWER_BODY("Lower body", listOf(setOf(FRONT_THIGHS), setOf(GLUTES), setOf(BACK_THIGHS), setOf(FRONT_THIGHS, INNER_THIGHS), setOf(CALVES))),
    PUSH("Push", listOf(setOf(CHEST), setOf(SHOULDERS), setOf(TRICEPS), setOf(CHEST))),
    PULL("Pull", listOf(setOf(LATS), setOf(UPPER_BACK), setOf(BICEPS), setOf(FOREARMS, UPPER_BACK))),
    CORE("Core", listOf(setOf(ABS), setOf(SIDE_ABS), setOf(LOWER_BACK), setOf(ABS))),
    MUSCLES("Single muscles", emptyList()),
    SKILL("Learn a skill", emptyList()),
}

/** A calisthenics skill with the exercises that lead to it, easiest first. */
enum class Skill(val label: String, val ladder: List<String>, val support: List<String>) {
    PUSH_UP("Push-up", listOf("wall_push_up", "incline_push_up", "knee_push_up", "push_up"), listOf("knee_plank", "chair_dips", "plank")),
    PULL_UP("Pull-up", listOf("bar_hang", "scapular_pull_up", "chair_pull_up", "pull_up_lowering", "chin_up", "pull_up"), listOf("table_row", "prone_pull", "towel_wring")),
    DIP("Dip", listOf("incline_push_up", "chair_dips", "bar_support", "dips"), listOf("push_up", "plank", "knee_push_up")),
    HANDSTAND("Handstand", listOf("incline_push_up", "pike_push_up", "wall_walk", "wall_handstand", "handstand_lowering"), listOf("plank", "shoulder_taps", "knee_plank")),
    PISTOL_SQUAT("Single-leg squat", listOf("chair_squat", "step_up", "raised_split_squat", "single_leg_squat", "pistol_squat"), listOf("one_leg_reach", "calf_raise", "glute_bridge")),
    L_SIT("L-sit", listOf("reverse_crunch", "leg_raise", "tuck_l_sit", "l_sit"), listOf("dead_bug", "flutter_kicks", "chair_dips")),
    MUSCLE_UP("Muscle-up", listOf("pull_up_lowering", "pull_up", "high_pull_up", "muscle_up"), listOf("dips", "chair_dips", "push_up", "tuck_front_lever")),
}

/** How intervals run. A format with [work] seconds beeps through; the others count rounds. */
enum class HiitFormat(val label: String, val how: String, val work: Int = 0, val rest: Int = 0) {
    EASY("20 on, 40 off", "20 seconds of work, 40 seconds of rest.", 20, 40),
    EVEN("30 on, 30 off", "30 seconds of work, 30 seconds of rest.", 30, 30),
    LONG("40 on, 20 off", "40 seconds of work, 20 seconds of rest.", 40, 20),
    TABATA("20 on, 10 off", "20 seconds of work, 10 seconds of rest, and a minute off after every round.", 20, 10),
    EVERY_MINUTE("Every minute", "Do the repetitions at the start of each minute. What's left of it is your rest."),
    MOST_ROUNDS("Most rounds", "Do as many rounds as you can in the time, with good form."),
    ;

    companion object {
        fun forIntensity(intensity: Intensity) = when (intensity) {
            Intensity.LIGHT -> EASY
            Intensity.MODERATE -> EVEN
            Intensity.HARD -> LONG
        }
    }
}

enum class FlexStyle(val label: String, val tag: ExerciseTag) {
    STRETCHING("Stretching", ExerciseTag.STRETCH),
    MOBILITY("Mobility", ExerciseTag.MOBILITY_DRILL),
    YOGA("Yoga flow", ExerciseTag.YOGA),
    MORNING("Morning", ExerciseTag.MOBILITY_DRILL),
    BEFORE_BED("Before bed", ExerciseTag.CALM),
    ROLLING("Foam rolling", ExerciseTag.ROLL),
}

enum class FlexArea(val label: String, val muscles: Set<Muscle>) {
    FULL_BODY("Full body", Muscle.entries.toSet()),
    HIPS_LEGS("Hips and legs", Muscle.LOWER),
    BACK("Back", setOf(UPPER_BACK, LATS, LOWER_BACK, SIDE_ABS)),
    SHOULDERS("Shoulders and neck", setOf(Muscle.SHOULDERS, UPPER_BACK, CHEST, TRICEPS, BICEPS)),
    SPLITS("Splits", setOf(INNER_THIGHS, BACK_THIGHS, GLUTES, FRONT_THIGHS)),
}

enum class BalanceKind(val label: String) { MIXED("Mixed"), BALANCE("Balance"), FOOTWORK("Footwork"), JUMPS("Jumps"), REACTION("Reaction") }

/** Everything the player chose for a workout. Fields that don't belong to the [type] are ignored. */
@Serializable
data class WorkoutSpec(
    val type: TrainingType = TrainingType.STRENGTH,
    val place: Place = Place.HOME,
    val intensity: Intensity = Intensity.MODERATE,
    val minutes: Int = 30,
    val target: Target = Target.FULL_BODY,
    /** For [Target.MUSCLES]: one to [MAX_MUSCLES]. */
    val muscles: Set<Muscle> = emptySet(),
    /** For [Target.SKILL]. */
    val skill: Skill = Skill.PUSH_UP,
    val goal: TrainingGoal = TrainingGoal.MUSCLE,
    /** At home: leave the equipment alone. */
    val bodyOnly: Boolean = false,
    val cardio: CardioKind = CardioKind.WALK,
    val format: CardioFormat = CardioFormat.STEADY,
    /** Cardio by distance instead of time, or null. */
    val meters: Int? = null,
    val hiit: HiitFormat = HiitFormat.EVEN,
    val flex: FlexStyle = FlexStyle.STRETCHING,
    val area: FlexArea = FlexArea.FULL_BODY,
    val balance: BalanceKind = BalanceKind.MIXED,
    /** Overrides the exercise's own fast and easy parts; used by programs. */
    val interval: Interval? = null,
) {
    /** What the title of the workout says. */
    val title: String
        get() = when (type) {
            TrainingType.STRENGTH, TrainingType.CALISTHENICS -> when (target) {
                Target.MUSCLES -> muscles.sortedBy { it.ordinal }.joinToString(" & ") { it.label }.let { it.take(1) + it.drop(1).lowercase() }
                Target.SKILL -> "Way to the ${skill.label.lowercase().replace("l-sit", "L-sit")}"
                else -> target.label + if (type == TrainingType.CALISTHENICS) " calisthenics" else ""
            }
            TrainingType.CARDIO -> when (format) {
                CardioFormat.STEADY -> cardio.label
                CardioFormat.INTERVALS -> "${cardio.label} intervals"
                CardioFormat.HILLS -> "${cardio.label} with hills"
            }
            TrainingType.HIIT -> "${target.label} HIIT"
            TrainingType.FLEXIBILITY -> if (area == FlexArea.FULL_BODY) flex.label else "${flex.label}: ${area.label.lowercase()}"
            TrainingType.BALANCE -> if (balance == BalanceKind.MIXED) type.label else balance.label
        }

    companion object {
        const val MAX_MUSCLES = 3
        val LENGTHS = listOf(10, 15, 20, 30, 45, 60, 75, 90)
        val DISTANCES = listOf(1_000, 2_000, 3_000, 5_000, 10_000, 15_000, 21_100, 42_200)
    }
}

/** What can be chosen, given what was chosen before. The equipment is per place. */
class WorkoutChoices(private val home: Set<Equipment>, private val gym: Set<Equipment>, private val book: ExerciseBook = ExerciseBook.DEFAULT) {
    fun equipment(spec: WorkoutSpec): Set<Equipment> = when (spec.place) {
        Place.HOME -> if (spec.bodyOnly) emptySet() else home
        Place.GYM -> gym
        Place.OUTDOORS -> Equipment.PARK + Equipment.BIKE + home.filter { it == Equipment.JUMP_ROPE }
        Place.POOL -> setOf(Equipment.POOL)
    }

    fun places(type: TrainingType): List<Place> = when (type) {
        TrainingType.STRENGTH, TrainingType.HIIT, TrainingType.BALANCE -> listOf(Place.HOME, Place.GYM)
        TrainingType.CALISTHENICS -> listOf(Place.HOME, Place.GYM, Place.OUTDOORS)
        TrainingType.CARDIO -> listOf(Place.OUTDOORS, Place.HOME, Place.GYM, Place.POOL)
        TrainingType.FLEXIBILITY -> listOf(Place.HOME)
    }

    fun targets(type: TrainingType): List<Target> = when (type) {
        TrainingType.STRENGTH -> Target.entries - Target.SKILL
        TrainingType.CALISTHENICS -> Target.entries
        TrainingType.HIIT -> listOf(Target.FULL_BODY, Target.UPPER_BODY, Target.LOWER_BODY, Target.CORE)
        else -> emptyList()
    }

    /** Skills whose last step is possible with the equipment at hand. */
    fun skills(spec: WorkoutSpec): List<Skill> {
        val equipment = equipment(spec)
        return Skill.entries.filter { s -> equipment.containsAll(checkNotNull(book.find(s.ladder.last())).needs) }
    }

    fun cardioKinds(spec: WorkoutSpec): List<CardioKind> {
        val equipment = equipment(spec)
        return CardioKind.entries.filter { spec.place in it.places && (it.needs == null || it.needs in equipment) }
    }

    fun formats(spec: WorkoutSpec): List<CardioFormat> {
        val equipment = equipment(spec)
        val there = book.all.filter { it.cardio?.kind == spec.cardio && equipment.containsAll(it.needs) }.mapNotNull { it.cardio?.format }.toSet()
        return CardioFormat.entries.filter { it in there }
    }

    fun flexStyles(): List<FlexStyle> =
        FlexStyle.entries.filter { it != FlexStyle.ROLLING || Equipment.FOAM_ROLLER in home || Equipment.FOAM_ROLLER in gym }

    /** Replaces whatever isn't possible (any more) by the closest thing that is. */
    fun fix(spec: WorkoutSpec): WorkoutSpec {
        var s = spec
        if (s.place !in places(s.type)) s = s.copy(place = places(s.type).first())
        val targets = targets(s.type)
        if (targets.isNotEmpty() && s.target !in targets) s = s.copy(target = Target.FULL_BODY)
        if (s.target == Target.MUSCLES && s.muscles.isEmpty()) s = s.copy(muscles = setOf(CHEST))
        if (s.target == Target.SKILL) skills(s).let { if (s.skill !in it) s = s.copy(skill = it.first()) }
        if (s.type == TrainingType.CARDIO) {
            cardioKinds(s).let { if (s.cardio !in it) s = s.copy(cardio = it.first()) }
            formats(s).let { if (s.format !in it) s = s.copy(format = it.first()) }
            if (!s.cardio.hasDistance || s.format != CardioFormat.STEADY) s = s.copy(meters = null)
        }
        if (s.flex !in flexStyles()) s = s.copy(flex = FlexStyle.STRETCHING)
        return s
    }
}
