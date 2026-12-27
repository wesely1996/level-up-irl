package com.levelupirl.domain.training

import com.levelupirl.domain.stats.SubStat
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTest {
    private val book = ExerciseBook.DEFAULT
    private val t0 = 1_800_000_000_000L
    private fun at(seconds: Int) = t0 + seconds * 1_000L

    private val strength = WorkoutPlan(
        "Test", WorkoutSpec(), listOf(PlanItem("push_up", 2, 10, rest = 60), PlanItem("side_plank", 1, 20, rest = 60)),
        warmUp = listOf(PlanItem("arm_circles", amount = 30)), coolDown = listOf(PlanItem("cobra", amount = 20)),
    )
    private val steps = Timeline.steps(strength, book)

    @Test fun aWorkoutRunsStepByStep() {
        assertEquals(
            listOf(StepKind.WARM_UP, StepKind.SET, StepKind.REST, StepKind.SET, StepKind.REST, StepKind.SET, StepKind.REST, StepKind.SET, StepKind.COOL_DOWN),
            steps.map { it.kind },
        )
        var s = Session(strength, t0)
        assertEquals(30, s.left(steps[0], at(0)))
        assertEquals(5, s.left(steps[0], at(25)))
        s = s.catchUp(steps, at(31))
        assertEquals(1, s.index)
        assertNull(s.left(steps[1], at(40)))
        // Ten push-ups done, then the rest runs by itself.
        s = s.next(steps, at(60), DoneSet("push_up", 0, reps = 10))
        assertEquals(StepKind.REST, s.step(steps)!!.kind)
        assertEquals(60, s.left(steps[2], at(60)))
        s = s.addTime(15).catchUp(steps, at(130))
        assertEquals(2, s.index)
        s = s.catchUp(steps, at(136))
        assertEquals(3, s.index)
        s = s.next(steps, at(170), DoneSet("push_up", 0, reps = 9)).skip(steps, at(180))
        assertEquals(5, s.index)
        // Both sides of the plank and the cool-down run without a tap, even while the phone sleeps.
        s = s.catchUp(steps, at(400))
        assertTrue(s.isFinished)
        assertEquals(at(180 + 20 + 5 + 20 + 20), s.finishedAt)
        assertEquals(listOf(10, 9, null, null), s.done.map { it.reps })
        assertEquals(245, s.activeSeconds(at(9_999)))
    }

    @Test fun pausesDontCount() {
        val s = Session(strength, t0).pause(at(10)).catchUp(steps, at(500))
        assertEquals(0, s.index)
        assertEquals(20, s.left(steps[0], at(500)))
        val on = s.resume(at(1_000))
        assertEquals(20, on.left(steps[0], at(1_000)))
        assertEquals(15, on.activeSeconds(at(1_005)))
    }

    @Test fun aForgottenWorkoutPausesItself() {
        val s = Session(strength, t0).catchUp(steps, at(30 + 5 * 3_600))
        assertTrue(s.isPaused && s.pausedByApp)
        assertEquals(30 + 20 * 60, s.activeSeconds(at(99_999)))
        assertFalse(s.next(steps, at(20_000), DoneSet("push_up", 0, reps = 5)).pausedByApp)
    }

    @Test fun goingBackForgetsTheResult() {
        var s = Session(strength, t0).catchUp(steps, at(30)).next(steps, at(60), DoneSet("push_up", 0, reps = 10))
        s = s.back(steps, at(65))
        assertEquals(1, s.index)
        assertTrue(s.done.isEmpty())
        s = s.next(steps, at(70), DoneSet("push_up", 0, reps = 8)).skipExercise(steps, at(80))
        assertEquals("side_plank", s.step(steps)!!.exerciseId)
        assertEquals(1, s.done.size)
        assertEquals(0, Session(strength, t0).back(steps, at(5)).index)
    }

    @Test fun supersetsRestAfterBoth() {
        val plan = strength.copy(items = listOf(PlanItem("push_up", 3, 10, rest = 90, withNext = true), PlanItem("squat", 2, 10, rest = 60)), warmUp = emptyList(), coolDown = emptyList())
        assertEquals(listOf("push_up", "squat", null, "push_up", "squat", null, "push_up"), Timeline.steps(plan, book).map { it.exerciseId })
    }

    @Test fun intervalsRunByThemselves() {
        val plan = WorkoutPlan("HIIT", WorkoutSpec(TrainingType.HIIT, hiit = HiitFormat.EVEN), listOf(PlanItem("jacks", amount = 30, rest = 30), PlanItem("squat", amount = 30, rest = 30)), rounds = 2)
        val all = Timeline.steps(plan, book)
        val s = Session(plan, t0).catchUp(all, at(10_000))
        assertTrue(s.isFinished)
        assertEquals(10 + 4 * 30 + 3 * 30, s.activeSeconds(at(10_000)))
        assertEquals(4, s.done.size)
        val result = WorkoutResult.of(s, book, at(10_000))!!
        assertEquals("sports", result.activityId)
        assertTrue(result.gains.getValue(SubStat.LOWER_BODY) > 0 && result.gains.getValue(SubStat.AGILITY) > 0)
    }

    @Test fun roundsAreCountedByHand() {
        val plan = WorkoutPlan("Rounds", WorkoutSpec(TrainingType.HIIT, hiit = HiitFormat.MOST_ROUNDS), listOf(PlanItem("burpees", amount = 5), PlanItem("squat", amount = 10)), rounds = 10)
        val all = Timeline.steps(plan, book)
        val s = Session(plan, t0).roundDone(at(100)).roundDone(at(200)).catchUp(all, at(700))
        assertTrue(s.isFinished)
        assertEquals(listOf(5, 10, 5, 10), WorkoutResult.of(s, book, at(700))!!.sets.map { it.reps })
        assertNull(WorkoutResult.of(Session(plan, t0).finish(at(100)), book, at(100)))
    }

    @Test fun aRunGoesOnUntilThePlayerStops() {
        val plan = WorkoutPlan("Run", WorkoutSpec(TrainingType.CARDIO, Place.OUTDOORS, cardio = CardioKind.RUN), listOf(PlanItem("steady_run", amount = 30)))
        val all = Timeline.steps(plan, book)
        assertEquals(1_800, all.single().goalSeconds)
        val s = Session(plan, t0).catchUp(all, at(2_400))
        assertFalse(s.isFinished || s.isPaused)
        val result = WorkoutResult.of(s.withMeters(6_000.0).stop(all, at(2_400)), book, at(2_400))!!
        assertEquals(40, result.minutes)
        assertEquals("running", result.activityId)
        assertEquals(6_000.0, result.meters!!, 0.0)
        assertEquals(2_400, result.sets.single().seconds)
        // A run that was only opened by mistake doesn't count.
        assertNull(WorkoutResult.of(Session(plan, t0).stop(all, at(20)), book, at(20)))
    }

    @Test fun runWalkIntervalsAddUpToTheChosenTime() {
        val spec = WorkoutSpec(TrainingType.CARDIO, Place.OUTDOORS, cardio = CardioKind.RUN, format = CardioFormat.INTERVALS, interval = Interval(60, 120))
        val all = Timeline.steps(WorkoutPlan("5k", spec, listOf(PlanItem("run_walk", amount = 26))), book)
        assertEquals(26 * 60, all.sumOf { it.seconds!! })
        assertEquals(6, all.count { it.kind == StepKind.WORK })
        assertTrue(all.last().seconds!! >= Timeline.INTERVAL_COOL_DOWN)
    }

    @Test fun simpleModeOnlyNeedsTicks() {
        val s = Session(strength, t0, simple = true).tick(0).catchUp(steps, at(90_000))
        assertFalse(s.isPaused)
        val result = WorkoutResult.of(s, book, at(90_000))!!
        assertEquals(2, result.sets.size)
        assertTrue(result.minutes <= strength.minutes(book))
        assertNull(WorkoutResult.of(s.tick(0), book, at(90_000)))
    }

    @Test fun onlyWarmingUpIsNoWorkout() = assertNull(WorkoutResult.of(Session(strength, t0).catchUp(steps, at(31)).finish(at(40)), book, at(40)))

    @Test fun aRunningWorkoutCanBeSaved() {
        val s = Session(strength, t0).catchUp(steps, at(30)).next(steps, at(60), DoneSet("push_up", 0, reps = 10, weightKg = 2.5)).pause(at(70))
        assertEquals(s, Json.decodeFromString(Session.serializer(), Json.encodeToString(Session.serializer(), s)))
    }

    @Test fun liftedWeightCountsBothHandsAndSides() {
        assertEquals(400.0, WorkoutResult.lifted(DoneSet("db_bench_press", 0, reps = 10, weightKg = 20.0), book), 0.0)
        assertEquals(400.0, WorkoutResult.lifted(DoneSet("db_row", 0, reps = 10, weightKg = 20.0), book), 0.0)
        assertEquals(200.0, WorkoutResult.lifted(DoneSet("bb_squat", 0, reps = 10, weightKg = 20.0), book), 0.0)
        assertEquals(200.0, WorkoutResult.lifted(DoneSet("db_goblet_squat", 0, reps = 10, weightKg = 20.0), book), 0.0)
    }

    @Test fun oneMinuteIsWorthAboutTheSameAsBefore() {
        val s = Session(strength, t0).catchUp(steps, at(30)).next(steps, at(60), DoneSet("push_up", 0, reps = 10)).finish(at(1_800))
        val gains = WorkoutResult.of(s, book, at(1_800))!!.gains
        assertNotNull(gains[SubStat.UPPER_BODY])
        assertEquals(30 * 0.10, gains.values.sum(), 0.01)
    }
}
