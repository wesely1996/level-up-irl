package com.levelupirl.domain.stats

/**
 * "Use it or lose it": after [graceDays] without activity in a stat's
 * category, the stat loses [pointsPerDay] per day, but never drops below
 * [floorFraction] of its last assessed baseline.
 */
class DecayEngine(
    private val graceDays: Int = 2,
    private val pointsPerDay: Double = 1.0,
    private val floorFraction: Double = 0.9,
) {
    /** Decay to apply after [daysInactive] full days without activity in the category. */
    fun decayFor(current: Double, baseline: Double, daysInactive: Int): Double {
        val decayingDays = (daysInactive - graceDays).coerceAtLeast(0)
        val floor = baseline * floorFraction
        val room = (current - floor).coerceAtLeast(0.0)
        return (decayingDays * pointsPerDay).coerceAtMost(room)
    }

    /**
     * Decay for one day, used by the daily tick. [daysInactive] counts full days since the
     * last activity in the stat's category, including the day being processed.
     */
    fun dailyDecay(current: Double, baseline: Double, daysInactive: Int): Double {
        if (daysInactive <= graceDays) return 0.0
        val room = (current - baseline * floorFraction).coerceAtLeast(0.0)
        return pointsPerDay.coerceAtMost(room)
    }

    /**
     * Days left until the first daily decay (which happens when [daysInactive] exceeds the grace
     * period); 0 means it is already decaying. Drives the warning card.
     */
    fun daysUntilDecay(daysInactive: Int): Int = (graceDays + 1 - daysInactive).coerceAtLeast(0)
}
