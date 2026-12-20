package com.levelupirl.domain.progression

import kotlin.math.pow
import kotlin.math.roundToLong

/** Character level from total XP. XP needed for the next level grows as 50 × level^1.6. */
object XpCurve {
    private const val BASE = 50.0
    private const val EXPONENT = 1.6

    /** XP needed to go from [level] to level + 1. */
    fun xpToNext(level: Int): Long {
        require(level >= 1)
        return (BASE * level.toDouble().pow(EXPONENT)).roundToLong()
    }

    fun levelFor(totalXp: Long): Int {
        var level = 1
        var remaining = totalXp
        while (remaining >= xpToNext(level)) {
            remaining -= xpToNext(level)
            level++
        }
        return level
    }

    /** Progress within the current level, 0.0 to 1.0, for the XP bar. */
    fun progressInLevel(totalXp: Long): Float {
        var level = 1
        var remaining = totalXp
        while (remaining >= xpToNext(level)) {
            remaining -= xpToNext(level)
            level++
        }
        return remaining.toFloat() / xpToNext(level)
    }
}
