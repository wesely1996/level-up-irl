package com.levelupirl.domain

import com.levelupirl.domain.goals.AwardFact
import com.levelupirl.domain.goals.GoalMetric
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.domain.goals.GoalProgress
import com.levelupirl.domain.goals.GoalSpec
import com.levelupirl.domain.goals.GoalSuggestions
import com.levelupirl.domain.goals.Periods
import com.levelupirl.domain.goals.Quests
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalsTest {
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()
    private fun reading(day: Long, minutes: Int) =
        AwardFact(day, isHabit = false, activityId = "reading", amount = minutes, xp = minutes.toLong(), categories = setOf(StatCategory.MENTAL))

    @Test fun weekStartsMondayAndMonthIsCalendarMonth() {
        val wed = day(2026, 12, 23)
        assertEquals(day(2026, 12, 21), Periods.range(GoalPeriod.WEEK, wed).start)
        assertEquals(day(2026, 12, 27), Periods.range(GoalPeriod.WEEK, wed).end)
        val feb = Periods.range(GoalPeriod.MONTH, day(2028, 2, 10))
        assertEquals(29, feb.days) // leap year
    }

    @Test fun progressCountsOnlyMatchingAwardsInRange() {
        val spec = GoalSpec("Read", GoalMetric.ACTIVITY_AMOUNT, 180, listOf("reading"))
        val awards = listOf(reading(10, 30), reading(11, 45), reading(20, 60))
        assertEquals(75, GoalProgress.progress(spec, awards, 10L..16L))
    }

    @Test fun activeDaysCountsDistinctDaysInCategory() {
        val spec = GoalSpec("Train", GoalMetric.ACTIVE_DAYS, 4, category = StatCategory.MENTAL)
        val awards = listOf(reading(10, 30), reading(10, 10), reading(12, 10))
        assertEquals(2, GoalProgress.progress(spec, awards, 10L..16L))
    }

    @Test fun questIsTodaysFairShareOfWhatIsLeft() {
        val week = Periods.range(GoalPeriod.WEEK, day(2026, 12, 21))
        val spec = GoalSpec("Read 180", GoalMetric.ACTIVITY_AMOUNT, 180, listOf("reading"))
        // Monday: 180 over 7 days → 26 min
        val monday = Quests.questFor(spec, week, week.start, emptyList())!!
        assertEquals(26, monday.target)
        // Read 100 on Monday, Tuesday's share = 80 / 6 → 14
        val tuesday = Quests.questFor(spec, week, week.start + 1, listOf(reading(week.start, 100)))!!
        assertEquals(14, tuesday.target)
        assertEquals(0, tuesday.progress)
        // Goal reached → no quest
        assertNull(Quests.questFor(spec, week, week.start + 1, listOf(reading(week.start, 200))))
    }

    @Test fun suggestionsTargetWeakAndDecayingStatsAndScaleWithWillpower() {
        val stats = mapOf(Stat.STR to 120.0, Stat.DEX to 110.0, Stat.INT to 85.0, Stat.WIS to 100.0, Stat.CHA to 95.0)
        val low = GoalSuggestions.suggest(GoalPeriod.WEEK, stats, emptySet(), willpower = 50.0)
        val high = GoalSuggestions.suggest(GoalPeriod.WEEK, stats, emptySet(), willpower = 200.0)
        assertEquals(Stat.INT, low.first().stat)
        assertTrue(high.first().target > low.first().target)
        val decaying = GoalSuggestions.suggest(GoalPeriod.WEEK, stats, setOf(StatCategory.PHYSICAL), willpower = 100.0)
        assertTrue(decaying.first().stat!!.category == StatCategory.PHYSICAL)
        val monthly = GoalSuggestions.suggest(GoalPeriod.MONTH, stats, emptySet(), willpower = 100.0)
        assertTrue(monthly.first().target > low.first().target * 3)
    }
}
