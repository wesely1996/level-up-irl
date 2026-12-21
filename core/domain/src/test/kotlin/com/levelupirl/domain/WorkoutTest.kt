package com.levelupirl.domain

import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.training.DoseUnit
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Exercises
import com.levelupirl.domain.training.Pattern
import com.levelupirl.domain.training.Workout
import com.levelupirl.domain.training.WorkoutFocus
import com.levelupirl.domain.training.WorkoutGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WorkoutTest {
    private val lengths = listOf(15, 20, 30, 45, 60)
    private fun scores(value: Double) = SubStat.entries.associateWith { value }

    private fun generator(equipment: Set<Equipment> = emptySet(), score: Double? = 100.0, willpower: Double = 100.0, seed: Int = 1, maxes: Map<String, Int> = emptyMap()) =
        WorkoutGenerator(equipment, score?.let { scores(it) }.orEmpty(), willpower, maxes, Random(seed))

    @Test fun workoutsOnlyUseAvailableEquipmentAndFitTheTime() {
        val rooms = Equipment.entries.map { setOf(it) } + listOf(emptySet(), Equipment.GYM, Equipment.entries.toSet(), setOf(Equipment.DUMBBELLS, Equipment.BENCH))
        for (room in rooms) for (focus in WorkoutFocus.entries) for (score in listOf(null, 80.0, 100.0, 130.0)) for (minutes in lengths) {
            val w = generator(room, score, seed = minutes).generate(focus, minutes)
            val about = "$focus $minutes min, $room, score $score: ${w.minutes} min ${w.items.map { it.exercise.id to it.sets }}"
            assertTrue(about, w.items.all { room.containsAll(it.exercise.needs) })
            assertEquals(about, w.items.size, w.items.map { it.exercise.id }.toSet().size)
            assertTrue(about, w.items.size >= 2 || w.items.single().exercise.solo)
            // An hour can be more than there are suitable exercises for; it isn't padded with more sets.
            val shortest = if (minutes == 60) 45 else minutes * 8 / 10
            assertTrue(about, w.minutes in shortest..(minutes + 1))
            assertTrue(about, w.items.all { it.amount in 1..it.exercise.dose.high })
        }
    }

    @Test fun aFullBodyWorkoutCoversEverythingWithoutEquipment() {
        val patterns = generator().generate(WorkoutFocus.FULL_BODY, 30).items.map { it.exercise.pattern }
        assertTrue("$patterns", patterns.containsAll(listOf(Pattern.SQUAT, Pattern.PUSH, Pattern.HINGE, Pattern.PULL, Pattern.CORE)))
    }

    @Test fun everyPieceOfEquipmentGetsUsed() {
        Equipment.entries.forEach { item ->
            // Dumbbell bench presses and box step-ups need two things, so give each item some company.
            val room = setOf(item, Equipment.DUMBBELLS)
            val used = (1..40).flatMap { seed ->
                WorkoutFocus.entries.flatMap { generator(room, 130.0, seed = seed).generate(it, 45).items }
            }.flatMap { it.exercise.needs }.toSet()
            assertTrue("$item is never used", item in used)
        }
    }

    @Test fun ownedEquipmentIsPreferred() {
        val gym = (1..50).map { generator(Equipment.GYM, seed = it).generate(WorkoutFocus.FULL_BODY, 45) }.flatMap { it.items }
        assertTrue(gym.count { it.exercise.needs.isNotEmpty() } > gym.size / 2)
    }

    @Test fun exercisesNeverExceedThePlayersLevel() {
        for (seed in 1..30) for (focus in WorkoutFocus.entries) {
            assertTrue(generator(Equipment.GYM, score = null, seed = seed).generate(focus, 45).items.all { it.exercise.level == 1 })
            assertTrue(generator(Equipment.GYM, score = 100.0, seed = seed).generate(focus, 45).items.all { it.exercise.level <= 2 })
        }
    }

    @Test fun willpowerAndMeasuredMaximumsSetTheAmount() {
        fun pushUps(willpower: Double, max: Int?) = (1..60).firstNotNullOf { seed ->
            generator(score = 100.0, willpower = willpower, seed = seed, maxes = max?.let { mapOf("push_up" to it) }.orEmpty())
                .generate(WorkoutFocus.UPPER_BODY, 30).items.firstOrNull { it.exercise.id == "push_up" }
        }.amount
        assertEquals(8, pushUps(70.0, 10)) // 80 % of the measured maximum
        assertEquals(10, pushUps(145.0, 10)) // 97 %
        assertTrue(pushUps(70.0, null) < pushUps(145.0, null))
    }

    @Test fun swappingKeepsThePurpose() {
        val g = generator(setOf(Equipment.DUMBBELLS))
        val w = g.generate(WorkoutFocus.UPPER_BODY, 30)
        w.items.indices.forEach { i ->
            val swapped = g.swap(w, i)
            assertNotEquals(w.items[i].exercise.id, swapped.items[i].exercise.id)
            assertEquals(w.items[i].exercise.pattern, swapped.items[i].exercise.pattern)
            assertEquals(w.items.size, swapped.items.map { it.exercise.id }.toSet().size)
        }
    }

    @Test fun onlyTickedExercisesAreLogged() {
        var w = generator().generate(WorkoutFocus.UPPER_BODY, 30)
        assertNull(w.log())
        w = w.toggle(0)
        val some = w.log()!!
        (1 until w.items.size).forEach { w = w.toggle(it) }
        assertTrue(w.finished)
        val all = w.log()!!
        assertEquals("strength_workout", all.activityId)
        assertEquals(w.minutes, all.minutes)
        assertTrue(some.minutes < all.minutes)
        assertTrue(all.gains.getValue(SubStat.UPPER_BODY) > all.gains.getValue(SubStat.CORE))
        assertFalse(SubStat.LOWER_BODY in all.gains)
    }

    @Test fun cardioIsLoggedAsWhatItWas() {
        fun activity(room: Set<Equipment>) = generator(room, score = null, seed = 3).generate(WorkoutFocus.CARDIO_AGILITY, 30).let { w ->
            w.items.indices.fold(w) { x, i -> x.toggle(i) }.log()!!.activityId
        }
        assertEquals("walking", activity(emptySet()))
        val pool = generator(setOf(Equipment.POOL), null, seed = 3).generate(WorkoutFocus.CARDIO_AGILITY, 30)
        if (pool.items.first().exercise.id == "swim") assertEquals(1, pool.items.size)
        Exercises.all.mapNotNull { it.activityId }.forEach { assertTrue(it, ActivityCatalog.find(it) != null) }
    }

    @Test fun aRunningWorkoutSurvivesARestart() {
        val w = generator(Equipment.GYM).generate(WorkoutFocus.FULL_BODY, 45).toggle(1)
        assertEquals(w, Workout.decode(w.encode()))
        assertNull(Workout.decode("FULL_BODY|unknown_exercise,3,10,0"))
        assertNull(Workout.decode("nonsense"))
    }

    @Test fun recommendsTheWeakestMeasuredSkill() {
        assertEquals(WorkoutFocus.FULL_BODY, WorkoutFocus.recommended(emptyMap()))
        assertEquals(WorkoutFocus.FULL_BODY, WorkoutFocus.recommended(scores(100.0)))
        assertEquals(WorkoutFocus.CORE_ONLY, WorkoutFocus.recommended(scores(100.0) + (SubStat.CORE to 80.0)))
        assertEquals(WorkoutFocus.FULL_BODY, WorkoutFocus.recommended(scores(100.0) + (SubStat.MATH to 60.0)))
        SubStat.entries.filter { it.parent.name in listOf("STR", "DEX") }.forEach { weak ->
            assertTrue(weak in WorkoutFocus.recommended(scores(100.0) + (weak to 70.0)).subStats)
        }
    }

    @Test fun theCatalogIsSound() {
        val all = Exercises.all
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.name }.toSet().size)
        all.forEach { e ->
            assertTrue(e.id, e.id.matches(Regex("[a-z0-9_]+")) && e.level in 1..3 && e.dose.low < e.dose.high && e.how.length > 20)
            assertEquals(e.id, e.pattern == Pattern.CARDIO, e.dose.unit == DoseUnit.MINUTES)
        }
        // Beginners without any equipment have something to swap to, for every purpose but cardio.
        Pattern.entries.filter { it != Pattern.CARDIO }.forEach { p ->
            assertTrue(p.name, Exercises.possibleWith(emptySet()).count { it.pattern == p && it.level == 1 } >= 2)
        }
        assertEquals(setOf(Equipment.BIKE), Equipment.parse(listOf("BIKE", "JETPACK")))
    }
}
