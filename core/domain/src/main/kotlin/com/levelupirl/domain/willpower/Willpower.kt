package com.levelupirl.domain.willpower

import com.levelupirl.domain.stats.StatScale
import kotlin.math.roundToInt

/**
 * Hidden Willpower stat. It is never shown to the player. It decides how close
 * to their limit generated tasks are:
 *
 * - low willpower → tasks at ~80 % of the player's measured max (still a growth
 *   stimulus, but very likely to be completed)
 * - average willpower → ~87.5 %
 * - high willpower → up to ~97 %, i.e. near-limit, maximum-growth tasks
 *
 * Doing more than the prescribed target ("pushing past the cap") raises
 * willpower. Quitting a test mid-way lowers it.
 */
object Willpower {
    const val LOW = 70.0
    const val HIGH = 145.0
    const val MIN_INTENSITY = 0.80
    const val MAX_INTENSITY = 0.97

    /** Willpower gained when the player beats a prescribed target. */
    const val OVERACHIEVE_GAIN = 1.5

    /** Willpower gained for seeing a test through to the end. */
    const val TEST_FINISHED_GAIN = 0.5

    /** A target counts as beaten when the player did this much of it. */
    const val OVERACHIEVE_FACTOR = 1.2

    /** Willpower lost when the player quits in the middle of a test. */
    const val ABANDON_PENALTY = 2.0

    /** Fraction of the player's max at which tasks should be set. */
    fun intensity(willpower: Double): Double {
        val t = ((willpower - LOW) / (HIGH - LOW)).coerceIn(0.0, 1.0)
        return MIN_INTENSITY + t * (MAX_INTENSITY - MIN_INTENSITY)
    }

    fun afterOverachieving(willpower: Double): Double = willpower + OVERACHIEVE_GAIN

    fun afterFinishingTest(willpower: Double): Double = willpower + TEST_FINISHED_GAIN

    /** Whether [done] clearly beats [target], which earns willpower. */
    fun overachieved(target: Int, done: Int): Boolean = done > target && done >= target * OVERACHIEVE_FACTOR

    fun afterAbandoningTest(willpower: Double): Double =
        (willpower - ABANDON_PENALTY).coerceAtLeast(StatScale.MIN)
}

/** A concrete task target, e.g. "3 × 16 push-ups". */
data class Prescription(val sets: Int, val repsPerSet: Int)

/**
 * Builds tasks that aim to maximize improvement (progressive overload) while
 * respecting the player's willpower-based intensity cap.
 */
object TaskPrescriber {
    /**
     * @param maxReps the player's latest measured max for the exercise in one set
     * @param progressWeek weeks since the last assessment; adds a small, steady overload
     */
    fun repetitions(maxReps: Int, willpower: Double, progressWeek: Int = 0): Prescription {
        require(maxReps > 0)
        val overload = 1.0 + 0.02 * progressWeek.coerceIn(0, 6)
        val reps = (maxReps * Willpower.intensity(willpower) * overload).roundToInt()
            .coerceIn(1, maxReps)
        // Volume: low intensity gets more sets to keep the total stimulus high.
        val sets = if (Willpower.intensity(willpower) < 0.85) 4 else 3
        return Prescription(sets = sets, repsPerSet = reps)
    }
}
