package com.levelupirl.app.training

import androidx.test.core.app.ApplicationProvider
import com.levelupirl.app.TestLevelUpApp
import com.levelupirl.app.sound.Sound
import com.levelupirl.data.db.AwardEntity
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.training.CardioFormat
import com.levelupirl.domain.training.CardioKind
import com.levelupirl.domain.training.DoneSet
import com.levelupirl.domain.training.HiitFormat
import com.levelupirl.domain.training.PlanItem
import com.levelupirl.domain.training.Place
import com.levelupirl.domain.training.RoutePoint
import com.levelupirl.domain.training.StepKind
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.Units
import com.levelupirl.domain.training.WorkoutPlan
import com.levelupirl.domain.training.WorkoutSpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestLevelUpApp::class)
class WorkoutPlayerTest {
    private val app = ApplicationProvider.getApplicationContext<TestLevelUpApp>()
    private val clock = app.clock
    private val container = app.container
    private val player = container.player
    private val workouts = container.workouts
    private val session get() = player.running.value!!.session
    private val step get() = player.running.value!!.step!!

    private val strength = WorkoutPlan(
        "Test", WorkoutSpec(TrainingType.STRENGTH), listOf(PlanItem("db_goblet_squat", sets = 2, amount = 10, rest = 60, weightKg = 12.0), PlanItem("plank", sets = 1, amount = 30, rest = 0)),
    )
    private val run = WorkoutSpec(TrainingType.CARDIO, place = Place.OUTDOORS, cardio = CardioKind.RUN, format = CardioFormat.STEADY, minutes = 20)

    @Before fun setUp() = runBlocking {
        clock.set(1_800_000_000_000)
        container.settings.update { it.withUnits(Units.METRIC).copy(spokenCues = true) }
        container.repository.createProfile("Robin", 1990, Sex.MALE, AvatarConfig(), 180.0, 80.0)
    }

    /** Lets the database and the main thread finish what they are doing. */
    private fun waitUntil(what: String, done: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(10)
        }
        error("Never happened: $what")
    }

    private fun start(plan: WorkoutPlan, gps: Boolean = false) = runBlocking { player.start(plan, gps) }
    private fun set(reps: Int, kg: Double? = null) = DoneSet(step.exerciseId!!, step.item, reps = reps, weightKg = kg)

    private fun pass(seconds: Int) = repeat(seconds) {
        clock.add(1)
        player.tick()
    }

    private fun finished(): Long? {
        waitUntil("finished") { player.finished.value != null }
        return player.finished.value!!.id
    }

    @Test fun setsRestsAndHoldsUntilTheSummary() = runBlocking {
        start(strength)
        assertEquals(StepKind.SET, step.kind)
        clock.add(40)
        player.next(session.index, set(10, 12.0))
        assertEquals(StepKind.REST, step.kind)
        assertEquals(60, session.left(step, clock.nowMillis()))
        pass(60)
        assertEquals("The rest ends by itself", 1, step.set)
        clock.add(35)
        player.next(session.index, set(8, 12.0))
        assertTrue("After the last set comes a rest or the next exercise", step.kind == StepKind.REST || step.item == 1)
        if (step.kind == StepKind.REST) player.skip(session.index)
        // A short "get ready" may come before the hold.
        while (step.kind == StepKind.REST) pass(1)
        assertEquals("plank", step.exerciseId)
        pass(29)
        assertNull(player.finished.value)
        pass(2)
        val id = finished()!!
        assertNull(player.running.value)
        val saved = workouts.workout(id).first()!!
        assertEquals(TrainingType.STRENGTH.name, saved.type)
        assertEquals(12.0 * 18, saved.liftedKg, 0.01)
        assertTrue(saved.kcal!! > 0)
        assertEquals(listOf(10, 8, null), workouts.sets(id).first().map { it.reps })
        assertEquals(30, workouts.sets(id).first().last().seconds)
        assertEquals(AwardEntity.SOURCE_ACTIVITY, workouts.reward(id)!!.source)
        assertNull("Nothing is left to continue", workouts.session())
        assertEquals(Sound.LEVEL_UP, app.cues.played.last())
        assertTrue(app.cues.said.contains("10 seconds left"))
    }

    /** The timer moved on right before the tap: the tap was meant for the step before. */
    @Test fun aLateTapDoesNothing() {
        start(strength)
        player.next(session.index, set(10))
        val rest = session.index
        clock.add(60) // the rest is over, but the screen still shows it
        player.skip(rest)
        assertEquals(rest + 1, session.index)
        assertEquals(StepKind.SET, step.kind)
        player.skip(rest)
        assertEquals(rest + 1, session.index)
    }

    @Test fun pauseStopsEverything() {
        start(strength)
        player.next(session.index, set(10))
        clock.add(20)
        player.togglePause()
        clock.add(500)
        player.tick()
        assertEquals(40, session.left(step, clock.nowMillis()))
        player.togglePause()
        assertEquals(40, session.left(step, clock.nowMillis()))
        assertEquals(20, session.activeSeconds(clock.nowMillis()))
        player.addTime(session.index, 15)
        assertEquals(55, session.left(step, clock.nowMillis()))
    }

    @Test fun finishingEarlyKeepsWhatWasDoneAndOnlyOnce() = runBlocking {
        start(strength)
        clock.add(400)
        player.next(session.index, set(10, 12.0))
        player.finish()
        player.finish()
        val id = finished()!!
        waitUntil("idle") { player.running.value == null }
        assertEquals(listOf(id), workouts.history.first().map { it.id })
        assertEquals(1, container.repository.todaysAwards().first().size)
        assertEquals(1, workouts.sets(id).first().size)
    }

    @Test fun nothingDoneMeansNothingSaved() = runBlocking {
        start(strength)
        clock.add(90)
        player.finish()
        assertNull(finished())
        assertTrue(workouts.history.first().isEmpty())
        assertTrue(container.repository.todaysAwards().first().isEmpty())
    }

    @Test fun discardForgetsTheWorkout() = runBlocking {
        start(strength)
        player.next(session.index, set(10))
        player.discard()
        waitUntil("discarded") { player.running.value == null }
        assertNull(workouts.session())
        assertNull(player.finished.value)
    }

    /** Android closed the app; another player with the same database takes over. */
    @Test fun goesOnAfterTheAppWasClosed() = runBlocking {
        start(strength)
        clock.add(30)
        player.next(session.index, set(9, 14.0))
        waitUntil("saved") { runBlocking { workouts.session()?.done?.size == 1 } }
        val cues = com.levelupirl.app.TestCues()
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate)
        val second = WorkoutPlayer(workouts, container.settings, clock, scope, cues, app.gps, {}, {})
        clock.add(75)
        second.restore()
        val restored = second.running.value!!
        assertEquals(1, restored.step!!.set)
        assertEquals(14.0, restored.session.done.single().weightKg!!, 0.0)
        assertEquals("The set started when the rest was over", 15, restored.session.elapsed(clock.nowMillis()))
        assertTrue("No sounds for the past", cues.played.isEmpty())
        second.finish()
        waitUntil("second saved") { second.finished.value != null }
        assertEquals(1, workouts.history.first().size)
    }

    @Test fun intervalsRunByThemselves() = runBlocking {
        val spec = WorkoutSpec(TrainingType.HIIT, hiit = HiitFormat.TABATA)
        start(WorkoutPlan("Tabata", spec, listOf(PlanItem("jacks", amount = 20), PlanItem("squat", amount = 20)), rounds = 2))
        val kinds = mutableListOf<StepKind>()
        while (player.finished.value == null && player.running.value?.step != null) {
            if (kinds.lastOrNull() != step.kind) kinds += step.kind
            pass(1)
            shadowOf(Looper.getMainLooper()).idle()
            check(kinds.size < 50)
        }
        val id = finished()!!
        assertEquals(4, kinds.count { it == StepKind.WORK })
        assertEquals(4, workouts.sets(id).first().size)
        assertTrue(app.cues.played.count { it == Sound.TICK } >= 3 * 4)
    }

    @Test fun roundsAreCounted() = runBlocking {
        val spec = WorkoutSpec(TrainingType.HIIT, hiit = HiitFormat.MOST_ROUNDS, minutes = 10)
        start(WorkoutPlan("Rounds", spec, listOf(PlanItem("squat", amount = 10), PlanItem("push_up", amount = 5)), rounds = 10))
        while (step.kind != StepKind.ROUNDS) player.skip(session.index)
        clock.add(200)
        player.roundDone()
        clock.add(200)
        player.roundDone()
        player.finish()
        val sets = workouts.sets(finished()!!).first()
        assertEquals(4, sets.size)
        assertEquals(20, sets.filter { it.exerciseId == "squat" }.sumOf { it.reps!! })
    }

    /** Sends one position a second, [speed] meters per second to the north. */
    private fun move(seconds: Int, speed: Double, accuracy: Float = 5f) = repeat(seconds) {
        clock.add(1)
        north += speed / 111_195
        app.gps.listener!!(RoutePoint(clock.nowMillis(), north, 10.0, accuracy))
        player.tick()
    }
    private var north = 50.0

    private fun startRun(plan: WorkoutPlan = runBlocking { workouts.build(run) }) {
        start(plan, gps = true)
        while (step.kind != StepKind.CARDIO) player.skipExercise(session.index)
    }

    @Test fun gpsMeasuresPausesAndSaves() = runBlocking {
        startRun()
        val before = session.activeSeconds(clock.nowMillis())
        move(400, 3.0)
        assertEquals(1_200.0, session.meters!!, 40.0)
        assertEquals(1, player.running.value!!.route!!.splits.size)
        assertTrue(app.cues.said.any { it.startsWith("1 kilometer") })

        move(60, 0.0) // a red light
        assertTrue(session.isPaused && session.pausedByApp)
        assertNotNull("GPS has to notice when it goes on", app.gps.listener)
        assertEquals(400.0, (session.activeSeconds(clock.nowMillis()) - before).toDouble(), 12.0)
        move(20, 3.0)
        assertFalse(session.isPaused)

        // Paused by hand: the way in between doesn't count.
        val meters = session.meters!!
        player.togglePause()
        assertNull(app.gps.listener)
        north += 0.01
        clock.add(300)
        player.togglePause()
        move(10, 3.0)
        assertEquals(meters + 30, session.meters!!, 15.0)

        player.finish()
        val id = finished()!!
        assertNull(app.gps.listener)
        val saved = workouts.workout(id).first()!!
        assertEquals(meters + 30, saved.meters!!, 15.0)
        assertEquals(1, saved.splits.split(',').size)
        assertTrue(workouts.routeFlow(id).first().size > 400)
        assertTrue(workouts.runningPoints().isEmpty())
        assertEquals("running", workouts.reward(id)!!.label)
    }

    /** In a tunnel nobody knows whether the player stands still. */
    @Test fun aBadSignalDoesNotPause() {
        startRun()
        move(60, 3.0)
        move(60, 0.0, accuracy = 80f)
        assertFalse(session.isPaused)
        assertFalse(player.signalLost(clock.nowMillis()))
        clock.add(10)
        assertTrue(player.signalLost(clock.nowMillis()))
    }

    @Test fun goalIsAnnouncedOnce() {
        startRun(runBlocking { workouts.build(run.copy(meters = 1_000)) })
        move(420, 3.0)
        assertEquals(1, app.cues.said.count { it.endsWith("done") && "kilometer" in it })
    }

    @Test fun routesSurviveAClosedApp() = runBlocking {
        startRun()
        move(100, 3.0)
        waitUntil("points saved") { runBlocking { workouts.runningPoints().size >= 100 } }
        val second = WorkoutPlayer(workouts, container.settings, clock, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), com.levelupirl.app.TestCues(), app.gps, {}, {})
        second.restore()
        assertEquals(300.0, second.running.value!!.session.meters!!, 15.0)
    }
}
