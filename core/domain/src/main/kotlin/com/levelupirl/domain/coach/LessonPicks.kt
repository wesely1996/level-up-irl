package com.levelupirl.domain.coach

import com.levelupirl.domain.stats.SubStat

/** Difficulty of a library lesson. */
enum class LessonLevel(val number: Int, val label: String) {
    BASICS(1, "Basics"),
    NEXT_STEP(2, "Next step"),
    ;

    companion object {
        fun of(number: Int): LessonLevel = entries.firstOrNull { it.number == number } ?: BASICS
    }
}

data class LessonInfo(val id: String, val subStat: SubStat, val level: LessonLevel)

/** Chooses which library lessons to put in front of the player. */
object LessonPicks {
    /** From this score on the basics are skipped. */
    private const val SKIP_BASICS = 110.0

    /**
     * One unfinished lesson per skill, for the [focus] skill first and then from the weakest up.
     * Skills with equal scores alternate between stats.
     */
    fun pick(lessons: List<LessonInfo>, scores: Map<SubStat, Double>, finished: Set<String>, focus: SubStat?, count: Int): List<LessonInfo> {
        val open = lessons.filter { it.id !in finished }.groupBy { it.subStat }
        fun score(s: SubStat) = scores[s] ?: 100.0
        return open.keys
            .sortedWith(compareBy<SubStat> { it != focus }.thenBy { score(it) }.thenBy { it.parent.subStats.indexOf(it) }.thenBy { it.ordinal })
            .take(count)
            .map { sub ->
                val byLevel = open.getValue(sub).sortedBy { it.level }
                byLevel.firstOrNull { score(sub) >= SKIP_BASICS && it.level != LessonLevel.BASICS } ?: byLevel.first()
            }
    }
}
