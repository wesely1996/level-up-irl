package com.levelupirl.domain.training

import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.SubStat

/** What a finished workout was, for deciding the next one. */
data class RecentWorkout(val epochDay: Long, val type: TrainingType, val intensity: Intensity, val muscles: Set<Muscle>)

/** "Pick for me": something the player hasn't done lately, that helps the weakest skill and spares tired muscles. */
object Suggest {
    private const val TIRED_DAYS = 2
    private const val WEAK = 5.0

    /** Measured physical skill that is clearly behind the others, if there is one. */
    fun weakest(scores: Map<SubStat, Double>): SubStat? {
        val physical = scores.filterKeys { it.parent == Stat.STR || it.parent == Stat.DEX }
        val low = physical.minByOrNull { it.value } ?: return null
        return low.key.takeIf { physical.values.max() - low.value >= WEAK }
    }

    /**
     * @param base the player's last choices; place, length and equipment stay as they are where possible
     */
    fun pick(base: WorkoutSpec, scores: Map<SubStat, Double>, recent: List<RecentWorkout>, today: Long, choices: WorkoutChoices): WorkoutSpec {
        val home = base.copy(place = if (base.place == Place.GYM) Place.GYM else Place.HOME, meters = null, interval = null)
        val strength = home.copy(type = TrainingType.STRENGTH)
        val outside = base.copy(type = TrainingType.CARDIO, meters = null, interval = null, format = CardioFormat.STEADY, minutes = base.minutes.coerceIn(20, 45))
        val candidates = listOf(
            strength.copy(target = Target.FULL_BODY) to setOf(SubStat.UPPER_BODY, SubStat.LOWER_BODY, SubStat.CORE, SubStat.MUSCULAR_ENDURANCE),
            strength.copy(target = Target.UPPER_BODY) to setOf(SubStat.UPPER_BODY),
            strength.copy(target = Target.LOWER_BODY) to setOf(SubStat.LOWER_BODY),
            strength.copy(target = Target.CORE, minutes = minOf(base.minutes, 20)) to setOf(SubStat.CORE),
            home.copy(type = TrainingType.HIIT, target = Target.FULL_BODY, hiit = HiitFormat.forIntensity(base.intensity), minutes = minOf(base.minutes, 20)) to setOf(SubStat.MUSCULAR_ENDURANCE, SubStat.CARDIO),
            // Whoever isn't fit yet starts with walking.
            if (base.place == Place.GYM) {
                outside.copy(place = Place.GYM, cardio = CardioKind.BIKE)
            } else {
                outside.copy(place = Place.OUTDOORS, cardio = if ((scores[SubStat.CARDIO] ?: 0.0) >= 95) CardioKind.RUN else CardioKind.WALK)
            } to setOf(SubStat.CARDIO),
            home.copy(type = TrainingType.BALANCE, balance = BalanceKind.MIXED, minutes = minOf(base.minutes, 20)) to setOf(SubStat.BALANCE, SubStat.AGILITY, SubStat.REACTION),
            home.copy(type = TrainingType.FLEXIBILITY, flex = FlexStyle.STRETCHING, area = FlexArea.FULL_BODY, minutes = minOf(base.minutes, 15)) to setOf(SubStat.BALANCE),
        )
        val weak = weakest(scores)
        // A hard day needs two easier ones for the same muscles; yesterday's normal workout needs one.
        val tired = recent.filter { it.type != TrainingType.FLEXIBILITY && it.type != TrainingType.BALANCE }
            .filter { today - it.epochDay <= if (it.intensity == Intensity.HARD) TIRED_DAYS else TIRED_DAYS - 1 }
            .flatMap { it.muscles }.toSet()
        return candidates.maxBy { (spec, helps) ->
            var fit = 0.0
            if (weak != null && weak in helps) fit += 4.0 - 0.5 * helps.size
            if (spec.type == TrainingType.STRENGTH && spec.target == Target.FULL_BODY) fit += 1.5
            val works = if (spec.type == TrainingType.STRENGTH || spec.type == TrainingType.HIIT) spec.target.slots.flatten().toSet() else emptySet()
            if (works.isNotEmpty()) fit -= 5.0 * works.count { it in tired } / works.size
            val last = recent.filter { it.type == spec.type && (it.type != TrainingType.STRENGTH || works.intersect(it.muscles).isNotEmpty()) }.maxOfOrNull { it.epochDay }
            fit += if (last == null) 1.0 else 0.4 * (today - last).coerceIn(0, 5) - 1.0
            fit
        }.first.let { choices.fix(it) }
    }
}
