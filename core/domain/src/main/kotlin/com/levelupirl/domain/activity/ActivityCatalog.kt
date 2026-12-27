package com.levelupirl.domain.activity

import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.stats.SubStat.*

enum class ActivityUnit(val label: String) { MINUTES("min"), REPS("reps") }

/**
 * A loggable real-life activity. [gainPerUnit] is the raw sub-stat training
 * gain per unit before daily diminishing returns (see TrainingRules).
 */
data class ActivityType(
    val id: String,
    val name: String,
    val unit: ActivityUnit,
    val xpPerUnit: Double,
    val coinsPerUnit: Double,
    val gainPerUnit: Map<SubStat, Double>,
    val defaultAmount: Int,
)

/**
 * Built-in activities. Ids are persisted: never rename or reuse one.
 * Rough calibration: 30 focused minutes ≈ 30 XP, 15 coins and +0.9 to the main sub-stat.
 */
object ActivityCatalog {
    private fun minutes(id: String, name: String, vararg gains: Pair<SubStat, Double>, default: Int = 30) =
        ActivityType(id, name, ActivityUnit.MINUTES, xpPerUnit = 1.0, coinsPerUnit = 0.5, gainPerUnit = gains.toMap(), defaultAmount = default)

    private fun reps(id: String, name: String, vararg gains: Pair<SubStat, Double>, default: Int = 20) =
        ActivityType(id, name, ActivityUnit.REPS, xpPerUnit = 0.4, coinsPerUnit = 0.2, gainPerUnit = gains.toMap(), defaultAmount = default)

    val all: List<ActivityType> = listOf(
        // Physical
        reps("push_ups", "Push-ups", UPPER_BODY to 0.04, MUSCULAR_ENDURANCE to 0.02),
        reps("squats", "Squats", LOWER_BODY to 0.04, MUSCULAR_ENDURANCE to 0.02),
        reps("sit_ups", "Sit-ups / crunches", CORE to 0.04, MUSCULAR_ENDURANCE to 0.01),
        reps("jumping_jacks", "Jumping jacks", CARDIO to 0.02, AGILITY to 0.01, default = 50),
        minutes("plank", "Plank", CORE to 0.5, MUSCULAR_ENDURANCE to 0.2, default = 3),
        minutes("strength_workout", "Strength workout", UPPER_BODY to 0.03, LOWER_BODY to 0.03, CORE to 0.02, MUSCULAR_ENDURANCE to 0.02, default = 45),
        minutes("running", "Running", CARDIO to 0.05, LOWER_BODY to 0.01),
        minutes("walking", "Walking", CARDIO to 0.025, LOWER_BODY to 0.005),
        minutes("cycling", "Cycling", CARDIO to 0.04, LOWER_BODY to 0.015),
        minutes("swimming", "Swimming", CARDIO to 0.04, UPPER_BODY to 0.01, MUSCULAR_ENDURANCE to 0.01),
        minutes("rowing", "Rowing", CARDIO to 0.04, UPPER_BODY to 0.01, MUSCULAR_ENDURANCE to 0.01, default = 20),
        minutes("yoga", "Yoga / stretching", BALANCE to 0.05, CORE to 0.01),
        minutes("sports", "Sports / dance", AGILITY to 0.04, CARDIO to 0.02, REACTION to 0.01, default = 60),
        minutes("gardening", "Gardening", MUSCULAR_ENDURANCE to 0.015, CARDIO to 0.01, BALANCE to 0.005),
        // Mental
        minutes("reading", "Reading", LANGUAGE to 0.03),
        minutes("study_science", "Study: science", SCIENCE to 0.03),
        minutes("study_math", "Study: math", MATH to 0.03, LOGIC to 0.01),
        minutes("study_history", "Study: history", HISTORY to 0.03),
        minutes("study_geography", "Study: geography", GEOGRAPHY to 0.03),
        minutes("language_learning", "Language learning", LANGUAGE to 0.03, WORKING_MEMORY to 0.005),
        minutes("puzzles", "Puzzles / chess", LOGIC to 0.02, PATTERN_RECOGNITION to 0.02, PROBLEM_SOLVING to 0.01),
        minutes("coding", "Coding", PROBLEM_SOLVING to 0.03, LOGIC to 0.02),
        minutes("memory_training", "Memory training", WORKING_MEMORY to 0.04, default = 15),
        // Creative & social
        minutes("drawing", "Drawing / painting", CREATIVITY to 0.03, EXPRESSION to 0.02),
        minutes("crafts", "Crafts / making things", CREATIVITY to 0.03, PROBLEM_SOLVING to 0.01, default = 45),
        minutes("cooking", "Cooking / baking", CREATIVITY to 0.02, PROBLEM_SOLVING to 0.005, default = 45),
        minutes("music", "Music practice", CREATIVITY to 0.02, EXPRESSION to 0.03),
        minutes("writing", "Creative writing", CREATIVITY to 0.03, EXPRESSION to 0.02, LANGUAGE to 0.005),
        minutes("socializing", "Quality time with people", SOCIAL_CONFIDENCE to 0.04, default = 60),
        minutes("public_speaking", "Public speaking", SOCIAL_CONFIDENCE to 0.05, EXPRESSION to 0.02, default = 15),
        minutes("journaling", "Journaling", EXPRESSION to 0.03, LANGUAGE to 0.005, default = 15),
        minutes("helping", "Helping / volunteering", SOCIAL_CONFIDENCE to 0.03, default = 60),
    )

    private val byId = all.associateBy { it.id }

    fun find(id: String): ActivityType? = byId[id]
}
