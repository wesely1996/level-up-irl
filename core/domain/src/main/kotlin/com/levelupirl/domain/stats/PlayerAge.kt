package com.levelupirl.domain.stats

import java.time.DateTimeException
import java.time.LocalDate
import java.time.Period

/** The app is for players aged [MIN] and over. */
object PlayerAge {
    const val MIN = 13
    private const val MAX = 110

    enum class Check { INVALID, TOO_YOUNG, OK }

    fun check(day: Int, month: Int, year: Int, today: LocalDate): Check {
        val birthday = try {
            LocalDate.of(year, month, day)
        } catch (_: DateTimeException) {
            return Check.INVALID
        }
        if (birthday > today) return Check.INVALID
        return when (Period.between(birthday, today).years) {
            in 0 until MIN -> Check.TOO_YOUNG
            in MIN..MAX -> Check.OK
            else -> Check.INVALID
        }
    }
}
