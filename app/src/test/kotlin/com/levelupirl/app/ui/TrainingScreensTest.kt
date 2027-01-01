package com.levelupirl.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.levelupirl.app.TestLevelUpApp
import com.levelupirl.app.ui.training.BodyScreen
import com.levelupirl.app.ui.training.ExerciseScreen
import com.levelupirl.app.ui.training.HistoryScreen
import com.levelupirl.app.ui.training.ItemEditor
import com.levelupirl.app.ui.training.LibraryScreen
import com.levelupirl.app.ui.training.NewWorkoutScreen
import com.levelupirl.app.ui.training.OwnExerciseScreen
import com.levelupirl.app.ui.training.PlayerMenu
import com.levelupirl.app.ui.training.PlayerScreen
import com.levelupirl.app.ui.training.PreviewScreen
import com.levelupirl.app.ui.training.ProgramScreen
import com.levelupirl.app.ui.training.ProgramsScreen
import com.levelupirl.app.ui.training.RoutinesScreen
import com.levelupirl.app.ui.training.SafetyQuestions
import com.levelupirl.app.ui.training.StatisticsScreen
import com.levelupirl.app.ui.training.SummaryScreen
import com.levelupirl.app.ui.training.TrainingHall
import com.levelupirl.app.ui.training.TrainingLinks
import com.levelupirl.data.db.WorkoutEntity
import com.levelupirl.designsystem.BodyMapArt
import com.levelupirl.designsystem.LocalBodySex
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.training.CardioFormat
import com.levelupirl.domain.training.CardioKind
import com.levelupirl.domain.training.DoneSet
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Exercise
import com.levelupirl.domain.training.ExerciseBook
import com.levelupirl.domain.training.HiitFormat
import com.levelupirl.domain.training.Intensity
import com.levelupirl.domain.training.Place
import com.levelupirl.domain.training.Muscle
import com.levelupirl.domain.training.PlanItem
import com.levelupirl.domain.training.Program
import com.levelupirl.domain.training.RoutePoint
import com.levelupirl.domain.training.Sport
import com.levelupirl.domain.training.StepKind
import com.levelupirl.domain.training.Target
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.Units
import com.levelupirl.domain.training.WorkoutPlan
import com.levelupirl.domain.training.WorkoutSpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h860dp-xxhdpi", application = TestLevelUpApp::class)
class TrainingScreensTest : ScreenTest() {
    private val workouts get() = app.container.workouts
    private val player get() = app.container.player
    private val gym = WorkoutSpec(TrainingType.STRENGTH, Place.GYM, target = Target.PUSH, minutes = 45)

    /** Wednesday, 10 March 2027, 18:00. */
    private fun setClock(day: LocalDate = LocalDate.of(2027, 3, 10)) = app.clock.set(day.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())

    private fun seed(kg: Double? = 78.0) = runBlocking {
        setClock()
        app.container.settings.update { it.withUnits(Units.METRIC) }
        app.container.repository.createProfile("Robin", 1990, Sex.MALE, AvatarConfig(), 180.0, kg)
        workouts.setEquipment(Place.HOME, setOf(Equipment.DUMBBELLS, Equipment.BENCH, Equipment.PULL_UP_BAR))
        workouts.setEquipment(Place.GYM, Equipment.GYM)
    }

    /** Does [plan] on [day], with every set as planned. */
    private fun done(plan: WorkoutPlan, day: LocalDate, kg: Double = 0.0, meters: Double? = null): Long = runBlocking {
        setClock(day)
        player.start(plan)
        while (player.running.value?.step != null) {
            val r = player.running.value!!
            val step = r.step!!
            app.clock.add(step.seconds ?: step.estimate)
            if (step.seconds != null) player.tick()
            if (player.running.value?.session?.index == r.session.index) {
                val item = r.plan.items.getOrNull(step.item)
                val e = r.exercise
                player.next(r.session.index, if (step.kind == StepKind.SET && e != null && item != null) DoneSet(e.id, step.item, reps = item.amount, weightKg = if (e.hasWeight) (item.weightKg ?: startWeight(e)) + kg else null) else null)
            }
        }
        waitFor { player.finished.value != null }
        val id = player.finished.value!!.id!!
        player.seenFinished()
        meters?.let { workouts.complete(id, it, null) }
        id
    }

    /** Weights a beginner could really use, because the pictures are shown in the README. */
    private fun startWeight(e: Exercise): Double = when {
        Equipment.DUMBBELLS in e.needs -> if (e.dose.low >= 10) 7.5 else 15.0
        Equipment.KETTLEBELL in e.needs || Equipment.CABLES in e.needs -> 15.0
        else -> 40.0
    }

    @Test fun equipmentRoom() {
        seed()
        runBlocking { workouts.setEquipment(Place.HOME, emptySet()) }
        show { EquipmentScreen(onBack = {}) }
        listOf("Dumbbells", "Bench", "Pull-up bar", "Resistance bands").forEach { tap(it) }
        val wanted = setOf(Equipment.DUMBBELLS, Equipment.BENCH, Equipment.PULL_UP_BAR, Equipment.BANDS)
        waitFor { workouts.equipment.first()[Place.HOME] == wanted }
        compose.onNodeWithText("At home").performScrollTo()
        compose.waitForIdle()
        snapshot("24-equipment")
        tap("At my gym")
        waitForText("your gym has")
        snapshot("24-equipment-gym")
        assertEquals("One place doesn't change the other", Equipment.GYM, runBlocking { workouts.equipment.first() }[Place.GYM])
    }

    @Test fun hall() {
        seed(kg = null)
        done(runBlocking { workouts.build(WorkoutSpec(minutes = 20)) }, LocalDate.of(2027, 3, 8))
        runBlocking { workouts.startProgram("dumbbells_home", setOf(1, 3, 5)) }
        setClock()
        show { TrainingHall(TrainingLinks(), onBack = {}) }
        waitForText("This week")
        waitForText("Calorie counter")
        snapshot("25-training-hall")
        tap("Not now")
        compose.onNodeWithText("Calorie counter").assertDoesNotExist()
        compose.onNodeWithText("Statistics").performScrollTo()
        compose.waitForIdle()
        snapshot("25-training-hall-2")
    }

    @Test fun newWorkoutToPreview() {
        seed()
        var shown = false
        show { NewWorkoutScreen(TrainingType.STRENGTH, onShow = { shown = true }, onOpenEquipment = {}, onBack = {}) }
        waitForText("exercises · ")
        snapshot("26-new-workout")
        tap("Gym")
        tap("Push")
        tap("Hard")
        waitForText("Gym")
        compose.waitForIdle()
        snapshot("26-new-workout-2")
        TrainingType.entries.forEach { tap(it.label.takeIf { l -> compose.onAllNodesWithText(l).fetchSemanticsNodes().size == 1 } ?: return@forEach) }
        tap("Strength".takeIf { compose.onAllNodesWithText(it).fetchSemanticsNodes().size == 1 } ?: "HIIT")
        waitFor { runCatching { compose.onNodeWithText("Show my workout").assertIsEnabled() }.isSuccess }
        tap("Show my workout", scroll = false)
        assertTrue(shown)
        assertNotNull(app.container.draft.value)
        assertNotNull(app.container.settings.workoutSpec)
    }

    @Test fun choosingMusclesOnTheBody() {
        seed()
        show { NewWorkoutScreen(TrainingType.STRENGTH, onShow = {}, onOpenEquipment = {}, onBack = {}) }
        waitForText("exercises · ")
        tap(Target.MUSCLES.label)
        val chosen = { Muscle.entries.filter { m -> compose.onNodeWithText(m.label).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true }.toSet() }
        val before = chosen()
        fun tapBody(side: String, x: Int, y: Int) {
            compose.onNodeWithContentDescription("Body map, $side", substring = true).performScrollTo().performTouchInput {
                click(percentOffset((x + .5f) / BodyMapArt.WIDTH, (y + .5f) / BodyMapArt.HEIGHT))
            }
            compose.waitForIdle()
        }
        tapBody("back", 44, 112)
        tapBody("front", 26, 70)
        waitFor { chosen() == before + Muscle.GLUTES + Muscle.BICEPS }
        snapshot("26-new-workout-body")
        assertEquals(WorkoutSpec.MAX_MUSCLES, chosen().size)
        tapBody("front", 38, 140) // one too many
        assertEquals(before + Muscle.GLUTES + Muscle.BICEPS, chosen())
        tapBody("front", 26, 70)
        waitFor { chosen() == before + Muscle.GLUTES }
        tapBody("front", 54, 15) // the head isn't a muscle
        assertEquals(before + Muscle.GLUTES, chosen())
    }

    @Test fun femaleBodyMap() {
        seed()
        val press = runBlocking { workouts.build(gym) }.items.first().exerciseId
        val page = mutableStateOf(0)
        show {
            CompositionLocalProvider(LocalBodySex provides Sex.FEMALE) {
                if (page.value == 0) NewWorkoutScreen(TrainingType.STRENGTH, onShow = {}, onOpenEquipment = {}, onBack = {})
                else ExerciseScreen(if (page.value == 1) press else "pull_up", {}, {}, {})
            }
        }
        waitForText("exercises · ")
        tap(Target.MUSCLES.label)
        tap("Glutes")
        tap("Lats")
        compose.onNodeWithContentDescription("Body map, front", substring = true).performScrollTo()
        compose.waitForIdle()
        snapshot("26-new-workout-body-2")
        page.value = 1
        waitForText("How to")
        snapshot("38-exercise-3")
        page.value = 2
        waitForText("PULL-UP")
        snapshot("38-exercise-4")
    }

    @Test fun previewAndStart() {
        seed()
        done(runBlocking { workouts.build(gym) }, LocalDate.of(2027, 3, 3))
        setClock()
        app.container.settings.setFlag("safety_seen")
        app.container.draft.value = runBlocking { workouts.build(gym) }
        var started = false
        show { PreviewScreen(onStarted = { started = true }, onAddExercise = {}, onOpenExercise = {}, onBack = {}) }
        waitForText("sets")
        waitForText("kcal")
        snapshot("27-preview")
        tap("Start", scroll = false)
        waitFor { started }
        assertEquals(StepKind.WARM_UP, player.running.value!!.step!!.kind)
    }

    @Test fun safetyQuestionsComeFirst() {
        seed()
        app.container.draft.value = runBlocking { workouts.build(gym) }
        var seen = false
        show { PixelPanel(Modifier.fillMaxWidth()) { SafetyQuestions(onDone = { seen = true }) } }
        snapshot("28-safety")
        compose.onAllNodesWithText("Yes")[0].performClick()
        tap("Next", scroll = false)
        assertTrue(!seen)
        waitForText("talk to a doctor")
        tap("I understand", scroll = false)
        assertTrue(seen)
    }

    @Test fun editingAnExercise() {
        seed()
        val container = app.container
        val start = WorkoutPlan("Test", gym, listOf(PlanItem("db_bench_press", 3, 10, 12, 90, 20.0), PlanItem("push_up", 3, 12, rest = 60), PlanItem("plank", 2, 30, rest = 30)))
        container.draft.value = start
        show {
            val plan by container.draft.collectAsState()
            val book = ExerciseBook.DEFAULT
            PixelPanel(Modifier.fillMaxWidth()) {
                ItemEditor(plan!!, 0, book.find(plan!!.items[0].exerciseId)!!, book, container.settings.current(), { container.draft.value = it }, {}, {}, {})
            }
        }
        snapshot("29-edit-exercise")
        compose.onNodeWithContentDescription("More sets").performClick()
        compose.onNodeWithContentDescription("More weight").performClick()
        compose.onNodeWithContentDescription("Less rest").performClick()
        compose.waitForIdle()
        assertEquals(PlanItem("db_bench_press", 4, 10, 12, 75, 22.5), container.draft.value!!.items[0])
        tap("Swap for another", scroll = false)
        waitForText("Swap for:")
        snapshot("29-swap")
        val other = runBlocking { workouts.builder(gym) }.alternatives(ExerciseBook.DEFAULT.find("db_bench_press")!!, gym, start.items.map { it.exerciseId }.toSet()).first()
        tap(other.name, scroll = false)
        assertEquals(other.id, container.draft.value!!.items[0].exerciseId)
        tap("Remove", scroll = false)
        assertEquals(listOf("push_up", "plank"), container.draft.value!!.items.map { it.exerciseId })
    }

    @Test fun playingSets() {
        seed()
        val plan = WorkoutPlan("Push day", gym, listOf(PlanItem("bb_bench_press", 3, 8, 10, 90, 60.0), PlanItem("push_up", 2, 12, rest = 60)))
        runBlocking { player.start(plan) }
        show { PlayerScreen(onLeave = {}) }
        waitForText("Set 1 of 3")
        waitForText("Warm-up set")
        snapshot("30-player-set")
        tap("Warm-up set done")
        compose.onNodeWithContentDescription("More weight").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Less repetitions").performScrollTo().performClick()
        app.clock.add(45)
        tap("Set done", scroll = false)
        waitForText("REST")
        app.clock.add(28)
        player.tick()
        compose.waitForIdle()
        waitForText("62")
        snapshot("30-player-rest")
        val done = player.running.value!!.session.done
        assertEquals(listOf(true, false), done.map { it.warmUp })
        assertEquals(62.5, done.last().weightKg!!, 0.0)
        assertEquals(7, done.last().reps)
        tap("Skip rest", scroll = false)
        waitForText("Set 2 of 3")
        // The next set starts with what was done last.
        tap("Set done", scroll = false)
        assertEquals(62.5, player.running.value!!.session.done.last().weightKg!!, 0.0)
        tap("Pause", scroll = false)
        waitForText("Paused")
        tap("Go on", scroll = false)
    }

    @Test fun playingIntervals() {
        seed()
        val spec = WorkoutSpec(TrainingType.HIIT, hiit = HiitFormat.LONG)
        runBlocking { player.start(WorkoutPlan("Full body HIIT", spec, listOf(PlanItem("jacks", amount = 30), PlanItem("squat", amount = 20), PlanItem("mountain_climbers", amount = 20)), rounds = 4)) }
        while (player.running.value!!.step!!.kind != StepKind.WORK) player.skip(player.running.value!!.session.index)
        show { PlayerScreen(onLeave = {}) }
        app.clock.add(15)
        player.tick()
        waitForText("25")
        snapshot("31-player-work")
        app.clock.add(25)
        player.tick()
        waitForText("REST")
        app.clock.add(20)
        player.tick()
        waitForText("Squats")
    }

    @Test fun playingARun() {
        seed()
        runBlocking { player.start(workouts.build(WorkoutSpec(TrainingType.CARDIO, Place.OUTDOORS, cardio = CardioKind.RUN, format = CardioFormat.STEADY, minutes = 30)), withGps = true) }
        while (player.running.value!!.step!!.kind != StepKind.CARDIO) player.skipExercise(player.running.value!!.session.index)
        show { PlayerScreen(onLeave = {}) }
        waitForText("Waiting for the GPS")
        run(760)
        player.tick()
        waitForText("distance")
        compose.waitForIdle()
        snapshot("32-player-run")
        tap("Finish", scroll = false)
        while (player.finished.value == null) { player.finish(); compose.waitForIdle() }
        val id = player.finished.value!!.id!!
        assertTrue(runBlocking { workouts.workout(id).first() }!!.meters!! > 1_900)
    }

    /** A loop through the park at 2.8 m/s. */
    private fun run(seconds: Int) = (1..seconds).forEach { s ->
        app.clock.add(1)
        val a = s * 2.8 / 300
        app.gps.listener!!(RoutePoint(app.clock.nowMillis(), 50.0 + (sin(a) * 300 + 60 * sin(3 * a)) / 111_195, 10.0 + (1 - cos(a)) * 300 / 71_474, 5f))
    }

    @Test fun summaryOfARun() {
        seed()
        runBlocking { player.start(workouts.build(WorkoutSpec(TrainingType.CARDIO, Place.OUTDOORS, cardio = CardioKind.RUN, format = CardioFormat.STEADY, minutes = 30)), withGps = true) }
        while (player.running.value!!.step!!.kind != StepKind.CARDIO) player.skipExercise(player.running.value!!.session.index)
        run(760)
        player.finish()
        waitFor { player.finished.value != null }
        val id = player.finished.value!!.id!!
        show { SummaryScreen(id, justDone = false, onRepeat = {}, onClose = {}) }
        waitForText("Your route")
        compose.onNodeWithText("Delete the route").performScrollTo()
        compose.waitForIdle()
        snapshot("33-route")
        tap("Delete the route")
        tap("Yes, delete the route")
        waitFor { workouts.routeFlow(id).first().isEmpty() }
        assertNotNull("The distance stays", runBlocking { workouts.workout(id).first() }!!.meters)
    }

    @Test fun simpleModeIsAList() {
        seed()
        app.container.settings.update { it.copy(simpleWorkouts = true) }
        val plan = WorkoutPlan("At home", WorkoutSpec(), listOf(PlanItem("squat", 3, 12), PlanItem("push_up", 3, 10), PlanItem("plank", 2, 30)))
        runBlocking { player.start(plan) }
        show { PlayerScreen(onLeave = {}) }
        waitForText("Finish with 0")
        compose.onNodeWithText("Finish with 0 of 3 done").assertIsNotEnabled()
        app.clock.add(600)
        compose.onNodeWithContentDescription("Squats").performClick()
        compose.onNodeWithContentDescription("Plank").performClick()
        waitForText("Finish with 2")
        snapshot("34-simple")
        tap("Finish with 2 of 3 done", scroll = false)
        waitFor { player.finished.value != null }
        val sets = runBlocking { workouts.sets(player.finished.value!!.id!!).first() }
        assertEquals(setOf("squat", "plank"), sets.map { it.exerciseId }.toSet())
    }

    @Test fun playerMenu() {
        seed()
        runBlocking { player.start(WorkoutPlan("Test", gym, listOf(PlanItem("bb_bench_press", 3, 8), PlanItem("push_up", 2, 12)))) }
        var left = false
        show { val r by player.running.collectAsState(); r?.let { PixelPanel(Modifier.fillMaxWidth()) { PlayerMenu(it, player, onLeave = { left = true }, onClose = {}) } } }
        tap("Skip this exercise", scroll = false)
        assertEquals("push_up", player.running.value!!.step!!.exerciseId)
        tap("Swap Push-ups", scroll = false)
        waitForText("Instead of")
        tap("Back", scroll = false)
        tap("Leave it running", scroll = false)
        assertTrue(left)
        tap("Delete this workout", scroll = false)
        tap("Delete this workout", scroll = false)
        waitFor { player.running.value == null }
        assertNull(player.finished.value)
    }

    @Test fun summaryAfterAWorkout() {
        seed()
        val plan = runBlocking { workouts.build(gym) }
        done(plan, LocalDate.of(2027, 3, 3))
        val id = done(plan, LocalDate.of(2027, 3, 10), kg = 2.5)
        show { SummaryScreen(id, justDone = true, onRepeat = {}, onClose = {}) }
        waitForText("New record")
        waitForText("XP")
        snapshot("35-summary")
        tap("Too easy")
        waitFor { workouts.workout(id).first()!!.feeling == 1 }
        compose.onNodeWithText("You trained").performScrollTo()
        compose.waitForIdle()
        snapshot("35-summary-2")
    }

    @Test fun historyStatisticsAndProgress() {
        seed()
        val push = runBlocking { workouts.build(gym) }
        val pull = runBlocking { workouts.build(gym.copy(target = Target.PULL)) }
        val walk = runBlocking { workouts.build(WorkoutSpec(TrainingType.CARDIO, Place.OUTDOORS, cardio = CardioKind.WALK, minutes = 30)) }
        listOf(1L to push, 3L to pull, 6L to walk, 8L to push, 11L to pull, 13L to walk, 15L to push, 18L to pull, 22L to push).forEachIndexed { i, (day, plan) ->
            done(plan, LocalDate.of(2027, 2, 15).plusDays(day), kg = i * 1.25, meters = if (plan === walk) 2_800.0 else null)
        }
        setClock()
        runBlocking { app.container.repository.logActivity("sports", 90, Sport.BADMINTON, Intensity.HARD) }
        var opened: Long? = null
        // The workout is random. Only exercises with weights and few repetitions have an estimate.
        val book = runBlocking { workouts.book() }
        val bench = push.items.first { book.find(it.exerciseId)!!.hasWeight && it.amount <= 10 }.exerciseId
        val page = mutableStateOf(0)
        show {
            when (page.value) {
                0 -> HistoryScreen(onOpen = { opened = it }, onBack = {})
                1 -> StatisticsScreen(onBack = {})
                else -> ExerciseScreen(bench, {}, {}, {})
            }
        }
        waitForText("10 workouts")
        waitForText("Badminton")
        snapshot("36-history")
        compose.onNodeWithText("Badminton").performClick()
        assertNotNull(opened)
        assertEquals(WorkoutEntity.TYPE_LOGGED, runBlocking { workouts.workout(opened!!).first() }!!.type)
        page.value = 1
        waitForText("Sets per muscle")
        tap("30 days")
        waitForText("Not trained") // only for longer times than a week
        compose.waitForIdle()
        assertEquals(10, runBlocking { workouts.totals(app.clock.today() - 29, app.clock.today()) }.workouts)
        assertTrue(compose.onAllNodesWithText("10").fetchSemanticsNodes().isNotEmpty())
        snapshot("37-statistics")
        page.value = 2
        waitForText("Your progress")
        snapshot("38-exercise")
        compose.onNodeWithText("Your progress").performScrollTo()
        compose.waitForIdle()
        snapshot("38-exercise-2")
        waitForText("Estimated most for one repetition")
    }

    @Test fun library() {
        seed()
        var opened: String? = null
        show { LibraryScreen(onOpen = { opened = it }, onNew = {}, onBack = {}) }
        waitForText("exercises")
        compose.onNodeWithText("Cardio").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("All").performClick()
        compose.waitForIdle()
        snapshot("39-library")
        compose.onNode(hasSetTextAction()).performTextInput("chest dumb")
        compose.waitForIdle()
        waitForText("Dumbbell bench press")
        compose.onNodeWithText("Dumbbell bench press").performClick()
        assertEquals("db_bench_press", opened)
    }

    @Test fun ownExercise() {
        seed()
        var saved = false
        show { OwnExerciseScreen(null, onDone = { saved = true }) }
        compose.onNodeWithText("Save").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Name").performScrollTo().performTextInput("Sandbag carry")
        tap("Lower back".takeIf { compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() } ?: "Abs")
        compose.onNodeWithText("Name").performScrollTo()
        compose.waitForIdle()
        snapshot("40-own-exercise")
        tap("Save")
        waitFor { saved }
        assertEquals("Sandbag carry", runBlocking { workouts.book() }.all.single { it.own }.name)
    }

    @Test fun programsAndRoutines() {
        seed()
        val page = mutableStateOf("list")
        var shown = false
        val id = Program.ALL.first { it.needs.isEmpty() }.id
        show {
            when (page.value) {
                "list" -> ProgramsScreen(onOpen = { page.value = it }, onBack = {})
                "routines" -> RoutinesScreen(onShow = { shown = true }, onBack = {})
                else -> ProgramScreen(page.value, onStarted = { page.value = "list" }, onBack = {})
            }
        }
        snapshot("41-programs")
        page.value = id
        waitForText("The weeks")
        snapshot("42-program")
        tap("Start this program")
        waitFor { page.value == "list" }
        waitForText("Running: 0 of")
        assertEquals(id, runBlocking { workouts.activeProgram() }!!.program.id)
        runBlocking { workouts.saveRoutine("Quick push", workouts.build(gym)) }
        page.value = "routines"
        waitForText("Quick push")
        snapshot("43-my-workouts")
        tap("Open")
        waitFor { shown }
        assertEquals("Quick push", app.container.draft.value!!.title)
    }

    @Test fun body() {
        seed(kg = null)
        runBlocking { listOf(20L to 80.5, 14L to 79.8, 7L to 79.1).forEach { (ago, kg) -> setClock(LocalDate.of(2027, 3, 10).minusDays(ago)); workouts.saveWeight(kg) } }
        setClock()
        show { Column { BodyScreen(onBack = {}) } }
        waitForText("Your weight over time")
        compose.onNodeWithContentDescription("Weight in kg").performTextInput("7")
        waitForText("Please check the weight")
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Weight in kg").performTextInput("8,5")
        compose.waitForIdle()
        compose.onNodeWithText("Save").performScrollTo().assertIsEnabled().performClick()
        waitForText("78.5 kg")
        snapshot("44-body")
        tap(Units.IMPERIAL.label)
        waitForText("173")
        tap("Delete weight and height")
        waitForText("All saved weights")
        tap("Delete", scroll = false)
        waitFor { workouts.body.first().let { it!!.kg == null && it.heightCm == null } }
    }
}
