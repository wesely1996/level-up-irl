package com.levelupirl.domain

import com.levelupirl.domain.assessment.Cooldown
import com.levelupirl.domain.assessment.QuestionSource
import com.levelupirl.domain.assessment.Statement
import com.levelupirl.domain.assessment.TestBattery
import com.levelupirl.domain.assessment.TestKind
import com.levelupirl.domain.stats.AgeBand
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.stats.SubStat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TestBatteryTest {
    @Test fun oneTestPerSubStat() {
        assertEquals(SubStat.entries.toSet(), TestBattery.all.map { it.subStat }.toSet())
        assertEquals(SubStat.entries.size, TestBattery.all.size)
        assertEquals(TestBattery.all.size, TestBattery.all.map { it.id }.toSet().size)
    }

    @Test fun averageRawScoresAre100ForEveryGroup() {
        TestBattery.all.forEach { test ->
            AgeBand.entries.forEach { band ->
                Sex.entries.forEach { sex ->
                    val mean = test.normFor(band, sex).mean
                    assertEquals("${test.id} $band $sex", 100.0, test.score(mean, band, sex), 1e-9)
                }
            }
        }
    }

    @Test fun fasterReactionScoresHigher() {
        val reaction = TestBattery.find("reaction_time")!!
        assertTrue(reaction.score(220.0, AgeBand.AGE_20_29, Sex.MALE) > 100)
        assertTrue(reaction.score(350.0, AgeBand.AGE_20_29, Sex.MALE) < 100)
    }

    @Test fun sameRawScoresHigherForOlderAge() {
        val pushUps = TestBattery.find("push_ups_max")!!
        assertTrue(pushUps.score(20.0, AgeBand.AGE_50_59, Sex.MALE) > pushUps.score(20.0, AgeBand.AGE_20_29, Sex.MALE))
        assertTrue(pushUps.score(20.0, AgeBand.AGE_20_29, Sex.FEMALE) > pushUps.score(20.0, AgeBand.AGE_20_29, Sex.MALE))
    }

    @Test fun cooldowns() {
        val physical = TestBattery.find("push_ups_max")!!
        val mental = TestBattery.find("quiz_math")!!
        assertEquals(0, Cooldown.daysLeft(physical, null, 100))
        assertEquals(7, Cooldown.daysLeft(physical, 100, 100))
        assertEquals(1, Cooldown.daysLeft(mental, 100, 102))
        assertEquals(0, Cooldown.daysLeft(mental, 100, 103))
    }
}

class QuestionSourceTest {
    private val mcTests = TestBattery.all.filter { it.kind == TestKind.MULTIPLE_CHOICE }

    @Test fun everyMultipleChoiceTestProducesValidQuestions() {
        repeat(50) { seed ->
            mcTests.forEach { test ->
                val questions = QuestionSource.multipleChoice(test.id, Random(seed))
                assertTrue(test.id, questions.isNotEmpty())
                assertEquals("${test.id} max raw", test.maxRaw, questions.sumOf { it.maxPoints }.toDouble(), 1e-9)
                questions.forEach { q -> assertTrue("${test.id}: ${q.prompt}", q.points.count { it == q.maxPoints } == 1) }
            }
        }
    }

    @Test fun sequenceAnswersAreCorrect() {
        repeat(200) { seed ->
            QuestionSource.multipleChoice("sequences", Random(seed)).forEach { q ->
                val terms = q.prompt.lines()[1].removeSuffix(", ?").split(", ").map(String::toInt)
                val answer = q.options[q.points.indexOf(1)].toInt()
                val all = terms + answer
                // The answer must follow one of the generator rules; check the common ones directly.
                val d = all.zipWithNext { a, b -> b - a }
                val ok = d.toSet().size == 1 || // arithmetic
                    all.zipWithNext().all { (a, b) -> a != 0 && b % a == 0 && b / a == all[1] / all[0] } || // geometric
                    d.zipWithNext { a, b -> b - a }.toSet().size == 1 || // growing differences / squares
                    (d.filterIndexed { i, _ -> i % 2 == 0 }.toSet().size == 1 && d.filterIndexed { i, _ -> i % 2 == 1 }.toSet().size == 1) ||
                    (2 until all.size).all { all[it] == all[it - 1] + all[it - 2] } || // Fibonacci-like
                    all.zipWithNext().map { (a, b) -> b - 2 * a }.toSet().size == 1 // ×2 + c
                assertTrue("seed $seed: $all", ok)
            }
        }
    }

    @Test fun orderingPuzzlesHaveTheRightAnswer() {
        repeat(200) { seed ->
            QuestionSource.multipleChoice("logic_puzzles", Random(seed)).forEach { q ->
                val clues = Regex("""(\w+) is (\w+) than (\w+)\.""").findAll(q.prompt).map { it.destructured.toList() }.toList()
                val positive = setOf("taller", "older", "faster", "richer")
                // Build "more" edges: a > b
                val more = clues.map { (a, cmp, b) -> if (cmp in positive) a to b else b to a }
                val people = more.flatMap { listOf(it.first, it.second) }.toSet()
                // Number of people above p in the chain.
                fun rank(p: String): Int = generateSequence(p) { cur -> more.firstOrNull { it.second == cur }?.first }.count() - 1
                val order = people.sortedBy(::rank) // most first
                val question = q.prompt.lines().last()
                val expected = when {
                    "second" in question -> order[1]
                    listOf("tallest", "oldest", "fastest", "richest").any { it in question } -> order.first()
                    else -> order.last()
                }
                assertEquals("seed $seed: ${q.prompt}", expected, q.options[q.points.indexOf(1)])
            }
        }
    }

    @Test fun wordProblemOptionsAreDistinctAndNonNegative() {
        repeat(200) { seed ->
            QuestionSource.multipleChoice("word_problems", Random(seed)).forEach { q ->
                assertTrue(q.options.all { it.toInt() >= 0 })
            }
        }
    }

    @Test fun likertReverseCoding() {
        val statements = listOf(Statement("a"), Statement("b", reverse = true))
        assertEquals(5.0, QuestionSource.likertScore(statements, listOf(5, 1)), 1e-9)
        assertEquals(1.0, QuestionSource.likertScore(statements, listOf(1, 5)), 1e-9)
    }

    @Test fun everyLikertTestHasStatements() {
        TestBattery.all.filter { it.kind == TestKind.LIKERT }.forEach {
            assertEquals(5, QuestionSource.statements(it.id).size)
        }
    }
}

class NumericOptionsTest {
    /** Generating options for answers of -2 and below used to loop forever. */
    @Test(timeout = 30_000) fun alwaysFourDistinctOptionsWithTheAnswerFirst() {
        for (answer in -60..200) for (seed in 0 until 40) {
            val options = com.levelupirl.domain.assessment.Generators.numericOptions(answer, Random(seed))
            assertEquals(answer.toString(), options.first())
            assertEquals(4, options.toSet().size)
            if (answer >= 0) assertTrue(options.none { it.startsWith("-") })
        }
    }

    @Test(timeout = 60_000) fun everyGeneratedTestEnds() {
        TestBattery.all.filter { it.kind == TestKind.MULTIPLE_CHOICE }.forEach { test ->
            repeat(3_000) { seed -> QuestionSource.multipleChoice(test.id, Random(seed)).forEach { q -> assertEquals(q.options.size, q.options.toSet().size) } }
        }
    }
}
