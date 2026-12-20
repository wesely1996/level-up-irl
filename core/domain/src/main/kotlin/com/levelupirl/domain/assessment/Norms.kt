package com.levelupirl.domain.assessment

import com.levelupirl.domain.stats.AgeBand
import com.levelupirl.domain.stats.Norm
import com.levelupirl.domain.stats.Sex

/**
 * Norm tables, version 1. Physical norms are approximations compiled from common
 * fitness-test reference tables (age- and sex-adjusted); mental norms are calibrated
 * to the bundled question difficulty. They are game approximations, not clinical
 * or medical standards, and will be refined as the question bank grows.
 */
internal object Norms {
    /** Multipliers applied to the 20–29 reference mean and SD, per age band. */
    private val strengthAge = mapOf(
        AgeBand.UNDER_20 to 1.0, AgeBand.AGE_20_29 to 1.0, AgeBand.AGE_30_39 to 0.85,
        AgeBand.AGE_40_49 to 0.7, AgeBand.AGE_50_59 to 0.55, AgeBand.AGE_60_PLUS to 0.45,
    )
    private val enduranceAge = mapOf(
        AgeBand.UNDER_20 to 1.0, AgeBand.AGE_20_29 to 1.0, AgeBand.AGE_30_39 to 0.93,
        AgeBand.AGE_40_49 to 0.85, AgeBand.AGE_50_59 to 0.76, AgeBand.AGE_60_PLUS to 0.66,
    )
    private val balanceAge = mapOf(
        AgeBand.UNDER_20 to 1.0, AgeBand.AGE_20_29 to 1.0, AgeBand.AGE_30_39 to 0.8,
        AgeBand.AGE_40_49 to 0.6, AgeBand.AGE_50_59 to 0.42, AgeBand.AGE_60_PLUS to 0.3,
    )
    private val reactionAge = mapOf(
        AgeBand.UNDER_20 to 1.0, AgeBand.AGE_20_29 to 1.0, AgeBand.AGE_30_39 to 1.03,
        AgeBand.AGE_40_49 to 1.07, AgeBand.AGE_50_59 to 1.11, AgeBand.AGE_60_PLUS to 1.17,
    )

    /** Builds an age- and sex-adjusted norm from 20–29 reference values. */
    fun physical(
        male: Pair<Double, Double>,
        female: Pair<Double, Double>,
        age: Map<AgeBand, Double>,
    ): (AgeBand, Sex) -> Norm = { band, sex ->
        val (mean, sd) = if (sex == Sex.MALE) male else female
        val f = age.getValue(band)
        Norm(mean * f, sd * f)
    }

    val strength = strengthAge
    val endurance = enduranceAge
    val balance = balanceAge

    /** Reaction time gets slower with age: the mean scales up, the SD stays. */
    fun reaction(mean: Double, sd: Double): (AgeBand, Sex) -> Norm = { band, _ ->
        Norm(mean * reactionAge.getValue(band), sd)
    }

    fun single(mean: Double, sd: Double): (AgeBand, Sex) -> Norm = { _, _ -> Norm(mean, sd) }
}
