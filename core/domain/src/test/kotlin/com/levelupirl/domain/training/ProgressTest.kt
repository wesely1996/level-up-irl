package com.levelupirl.domain.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {
    private val book = ExerciseBook.DEFAULT
    private val bench = book.find("bb_bench_press")!!
    private val squat = book.find("bb_squat")!!
    private val range = RepRange(8, 12)

    private fun past(day: Long, weight: Double, vararg reps: Int) = PastSets(day, reps.map { DoneSet("x", 0, reps = it, weightKg = weight) })

    @Test fun firstMoreRepsThenMoreWeight() {
        assertEquals(Suggestion(null, 8, Suggestion.Reason.FIRST_TIME), Progression.next(bench, range, emptyList(), 100))
        assertEquals(Suggestion(60.0, 10, Suggestion.Reason.MORE_REPS), Progression.next(bench, range, listOf(past(98, 60.0, 12, 10, 9)), 100))
        assertEquals(Suggestion(62.5, 8, Suggestion.Reason.MORE_WEIGHT), Progression.next(bench, range, listOf(past(98, 60.0, 12, 12, 12)), 100))
        assertEquals(Suggestion(65.0, 8, Suggestion.Reason.MORE_WEIGHT), Progression.next(squat, range, listOf(past(98, 60.0, 12, 12, 12)), 100))
        assertEquals(61.0, Progression.next(squat, range, listOf(past(98, 60.0, 12, 12, 12)), 100, step = 1.0).weightKg!!, 0.0)
    }

    @Test fun lessWeightAfterFailingTwiceOrALongBreak() {
        val once = listOf(past(98, 60.0, 8, 6, 6))
        assertEquals(Suggestion(60.0, 8, Suggestion.Reason.SAME), Progression.next(bench, range, once, 100))
        assertEquals(Suggestion(52.5, 8, Suggestion.Reason.LESS_WEIGHT), Progression.next(bench, range, once + past(95, 60.0, 7, 7, 7), 100))
        assertEquals(Suggestion.Reason.LONG_PAUSE, Progression.next(bench, range, listOf(past(50, 60.0, 12, 12)), 100).reason)
        // Never to nothing.
        assertTrue(Progression.next(bench, range, listOf(past(50, 2.5, 12, 12)), 100).weightKg!! > 0)
    }

    @Test fun switchingToManyRepsStartsLighter() {
        val next = Progression.next(bench, RepRange(15, 20), listOf(past(98, 100.0, 5, 5, 5)), 100)
        assertTrue("$next", next.weightKg!! in 70.0..80.0)
    }

    @Test fun bodyweightExercisesAddRepsUntilMastered() {
        val e = book.find("push_up")!!
        fun did(vararg reps: Int) = listOf(PastSets(99, reps.map { DoneSet("push_up", 0, reps = it) }))
        assertEquals(11, Progression.nextAmount(e, did(12, 10), 100))
        assertEquals(e.dose.high, Progression.nextAmount(e, did(e.dose.high, e.dose.high), 100))
        assertTrue(Progression.mastered(e, did(e.dose.high, e.dose.high)))
        assertNull(Progression.nextAmount(e, emptyList(), 100))
    }

    @Test fun oneRepMaxOnlyFromShortSets() {
        assertEquals(100.0, Progression.oneRepMax(100.0, 1)!!, 0.0)
        assertEquals(133.3, Progression.oneRepMax(100.0, 10)!!, 0.1)
        assertNull(Progression.oneRepMax(100.0, 11))
    }

    @Test fun recordsNeedSomethingToBeat() {
        val before = listOf(DoneSet("bb_squat", 0, reps = 5, weightKg = 80.0), DoneSet("plank", 0, seconds = 60))
        val now = listOf(DoneSet("bb_squat", 0, reps = 5, weightKg = 85.0), DoneSet("bb_squat", 0, reps = 5, weightKg = 200.0, warmUp = true), DoneSet("plank", 0, seconds = 60), DoneSet("push_up", 0, reps = 30))
        assertEquals(listOf(Record("bb_squat", RecordKind.WEIGHT, 85.0, 5)), Records.broken(before, now))
        val run = Records.best("steady_run", listOf(DoneSet("steady_run", 0, seconds = 1_500, meters = 5_000.0), DoneSet("steady_run", 0, seconds = 100, meters = 500.0)))
        assertEquals(listOf(RecordKind.DISTANCE, RecordKind.PACE), run.map { it.kind })
        assertEquals(5_000 / 1_500.0, run.last().value, 1e-9)
    }

    @Test fun platesAddUp() {
        assertEquals(listOf(20.0, 1.25), Plates.forWeight(62.5, 20.0, Plates.KG)!!.perSide)
        assertEquals(listOf(25.0, 25.0, 15.0), Plates.forWeight(150.0, 20.0, Plates.KG)!!.perSide)
        assertEquals(1.0, Plates.forWeight(61.0, 20.0, Plates.KG)!!.missing, 1e-9)
        assertNull(Plates.forWeight(15.0, 20.0, Plates.KG))
        assertEquals(listOf(45.0), Plates.forWeight(135.0, Plates.BAR_LB, Plates.LB)!!.perSide)
    }

    @Test fun unitsConvertBothWays() {
        assertEquals("62.5 kg", Units.METRIC.weight(62.5))
        assertEquals("135 lb", Units.IMPERIAL.weight(Units.IMPERIAL.toKg(135.0)))
        assertEquals("5.02 km", Units.METRIC.distance(5_020.0))
        assertEquals("5:30 /km", Units.METRIC.pace(5_000.0, 1_650))
        assertEquals("5 ft 11 in", Units.IMPERIAL.height(180.0))
        assertEquals(72.5, Units.parse("72,5")!!, 0.0)
        assertNull(Units.parse("NaN"))
        assertEquals("1:02:03", Units.clock(3_723))
        assertEquals(Units.IMPERIAL, Units.forCountry("us"))
    }

    @Test fun caloriesMatchTheExamplesInThePlan() {
        val man = Body(80.0, 180.0, 35, male = true)
        val woman = Body(60.0, 165.0, 30, male = false)
        val weights = WorkoutSpec(place = Place.GYM)
        fun kcal(spec: WorkoutSpec, body: Body, minutes: Int, meters: Double? = null) = Calories.active(Calories.met(spec, meters = meters, seconds = minutes * 60), body, minutes * 60)
        assertEquals(153.0, kcal(weights, man, 45), 1.0)
        assertEquals(114.0, kcal(weights, woman, 45), 1.0)
        assertEquals(303.0, kcal(weights.copy(intensity = Intensity.HARD), man, 45), 1.0)
        assertEquals(201.0, kcal(WorkoutSpec(TrainingType.HIIT, intensity = Intensity.HARD), man, 15), 1.0)
        assertEquals(334.0, kcal(WorkoutSpec(TrainingType.CARDIO, cardio = CardioKind.RUN), man, 30, 4_850.0), 1.0)
        assertEquals(150, Calories.round(152.4))
    }

    @Test fun fasterBurnsMore() {
        fun met(kind: CardioKind, kmh: Double) = Calories.met(WorkoutSpec(TrainingType.CARDIO, cardio = kind), meters = kmh * 1_000, seconds = 3_600).value
        CardioKind.entries.filter { it.hasRoute }.forEach { kind ->
            val speeds = listOf(3.0, 5.0, 7.0, 9.0, 12.0, 15.0, 20.0, 28.0).map { met(kind, it) }
            assertEquals("$kind", speeds.sorted(), speeds)
        }
        // Without a height, resting is 1 kcal per kg and hour.
        assertEquals(70.0, Calories.restingPerHour(Body(70.0, null, 30, true)), 0.0)
        // Every choice has a value above resting.
        TrainingType.entries.forEach { t -> Intensity.entries.forEach { i -> CardioKind.entries.forEach { k -> CardioFormat.entries.forEach { f -> assertTrue(Calories.met(WorkoutSpec(t, intensity = i, cardio = k, format = f)).value > 1.5) } } } }
        Sport.entries.forEach { s -> assertTrue("$s", s.met(Intensity.LIGHT).value <= s.met(Intensity.MODERATE).value && s.met(Intensity.MODERATE).value <= s.met(Intensity.HARD).value) }
    }
}
