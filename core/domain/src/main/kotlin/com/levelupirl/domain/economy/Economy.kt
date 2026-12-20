package com.levelupirl.domain.economy

/** All coin/XP tuning in one place. Target: a consistent player earns ~100–150 coins a day. */
object Economy {
    const val HABIT_XP = 10L
    const val HABIT_STAT_GAIN = 0.3
    const val LEVEL_UP_COINS_PER_LEVEL = 25L
    const val MAX_STREAK_BONUS = 0.5
    const val STREAK_DAYS_FOR_MAX_BONUS = 30

    /** ×1.0 on day one, rising linearly to ×1.5 at a 30-day streak. */
    fun streakMultiplier(streak: Int): Double =
        1.0 + MAX_STREAK_BONUS * (streak.coerceIn(0, STREAK_DAYS_FOR_MAX_BONUS) / STREAK_DAYS_FOR_MAX_BONUS.toDouble())

    fun habitCoins(difficulty: Difficulty, streak: Int): Long =
        Math.round(difficulty.baseCoins * streakMultiplier(streak))

    /** Bonus coins for reaching [newLevel]. */
    fun levelUpCoins(newLevel: Int): Long = LEVEL_UP_COINS_PER_LEVEL * newLevel
}

enum class Difficulty(val label: String, val baseCoins: Int) {
    EASY("Easy", 5),
    MEDIUM("Medium", 10),
    HARD("Hard", 20),
}
