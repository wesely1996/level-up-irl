package com.levelupirl.domain.assessment

import com.levelupirl.domain.stats.AgeBand
import com.levelupirl.domain.stats.Norm
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.stats.StatCategory
import com.levelupirl.domain.stats.StatScale
import com.levelupirl.domain.stats.SubStat

/** How a test is run, which decides the UI used for it. */
enum class TestKind {
    /** Do as many reps as possible, no time limit; enter the count. */
    COUNT_UNTIMED,

    /** Count reps within [AssessmentTest.durationSeconds]; enter the count. */
    COUNT_TIMED,

    /** Hold a position as long as possible; measured with a stopwatch. */
    HOLD,

    /** Tap when the screen changes; average reaction time in ms. */
    REACTION,

    /** Multiple choice questions; raw score = points. */
    MULTIPLE_CHOICE,

    /** Remember and repeat growing digit sequences; raw score = longest span. */
    DIGIT_SPAN,

    /** Self-report statements rated 1–5; raw score = mean. */
    LIKERT,

    /** List as many ideas as possible in the time limit; raw score = idea count. */
    IDEAS,
}

/**
 * One test of the assessment battery. Every sub-stat has exactly one test, so a
 * full battery measures the whole character and a retest targets one sub-stat.
 */
data class AssessmentTest(
    val id: String,
    val name: String,
    val subStat: SubStat,
    val kind: TestKind,
    val instructions: String,
    val unit: String = "",
    val durationSeconds: Int = 0,
    /** True when a lower raw result is better (reaction time). */
    val lowerIsBetter: Boolean = false,
    /** Plausible maximum raw result, used to reject typos. */
    val maxRaw: Double,
    private val norm: (AgeBand, Sex) -> Norm,
) {
    val category: StatCategory get() = subStat.parent.category

    /** Days before this test can be retaken. */
    val cooldownDays: Int get() = if (category == StatCategory.PHYSICAL) 7 else 3

    fun normFor(ageBand: AgeBand, sex: Sex): Norm = norm(ageBand, sex)

    /** Normalized 100-scale score for a raw result. */
    fun score(raw: Double, ageBand: AgeBand, sex: Sex): Double {
        val n = normFor(ageBand, sex)
        val oriented = if (lowerIsBetter) 2 * n.mean - raw else raw
        return StatScale.normalize(oriented, n)
    }
}

/** Retest cooldown bookkeeping on epoch days. */
object Cooldown {
    /** Days until [test] may be taken again; 0 = available now (or never taken). */
    fun daysLeft(test: AssessmentTest, lastTakenDay: Long?, today: Long): Int =
        if (lastTakenDay == null) 0 else (lastTakenDay + test.cooldownDays - today).coerceAtLeast(0).toInt()
}
