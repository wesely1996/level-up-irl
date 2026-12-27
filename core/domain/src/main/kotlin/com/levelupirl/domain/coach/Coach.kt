package com.levelupirl.domain.coach

import com.levelupirl.domain.home.HomeThings
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatCategory
import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.training.Equipment

/** What the rule-based coach knows about the player. */
data class CoachInput(
    val name: String,
    val testsTaken: Int,
    val totalTests: Int,
    val subStats: Map<SubStat, Double>,
    val decaying: Map<StatCategory, Int>,
    val bestStreak: Int,
    val hasGoals: Boolean,
)

/** One piece of advice, optionally pointing at a sub-stat to study. */
data class Advice(val message: String, val focus: SubStat? = null)

/**
 * Tier-0 coach: no AI, always available, fully offline. Picks the single most
 * useful thing to say, in priority order.
 */
object RuleBasedCoach {
    fun advise(input: CoachInput): Advice {
        val weakest = input.subStats.minByOrNull { it.value }?.key
        return when {
            input.testsTaken == 0 ->
                Advice("Hoo! Welcome, ${input.name}. Let's find your starting line first: take the Quick Start Check. You can rest between tests.")
            input.decaying.any { it.value == 0 } -> {
                val c = input.decaying.entries.first { it.value == 0 }.key
                Advice("Your ${labels(c)} stats are fading. Even 15 minutes of training today stops it.", firstSubStatOf(c))
            }
            input.decaying.isNotEmpty() -> {
                val c = input.decaying.keys.first()
                Advice("Your ${labels(c)} stats start fading tomorrow. A short session today keeps them sharp.", firstSubStatOf(c))
            }
            input.testsTaken < input.totalTests ->
                Advice("You've finished ${input.testsTaken} of ${input.totalTests} tests. Finishing the rest makes your goals and quests fit you better.")
            weakest != null && (input.subStats[weakest] ?: 100.0) < 100 ->
                Advice("Your ${weakest.displayName} (${weakest.parent.abbreviation}) has the most room to grow. Want a lesson on it?", weakest)
            input.bestStreak >= 7 ->
                Advice("A ${input.bestStreak}-day streak! Consistency is the real superpower. Ready for a harder goal?")
            else -> Advice("Steady progress, ${input.name}. Pick a lesson to learn something new today.", weakest)
        }
    }

    private fun labels(c: StatCategory) = Stat.entries.filter { it.category == c }.joinToString("/") { it.abbreviation }

    private fun firstSubStatOf(c: StatCategory): SubStat = SubStat.entries.first { it.parent.category == c }
}

/** Prompts for AI-generated lessons (tiers 1 and 2). */
object LessonPrompts {
    val system = """
        You are the Book Nook Coach, a kind and wise owl in a cozy pixel-art self-improvement game.
        You write short, practical lessons that help a real person improve a real-life skill.
        Write in plain, warm, encouraging English. Be accurate and evidence-based; never invent facts or statistics.
        For physical topics, include a brief safety note and good-form cues; never suggest anything dangerous.
        Format the lesson as Markdown: a "# Title", 3 to 4 "## " sections with short paragraphs, "- " bullet lists or
        "1. " numbered steps, using **bold** but no italics, tables, links or images. Explain why something works, not only what to do,
        and give concrete examples and numbers. Include one line starting with "**Tip:** " and, for physical topics, one
        starting with "**Safety:** ". Then a "## Check yourself" section with 2 questions, each written as a line
        "- **Q:** question" followed by a line "- **A:** answer". Finish with a "## Practice" section containing exactly
        3 "- [ ] " checklist items the reader can do this week.
        Keep it between 400 and 600 words. Output only the lesson.
    """.trimIndent()

    /**
     * @param score the player's current sub-stat score on the 100 scale
     * @param intensity hidden-willpower task intensity (0.80–0.97), used to pitch the difficulty
     * @param equipment what the player can train with; only mentioned for physical skills
     * @param things what else the player has at home for this skill
     */
    fun lessonRequest(subStat: SubStat, score: Double, intensity: Double, wish: String?, equipment: Set<Equipment> = emptySet(), things: List<String> = emptyList()): String {
        val level = when {
            score < 90 -> "a beginner"
            score < 110 -> "someone around average"
            score < 125 -> "someone above average"
            else -> "an advanced learner"
        }
        val push = if (intensity >= 0.9) "Make the practice challenging." else "Keep the practice approachable so they can succeed and build momentum."
        return buildString {
            append("Write a lesson to improve ${subStat.displayName} (part of ${subStat.parent.displayName}) for $level ")
            append("(their score is ${score.toInt()}, where 100 is the average adult). $push")
            if (subStat.parent.category == StatCategory.PHYSICAL) {
                append("\nAvailable equipment: a floor, a wall, a sturdy chair, stairs and a backpack")
                equipment.forEach { append(", ").append(it.displayName.lowercase()) }
                things.forEach { append(", ").append(it) }
                append(". Only use exercises that work with this equipment.")
            } else {
                append("\nAt home they have: ").append((HomeThings.ALWAYS + things).joinToString(", "))
                append(". Use these things in the practice where they help, and don't ask for others they would have to buy.")
            }
            if (!wish.isNullOrBlank()) append("\nThey asked specifically about: ${wish.take(200)}")
        }
    }
}
