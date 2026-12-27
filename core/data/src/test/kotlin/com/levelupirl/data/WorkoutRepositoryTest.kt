package com.levelupirl.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.levelupirl.data.backup.BackupManager
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.db.WorkoutEntity
import com.levelupirl.data.repo.GameRepository
import com.levelupirl.data.repo.TimeProvider
import com.levelupirl.data.repo.WorkoutRepository
import com.levelupirl.data.settings.SettingsStore
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.domain.goals.GoalSuggestions
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.training.CardioKind
import com.levelupirl.domain.training.DoneSet
import com.levelupirl.domain.training.DoseUnit
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Intensity
import com.levelupirl.domain.training.Muscle
import com.levelupirl.domain.training.OwnExercise
import com.levelupirl.domain.training.Pattern
import com.levelupirl.domain.training.Place
import com.levelupirl.domain.training.PlanItem
import com.levelupirl.domain.training.RecordKind
import com.levelupirl.domain.training.RoutePoint
import com.levelupirl.domain.training.Session
import com.levelupirl.domain.training.Sport
import com.levelupirl.domain.training.Target
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.Units
import com.levelupirl.domain.training.WorkoutPlan
import com.levelupirl.domain.training.WorkoutSpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkoutRepositoryTest {
    /** Epoch day 20,000 is a Thursday in 2024. */
    private class Clock(var millis: Long = 20_000 * DAY + 10 * HOUR) : TimeProvider {
        override fun nowMillis() = millis
        override fun today() = millis / DAY
    }

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val time = Clock()
    private lateinit var db: LevelUpDatabase
    private lateinit var game: GameRepository
    private lateinit var settings: SettingsStore
    private lateinit var repo: WorkoutRepository

    @Before fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(context, LevelUpDatabase::class.java).allowMainThreadQueries().build()
        game = GameRepository(db, time)
        settings = SettingsStore(context)
        settings.update { it.copy(units = Units.METRIC) }
        repo = WorkoutRepository(db, game, settings, time)
        game.createProfile("Robin", 1990, Sex.FEMALE, AvatarConfig(), heightCm = 165.0, weightKg = 60.0)
        repo.prepare()
    }

    @After fun tearDown() = db.close()

    private val bench = WorkoutPlan("Bench", WorkoutSpec(place = Place.GYM, target = Target.PUSH), listOf(PlanItem("bb_bench_press", 3, 8, 12, 90)))

    /** Does [bench] with three sets, taking half an hour. */
    private suspend fun train(plan: WorkoutPlan = bench, weight: Double = 40.0, reps: Int = 12): Long? {
        var s = Session(plan, time.millis)
        val steps = s.steps(repo.book())
        repeat(3) { n ->
            while (s.step(steps)?.isTraining != true) s = s.skip(steps, time.millis)
            time.millis += 10 * MINUTE
            s = s.next(steps, time.millis, DoneSet(plan.items.first().exerciseId, 0, reps = reps, weightKg = weight))
            assertEquals(n + 1, s.done.size)
        }
        return repo.finish(s.finish(time.millis))
    }

    private fun nextDay(days: Int = 1) { time.millis += days * DAY }

    @Test fun aWorkoutIsSavedPaidAndUndone() = runTest {
        repo.saveSession(Session(bench, time.millis))
        val id = train()!!
        val workout = repo.workout(id).first()!!
        assertEquals("Bench", workout.title)
        assertEquals(30 * 60, workout.seconds)
        assertEquals(3 * 12 * 40.0, workout.liftedKg, 0.0)
        assertEquals("CHEST", workout.muscles)
        // (3.5 × 60 kg − resting) for half an hour
        assertEquals(76.0, workout.kcal!!, 2.0)
        assertNull(repo.session())
        assertEquals(3, repo.sets(id).first().size)

        val award = game.todaysAwards().first().single()
        assertEquals("strength_workout" to 30, award.label to award.amount)
        assertEquals(30L, award.xp)
        assertTrue(game.achievements.first().any { it.id == "workout_1" })

        repo.delete(id)
        assertNull(repo.workout(id).first())
        assertTrue(game.todaysAwards().first().isEmpty())
        assertTrue(db.workoutDao().allSets().isEmpty())
        assertEquals(0L, game.player.first()!!.totalXp)
    }

    @Test fun anOldWorkoutCanBeDeletedButStaysPaid() = runTest {
        val id = train()!!
        nextDay()
        val xp = game.player.first()!!.totalXp
        repo.delete(id)
        assertNull(repo.workout(id).first())
        assertEquals(xp, game.player.first()!!.totalXp)
    }

    @Test fun nothingDoneIsNotSaved() = runTest {
        repo.saveSession(Session(bench, time.millis))
        assertNull(repo.finish(Session(bench, time.millis).finish(time.millis + MINUTE)))
        assertNull(repo.session())
        assertTrue(repo.history.first().isEmpty() && game.todaysAwards().first().isEmpty())
    }

    @Test fun theNextWorkoutGetsHeavierAndBeatsRecords() = runTest {
        val first = train()!!
        assertEquals(0, repo.workout(first).first()!!.records)
        nextDay(3)
        val next = repo.refresh(bench)
        assertEquals(42.5, next.items.single().weightKg!!, 0.0)
        val second = train(weight = 42.5, reps = 8)!!
        assertEquals(1, repo.workout(second).first()!!.records)
        assertEquals(RecordKind.WEIGHT to 42.5, repo.records(second).single().let { it.kind to it.value })
        assertTrue(repo.records(first).isEmpty())
        assertTrue(game.achievements.first().any { it.id == "record" })
    }

    @Test fun distanceIsAddedAfterwards() = runTest {
        val plan = WorkoutPlan("Bike", WorkoutSpec(TrainingType.CARDIO, Place.GYM, cardio = CardioKind.TREADMILL), listOf(PlanItem("treadmill_steady", amount = 30, rest = 0)))
        val s = Session(plan, time.millis)
        time.millis += 30 * MINUTE
        val id = repo.finish(s.stop(s.steps(repo.book()), time.millis))!!
        val before = repo.workout(id).first()!!
        assertNull(before.meters)
        repo.complete(id, 5_000.0, feeling = 2)
        val after = repo.workout(id).first()!!
        assertEquals(5_000.0, after.meters!!, 0.0)
        assertEquals(2, after.feeling)
        // 10 km/h is faster than the average assumed before.
        assertTrue("${before.kcal} ${after.kcal}", after.kcal!! > before.kcal!!)
        assertEquals(5_000.0, repo.sets(id).first().single().meters!!, 0.0)
        assertEquals(30, game.todaysAwards().first().single().amount)
    }

    @Test fun aRunWithGpsKeepsItsRoute() = runTest {
        val plan = WorkoutPlan("Run", WorkoutSpec(TrainingType.CARDIO, Place.OUTDOORS, cardio = CardioKind.RUN), listOf(PlanItem("steady_run", amount = 20, rest = 0)))
        val s = Session(plan, time.millis, gps = true)
        repo.addPoints((0..1_200).map { RoutePoint(time.millis + it * 1_000, it * 2.8 / 111_194.9, 0.0, 5f) })
        time.millis += 20 * MINUTE
        val id = repo.finish(s.stop(s.steps(repo.book()), time.millis))!!
        val workout = repo.workout(id).first()!!
        assertEquals(3_360.0, workout.meters!!, 20.0)
        assertEquals(3, workout.splits.split(',').size)
        assertEquals(1_201, repo.routeFlow(id).first().size)
        assertEquals(1, repo.routeCount.first())
        val withRoutes = BackupManager(db).export(0, withRoutes = true)
        assertFalse("lat" in BackupManager(db).export(0))
        repo.deleteAllRoutes()
        assertEquals(0, repo.routeCount.first())
        BackupManager(db).import(withRoutes)
        assertEquals(1_201, repo.routeFlow(id).first().size)
        repo.delete(id)
        assertEquals(0, repo.routeCount.first())
    }

    @Test fun trainingLoggedByHandCountsToo() = runTest {
        game.logActivity("sports", 60, Sport.FOOTBALL, Intensity.HARD)
        game.logActivity("reading", 30)
        game.logActivity("push_ups", 20)
        val logged = repo.history.first().single()
        assertEquals("Football (soccer)" to WorkoutEntity.TYPE_LOGGED, logged.title to logged.type)
        assertEquals(500.0, logged.kcal!!, 25.0)
        game.undoAward(game.todaysAwards().first().first { it.label == "sports" }.id)
        assertTrue(repo.history.first().isEmpty())
    }

    @Test fun workoutGoalsCountWorkouts() = runTest {
        game.setGoal(GoalPeriod.WEEK, GoalSuggestions.workouts(2))
        train()
        game.logActivity("reading", 30)
        assertEquals(1, game.currentGoals().first().single().progress)
        assertTrue(game.currentGoals().first().single().quest!!.done)
        game.logActivity("running", 30)
        assertTrue(game.currentGoals().first().single().reached)
        game.logActivity("plank", 2)
        assertEquals(2, game.currentGoals().first().single().progress)
    }

    @Test fun aProgramMovesOnAndUndoTakesTheStepBack() = runTest {
        repo.startProgram("gym_start", setOf(1, 3, 5))
        val plan = repo.programPlan()!!
        assertEquals("gym_start" to 0, plan.programId to plan.programStep)
        assertTrue(plan.items.size >= 3)
        val id = train(plan.copy(items = plan.items.map { it.copy(sets = 3) }), weight = 20.0, reps = 10)!!
        assertEquals(1, repo.program.first()!!.progress.done)
        repo.delete(id)
        assertEquals(0, repo.program.first()!!.progress.done)
        // The same exercises come back in the second week.
        repeat(3) { train(repo.programPlan()!!.let { p -> p.copy(items = p.items.map { it.copy(sets = 3) }) }, weight = 20.0, reps = 10); nextDay() }
        val week1 = repo.program.first()!!.progress.picks.getValue(0)
        // It's no longer the light first week: more sets, so perhaps fewer of the small exercises.
        val week2 = repo.programPlan()!!.items.map { it.exerciseId }
        assertTrue("$week1 $week2", week2.size >= 4 && week1.containsAll(week2))
        repo.stopProgram()
        assertNull(repo.program.first())
        assertNull(repo.programPlan())
    }

    @Test fun aWholeProgramCanBeFinished() = runTest {
        repo.startProgram("first_steps", setOf(1, 4))
        repeat(8) {
            val plan = repo.programPlan()!!
            var s = Session(plan, time.millis, simple = true)
            plan.items.indices.forEach { i -> s = s.tick(i) }
            assertNotNull(repo.finish(s.finish(time.millis + 20 * MINUTE)))
            nextDay(3)
        }
        assertNull(repo.program.first())
        assertEquals(setOf("first_steps"), repo.finishedPrograms.first())
        assertTrue(game.achievements.first().any { it.id == "program" })
    }

    @Test fun ownExercisesAndWorkoutsAreKept() = runTest {
        val id = repo.saveOwnExercise(OwnExercise("", " Rope climb ", Pattern.PULL, setOf(Muscle.LATS), unit = DoseUnit.REPS))
        assertEquals("Rope climb", repo.book().find(id)!!.name)
        val routine = repo.saveRoutine("My day", bench.copy(items = bench.items + PlanItem(id, 3, 5)))
        assertEquals("My day", repo.routines.first().single().plan.title)
        repo.deleteOwnExercise(id)
        // Gone from the lists, but old workouts still know its name.
        assertTrue(repo.book().all.none { it.id == id })
        assertEquals("Rope climb", repo.book().find(id)!!.name)
        repo.saveRoutine("Renamed", bench, routine)
        assertEquals(listOf("Renamed"), repo.routines.first().map { it.name })
        repo.deleteRoutine(routine)
        assertTrue(repo.routines.first().isEmpty())
    }

    @Test fun weightAndHeightCanBeForgotten() = runTest {
        train()
        nextDay()
        repo.saveWeight(59.0)
        assertEquals(59.0, repo.body.first()!!.kg!!, 0.0)
        assertEquals(2, repo.weights.first().size)
        repo.deleteBody()
        assertNull(repo.body.first()!!.body())
        assertNull(repo.body.first()!!.heightCm)
        assertTrue(repo.history.first().all { it.bodyKg == null && it.kcal != null })
        assertNull(repo.estimateKcal(bench))
    }

    @Test fun onlyClearlyAdultPlayersAreAdults() = runTest {
        // In the year of the 18th birthday, the player could still be 17.
        val year = java.time.LocalDate.ofEpochDay(time.today()).year
        game.createProfile("Robin", year - 18, Sex.MALE, AvatarConfig())
        assertFalse(repo.body.first()!!.adult)
        game.createProfile("Robin", year - 19, Sex.MALE, AvatarConfig())
        assertTrue(repo.body.first()!!.adult)
    }

    @Test fun equipmentAndARunningWorkoutSurviveTheUpdate() = runTest {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        suspend fun update(equipment: Set<String>, workout: String?): Map<Place, Set<Equipment>> {
            prefs.edit().clear().putStringSet("equipment", equipment).putString("workout", workout).commit()
            listOf(Place.HOME, Place.GYM).forEach { repo.setEquipment(it, emptySet()) }
            repo.prepare()
            return repo.equipment.first()
        }
        val home = update(setOf("DUMBBELLS", "BANDS"), "UPPER_BODY|push_up,3,10,1;db_row,3,10,0")
        assertEquals(setOf(Equipment.DUMBBELLS, Equipment.BANDS), home[Place.HOME])
        assertEquals(Equipment.GYM, home[Place.GYM])
        val session = repo.session()!!
        assertTrue(session.simple)
        assertEquals(setOf(0), session.ticked)
        assertEquals(listOf("push_up", "db_row"), session.plan.items.map { it.exerciseId })

        val new = setOf("CABLES", "FOAM_ROLLER", "ELLIPTICAL", "STAIR_CLIMBER", "PUNCHING_BAG")
        val gym = update(Equipment.GYM.map { it.name }.toSet() - new, "nonsense")
        assertEquals(emptySet<Equipment>(), gym[Place.HOME])
        assertEquals(Equipment.GYM, gym[Place.GYM])
        // Only once: unticking everything later stays that way.
        repo.setEquipment(Place.GYM, emptySet())
        repo.prepare()
        assertEquals(emptySet<Equipment>(), repo.equipment.first()[Place.GYM])
    }

    @Test fun backupsKeepWorkoutsAndOldOnesStillLoad() = runTest {
        train()
        repo.setEquipment(Place.HOME, setOf(Equipment.DUMBBELLS))
        repo.saveRoutine("Mine", bench)
        repo.startProgram("gym_start", setOf(1, 3, 5))
        val text = BackupManager(db).export(0)
        repo.setEquipment(Place.HOME, emptySet())
        repo.deleteBody()
        repo.stopProgram()
        BackupManager(db).import(text)
        assertEquals(setOf(Equipment.DUMBBELLS), repo.equipment.first()[Place.HOME])
        assertEquals(60.0 to 165.0, repo.body.first()!!.let { it.kg to it.heightCm })
        assertEquals("gym_start", repo.program.first()!!.program.id)
        assertEquals(3, db.workoutDao().allSets().size)
        assertEquals(1, repo.routines.first().size)

        // What version 1.4 wrote: none of the new parts, and equipment wasn't in it.
        val new = listOf("bodyWeights", "equipment", "workouts", "workoutSets", "routines", "ownExercises", "programs", "routes")
        val old = org.json.JSONObject(text).apply { new.forEach { remove(it) }; put("formatVersion", 6); getJSONArray("profile").getJSONObject(0).remove("heightCm") }
        BackupManager(db).import(old.toString())
        assertTrue(repo.history.first().isEmpty())
        assertNull(repo.body.first()!!.kg)
        assertEquals(setOf(Equipment.DUMBBELLS), repo.equipment.first()[Place.HOME])
    }

    @Test fun totalsAddUp() = runTest {
        train()
        nextDay()
        game.logActivity("running", 30)
        val week = repo.totals(time.today() - 6, time.today())
        assertEquals(2, week.workouts)
        assertEquals(60 * 60, week.seconds)
        assertEquals(3, week.sets[Muscle.CHEST])
        assertEquals(1, repo.totals(time.today(), time.today()).workouts)
    }

    @Test fun choicesAndUnitsAreRemembered() {
        val spec = WorkoutSpec(TrainingType.HIIT, minutes = 15, muscles = setOf(Muscle.CALVES))
        settings.workoutSpec = spec
        settings.update { it.copy(units = Units.IMPERIAL, showCalories = false, weightStepKg = 1.25) }
        val again = SettingsStore(context)
        assertEquals(spec, again.workoutSpec)
        assertEquals(Units.IMPERIAL, again.current().units)
        assertEquals(false, again.current().showCalories)
        assertEquals(1.25, again.current().weightStepKg!!, 0.0)
    }

    @Test fun suggestionsAlwaysGiveAWorkout() = runTest {
        repeat(6) {
            val plan = repo.build(repo.suggestion(WorkoutSpec()))
            assertTrue(plan.items.isNotEmpty())
            var s = Session(plan, time.millis, simple = true)
            plan.items.indices.forEach { i -> s = s.tick(i) }
            repo.finish(s.finish(time.millis))
            nextDay()
        }
        // A week of suggestions isn't always the same.
        assertTrue(repo.history.first().map { it.type }.toSet().size >= 2)
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
    }
}
