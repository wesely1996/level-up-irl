package com.levelupirl.domain.training

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** One exercise of a workout. What [amount] counts depends on the exercise: repetitions, seconds or minutes. */
@Serializable
data class PlanItem(
    val exerciseId: String,
    val sets: Int = 1,
    /** Aim for this much, per side for one-sided exercises. */
    val amount: Int,
    /** With a weight: the top of the range. Reaching it in every set earns more weight next time. */
    val upTo: Int? = null,
    val rest: Int = 60,
    /** Suggested weight, or null when the player has to find it first. */
    val weightKg: Double? = null,
    /** Done back to back with the next exercise, resting only after both. */
    val withNext: Boolean = false,
    val note: String = "",
)

/** A finished recipe: everything the player, the preview and own workouts need. */
@Serializable
data class WorkoutPlan(
    val title: String,
    val spec: WorkoutSpec,
    val items: List<PlanItem>,
    val warmUp: List<PlanItem> = emptyList(),
    val coolDown: List<PlanItem> = emptyList(),
    /** For [TrainingType.HIIT]: how often the whole list is done. */
    val rounds: Int = 1,
    /** Which program this belongs to, and which of its workouts, counted from 0. */
    val programId: String? = null,
    val programStep: Int? = null,
    val routineId: Long? = null,
) {
    val isHiit: Boolean get() = spec.type == TrainingType.HIIT

    fun exercises(book: ExerciseBook): List<Exercise> = items.mapNotNull { book.find(it.exerciseId) }

    fun muscles(book: ExerciseBook): Worked {
        val all = exercises(book)
        val main = all.flatMap { it.worked.main }.toSet()
        return Worked(main, all.flatMap { it.worked.helping }.toSet() - main)
    }

    fun seconds(book: ExerciseBook): Int = Timeline.steps(this, book).sumOf { it.estimate }

    fun minutes(book: ExerciseBook): Int = (seconds(book) / 60.0).roundToInt().coerceAtLeast(1)

    /** Items of exercises that no longer exist are dropped, for example after deleting an own exercise. */
    fun cleaned(book: ExerciseBook): WorkoutPlan = copy(
        items = items.filter { book.find(it.exerciseId) != null },
        warmUp = warmUp.filter { book.find(it.exerciseId) != null },
        coolDown = coolDown.filter { book.find(it.exerciseId) != null },
    )

    fun remove(index: Int) = copy(items = items.filterIndexed { i, _ -> i != index }.unlinkLast())

    fun move(index: Int, by: Int): WorkoutPlan {
        val to = index + by
        if (to !in items.indices) return this
        return copy(items = items.toMutableList().also { it.add(to, it.removeAt(index)) }.unlinkLast())
    }

    fun replace(index: Int, item: PlanItem) = copy(items = items.mapIndexed { i, old -> if (i == index) item else old }.unlinkLast())

    fun add(item: PlanItem) = copy(items = items + item)

    /** The last exercise has nothing to be paired with. */
    private fun List<PlanItem>.unlinkLast() = if (lastOrNull()?.withNext == true) dropLast(1) + last().copy(withNext = false) else this
}

/** "3 × 12", "2 × 30 s per side", "20 min" and so on, without the weight. */
fun PlanItem.doseLabel(exercise: Exercise, plan: WorkoutPlan? = null): String {
    val side = if (exercise.dose.perSide) " per side" else ""
    if (plan?.isHiit == true) {
        val format = plan.spec.hiit
        return if (format.work > 0) "${format.work} s" else "$amount$side"
    }
    val range = if (upTo != null && upTo > amount) "$amount–$upTo" else "$amount"
    return when (exercise.dose.unit) {
        DoseUnit.REPS -> "$sets × $range$side"
        DoseUnit.SECONDS -> "$sets × $amount s$side"
        DoseUnit.MINUTES -> plan?.spec?.meters?.let { Units.METRIC.distance(it.toDouble()) } ?: "$amount min"
    }
}

/** What a moment of a workout is about; decides the color, sound and spoken words. */
enum class StepKind { WARM_UP, SET, REST, WORK, EASY, CARDIO, ROUNDS, COOL_DOWN }

/**
 * One moment of a workout. With [seconds] it ends by itself, otherwise the player ends it.
 *
 * @param item index in [WorkoutPlan.items], or -1 for warm-up and cool-down
 * @param set counted from 0
 */
data class Step(
    val kind: StepKind,
    val exerciseId: String?,
    val seconds: Int? = null,
    val item: Int = -1,
    val set: Int = 0,
    val sets: Int = 1,
    val round: Int = 0,
    val rounds: Int = 1,
    /** 1 or 2 for one-sided holds. */
    val side: Int = 0,
    /** Estimated seconds, equal to [seconds] when there are any. */
    val estimate: Int = seconds ?: 0,
    /** For steps without an end: play a sound at this time. */
    val goalSeconds: Int? = null,
    val goalMeters: Int? = null,
) {
    /** Counts as training of the exercise, unlike rests, warm-up and cool-down. */
    val isTraining: Boolean get() = kind in TRAINING

    private companion object {
        val TRAINING = setOf(StepKind.SET, StepKind.WORK, StepKind.CARDIO, StepKind.ROUNDS)
    }
}

/** Turns a plan into the steps the player goes through, one after the other. */
object Timeline {
    private const val SECONDS_PER_REP = 3
    private const val SET_UP = 10
    private const val CHANGE_POSITION = 5
    private const val TABATA_PAUSE = 60
    private const val GET_READY = 10

    /** Easy minutes before and after hard intervals. */
    const val INTERVAL_WARM_UP = 300
    const val INTERVAL_COOL_DOWN = 180

    fun steps(plan: WorkoutPlan, book: ExerciseBook): List<Step> = buildList {
        plan.warmUp.forEach { frame(it, StepKind.WARM_UP, book) }
        val start = size
        when {
            plan.isHiit -> hiit(plan, book)
            plan.spec.type == TrainingType.CARDIO -> cardio(plan, book)
            else -> sets(plan, book)
        }
        // Nobody rests before the end.
        while (lastOrNull()?.kind == StepKind.REST) removeAt(lastIndex)
        // Time to get into position when the first exercise starts by itself.
        getOrNull(start)?.let { if (it.isTraining && it.seconds != null) add(start, Step(StepKind.REST, null, GET_READY, item = it.item)) }
        plan.coolDown.forEach { frame(it, StepKind.COOL_DOWN, book) }
    }

    /** Seconds one set takes, both sides included. */
    fun setSeconds(item: PlanItem, exercise: Exercise): Int {
        val sides = if (exercise.dose.perSide) 2 else 1
        return when (exercise.dose.unit) {
            DoseUnit.REPS -> item.amount * SECONDS_PER_REP * sides + SET_UP
            DoseUnit.SECONDS -> item.amount * sides
            DoseUnit.MINUTES -> item.amount * 60
        }
    }

    private fun MutableList<Step>.frame(item: PlanItem, kind: StepKind, book: ExerciseBook) {
        val exercise = book.find(item.exerciseId) ?: return
        val sides = if (exercise.dose.perSide && exercise.dose.unit == DoseUnit.SECONDS) listOf(1, 2) else listOf(0)
        sides.forEach { add(Step(kind, exercise.id, item.amount, side = it)) }
    }

    private fun MutableList<Step>.sets(plan: WorkoutPlan, book: ExerciseBook) {
        var i = 0
        while (i < plan.items.size) {
            // Exercises linked with the next one form a superset.
            var last = i
            while (plan.items[last].withNext && last < plan.items.lastIndex) last++
            val group = (i..last).toList()
            val sets = group.maxOf { plan.items[it].sets }
            repeat(sets) { set ->
                group.filter { set < plan.items[it].sets }.forEach { index ->
                    val item = plan.items[index]
                    val exercise = book.find(item.exerciseId) ?: return@forEach
                    oneSet(item, exercise, index, set)
                }
                val rest = plan.items[last].rest
                if (rest > 0 && any { it.item == last || it.item in group }) add(Step(StepKind.REST, null, rest, item = last, set = set, sets = sets))
            }
            i = last + 1
        }
    }

    private fun MutableList<Step>.oneSet(item: PlanItem, exercise: Exercise, index: Int, set: Int) {
        val step = Step(StepKind.SET, exercise.id, item = index, set = set, sets = item.sets)
        when (exercise.dose.unit) {
            DoseUnit.REPS -> add(step.copy(estimate = setSeconds(item, exercise)))
            DoseUnit.MINUTES -> add(step.copy(kind = StepKind.CARDIO, estimate = item.amount * 60, goalSeconds = item.amount * 60))
            DoseUnit.SECONDS -> if (exercise.dose.perSide) {
                add(step.copy(seconds = item.amount, estimate = item.amount, side = 1))
                add(Step(StepKind.REST, null, CHANGE_POSITION, item = index, set = set, sets = item.sets))
                add(step.copy(seconds = item.amount, estimate = item.amount, side = 2))
            } else {
                add(step.copy(seconds = item.amount, estimate = item.amount))
            }
        }
    }

    private fun MutableList<Step>.hiit(plan: WorkoutPlan, book: ExerciseBook) {
        val items = plan.items.withIndex().filter { book.find(it.value.exerciseId) != null }
        if (items.isEmpty()) return
        val format = plan.spec.hiit
        when (format) {
            HiitFormat.MOST_ROUNDS -> {
                val cap = plan.rounds * 60 // here the plan's rounds are minutes
                add(Step(StepKind.ROUNDS, null, cap, item = 0, estimate = cap))
            }
            HiitFormat.EVERY_MINUTE -> repeat(plan.rounds) { round ->
                items.forEach { (index, item) -> add(Step(StepKind.WORK, item.exerciseId, 60, index, round, plan.rounds, round, plan.rounds)) }
            }
            else -> repeat(plan.rounds) { round ->
                items.forEachIndexed { n, (index, item) ->
                    add(Step(StepKind.WORK, item.exerciseId, format.work, index, round, plan.rounds, round, plan.rounds))
                    val pause = if (format == HiitFormat.TABATA && n == items.lastIndex) TABATA_PAUSE else format.rest
                    add(Step(StepKind.REST, null, pause, item = index, set = round, sets = plan.rounds, round = round, rounds = plan.rounds))
                }
            }
        }
    }

    private fun MutableList<Step>.cardio(plan: WorkoutPlan, book: ExerciseBook) {
        plan.items.forEachIndexed { index, item ->
            val exercise = book.find(item.exerciseId) ?: return@forEachIndexed
            val total = item.amount * 60
            val interval = plan.spec.interval ?: exercise.cardio?.interval?.forIntensity(plan.spec.intensity)
            if (interval == null) {
                val meters = plan.spec.meters
                add(Step(StepKind.CARDIO, exercise.id, item = index, estimate = total, goalSeconds = total.takeIf { meters == null }, goalMeters = meters))
                return@forEachIndexed
            }
            val warm = if (total >= 1_200) INTERVAL_WARM_UP else total / 5
            val cool = if (total >= 1_200) INTERVAL_COOL_DOWN else total / 10
            val rounds = ((total - warm - cool) / (interval.work + interval.easy)).coerceAtLeast(1)
            add(Step(StepKind.EASY, exercise.id, warm, item = index, rounds = rounds))
            repeat(rounds) { r ->
                add(Step(StepKind.WORK, exercise.id, interval.work, item = index, set = r, sets = rounds, round = r, rounds = rounds))
                if (r < rounds - 1) add(Step(StepKind.EASY, exercise.id, interval.easy, item = index, set = r, sets = rounds, round = r, rounds = rounds))
            }
            add(Step(StepKind.EASY, exercise.id, total - warm - rounds * interval.work - (rounds - 1) * interval.easy, item = index, set = rounds, sets = rounds, round = rounds, rounds = rounds))
        }
    }

    /** Light workouts get longer easy parts, hard ones shorter. */
    private fun Interval.forIntensity(intensity: Intensity) = when (intensity) {
        Intensity.LIGHT -> copy(easy = easy * 3 / 2)
        Intensity.MODERATE -> this
        Intensity.HARD -> copy(easy = (easy * 3 / 4).coerceAtLeast(15))
    }
}
