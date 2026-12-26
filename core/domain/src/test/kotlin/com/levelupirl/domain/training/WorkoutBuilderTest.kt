package com.levelupirl.domain.training

import com.levelupirl.domain.stats.SubStat
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class WorkoutBuilderTest {
    private val book = ExerciseBook.DEFAULT

    private fun fitness(score: Double? = 100.0, willpower: Double = 100.0, adult: Boolean = true, history: Map<String, List<PastSets>> = emptyMap(), maxes: Map<String, Int> = emptyMap()) =
        PlayerFitness(score?.let { s -> SubStat.entries.associateWith { s } }.orEmpty(), willpower, maxes, history, adult, today = 100)

    private fun build(spec: WorkoutSpec, home: Set<Equipment> = emptySet(), player: PlayerFitness = fitness(), seed: Int = 1): WorkoutPlan {
        val choices = WorkoutChoices(home, Equipment.GYM)
        val fixed = choices.fix(spec)
        return WorkoutBuilder(book, choices.equipment(fixed), player, Random(seed)).build(fixed)
    }

    /** Every combination a player can choose, for one length, intensity and home. */
    private fun everyChoice(home: Set<Equipment>, minutes: Int, intensity: Intensity): List<WorkoutSpec> {
        val choices = WorkoutChoices(home, Equipment.GYM)
        return TrainingType.entries.flatMap { type ->
            choices.places(type).flatMap { place ->
                val base = WorkoutSpec(type, place, intensity, minutes)
                when (type) {
                    TrainingType.STRENGTH, TrainingType.CALISTHENICS -> choices.targets(type).flatMap { t ->
                        when (t) {
                            Target.MUSCLES -> Muscle.entries.map { base.copy(target = t, muscles = setOf(it)) } + base.copy(target = t, muscles = setOf(Muscle.CHEST, Muscle.TRICEPS, Muscle.CALVES))
                            Target.SKILL -> choices.skills(base).map { base.copy(target = t, skill = it) }
                            else -> TrainingGoal.entries.map { base.copy(target = t, goal = it) }
                        }
                    }
                    TrainingType.HIIT -> choices.targets(type).flatMap { t -> HiitFormat.entries.map { base.copy(target = t, hiit = it) } }
                    TrainingType.CARDIO -> choices.cardioKinds(base).flatMap { k -> choices.formats(base.copy(cardio = k)).map { base.copy(cardio = k, format = it) } }
                    TrainingType.FLEXIBILITY -> choices.flexStyles().flatMap { f -> FlexArea.entries.map { base.copy(flex = f, area = it) } }
                    TrainingType.BALANCE -> BalanceKind.entries.map { base.copy(balance = it) }
                }
            }
        }
    }

    @Test fun everyChoiceGivesAWorkoutThatFits() {
        val homes = listOf(emptySet(), setOf(Equipment.DUMBBELLS, Equipment.PULL_UP_BAR, Equipment.JUMP_ROPE), Equipment.entries.toSet())
        var count = 0
        for (home in homes) for (minutes in WorkoutSpec.LENGTHS) for (intensity in Intensity.entries) for (spec in everyChoice(home, minutes, intensity)) {
            val score = listOf(null, 80.0, 100.0, 130.0)[count++ % 4]
            val choices = WorkoutChoices(home, Equipment.GYM)
            assertEquals(spec, choices.fix(spec))
            val room = choices.equipment(spec)
            val plan = build(spec, home, fitness(score), seed = count)
            val about = "$spec at $score with $home:\n${plan.minutes(book)} min, ${plan.items.map { it.exerciseId to it.sets }}"
            val exercises = plan.exercises(book)
            assertEquals(about, plan.items.size, exercises.size)
            assertTrue(about, exercises.all { room.containsAll(it.needs) })
            assertEquals(about, exercises.size, exercises.toSet().size)
            assertTrue(about, exercises.isNotEmpty() && (exercises.size >= 2 || spec.type == TrainingType.CARDIO || spec.type == TrainingType.FLEXIBILITY))
            assertTrue(about, plan.items.all { it.amount >= 1 && it.sets >= 1 })
            assertTrue(about, plan.minutes(book) <= minutes + 2)
            // Where there are only a few suitable exercises, long workouts aren't padded.
            if (minutes <= 30 && spec.target == Target.FULL_BODY && spec.type != TrainingType.FLEXIBILITY && spec.type != TrainingType.BALANCE) assertTrue(about, plan.minutes(book) >= minutes * 7 / 10)
            assertTrue(about, plan.title.isNotBlank())
            assertEquals(about, plan, Json.decodeFromString(WorkoutPlan.serializer(), Json.encodeToString(WorkoutPlan.serializer(), plan)))
        }
        assertTrue("$count", count > 5_000)
    }

    @Test fun aFullBodyWorkoutCoversEverythingWithoutEquipment() {
        val patterns = build(WorkoutSpec(minutes = 45)).exercises(book).map { it.pattern }
        assertTrue("$patterns", patterns.containsAll(Pattern.STRENGTH))
    }

    @Test fun chosenMusclesAreTrained() = Muscle.entries.forEach { m ->
        val plan = build(WorkoutSpec(place = Place.GYM, target = Target.MUSCLES, muscles = setOf(m), minutes = 30))
        assertTrue("$m ${plan.items}", plan.items.size >= 3 && plan.exercises(book).all { m in it.worked.main })
    }

    @Test fun neverHarderThanTheLevelAndGymMachinesArePreferred() {
        repeat(30) { seed ->
            assertTrue(build(WorkoutSpec(place = Place.GYM, minutes = 60), player = fitness(null), seed = seed).exercises(book).all { it.level == 1 })
        }
        val gym = (1..30).flatMap { build(WorkoutSpec(place = Place.GYM, minutes = 45), seed = it).exercises(book) }
        assertTrue("${gym.count { it.needs.isNotEmpty() }} of ${gym.size}", gym.count { it.needs.isNotEmpty() } > gym.size * 2 / 3)
    }

    @Test fun aGymWorkoutUsesSeveralKindsOfEquipment() = (1..30).forEach { seed ->
        listOf(Target.PUSH, Target.PULL, Target.FULL_BODY).forEach { target ->
            val plan = build(WorkoutSpec(place = Place.GYM, target = target, minutes = 45), seed = seed)
            val kinds = plan.exercises(book).flatMap { it.needs }.filter { it in Exercise.LOADED }
            assertTrue("$target $seed: $kinds", kinds.toSet().size >= 2)
        }
    }

    /** More weight on these machines makes the exercise easier, so it can't count as progress. */
    @Test fun assistedExercisesHaveNoWeight() =
        book.all.filter { "assisted" in it.name.lowercase() }.forEach { assertFalse(it.name, it.hasWeight) }

    @Test fun everyPieceOfEquipmentGetsUsed() {
        val specs = everyChoice(Equipment.entries.toSet(), 30, Intensity.MODERATE)
        val used = specs.flatMapIndexed { i, s -> build(s, Equipment.entries.toSet(), fitness(130.0), i).exercises(book) }.flatMap { it.needs }.toSet()
        assertEquals(emptySet<Equipment>(), Equipment.entries.toSet() - used)
    }

    @Test fun pushDaysOnlyPush() = (1..30).forEach { seed ->
        mapOf(Target.PUSH to Pattern.PUSH, Target.PULL to Pattern.PULL).forEach { (target, pattern) ->
            val exercises = build(WorkoutSpec(place = Place.GYM, target = target, minutes = 60), seed = seed).exercises(book)
            assertTrue("${exercises.map { it.id }}", exercises.all { it.pattern == pattern })
            // Not the same exercise twice with another weight.
            assertTrue("${exercises.map { it.id }}", exercises.groupBy { it.worked }.values.all { it.size <= 2 })
        }
    }

    @Test fun stretchingStartsStandingAndEndsLying() {
        val ids = build(WorkoutSpec(TrainingType.FLEXIBILITY, flex = FlexStyle.YOGA, minutes = 30)).items.map { it.exerciseId }
        assertEquals("cat_cow", ids.first())
        assertEquals("rest_pose", ids.last())
        assertTrue("$ids", ids.indexOf("tree_pose") < ids.indexOf("butterfly"))
    }

    @Test fun calisthenicsNeverUsesWeights() = (1..30).forEach { seed ->
        val plan = build(WorkoutSpec(TrainingType.CALISTHENICS, Place.GYM, minutes = 45), player = fitness(130.0), seed = seed)
        assertTrue("${plan.items}", plan.exercises(book).none { it.hasWeight || ExerciseTag.BACKPACK in it.tags })
    }

    @Test fun lightHiitHasNoJumps() = (1..30).forEach { seed ->
        val plan = build(WorkoutSpec(TrainingType.HIIT, intensity = Intensity.LIGHT, hiit = HiitFormat.EASY, minutes = 20), player = fitness(130.0), seed = seed)
        assertTrue("${plan.items}", plan.exercises(book).all { ExerciseTag.LOW_IMPACT in it.tags && ExerciseTag.JUMP !in it.tags })
    }

    @Test fun young_playersLiftAtLeastEightTimes() = everyChoice(emptySet(), 45, Intensity.HARD).filter { it.place == Place.GYM }.forEach { spec ->
        build(spec, player = fitness(130.0, adult = false)).let { plan ->
            plan.items.filter { book.find(it.exerciseId)!!.hasWeight && book.find(it.exerciseId)!!.dose.unit == DoseUnit.REPS && !plan.isHiit }
                .forEach { assertTrue("$it", it.amount >= RepRange.YOUNG_MIN) }
        }
    }

    @Test fun weightsComeFromTheLastWorkout() {
        val past = listOf(PastSets(97, List(3) { DoneSet("db_bench_press", 0, reps = 12, weightKg = 20.0) }))
        val player = fitness(history = mapOf("db_bench_press" to past))
        val item = WorkoutBuilder(book, Equipment.GYM, player).item(book.find("db_bench_press")!!, WorkoutSpec(place = Place.GYM))
        assertEquals(22.5, item.weightKg!!, 0.0)
        assertEquals(8 to 12, item.amount to item.upTo)
        assertNull(WorkoutBuilder(book, Equipment.GYM, fitness()).item(book.find("db_bench_press")!!, WorkoutSpec(place = Place.GYM)).weightKg)
    }

    @Test fun measuredMaximumsSetTheAmount() {
        val item = WorkoutBuilder(book, emptySet(), fitness(maxes = mapOf("push_up" to 10))).item(book.find("push_up")!!, WorkoutSpec())
        assertEquals(9, item.amount)
    }

    @Test fun skillsGoUpTheLadder() {
        val bar = setOf(Equipment.PULL_UP_BAR)
        val spec = WorkoutSpec(TrainingType.CALISTHENICS, target = Target.SKILL, skill = Skill.PULL_UP)
        assertEquals("bar_hang", build(spec, bar, fitness(null)).items.first().exerciseId)
        val held = mapOf("bar_hang" to listOf(PastSets(98, List(3) { DoneSet("bar_hang", 0, seconds = 60) })))
        assertEquals("scapular_pull_up", build(spec, bar, fitness(null, history = held)).items.first().exerciseId)
    }

    @Test fun replacingKeepsSetsAndTrainsTheSameMuscle() {
        val spec = WorkoutSpec(place = Place.GYM)
        val plan = build(spec)
        val builder = WorkoutBuilder(book, Equipment.GYM, fitness())
        plan.items.indices.forEach { i ->
            val old = book.find(plan.items[i].exerciseId)!!
            val other = builder.alternatives(old, spec, plan.items.map { it.exerciseId }.toSet())
            assertTrue(old.id, other.size >= 2)
            val next = builder.replace(plan, i, other.first())
            assertNotEquals(old.id, next.items[i].exerciseId)
            assertEquals(plan.items[i].sets, next.items[i].sets)
            assertTrue(other.first().id, book.find(next.items[i].exerciseId)!!.worked.main.any { it in old.worked.main })
        }
    }

    @Test fun plansCanBeChangedByHand() {
        val plan = build(WorkoutSpec(minutes = 45))
        val ids = plan.items.map { it.exerciseId }
        assertEquals(ids.drop(1), plan.remove(0).items.map { it.exerciseId })
        assertEquals(listOf(ids[1], ids[0]), plan.move(0, 1).items.take(2).map { it.exerciseId })
        assertEquals(plan, plan.move(0, -1))
        val linked = plan.replace(1, plan.items[1].copy(withNext = true))
        assertTrue(linked.items[1].withNext)
        assertFalse(linked.copy(items = linked.items.take(2)).move(0, 1).move(0, 1).items.last().withNext)
    }

    @Test fun programsHaveAWorkoutForEveryDay() = Program.ALL.forEach { program ->
        val home = program.needs
        val choices = WorkoutChoices(home, Equipment.GYM)
        program.days.forEach { perWeek ->
            repeat(program.steps(perWeek)) { step ->
                val spec = program.spec(step, perWeek)
                assertEquals("${program.id} $step", spec, choices.fix(spec))
                val plan = build(spec, home)
                assertTrue("${program.id} $step ${plan.minutes(book)}", plan.items.isNotEmpty() && plan.minutes(book) <= maxOf(spec.minutes, 36) + 2)
            }
        }
        assertEquals(program, Program.find(program.id))
    }

    @Test fun aProgramSurvivesMissedDays() {
        val monday = LocalDate.of(2026, 12, 28)
        val start = ProgramProgress("gym_start", monday.toEpochDay(), setOf(1, 3, 5))
        assertEquals(monday, start.nextDay(monday))
        assertEquals(monday.plusDays(2), start.nextDay(monday.plusDays(1)))
        val one = start.finished(monday.toEpochDay(), listOf("squat"))
        assertEquals(monday.plusDays(2), one.nextDay(monday))
        // Two weeks of nothing: the same workout is still next.
        assertEquals(monday.plusDays(14), one.nextDay(monday.plusDays(14)))
        assertEquals(1, one.slot)
        assertNull(one.repeat)
        val week2 = one.copy(done = 3)
        assertEquals(listOf("squat"), week2.repeat)
        assertNull(one.copy(done = 12).repeat)
        assertTrue(one.copy(done = 24).isFinished && one.copy(done = 24).spec == null)
    }

    @Test fun repeatingKeepsTheExercises() {
        val spec = WorkoutSpec(place = Place.GYM, minutes = 45)
        val first = build(spec)
        val ids = first.items.map { it.exerciseId }
        val again = WorkoutBuilder(book, Equipment.GYM, fitness()).again(spec, ids)!!
        assertEquals(ids.toSet(), again.items.map { it.exerciseId }.toSet())
        assertNull(WorkoutBuilder(book, emptySet(), fitness()).again(spec, ids))
    }

    @Test fun suggestionsHelpWeakSkillsAndSpareTiredMuscles() {
        val choices = WorkoutChoices(emptySet(), Equipment.GYM)
        fun pick(scores: Map<SubStat, Double>, recent: List<RecentWorkout>) = Suggest.pick(WorkoutSpec(), scores, recent, 100, choices)
        val even = SubStat.entries.associateWith { 100.0 }
        assertEquals(Target.FULL_BODY, pick(even, emptyList()).target)
        assertNull(Suggest.weakest(even))
        assertEquals(TrainingType.CARDIO, pick(even + (SubStat.CARDIO to 80.0), emptyList()).type)
        assertEquals(CardioKind.WALK, pick(even + (SubStat.CARDIO to 80.0), emptyList()).cardio)
        val hard = RecentWorkout(99, TrainingType.STRENGTH, Intensity.HARD, Muscle.entries.toSet())
        assertNotEquals(TrainingType.STRENGTH, pick(even, listOf(hard)).type)
        assertNotEquals(TrainingType.HIIT, pick(even, listOf(hard)).type)
    }
}
