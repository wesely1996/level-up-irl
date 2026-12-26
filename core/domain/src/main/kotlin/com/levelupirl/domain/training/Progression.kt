package com.levelupirl.domain.training

import kotlinx.serialization.Serializable
import kotlin.math.floor
import kotlin.math.roundToInt

/** One finished set, interval or cardio block. */
@Serializable
data class DoneSet(
    val exerciseId: String,
    /** Index in the plan's items. */
    val item: Int,
    val reps: Int? = null,
    val seconds: Int? = null,
    /** Per hand for dumbbell pairs. */
    val weightKg: Double? = null,
    val meters: Double? = null,
    /** Lighter sets before the real ones; don't count for records and suggestions. */
    val warmUp: Boolean = false,
    /** Which step of the workout this was, so going back can take it back. */
    val step: Int = -1,
)

/** The sets of one exercise from one earlier workout, newest workout first in lists. */
data class PastSets(val epochDay: Long, val sets: List<DoneSet>)

/** Repetitions to aim for with weights. */
data class RepRange(val low: Int, val high: Int) {
    companion object {
        /** Players under 18 never get sets with fewer reps than this, so the weights stay moderate. */
        const val YOUNG_MIN = 8

        fun of(intensity: Intensity, goal: TrainingGoal, adult: Boolean, exercise: Exercise? = null): RepRange {
            val base = when (goal) {
                TrainingGoal.STRENGTH -> when (intensity) {
                    Intensity.LIGHT -> RepRange(8, 10)
                    Intensity.MODERATE -> RepRange(5, 8)
                    Intensity.HARD -> RepRange(3, 5)
                }
                TrainingGoal.MUSCLE -> when (intensity) {
                    Intensity.LIGHT -> RepRange(12, 15)
                    Intensity.MODERATE -> RepRange(8, 12)
                    Intensity.HARD -> RepRange(6, 8)
                }
                TrainingGoal.ENDURANCE -> when (intensity) {
                    Intensity.LIGHT -> RepRange(15, 20)
                    Intensity.MODERATE -> RepRange(15, 20)
                    Intensity.HARD -> RepRange(20, 25)
                }
            }
            // Small muscles and single joints don't take very heavy sets well.
            val gentle = if (exercise != null && exercise.dose.low >= 10 && base.low < 10) RepRange(10, 15) else base
            return if (!adult && gentle.low < YOUNG_MIN) RepRange(YOUNG_MIN, maxOf(gentle.high, 12)) else gentle
        }
    }
}

/** What to do next time, from what was done before. */
data class Suggestion(val weightKg: Double?, val amount: Int, val reason: Reason) {
    enum class Reason(val label: String) {
        FIRST_TIME("First time: pick a weight you can lift with good form"),
        MORE_WEIGHT("You reached the top last time, so a bit more weight"),
        MORE_REPS("One more than last time"),
        SAME("Same as last time"),
        LESS_WEIGHT("A bit lighter, so all sets work again"),
        LONG_PAUSE("A bit lighter after the long break"),
    }
}

object Progression {
    const val UPPER_STEP = 2.5
    const val LOWER_STEP = 5.0
    private const val BACK_OFF = 0.9
    private const val LONG_BREAK_DAYS = 28

    /**
     * Double progression: first more repetitions, then more weight.
     *
     * @param step the smallest step the player can add; null uses 2.5 kg, or 5 kg for the legs
     */
    fun next(exercise: Exercise, range: RepRange, past: List<PastSets>, today: Long, step: Double? = null): Suggestion {
        val history = past.map { p -> p.copy(sets = p.sets.filter { !it.warmUp && it.weightKg != null && (it.reps ?: 0) > 0 }) }.filter { it.sets.isNotEmpty() }
        val last = history.firstOrNull() ?: return Suggestion(null, range.low, Suggestion.Reason.FIRST_TIME)
        val weight = last.sets.maxOf { it.weightKg!! }
        val sets = last.sets.filter { it.weightKg == weight }
        val least = sets.minOf { it.reps!! }
        val grid = step ?: if (exercise.pattern == Pattern.SQUAT || exercise.pattern == Pattern.HINGE) LOWER_STEP else UPPER_STEP
        if (today - last.epochDay > LONG_BREAK_DAYS) return Suggestion(lighter(weight, grid), range.low, Suggestion.Reason.LONG_PAUSE)
        return when {
            least >= range.high -> Suggestion(weight + grid, range.low, Suggestion.Reason.MORE_WEIGHT)
            least >= range.low -> Suggestion(weight, least + 1, Suggestion.Reason.MORE_REPS)
            failedTwice(history, weight, range) -> Suggestion(lighter(weight, grid), range.low, Suggestion.Reason.LESS_WEIGHT)
            // Far below the range, for example after switching from few heavy reps to many light ones.
            least < range.low - 3 -> Suggestion(fitWeight(weight, least, range.low, grid), range.low, Suggestion.Reason.LESS_WEIGHT)
            else -> Suggestion(weight, range.low, Suggestion.Reason.SAME)
        }
    }

    private fun failedTwice(history: List<PastSets>, weight: Double, range: RepRange): Boolean {
        val lastTwo = history.take(2)
        return lastTwo.size == 2 && lastTwo.all { p -> p.sets.maxOf { it.weightKg!! } >= weight && p.sets.minOf { it.reps!! } < range.low }
    }

    private fun lighter(weight: Double, grid: Double) = roundDown(weight * BACK_OFF, grid).coerceAtLeast(minOf(weight, grid))

    /** The weight that should allow [reps], judged from a set of [did]. */
    private fun fitWeight(weight: Double, did: Int, reps: Int, grid: Double): Double =
        roundDown(weight * (1 + did / 30.0) / (1 + reps / 30.0), grid).coerceAtLeast(minOf(weight, grid))

    private fun roundDown(value: Double, grid: Double) = floor(value / grid + 1e-6) * grid

    /** One or a few more than last time for bodyweight exercises, or null without history. */
    fun nextAmount(exercise: Exercise, past: List<PastSets>, today: Long): Int? {
        val seconds = exercise.dose.unit == DoseUnit.SECONDS
        val last = past.firstOrNull { p -> p.sets.any { !it.warmUp && (if (seconds) it.seconds else it.reps) != null } } ?: return null
        val least = last.sets.filter { !it.warmUp }.mapNotNull { if (seconds) it.seconds else it.reps }.min()
        val more = when {
            today - last.epochDay > LONG_BREAK_DAYS -> (least * BACK_OFF).roundToInt()
            seconds -> least + 5
            else -> least + 1
        }
        return more.coerceIn(1, maxOf(exercise.dose.high, least))
    }

    /** Every set reached the top of the dose, so a harder variant makes sense. */
    fun mastered(exercise: Exercise, past: List<PastSets>): Boolean {
        val last = past.firstOrNull() ?: return false
        val amounts = last.sets.filter { !it.warmUp }.mapNotNull { if (exercise.dose.unit == DoseUnit.SECONDS) it.seconds else it.reps }
        return amounts.size >= 2 && amounts.min() >= exercise.dose.high
    }

    /** Estimated one-rep max (Epley). Only from sets of up to 10 reps; not for players under 18. */
    fun oneRepMax(weightKg: Double, reps: Int): Double? = if (reps in 1..10 && weightKg > 0) weightKg * (1 + if (reps == 1) 0.0 else reps / 30.0) else null

    /** Two or three lighter sets before a heavy first exercise: percent of the weight to reps. */
    val WARM_UP_SETS = listOf(0.5 to 8, 0.7 to 5)
}

enum class RecordKind(val label: String) {
    WEIGHT("Heaviest"),
    REPS("Most reps"),
    HOLD("Longest hold"),
    DISTANCE("Farthest"),
    PACE("Fastest"),
}

data class Record(val exerciseId: String, val kind: RecordKind, val value: Double, val reps: Int? = null)

/** Personal bests per exercise. */
object Records {
    /** Shorter distances are too easy to beat by accident. */
    private const val MIN_PACE_METERS = 1_000.0

    fun best(exerciseId: String, sets: List<DoneSet>): List<Record> {
        val real = sets.filter { !it.warmUp && it.exerciseId == exerciseId }
        return buildList {
            real.filter { (it.weightKg ?: 0.0) > 0 && (it.reps ?: 0) > 0 }.maxWithOrNull(compareBy({ it.weightKg }, { it.reps }))
                ?.let { add(Record(exerciseId, RecordKind.WEIGHT, it.weightKg!!, it.reps)) }
            real.filter { it.weightKg == null && it.meters == null }.mapNotNull { it.reps }.maxOrNull()
                ?.takeIf { it > 0 }?.let { add(Record(exerciseId, RecordKind.REPS, it.toDouble())) }
            real.filter { it.weightKg == null && it.reps == null && it.meters == null }.mapNotNull { it.seconds }.maxOrNull()
                ?.takeIf { it > 0 }?.let { add(Record(exerciseId, RecordKind.HOLD, it.toDouble())) }
            real.mapNotNull { it.meters }.maxOrNull()?.takeIf { it > 0 }?.let { add(Record(exerciseId, RecordKind.DISTANCE, it)) }
            real.filter { (it.meters ?: 0.0) >= MIN_PACE_METERS && (it.seconds ?: 0) > 0 }.maxOfOrNull { it.meters!! / it.seconds!! }
                ?.let { add(Record(exerciseId, RecordKind.PACE, it)) }
        }
    }

    /** Records [now] sets that [before] didn't have. A first try is a start, not a record. */
    fun broken(before: List<DoneSet>, now: List<DoneSet>): List<Record> = now.map { it.exerciseId }.distinct().flatMap { id ->
        val old = best(id, before).associateBy { it.kind }
        best(id, now).filter { new -> old[new.kind]?.let { new.value > it.value } ?: false }
    }
}

/** Which plates to put on each side of a barbell. */
object Plates {
    val KG = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    val LB = listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)
    const val BAR_KG = 20.0
    const val BAR_LB = 45.0

    data class Result(val perSide: List<Double>, /** Weight that can't be reached with these plates. */ val missing: Double)

    /** All values in the same unit. Null when [total] is lighter than the bar. */
    fun forWeight(total: Double, bar: Double, plates: List<Double>): Result? {
        if (total < bar - 1e-3) return null
        var side = (total - bar) / 2
        val out = mutableListOf<Double>()
        plates.sortedDescending().forEach { p ->
            while (side >= p - 1e-6) {
                out += p
                side -= p
            }
        }
        return Result(out, (side * 2).coerceAtLeast(0.0).let { if (it < 1e-6) 0.0 else it })
    }
}
