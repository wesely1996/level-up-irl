package com.levelupirl.domain.progression

/**
 * Diminishing returns on training, per sub-stat per day, so that logging hours of
 * the same thing in one day can't be farmed:
 * - the first [FULL_RATE_LIMIT] points of the day count fully,
 * - up to [HALF_RATE_LIMIT] they count half,
 * - after that nothing more counts that day.
 * Maximum effective gain per sub-stat per day is therefore 2.0.
 */
object TrainingRules {
    const val FULL_RATE_LIMIT = 1.0
    const val HALF_RATE_LIMIT = 3.0

    /** Effective gain of [raw] training points when [alreadyRawToday] points were logged today. */
    fun effectiveGain(raw: Double, alreadyRawToday: Double): Double {
        require(raw >= 0 && alreadyRawToday >= 0)
        fun cumulative(x: Double): Double = when {
            x <= FULL_RATE_LIMIT -> x
            x <= HALF_RATE_LIMIT -> FULL_RATE_LIMIT + (x - FULL_RATE_LIMIT) / 2
            else -> FULL_RATE_LIMIT + (HALF_RATE_LIMIT - FULL_RATE_LIMIT) / 2
        }
        return cumulative(alreadyRawToday + raw) - cumulative(alreadyRawToday)
    }
}
