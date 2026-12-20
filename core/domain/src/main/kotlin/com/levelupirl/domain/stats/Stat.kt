package com.levelupirl.domain.stats

/** Which kind of activity keeps a stat from decaying. */
enum class StatCategory { PHYSICAL, MENTAL, CREATIVE_SOCIAL }

/**
 * The six visible core stats. Each one breaks down into [SubStat]s that the
 * character sheet can expand for a detailed view.
 */
enum class Stat(val abbreviation: String, val displayName: String, val category: StatCategory) {
    STR("STR", "Strength", StatCategory.PHYSICAL),
    DEX("DEX", "Dexterity", StatCategory.PHYSICAL),
    INT("INT", "Intelligence", StatCategory.MENTAL),
    WIS("WIS", "Wisdom", StatCategory.MENTAL),
    CHA("CHA", "Charisma & Creativity", StatCategory.CREATIVE_SOCIAL),
    EQ("EQ", "Emotional Intelligence", StatCategory.CREATIVE_SOCIAL),
    ;

    val subStats: List<SubStat> get() = SubStat.entries.filter { it.parent == this }
}

/**
 * Detailed breakdown of a core stat. A core stat's value is the weighted mean
 * of its sub-stats (see [StatAggregator]).
 */
enum class SubStat(val parent: Stat, val displayName: String, val weight: Double = 1.0) {
    // STR
    UPPER_BODY(Stat.STR, "Upper body"),
    LOWER_BODY(Stat.STR, "Lower body"),
    CORE(Stat.STR, "Core"),
    MUSCULAR_ENDURANCE(Stat.STR, "Muscular endurance"),

    // DEX
    AGILITY(Stat.DEX, "Agility"),
    CARDIO(Stat.DEX, "Cardio endurance"),
    REACTION(Stat.DEX, "Reaction time"),
    BALANCE(Stat.DEX, "Balance & flexibility"),

    // INT
    SCIENCE(Stat.INT, "Science"),
    HISTORY(Stat.INT, "History"),
    GEOGRAPHY(Stat.INT, "Geography"),
    LANGUAGE(Stat.INT, "Language & literature"),
    MATH(Stat.INT, "Mathematics"),

    // WIS
    LOGIC(Stat.WIS, "Logic"),
    PATTERN_RECOGNITION(Stat.WIS, "Pattern recognition"),
    WORKING_MEMORY(Stat.WIS, "Working memory"),
    PROBLEM_SOLVING(Stat.WIS, "Problem solving"),

    // CHA
    CREATIVITY(Stat.CHA, "Creativity"),
    EXPRESSION(Stat.CHA, "Expression"),
    SOCIAL_CONFIDENCE(Stat.CHA, "Social confidence"),

    // EQ
    SELF_AWARENESS(Stat.EQ, "Self-awareness"),
    EMPATHY(Stat.EQ, "Empathy"),
    EMOTION_RECOGNITION(Stat.EQ, "Emotion recognition"),
    SELF_REGULATION(Stat.EQ, "Self-regulation"),
}

/** Combines sub-stat values into their parent core stat value. */
object StatAggregator {
    /** Missing sub-stats count as average ([StatScale.AVERAGE]). */
    fun aggregate(stat: Stat, subValues: Map<SubStat, Double>): Double {
        val subs = stat.subStats
        val totalWeight = subs.sumOf { it.weight }
        return subs.sumOf { (subValues[it] ?: StatScale.AVERAGE) * it.weight } / totalWeight
    }
}
