package com.levelupirl.domain

import com.levelupirl.domain.stats.PlayerAge
import com.levelupirl.domain.stats.PlayerAge.Check
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PlayerAgeTest {
    private fun check(day: Int, month: Int, year: Int, today: LocalDate = LocalDate.of(2026, 6, 15)) = PlayerAge.check(day, month, year, today)

    @Test fun playersAreAtLeastThirteen() {
        assertEquals(Check.OK, check(15, 6, 2013)) // 13 today
        assertEquals(Check.TOO_YOUNG, check(16, 6, 2013)) // 13 tomorrow
        assertEquals(Check.TOO_YOUNG, check(15, 6, 2026))
        assertEquals(Check.OK, check(1, 1, 1990))
    }

    @Test fun leapDayBirthdaysCountFromMarch() {
        assertEquals(Check.TOO_YOUNG, check(29, 2, 2012, LocalDate.of(2025, 2, 28)))
        assertEquals(Check.OK, check(29, 2, 2012, LocalDate.of(2025, 3, 1)))
    }

    @Test fun impossibleDatesAreInvalid() {
        assertEquals(Check.INVALID, check(31, 2, 1990))
        assertEquals(Check.INVALID, check(29, 2, 2013))
        assertEquals(Check.INVALID, check(1, 13, 1990))
        assertEquals(Check.INVALID, check(0, 1, 1990))
        assertEquals(Check.INVALID, check(16, 6, 2026)) // tomorrow
        assertEquals(Check.INVALID, check(1, 1, 1900))
    }
}
