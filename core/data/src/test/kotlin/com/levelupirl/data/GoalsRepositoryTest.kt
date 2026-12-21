package com.levelupirl.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.levelupirl.data.db.GoalEntity
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.repo.GameRepository
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.goals.GoalMetric
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.domain.goals.GoalSpec
import com.levelupirl.domain.goals.Quests
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.stats.Stat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoalsRepositoryTest {
    private lateinit var db: LevelUpDatabase
    private lateinit var repo: GameRepository
    private val monday = LocalDate.of(2026, 12, 21).toEpochDay()
    private val time = FakeTime(day = monday)
    private val readWeek = GoalSpec("Read 70 min", GoalMetric.ACTIVITY_AMOUNT, 70, listOf("reading"), stat = Stat.INT)

    @Before fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = GameRepository(db, time)
        repo.createProfile("Ari", 1996, Sex.MALE, AvatarConfig())
    }

    @After fun tearDown() = db.close()

    private suspend fun coins() = repo.coins.first()

    @Test fun needsWeeklyThenMonthlyGoal() = runTest {
        assertEquals(GoalPeriod.WEEK, repo.periodNeedingGoal().first())
        repo.setGoal(GoalPeriod.WEEK, readWeek)
        assertEquals(GoalPeriod.MONTH, repo.periodNeedingGoal().first())
        repo.setGoal(GoalPeriod.MONTH, readWeek.copy(target = 300))
        assertNull(repo.periodNeedingGoal().first())
    }

    @Test fun dailyQuestPaysAndUndoTakesItBack() = runTest {
        repo.setGoal(GoalPeriod.WEEK, readWeek) // 70 / 7 → 10 min a day
        val quest = repo.currentGoals().first().single().quest!!
        assertEquals(10, quest.target)

        val award = repo.logActivity("reading", 10)!! // 5 coins (+20 "First step" badge)
        assertEquals(20L + 5 + Quests.QUEST_COINS, coins())
        repo.logActivity("reading", 5) // quest already claimed: no double pay
        assertEquals(20L + 5 + 3 + Quests.QUEST_COINS, coins())

        repo.undoAward(award.id) // back to 5 min < 10 → quest unearned
        assertEquals(20L + 3, coins()) // badges are never taken back
        assertFalse(repo.currentGoals().first().single().quest!!.done)
    }

    @Test fun reachingTheGoalPaysOnceAndFinalizes() = runTest {
        repo.setGoal(GoalPeriod.WEEK, readWeek)
        repo.logActivity("reading", 80) // 40 coins + quest 15 + goal 120 + level-up bonus (80 XP ≥ 50 → level 2: 50)
        val view = repo.currentGoals().first().single()
        assertTrue(view.reached)
        assertTrue("today's quest shows as done", view.quest!!.done)
        // + badges "First step" (20) and "Goal getter" (50)
        assertEquals(40L + 15 + 120 + 50 + 20 + 50, coins())

        time.day += 7 // next Monday
        time.day -= 6 // Tuesday of the same week: goal already reached, no quest
        assertNull(repo.currentGoals().first().single().quest)
        time.day += 6
        repo.runDailyTick()
        assertEquals(GoalEntity.STATUS_COMPLETED, db.goalDao().all().single().status)
        assertEquals(GoalPeriod.WEEK, repo.periodNeedingGoal().first())
    }

    @Test fun missedGoalFails() = runTest {
        repo.setGoal(GoalPeriod.WEEK, readWeek)
        time.day += 7
        repo.runDailyTick()
        assertEquals(GoalEntity.STATUS_FAILED, db.goalDao().all().single().status)
    }

    @Test fun suggestionsComeFromCurrentStats() = runTest {
        val suggestions = repo.goalSuggestions(GoalPeriod.WEEK)
        assertEquals(4, suggestions.size)
    }

    @Test fun statHistoryIsRecorded() = runTest {
        repo.logActivity("reading", 30)
        time.day++
        repo.runDailyTick()
        val history = repo.statHistory(30).first()
        assertEquals(2, history.getValue(Stat.INT).size)
    }

    @Test fun oneMinuteGoalsAreNotAGoldMine() = runTest {
        repo.setGoal(GoalPeriod.WEEK, readWeek.copy(target = 1))
        repo.setGoal(GoalPeriod.MONTH, readWeek.copy(target = 1))
        repo.logActivity("reading", 1)
        val goalCoins = db.goalDao().allClaims().sumOf { it.coins }
        assertEquals(12L, goalCoins) // two goals at 5 and two quests at 1
    }

    @Test fun beatingAQuestRaisesWillpowerOnceAndUndoTakesItBack() = runTest {
        repo.setGoal(GoalPeriod.WEEK, readWeek) // 10 min a day
        repo.setGoal(GoalPeriod.MONTH, readWeek.copy(target = 300))
        val before = repo.willpower()
        repo.logActivity("reading", 11)
        assertEquals("barely more isn't pushing past the cap", before, repo.willpower(), 1e-9)
        val award = repo.logActivity("reading", 40)!!
        assertEquals(before + 1.5, repo.willpower(), 1e-9)
        repo.logActivity("reading", 40)
        assertEquals("once a day", before + 1.5, repo.willpower(), 1e-9)
        repo.undoAward(repo.todaysAwards().first().first { it.amount == 40 && it.id != award.id }.id)
        repo.undoAward(award.id)
        assertEquals(before, repo.willpower(), 1e-9)
    }

    @Test fun beatingATinyGoalDoesNotRaiseWillpower() = runTest {
        repo.setGoal(GoalPeriod.WEEK, readWeek.copy(target = 7))
        val before = repo.willpower()
        repo.logActivity("reading", 60)
        assertEquals(before, repo.willpower(), 1e-9)
    }

    @Test fun openScreensRollOverAtMidnight() = runTest {
        repo.setGoal(GoalPeriod.WEEK, readWeek)
        repo.setGoal(GoalPeriod.MONTH, readWeek.copy(target = 300))
        repo.logActivity("reading", 10)
        time.day += 6 // Sunday
        repo.logActivity("reading", 10)

        val needed = mutableListOf<GoalPeriod?>()
        val sizes = mutableListOf<Int>()
        backgroundScope.launch { repo.periodNeedingGoal().collect { needed += it } }
        backgroundScope.launch { repo.todaysAwards().collect { sizes += it.size } }
        waitUntil { needed.isNotEmpty() && sizes.isNotEmpty() }
        assertNull(needed.last())
        assertEquals(1, sizes.last())
        time.day += 1 // midnight, with both flows still collected
        waitUntil { needed.last() == GoalPeriod.WEEK && sizes.last() == 0 }
    }

    private suspend fun waitUntil(condition: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(10_000) { while (!condition()) delay(20) }
    }
}
