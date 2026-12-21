package com.levelupirl.domain

import com.levelupirl.domain.coach.CoachInput
import com.levelupirl.domain.coach.LessonPrompts
import com.levelupirl.domain.coach.RuleBasedCoach
import com.levelupirl.domain.stats.StatCategory
import com.levelupirl.domain.stats.SubStat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachTest {
    private val base = CoachInput("Ari", 20, 20, SubStat.entries.associateWith { 100.0 }, emptyMap(), 0, true)

    @Test fun untestedPlayersAreSentToTheAssessment() =
        assertTrue(RuleBasedCoach.advise(base.copy(testsTaken = 0)).message.contains("Quick Start Check"))

    @Test fun decayBeatsEverythingElse() {
        val a = RuleBasedCoach.advise(base.copy(decaying = mapOf(StatCategory.MENTAL to 0)))
        assertTrue(a.message.contains("fading"))
        assertEquals(StatCategory.MENTAL, a.focus!!.parent.category)
    }

    @Test fun weakestSubStatGetsALesson() {
        val a = RuleBasedCoach.advise(base.copy(subStats = base.subStats + (SubStat.BALANCE to 82.0)))
        assertEquals(SubStat.BALANCE, a.focus)
    }

    @Test fun lessonPromptMentionsTheSkillAndLevel() {
        val p = LessonPrompts.lessonRequest(SubStat.CORE, 85.0, 0.8, "planks hurt my back")
        assertTrue(p.contains("Core") && p.contains("beginner") && p.contains("planks hurt my back"))
    }
}
