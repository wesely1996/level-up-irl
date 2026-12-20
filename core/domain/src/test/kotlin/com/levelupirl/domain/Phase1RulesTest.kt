package com.levelupirl.domain

import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.economy.Difficulty
import com.levelupirl.domain.economy.Economy
import com.levelupirl.domain.habits.StreakRules
import com.levelupirl.domain.progression.TrainingRules
import com.levelupirl.domain.stats.DecayEngine
import com.levelupirl.domain.stats.SubStat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityCatalogTest {
    @Test fun idsAreUnique() = assertEquals(ActivityCatalog.all.size, ActivityCatalog.all.map { it.id }.toSet().size)

    @Test fun everyActivityTrainsSomething() = ActivityCatalog.all.forEach { assertTrue(it.id, it.gainPerUnit.isNotEmpty()) }

    @Test fun everySubStatCanBeTrained() {
        val trained = ActivityCatalog.all.flatMap { it.gainPerUnit.keys }.toSet()
        assertEquals(SubStat.entries.toSet(), trained)
    }
}

class EconomyTest {
    @Test fun streakMultiplierRange() {
        assertEquals(1.0, Economy.streakMultiplier(0), 1e-9)
        assertEquals(1.25, Economy.streakMultiplier(15), 1e-9)
        assertEquals(1.5, Economy.streakMultiplier(100), 1e-9)
    }

    @Test fun habitCoins() {
        assertEquals(10L, Economy.habitCoins(Difficulty.MEDIUM, 0))
        assertEquals(30L, Economy.habitCoins(Difficulty.HARD, 30))
    }
}

class StreakRulesTest {
    @Test fun consecutiveDaysExtend() = assertEquals(4, StreakRules.afterCompletion(9, 10, 3))

    @Test fun sameDayKeeps() = assertEquals(3, StreakRules.afterCompletion(10, 10, 3))

    @Test fun gapRestarts() = assertEquals(1, StreakRules.afterCompletion(7, 10, 3))

    @Test fun brokenAfterMissedDay() {
        assertFalse(StreakRules.isBroken(9, 10))
        assertTrue(StreakRules.isBroken(8, 10))
        assertTrue(StreakRules.isBroken(null, 10))
    }
}

class TrainingRulesTest {
    @Test fun fullRateFirst() = assertEquals(0.9, TrainingRules.effectiveGain(0.9, 0.0), 1e-9)

    @Test fun halfRateAfterLimit() = assertEquals(0.5, TrainingRules.effectiveGain(1.0, 1.0), 1e-9)

    @Test fun straddlesBoundary() = assertEquals(0.5 + 0.25, TrainingRules.effectiveGain(1.0, 0.5), 1e-9)

    @Test fun cappedPerDay() {
        assertEquals(2.0, TrainingRules.effectiveGain(100.0, 0.0), 1e-9)
        assertEquals(0.0, TrainingRules.effectiveGain(1.0, 5.0), 1e-9)
    }
}

class DailyDecayTest {
    private val engine = DecayEngine()

    @Test fun noneWithinGrace() = assertEquals(0.0, engine.dailyDecay(110.0, 100.0, 2), 1e-9)

    @Test fun onePointAfterGrace() = assertEquals(1.0, engine.dailyDecay(110.0, 100.0, 3), 1e-9)

    @Test fun stopsAtFloor() = assertEquals(0.5, engine.dailyDecay(90.5, 100.0, 10), 1e-9)

    @Test fun nothingBelowFloor() = assertEquals(0.0, engine.dailyDecay(85.0, 100.0, 10), 1e-9)
}
