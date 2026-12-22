package com.levelupirl.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.levelupirl.data.backup.BackupManager
import com.levelupirl.data.db.LessonProgressEntity
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.WorkoutFocus
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.repo.GameRepository
import com.levelupirl.data.repo.TimeProvider
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.economy.Difficulty
import com.levelupirl.domain.economy.Economy
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.stats.StatCategory
import com.levelupirl.domain.stats.SubStat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

internal class FakeTime(var day: Long = 20_000) : TimeProvider {
    override fun nowMillis(): Long = day * 86_400_000L
    override fun today(): Long = day
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GameRepositoryTest {
    private lateinit var db: LevelUpDatabase
    private lateinit var repo: GameRepository
    private val time = FakeTime()

    @Before fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = GameRepository(db, time)
        repo.createProfile("Ari", 1996, Sex.MALE, AvatarConfig())
    }

    @After fun tearDown() = db.close()

    private suspend fun player() = repo.player.first()!!
    private suspend fun sub(s: SubStat) = player().subStats.getValue(s)

    @Test fun undoBringsBackTheFadingWarning() = runTest {
        repo.logActivity("reading", 30)
        time.day += 10
        val before = player().decayWarnings
        assertTrue(StatCategory.MENTAL in before && StatCategory.PHYSICAL in before)
        val reading = repo.logActivity("reading", 1)!!
        val running = repo.logActivity("running", 1)!!
        assertTrue(player().decayWarnings.keys.none { it == StatCategory.MENTAL || it == StatCategory.PHYSICAL })
        repo.undoAward(reading.id)
        repo.undoAward(running.id)
        assertEquals(before, player().decayWarnings)
    }

    @Test fun savingTheSameTestResultAgainIsHarmless() = runTest {
        val first = repo.recordTestResult("push_ups_max", 20.0) as GameRepository.TestOutcome.Scored
        val willpower = repo.willpower()
        val again = repo.recordTestResult("push_ups_max", 20.0) as GameRepository.TestOutcome.Scored
        assertEquals(first.result.id, again.result.id)
        assertEquals(1, db.assessmentDao().allResults().size)
        assertEquals(willpower, repo.willpower(), 1e-9)
        assertTrue(repo.recordTestResult("push_ups_max", 21.0) is GameRepository.TestOutcome.OnCooldown)
    }

    @Test fun finishingATestRaisesWillpowerALittle() = runTest {
        val before = repo.willpower()
        repo.recordTestResult("push_ups_max", 20.0)
        assertEquals(before + 0.5, repo.willpower(), 1e-9)
    }

    @Test fun newCharacterIsAverage() = runTest {
        val p = player()
        assertEquals(1, p.level)
        assertEquals(0L, p.coins)
        assertTrue(p.subStats.values.all { it == 100.0 })
    }

    @Test fun loggingActivityGrantsXpCoinsAndStats() = runTest {
        repo.logActivity("reading", 30)
        val p = player()
        assertEquals(30L, p.totalXp)
        assertEquals(15L + 20, p.coins) // + "First step" badge
        assertEquals(100.9, p.subStats.getValue(SubStat.LANGUAGE), 1e-9)
    }

    @Test fun diminishingReturnsWithinADay() = runTest {
        repo.logActivity("reading", 100) // raw 3.0 → effective 2.0 (the daily max)
        repo.logActivity("reading", 30) // nothing more counts today
        assertEquals(102.0, sub(SubStat.LANGUAGE), 1e-9)
        time.day++
        repo.logActivity("reading", 30) // new day, full rate again
        assertEquals(102.9, sub(SubStat.LANGUAGE), 1e-9)
    }

    @Test fun levelUpPaysBonusOnce() = runTest {
        repo.logActivity("strength_workout", 60) // 60 XP ≥ 50 needed for level 2
        val p = player()
        assertEquals(2, p.level)
        assertEquals(30L + Economy.levelUpCoins(2) + 20, p.coins) // + "First step" badge
    }

    @Test fun habitStreaksAndUndo() = runTest {
        val id = repo.addHabit("Drink water", SubStat.CARDIO, Difficulty.MEDIUM)
        repo.completeHabit(id)
        assertNull("second completion on the same day is ignored", repo.completeHabit(id))
        time.day++
        repo.completeHabit(id)
        val habit = repo.habits.first().single()
        assertEquals(2, habit.streak)
        val coinsBefore = player().coins

        repo.uncompleteHabit(id)
        val undone = repo.habits.first().single()
        assertEquals(1, undone.streak)
        assertEquals(time.day - 1, undone.lastCompletedDay)
        assertTrue(player().coins < coinsBefore)
    }

    @Test fun dailyTickBreaksStreaksAndDecaysAfterGrace() = runTest {
        val id = repo.addHabit("Push-ups", SubStat.UPPER_BODY, Difficulty.EASY)
        repo.completeHabit(id)
        repo.logActivity("reading", 10) // keeps MENTAL active today
        time.day += 3 // 3 days with no activity at all
        repo.runDailyTick()

        assertEquals(0, repo.habits.first().single().streak)
        // PHYSICAL was active on day 0 → decays only on day 3: −1
        assertEquals(100.3 - 1.0, sub(SubStat.UPPER_BODY), 1e-9)
        assertEquals(99.0, sub(SubStat.CARDIO), 1e-9)
        // Running the tick again the same day changes nothing.
        repo.runDailyTick()
        assertEquals(99.0, sub(SubStat.CARDIO), 1e-9)
    }

    @Test fun decayStopsAtNinetyPercentOfBaseline() = runTest {
        time.day += 60
        repo.runDailyTick()
        assertEquals(90.0, sub(SubStat.CARDIO), 1e-9)
    }

    @Test fun decayWarningAppearsBeforeDecay() = runTest {
        assertTrue(player().decayWarnings.isEmpty())
        time.day += 1
        assertTrue(player().decayWarnings.isEmpty())
        time.day += 1
        assertEquals("decays tomorrow", 1, player().decayWarnings[StatCategory.PHYSICAL])
        time.day += 1
        assertEquals("decaying now", 0, player().decayWarnings[StatCategory.PHYSICAL])
    }

    @Test fun redeemingRewardsSpendsCoins() = runTest {
        val reward = repo.addReward("Chocolate", 10, repeatable = false)
        assertTrue(repo.redeem(reward) is GameRepository.RedeemResult.NotEnoughCoins)
        repo.logActivity("reading", 30) // 15 coins + 20 "First step" badge
        assertEquals(GameRepository.RedeemResult.Success, repo.redeem(reward))
        assertEquals(35L - 10 + 25, player().coins) // + 25 "Treat yourself" badge
        assertTrue("one-time rewards disappear", repo.rewards.first().isEmpty())
    }

    @Test fun aWorkoutIsLoggedOnceAndTrainsWhatWasDone() = runTest {
        var workout = repo.workoutGenerator(setOf(Equipment.DUMBBELLS)).generate(WorkoutFocus.CORE_ONLY, 20)
        assertTrue("untested players start easy", workout.items.all { it.exercise.level == 1 })
        workout.items.indices.forEach { workout = workout.toggle(it) }
        val award = repo.logWorkout(workout.log()!!)
        assertEquals("strength_workout", award.label)
        assertEquals(workout.minutes, award.amount)
        val p = player()
        assertTrue(p.subStats.getValue(SubStat.CORE) > p.subStats.getValue(SubStat.LOWER_BODY))
        repo.undoAward(award.id)
        assertEquals(100.0, player().subStats.getValue(SubStat.CORE), 1e-9)
    }

    @Test fun workoutsMatchTheMeasuredLevel() = runTest {
        assertEquals(WorkoutFocus.FULL_BODY, repo.recommendedFocus())
        repo.recordTestResult("push_ups_max", 60.0)
        repo.recordTestResult("plank_hold", 20.0)
        assertEquals(WorkoutFocus.CORE_ONLY, repo.recommendedFocus())
        val items = (1..20).flatMap { repo.workoutGenerator(emptySet()).generate(WorkoutFocus.UPPER_BODY, 30).items }
        assertTrue(items.any { it.exercise.level == 3 })
    }

    @Test fun backupRoundTrip() = runTest {
        repo.logActivity("running", 30)
        db.lessonDao().upsertProgress(listOf(LessonProgressEntity("a", "Run", 5)))
        repo.addHabit("Read", SubStat.LANGUAGE, Difficulty.EASY)
        val backup = BackupManager(db)
        val json = backup.export(time.nowMillis())
        val before = player()

        repo.logActivity("running", 30)
        db.lessonDao().clearProgress()
        backup.import(json)
        assertEquals("Run", db.lessonDao().progress("a")!!.doneTasks)

        assertEquals(before, player())
        assertEquals(1, repo.habits.first().size)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AssessmentRepositoryTest {
    private lateinit var db: LevelUpDatabase
    private lateinit var repo: GameRepository
    private val time = FakeTime(day = java.time.LocalDate.of(2026, 6, 1).toEpochDay())

    @Before fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = GameRepository(db, time)
        repo.createProfile("Ari", 1996, Sex.MALE, AvatarConfig()) // 30 in 2026 → AGE_30_39
    }

    @After fun tearDown() = db.close()

    private suspend fun sub(s: SubStat) = repo.player.first()!!.subStats.getValue(s)

    @Test fun resultReanchorsSubStatUsingAgeNorms() = runTest {
        // Male 30–39 push-up norm: mean 27 × 0.85 = 22.95, sd 12 × 0.85 = 10.2
        val outcome = repo.recordTestResult("push_ups_max", 33.15) as GameRepository.TestOutcome.Scored
        assertEquals(115.0, outcome.result.score, 1e-6)
        assertEquals(100.0, outcome.result.previousValue, 1e-9)
        assertEquals(115.0, sub(SubStat.UPPER_BODY), 1e-6)
        // Decay floor now follows the new baseline.
        time.day += 60
        repo.runDailyTick()
        assertEquals(115.0 * 0.9, sub(SubStat.UPPER_BODY), 1e-6)
    }

    @Test fun retestCooldown() = runTest {
        repo.recordTestResult("quiz_math", 7.0)
        assertEquals(GameRepository.TestOutcome.OnCooldown(3), repo.recordTestResult("quiz_math", 9.0))
        time.day += 3
        assertTrue(repo.recordTestResult("quiz_math", 9.0) is GameRepository.TestOutcome.Scored)
        assertEquals(9.0, repo.latestTestResults.first().getValue("quiz_math").raw, 1e-9)
    }

    @Test fun implausibleResultsAreRejected() = runTest {
        assertEquals(GameRepository.TestOutcome.Invalid, repo.recordTestResult("push_ups_max", 5000.0))
        assertEquals(GameRepository.TestOutcome.Invalid, repo.recordTestResult("nope", 1.0))
    }

    @Test fun quittingMidTestLowersWillpower() = runTest {
        repo.recordTestAbandoned("plank_hold")
        assertEquals(98.0, repo.willpower(), 1e-9)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemovedStatTest {
    @Test fun habitWithRemovedSubStatStillPaysCoinsAndXp() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries().build()
        val repo = GameRepository(db, FakeTime())
        repo.createProfile("Ari", 1996, Sex.MALE, AvatarConfig())
        // Simulates a habit saved before the EQ stat was removed.
        val id = db.habitDao().insert(
            com.levelupirl.data.db.HabitEntity(name = "Meditate", subStat = "SELF_REGULATION", difficulty = "EASY", createdDay = 20_000),
        )
        val award = repo.completeHabit(id)!!
        assertEquals(5L, award.coins)
        assertEquals(10L, award.xp)
        assertEquals("", award.gains)
        db.close()
    }
}
