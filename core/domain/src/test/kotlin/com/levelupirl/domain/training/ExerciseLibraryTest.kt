package com.levelupirl.domain.training

import com.levelupirl.domain.activity.ActivityCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseLibraryTest {
    private val book = ExerciseBook.DEFAULT
    private val all = book.all

    @Test fun everyExerciseIsComplete() {
        assertTrue("${all.size}", all.size >= 300)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.name.lowercase() }.toSet().size)
        all.forEach { e ->
            assertTrue(e.id, e.id.matches(Regex("[a-z][a-z0-9_]*")) && !e.id.startsWith(OwnExercise.PREFIX))
            assertTrue(e.id, e.level in 1..3 && e.dose.low in 1..e.dose.high)
            assertTrue(e.id, e.worked.main.isNotEmpty() && e.worked.main.intersect(e.worked.helping).isEmpty())
            assertTrue(e.id, e.steps.size in 3..5 && e.mistakes.size in 1..3)
            (e.steps + e.mistakes + e.how).forEach { assertTrue("${e.id}: $it", it.trim() == it && it.last() in ".!?" && it.length <= 130) }
            assertEquals(e.id, e.pattern == Pattern.CARDIO, e.cardio != null)
            assertEquals(e.id, e.cardio?.format == CardioFormat.INTERVALS, e.cardio?.interval != null)
            e.activityId?.let { assertNotNull(it, ActivityCatalog.find(it)) }
        }
    }

    @Test fun easierVariantsFormLaddersThatEnd() {
        all.forEach { e ->
            val seen = mutableSetOf(e.id)
            var at = e
            while (at.easier != null) {
                val next = checkNotNull(book.easier(at)) { "${at.id}: ${at.easier}" }
                assertTrue("${at.id} -> ${next.id}", next.level <= at.level && seen.add(next.id))
                assertTrue(at in book.harder(next))
                at = next
            }
        }
        Skill.entries.forEach { s -> (s.ladder + s.support).forEach { assertNotNull("$s $it", book.find(it)) } }
    }

    @Test fun everyMuscleCanBeTrainedAndStretchedWithoutEquipment() {
        val free = book.possibleWith(emptySet())
        Muscle.entries.forEach { m ->
            assertTrue("$m", free.count { it.pattern.isStrength && m in it.worked.main && it.level == 1 } >= 1)
            assertTrue("$m", free.any { ExerciseTag.STRETCH in it.tags && m in it.worked.main })
        }
        Muscle.entries.forEach { m -> assertTrue("$m", book.possibleWith(Equipment.GYM).count { it.pattern.isStrength && m in it.worked.main } >= 4) }
    }

    @Test fun everyPieceOfEquipmentIsUseful() = Equipment.entries.forEach { item -> assertTrue("$item", all.any { item in it.needs }) }

    @Test fun ownExercisesWorkLikeBuiltInOnes() {
        val own = OwnExercise("own_1", "Garden stairs", Pattern.SQUAT, setOf(Muscle.GLUTES), unit = DoseUnit.SECONDS).toExercise()
        val more = ExerciseBook(listOf(own))
        assertEquals(own, more.find("own_1"))
        assertTrue(own in more.possibleWith(emptySet()) && own.how.isNotBlank())
    }
}
