package com.levelupirl.data

import com.levelupirl.data.coach.LessonLibrary
import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.assessment.TestBattery
import com.levelupirl.domain.coach.LessonBlock
import com.levelupirl.domain.coach.LessonLevel
import com.levelupirl.domain.coach.LessonText
import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.stats.subStatOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the published lessons in `content/lessons`. */
class LessonContentTest {
    private val folder = File("../../content/lessons")
    private val lessons = LessonLibrary.parseManifest(File(folder, "manifest.json").readText())
    private fun text(file: String) = File(folder, file).readText()

    @Test fun theManifestMatchesTheFiles() {
        assertEquals(folder.listFiles { f -> f.extension == "md" }!!.map { it.name }.toSet(), lessons.map { it.file }.toSet())
        assertEquals(lessons.size, lessons.map { it.id }.toSet().size)
        lessons.forEach { l ->
            assertEquals("${l.id}: run tools/lessons/build_manifest.py", LessonLibrary.sha256(text(l.file)), l.sha256)
            assertEquals(l.id, LessonBlock.Title(l.title), LessonText.parse(text(l.file)).first())
            assertTrue(l.id, l.summary.length in 20..70 && l.minutes in 1..5)
        }
    }

    @Test fun everySkillHasBasicsAndANextStep() {
        SubStat.entries.forEach { sub ->
            val levels = lessons.filter { subStatOrNull(it.subStat) == sub }.map { it.level }.toSet()
            assertEquals(sub.name, LessonLevel.entries.toSet(), levels)
        }
    }

    @Test fun everyLessonHasTheSameShape() = lessons.forEach { l ->
        val raw = text(l.file)
        val blocks = LessonText.parse(raw)
        val words = raw.split(Regex("\\s+")).size
        assertTrue("${l.id}: $words words", words in 300..550)
        assertEquals(l.id, 1, blocks.count { it is LessonBlock.Title })
        assertEquals(l.id, 3, blocks.count { it is LessonBlock.Task })
        assertTrue(l.id, blocks.count { it is LessonBlock.Question } in 2..3)
        assertTrue(l.id, blocks.any { it is LessonBlock.Note && it.label == "Tip" })
        assertTrue(l.id, blocks.takeLast(3).all { it is LessonBlock.Task })
        // Only what every released version can show: no single stars, links, tables or small headings.
        val plain = raw.replace("**", "")
        assertFalse(l.id, plain.contains('*') || plain.contains("](") || plain.contains('|') || plain.contains("###"))
        assertEquals("${l.id}: unclosed bold", 0, Regex("\\*\\*").findAll(raw).count() % 2)
        assertTrue(l.id, raw.lines().none { it.split("**").size % 2 == 0 })
    }

    @Test fun strengthAndMovementLessonsMentionSafety() = lessons
        .filter { it.id.startsWith("str-") || it.id.startsWith("dex-") && it.id != "dex-see-it-sooner" }
        .forEach { l -> assertTrue(l.id, LessonText.parse(text(l.file)).any { it is LessonBlock.Note && it.label == "Safety" }) }

    /** "Log" and "retake" tasks must name things exactly as the app does. */
    @Test fun practiceNamesExistInTheApp() {
        val names = ActivityCatalog.all.map { it.name } + TestBattery.all.map { it.name }
        lessons.forEach { l ->
            LessonText.tasks(text(l.file)).filter { Regex("""\b(log|retake)\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) }.forEach { task ->
                val from = Regex("""\b(log|retake)\b""", RegexOption.IGNORE_CASE).find(task)!!.range.first
                Regex("\"([^\"]+)\"").findAll(task.substring(from)).forEach { m -> assertTrue("${l.id}: ${m.groupValues[1]}", m.groupValues[1] in names) }
            }
        }
    }
}
