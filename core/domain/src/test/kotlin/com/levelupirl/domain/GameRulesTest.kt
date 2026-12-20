package com.levelupirl.domain

import com.levelupirl.domain.progression.XpCurve
import com.levelupirl.domain.stats.AgeBand
import com.levelupirl.domain.stats.DecayEngine
import com.levelupirl.domain.stats.Norm
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatAggregator
import com.levelupirl.domain.stats.StatScale
import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.update.AppVersion
import com.levelupirl.domain.willpower.Prescription
import com.levelupirl.domain.willpower.TaskPrescriber
import com.levelupirl.domain.willpower.Willpower
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatScaleTest {
    private val pushUps = Norm(mean = 20.0, standardDeviation = 10.0)

    @Test fun averageResultIs100() = assertEquals(100.0, StatScale.normalize(20.0, pushUps), 1e-9)

    @Test fun oneSdAboveIs115() = assertEquals(115.0, StatScale.normalize(30.0, pushUps), 1e-9)

    @Test fun noUpperCap() = assertEquals(250.0, StatScale.normalize(120.0, pushUps), 1e-9)

    @Test fun flooredAtMin() = assertEquals(StatScale.MIN, StatScale.normalize(-100.0, pushUps), 1e-9)

    @Test fun rawForIsInverse() = assertEquals(35.0, StatScale.rawFor(StatScale.normalize(35.0, pushUps), pushUps), 1e-9)

    @Test fun ageBands() {
        assertEquals(AgeBand.AGE_20_29, AgeBand.of(29))
        assertEquals(AgeBand.AGE_60_PLUS, AgeBand.of(75))
    }
}

class SubStatTest {
    @Test fun everyStatHasSubStats() = Stat.entries.forEach { assertTrue(it.subStats.isNotEmpty()) }

    @Test fun aggregateIsWeightedMeanWithMissingAsAverage() {
        val value = StatAggregator.aggregate(
            Stat.STR,
            mapOf(SubStat.UPPER_BODY to 140.0, SubStat.LOWER_BODY to 120.0),
        )
        // (140 + 120 + 100 + 100) / 4
        assertEquals(115.0, value, 1e-9)
    }
}

class DecayEngineTest {
    private val engine = DecayEngine()

    @Test fun noDecayDuringGrace() = assertEquals(0.0, engine.decayFor(120.0, 110.0, 2), 1e-9)

    @Test fun decaysOnePerDayAfterGrace() = assertEquals(3.0, engine.decayFor(120.0, 110.0, 5), 1e-9)

    @Test fun neverBelowNinetyPercentOfBaseline() =
        assertEquals(21.0, engine.decayFor(120.0, 110.0, 100), 1e-9) // floor 99

    @Test fun warningCountdown() {
        assertEquals(3, engine.daysUntilDecay(0))
        assertEquals(1, engine.daysUntilDecay(2))
        assertEquals(0, engine.daysUntilDecay(3))
        // Consistent with dailyDecay: the countdown hits 0 exactly when decay starts.
        assertEquals(0.0, engine.dailyDecay(120.0, 100.0, 2), 1e-9)
        assertEquals(1.0, engine.dailyDecay(120.0, 100.0, 3), 1e-9)
    }
}

class XpCurveTest {
    @Test fun startsAtLevelOne() = assertEquals(1, XpCurve.levelFor(0))

    @Test fun levelsUpAtThreshold() {
        assertEquals(2, XpCurve.levelFor(XpCurve.xpToNext(1)))
        assertEquals(1, XpCurve.levelFor(XpCurve.xpToNext(1) - 1))
    }

    @Test fun costGrows() = assertTrue(XpCurve.xpToNext(10) > XpCurve.xpToNext(9))
}

class WillpowerTest {
    @Test fun lowWillpowerTrainsAtEightyPercent() = assertEquals(0.80, Willpower.intensity(50.0), 1e-9)

    @Test fun highWillpowerTrainsNearLimit() = assertEquals(0.97, Willpower.intensity(200.0), 1e-9)

    @Test fun intensityRisesWithWillpower() =
        assertTrue(Willpower.intensity(110.0) > Willpower.intensity(90.0))

    @Test fun lowWillpowerPrescription() {
        val p = TaskPrescriber.repetitions(maxReps = 20, willpower = 60.0)
        assertEquals(Prescription(sets = 4, repsPerSet = 16), p)
    }

    @Test fun prescriptionNeverExceedsMax() {
        val p = TaskPrescriber.repetitions(maxReps = 20, willpower = 300.0, progressWeek = 6)
        assertEquals(20, p.repsPerSet)
    }

    @Test fun overachievingRequiresBeatingEverySet() {
        val p = Prescription(sets = 3, repsPerSet = 10)
        assertTrue(TaskPrescriber.overachieved(p, listOf(11, 12, 11)))
        assertFalse(TaskPrescriber.overachieved(p, listOf(11, 10, 11)))
        assertFalse(TaskPrescriber.overachieved(p, listOf(15, 15)))
    }

    @Test fun abandoningLowersWillpower() = assertEquals(98.0, Willpower.afterAbandoningTest(100.0), 1e-9)
}

class AppVersionTest {
    @Test fun parsesTags() {
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("v1.2.3"))
        assertEquals(AppVersion(0, 10, 0), AppVersion.parse("0.10.0"))
        assertNull(AppVersion.parse("build-12"))
    }

    @Test fun comparesNumerically() = assertTrue(AppVersion(0, 10, 0) > AppVersion(0, 9, 9))
}
