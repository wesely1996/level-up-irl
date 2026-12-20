package com.levelupirl.domain.stats

/**
 * IQ-style normalized scale: 100 is the average adult, every 15 points is one
 * standard deviation. There is no upper limit, and the floor is [MIN].
 */
object StatScale {
    const val AVERAGE = 100.0
    const val POINTS_PER_SD = 15.0
    const val MIN = 1.0

    fun normalize(raw: Double, norm: Norm): Double {
        val z = (raw - norm.mean) / norm.standardDeviation
        return (AVERAGE + POINTS_PER_SD * z).coerceAtLeast(MIN)
    }

    /** Inverse of [normalize]: the raw result that corresponds to a stat value. */
    fun rawFor(stat: Double, norm: Norm): Double =
        norm.mean + (stat - AVERAGE) / POINTS_PER_SD * norm.standardDeviation
}

/** Population mean/SD for one test, for a given demographic group. */
data class Norm(val mean: Double, val standardDeviation: Double) {
    init {
        require(standardDeviation > 0) { "standardDeviation must be positive" }
    }
}

enum class Sex { MALE, FEMALE }

/** Age bands used by physical norm tables. */
enum class AgeBand(val range: IntRange) {
    UNDER_20(0..19),
    AGE_20_29(20..29),
    AGE_30_39(30..39),
    AGE_40_49(40..49),
    AGE_50_59(50..59),
    AGE_60_PLUS(60..200),
    ;

    companion object {
        fun of(age: Int): AgeBand = entries.first { age in it.range }
    }
}

/** Physical tests are normed by age and sex; mental tests use a single adult norm. */
data class NormGroup(val ageBand: AgeBand, val sex: Sex)
