package com.levelupirl.domain

import com.levelupirl.domain.coach.LessonBlock
import com.levelupirl.domain.coach.LessonInfo
import com.levelupirl.domain.coach.LessonLevel
import com.levelupirl.domain.coach.LessonPicks
import com.levelupirl.domain.coach.LessonPrompts
import com.levelupirl.domain.coach.LessonText
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.training.Equipment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonTest {
    @Test fun readsEveryPartOfALesson() {
        val blocks = LessonText.parse(
            """
            # Title

            Hello **you**.
            ## Part
            1. One
            - Two
            **Tip:** Try it.
            - **Q:** Why?
            - **A:** Because.
            - [ ] Do it
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                LessonBlock.Title("Title"), LessonBlock.Paragraph("Hello **you**."), LessonBlock.Heading("Part"),
                LessonBlock.Item("1.", "One"), LessonBlock.Item("•", "Two"), LessonBlock.Note("Tip", "Try it."),
                LessonBlock.Question("Why?", "Because."), LessonBlock.Task("Do it"),
            ),
            blocks,
        )
    }

    @Test fun oddMarkdownFromAnAiLosesNothing() {
        val blocks = LessonText.parse("### Small heading\n* star item\n- **Q:** No answer?\n- [x] Ticked\n- **A:** Lost answer\n- **Q:** Last?")
        assertEquals(
            listOf(
                LessonBlock.Heading("Small heading"), LessonBlock.Item("•", "star item"), LessonBlock.Item("•", "No answer?"),
                LessonBlock.Task("Ticked"), LessonBlock.Item("•", "**A:** Lost answer"), LessonBlock.Item("•", "Last?"),
            ),
            blocks,
        )
    }

    private val library = SubStat.entries.flatMap { s -> LessonLevel.entries.map { LessonInfo("$s-${it.number}", s, it) } }
    private val average = SubStat.entries.associateWith { 100.0 }

    @Test fun picksTheFocusFirstThenTheWeakest() {
        val picks = LessonPicks.pick(library, average + (SubStat.MATH to 80.0) + (SubStat.CORE to 90.0), emptySet(), SubStat.BALANCE, 3)
        assertEquals(listOf("BALANCE-1", "MATH-1", "CORE-1"), picks.map { it.id })
    }

    @Test fun finishedAndTooEasyLessonsAreSkipped() {
        val scores = average + (SubStat.MATH to 80.0)
        assertEquals("MATH-2", LessonPicks.pick(library, scores, setOf("MATH-1"), null, 1).single().id)
        assertEquals("CORE-2", LessonPicks.pick(library, average + (SubStat.CORE to 120.0), emptySet(), SubStat.CORE, 1).single().id)
        assertEquals("CORE-1", LessonPicks.pick(library, average + (SubStat.CORE to 120.0), setOf("CORE-2"), SubStat.CORE, 1).single().id)
        assertTrue(LessonPicks.pick(library, average, library.map { it.id }.toSet(), null, 4).isEmpty())
    }

    @Test fun newPlayersGetAMixOfStats() {
        assertEquals(Stat.entries, LessonPicks.pick(library, average, emptySet(), null, 5).map { it.subStat.parent })
    }

    @Test fun aiLessonsKnowTheEquipmentForPhysicalSkillsOnly() {
        val room = setOf(Equipment.DUMBBELLS, Equipment.PULL_UP_BAR)
        assertTrue(LessonPrompts.lessonRequest(SubStat.UPPER_BODY, 100.0, 0.9, null, room).contains("dumbbells, pull-up bar. Only"))
        assertFalse(LessonPrompts.lessonRequest(SubStat.MATH, 100.0, 0.9, null, room).contains("dumbbells"))
        assertTrue(LessonPrompts.lessonRequest(SubStat.UPPER_BODY, 100.0, 0.9, null, room, listOf("Sandbag")).contains("pull-up bar, Sandbag. Only"))
        assertTrue(LessonPrompts.lessonRequest(SubStat.CREATIVITY, 100.0, 0.9, null, room, listOf("charcoal")).contains("a pen, a notebook, a phone, charcoal. Use"))
    }
}
