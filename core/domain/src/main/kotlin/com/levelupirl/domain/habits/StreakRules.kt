package com.levelupirl.domain.habits

/** Streak bookkeeping on epoch days. A streak survives as long as no full day is missed. */
object StreakRules {
    /** New streak after completing on [today]. */
    fun afterCompletion(lastCompletedDay: Long?, today: Long, streak: Int): Int = when (lastCompletedDay) {
        today -> streak
        today - 1 -> streak + 1
        else -> 1
    }

    /** Whether the streak is lost when the day [today] begins. */
    fun isBroken(lastCompletedDay: Long?, today: Long): Boolean =
        lastCompletedDay == null || lastCompletedDay < today - 1
}
