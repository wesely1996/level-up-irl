package com.levelupirl.domain.training

import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.willpower.TaskPrescriber
import com.levelupirl.domain.willpower.Willpower
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/** What the app knows about the player when it builds a workout. */
data class PlayerFitness(
    /** Measured sub-stats; skills without a score start at beginner level. */
    val scores: Map<SubStat, Double> = emptyMap(),
    val willpower: Double = 100.0,
    /** Measured maximum per exercise id, in reps or seconds. */
    val maxes: Map<String, Int> = emptyMap(),
    /** Earlier sets per exercise id, newest workout first. */
    val history: Map<String, List<PastSets>> = emptyMap(),
    /** Under 18, or possibly under 18, means false. */
    val adult: Boolean = true,
    /** Smallest weight step at home, or null for the usual ones. */
    val step: Double? = null,
    val today: Long = 0,
) {
    fun level(pattern: Pattern): Int {
        val score = scores[pattern.subStat] ?: return 1
        return when {
            score < 95 -> 1
            score < 115 -> 2
            else -> 3
        }
    }
}

/** Builds workouts from the player's choices, the equipment at hand and what the player can do. */
class WorkoutBuilder(
    private val book: ExerciseBook,
    private val equipment: Set<Equipment>,
    private val player: PlayerFitness,
    private val random: Random = Random.Default,
) {
    private val possible = book.possibleWith(equipment)
    private val effort = (Willpower.intensity(player.willpower) - Willpower.MIN_INTENSITY) / (Willpower.MAX_INTENSITY - Willpower.MIN_INTENSITY)

    fun build(spec: WorkoutSpec): WorkoutPlan = when (spec.type) {
        TrainingType.STRENGTH, TrainingType.CALISTHENICS -> strength(spec)
        TrainingType.CARDIO -> cardio(spec)
        TrainingType.HIIT -> hiit(spec)
        TrainingType.FLEXIBILITY -> flexibility(spec)
        TrainingType.BALANCE -> balance(spec)
    }

    // --- Strength and calisthenics ---

    private fun strength(spec: WorkoutSpec): WorkoutPlan {
        val pool = possible.filter { fits(it, spec) }
        val warmUp = warmUp(spec, muscles(spec))
        val empty = WorkoutPlan(spec.title, spec, emptyList(), warmUp, coolDown(spec, muscles(spec)))
        val picked = mutableListOf<Exercise>()
        if (spec.target == Target.SKILL) {
            picked += skill(spec)
        } else {
            val slots = slots(spec)
            slots.forEach { slot -> pick(pool, slot, spec, picked)?.let { picked += it } }
            // Long workouts go around again with other exercises.
            val extras = mutableListOf<Exercise>()
            repeat(3) { slots.forEach { slot -> pick(pool, slot, spec, picked + extras)?.let { extras += it } } }
            return fill(empty, picked, extras, spec)
        }
        return fill(empty, picked, emptyList(), spec)
    }

    /** The same exercises as in an earlier workout, with today's sets, repetitions and weights. */
    fun again(spec: WorkoutSpec, exerciseIds: List<String>): WorkoutPlan? {
        val exercises = exerciseIds.mapNotNull { book.find(it) }.filter { equipment.containsAll(it.needs) }
        if (exercises.size < exerciseIds.size || exercises.isEmpty()) return null
        val start = WorkoutPlan(spec.title, spec, emptyList(), warmUp(spec, muscles(spec)), coolDown(spec, muscles(spec)))
        return fill(start, exercises, emptyList(), spec)
    }

    private fun slots(spec: WorkoutSpec): List<Set<Muscle>> = when (spec.target) {
        Target.MUSCLES -> spec.muscles.sortedBy { it.ordinal }.map { setOf(it) }.let { one -> List(maxOf(3, one.size * 2)) { one[it % one.size] } }
        else -> spec.target.slots
    }

    private fun fits(e: Exercise, spec: WorkoutSpec): Boolean = e.pattern.isStrength && when (spec.target) {
        Target.PUSH -> e.pattern == Pattern.PUSH
        Target.PULL -> e.pattern == Pattern.PULL
        else -> true
    } && when {
        spec.type == TrainingType.CALISTHENICS -> e.isCalisthenics
        // A gym has better things than backpacks and walls.
        spec.place == Place.GYM -> ExerciseTag.BACKPACK !in e.tags
        else -> true
    }

    /** The two steps of the ladder the player is at, then exercises that support the skill. */
    private fun skill(spec: WorkoutSpec): List<Exercise> {
        val ladder = spec.skill.ladder.mapNotNull { book.find(it) }.filter { equipment.containsAll(it.needs) }
        val at = skillStep(ladder)
        val steps = listOfNotNull(ladder.getOrNull(at), ladder.getOrNull(at - 1))
        val support = spec.skill.support.mapNotNull { book.find(it) }.filter { equipment.containsAll(it.needs) && it !in steps && it.level <= player.level(it.pattern) }
        // Nobody needs the knee plank next to the plank.
        val picked = steps + support.filter { e -> support.none { it.easier == e.id } }
        if (picked.size >= MIN_EXERCISES) return picked
        val easier = generateSequence(steps.last()) { book.easier(it) }.drop(1).filter { equipment.containsAll(it.needs) && it !in picked }
        return (picked + easier).take(MIN_EXERCISES)
    }

    private fun skillStep(ladder: List<Exercise>): Int {
        // The hardest exercise ever done decides, one further when it was mastered.
        val done = ladder.indexOfLast { player.history[it.id].orEmpty().isNotEmpty() }
        if (done >= 0) {
            val mastered = Progression.mastered(ladder[done], player.history.getValue(ladder[done].id))
            return if (mastered) minOf(done + 1, ladder.lastIndex) else done
        }
        val level = player.level(ladder.first().pattern)
        return ladder.indexOfFirst { it.level >= level }.coerceAtLeast(0)
    }

    /** Exercises whose main muscles match, near the player's level, with some variety. Never harder than the level. */
    private fun pick(pool: List<Exercise>, slot: Set<Muscle>, spec: WorkoutSpec, taken: List<Exercise>): Exercise? {
        val ids = taken.map { it.id }.toSet()
        val patterns = taken.groupingBy { it.pattern }.eachCount()
        val shapes = taken.map { it.worked.main }.toSet()
        val suitable = pool.filter { it.id !in ids && it.level <= player.level(it.pattern) }
        return suitable.filter { e -> e.worked.main.any { it in slot } }
            // Some muscles have few exercises of their own at home; then it's enough that they help.
            .ifEmpty { if (taken.size < MIN_EXERCISES) suitable.filter { e -> e.worked.helping.any { it in slot } } else emptyList() }
            .ifEmpty { if (taken.size < 2) suitable.filter { e -> e.worked.main.any { it in Muscle.regionOf(slot.first()) } } else emptyList() }
            .maxByOrNull { e ->
                val wanted = player.level(e.pattern) - if (spec.intensity == Intensity.LIGHT) 1 else 0
                var fit = -1.5 * abs(wanted.coerceAtLeast(1) - e.level)
                // At a gym, bands and balls are only the second choice after weights and bars.
                if (e.needs.isNotEmpty()) fit += if (spec.place == Place.GYM && e.needs.any { it in GYM_FIRST }) 3.0 else 1.5
                // The first muscle listed is the one an exercise trains most.
                if (e.worked.main.first() in slot) fit += 1.0
                if (Muscle.regionOf(slot.first()) != Muscle.MIDDLE && e.worked.all.size >= 3 && taken.size < 4) fit += 0.8
                if (e.worked.main in shapes) fit -= if (taken.any { it.worked == e.worked }) 3.0 else 1.0
                // Holding still is for the core and for learning skills.
                if (e.dose.unit == DoseUnit.SECONDS && e.pattern != Pattern.CORE) fit -= 1.0
                fit -= 0.3 * (patterns[e.pattern] ?: 0)
                // A gym has more to offer than one kind of machine.
                if (spec.place == Place.GYM) fit -= 0.7 * taken.count { t -> t.needs.any { it in Exercise.LOADED && it in e.needs } }
                if (ExerciseTag.HEAVY in e.tags && spec.intensity == Intensity.LIGHT) fit -= 2.0
                // Exercises done before make progress visible, but not every time the same.
                if (player.history[e.id].orEmpty().isNotEmpty()) fit += 0.6
                if (e.own) fit += 0.5
                fit + random.nextDouble() * 2.0
            }
    }

    private fun fill(start: WorkoutPlan, exercises: List<Exercise>, extras: List<Exercise>, spec: WorkoutSpec): WorkoutPlan {
        val limit = spec.minutes * 60
        val sets = when (spec.intensity) {
            Intensity.LIGHT -> 2
            Intensity.MODERATE -> 3
            Intensity.HARD -> 4
        }
        var plan = start
        exercises.forEachIndexed { n, e ->
            val next = plan.add(item(e, spec, sets))
            if (next.seconds(book) <= limit || n < MIN_EXERCISES) plan = next
        }
        // Too long even with the fewest exercises: fewer sets, then a shorter frame.
        while (plan.seconds(book) > limit) {
            val i = plan.items.indices.filter { plan.items[it].sets > 1 }.maxByOrNull { plan.items[it].sets * 100 + it }
            plan = when {
                i != null -> plan.replace(i, plan.items[i].copy(sets = plan.items[i].sets - 1))
                plan.coolDown.isNotEmpty() -> plan.copy(coolDown = plan.coolDown.dropLast(1))
                plan.warmUp.size > 1 -> plan.copy(warmUp = plan.warmUp.dropLast(1))
                plan.items.size > 2 -> plan.remove(plan.items.lastIndex)
                else -> break
            }
        }
        extras.forEach { e ->
            val next = plan.add(item(e, spec, sets))
            if (plan.items.size < MAX_EXERCISES && next.seconds(book) <= limit) plan = next
        }
        // Still time left: one more set, the first exercises first.
        var grew = true
        while (grew) {
            grew = false
            plan.items.indices.forEach { i ->
                val item = plan.items[i]
                if (item.sets >= MAX_SETS) return@forEach
                val next = plan.replace(i, item.copy(sets = item.sets + 1))
                if (next.seconds(book) <= limit) { plan = next; grew = true }
            }
        }
        return ordered(plan)
    }

    /** Big lifts first, while the player is fresh; the core last, because the big lifts need it. */
    private fun ordered(plan: WorkoutPlan): WorkoutPlan {
        if (plan.spec.target == Target.SKILL) return plan
        fun weight(item: PlanItem): Int {
            val e = checkNotNull(book.find(item.exerciseId))
            return when {
                ExerciseTag.HEAVY in e.tags -> 0
                e.pattern == Pattern.CORE -> 3
                e.dose.low >= 10 && e.worked.all.size <= 2 -> 2
                else -> 1
            }
        }
        return plan.copy(items = plan.items.sortedBy { weight(it) })
    }

    /** One exercise with sets, repetitions, rest and, when it's known, the weight. */
    fun item(exercise: Exercise, spec: WorkoutSpec, sets: Int = 3): PlanItem {
        val rest = when (spec.intensity) {
            Intensity.LIGHT -> 60
            Intensity.MODERATE -> 90
            Intensity.HARD -> 150
        }.let { if (spec.goal == TrainingGoal.ENDURANCE || exercise.pattern == Pattern.CORE) minOf(it, 60) else it }
            .let { if (exercise.dose.low >= 10 && !exercise.worked.all.any { m -> m == Muscle.LOWER_BACK }) minOf(it, 90) else it }
        val past = player.history[exercise.id].orEmpty()
        if (exercise.dose.unit == DoseUnit.MINUTES) return PlanItem(exercise.id, 1, spec.minutes, rest = 0)
        if (exercise.hasWeight && exercise.dose.unit == DoseUnit.REPS) {
            val range = RepRange.of(spec.intensity, spec.goal, player.adult, exercise)
            val next = Progression.next(exercise, range, past, player.today, player.step)
            return PlanItem(exercise.id, sets, next.amount, range.high, rest, next.weightKg)
        }
        return PlanItem(exercise.id, sets, amount(exercise, spec.intensity, past), rest = rest)
    }

    private fun amount(e: Exercise, intensity: Intensity, past: List<PastSets>): Int {
        val seconds = e.dose.unit == DoseUnit.SECONDS
        val factor = when (intensity) {
            Intensity.LIGHT -> 0.8
            Intensity.MODERATE -> 1.0
            Intensity.HARD -> 1.1
        }
        val known = Progression.nextAmount(e, past, player.today)
            ?: player.maxes[e.id]?.takeIf { it > 0 }?.let { TaskPrescriber.repetitions(it, player.willpower).repsPerSet.coerceAtMost(e.dose.high) }
        val raw = if (known != null) {
            if (intensity == Intensity.LIGHT) known * factor else known.toDouble()
        } else {
            val share = when (intensity) {
                Intensity.LIGHT -> 0.0 + 0.3 * effort
                Intensity.MODERATE -> 0.25 + 0.45 * effort
                Intensity.HARD -> 0.55 + 0.45 * effort
            }
            e.dose.low + (e.dose.high - e.dose.low) * share
        }
        return if (seconds) ((raw / 5).roundToInt() * 5).coerceAtLeast(5) else raw.roundToInt().coerceAtLeast(1)
    }

    private fun muscles(spec: WorkoutSpec): Set<Muscle> = when (spec.target) {
        Target.MUSCLES -> spec.muscles
        Target.SKILL -> spec.skill.ladder.mapNotNull { book.find(it) }.flatMap { it.worked.main }.toSet()
        else -> spec.target.slots.flatten().toSet()
    }

    // --- Before and after ---

    /** Something for the pulse, then joints that will work. Longer for longer workouts. */
    private fun warmUp(spec: WorkoutSpec, muscles: Set<Muscle>): List<PlanItem> {
        val seconds = if (spec.minutes <= 15) 30 else 40
        val count = when {
            spec.minutes <= 10 -> 2
            spec.minutes <= 20 -> 3
            spec.minutes <= 45 -> 4
            else -> 6
        }
        val pulse = listOf("march_cardio", "step_jacks").shuffled(random)
        val joints = MOBILITY.filter { id -> checkNotNull(book.find(id)).worked.all.any { it in muscles } }.shuffled(random)
        return (listOf(pulse[0]) + joints.take(count - 1 - if (count > 4) 1 else 0) + if (count > 4) listOf(pulse[1]) else emptyList())
            .map { PlanItem(it, amount = seconds.halfPerSide(it), rest = 0) }
    }

    /** Stretches for what was trained. */
    private fun coolDown(spec: WorkoutSpec, muscles: Set<Muscle>): List<PlanItem> {
        val count = when {
            spec.minutes <= 10 -> 0
            spec.minutes <= 20 -> 1
            spec.minutes <= 45 -> 2
            else -> 4
        }
        val stretches = COOL_DOWN.filter { id -> checkNotNull(book.find(id)).worked.main.any { it in muscles } }.shuffled(random)
        val picked = mutableListOf<String>()
        stretches.forEach { id ->
            val main = checkNotNull(book.find(id)).worked.main
            if (picked.size < count && picked.none { p -> checkNotNull(book.find(p)).worked.main == main }) picked += id
        }
        return picked.map { PlanItem(it, amount = 40.halfPerSide(it), rest = 0) }
    }

    private fun Int.halfPerSide(id: String) = if (checkNotNull(book.find(id)).let { it.dose.perSide && it.dose.unit == DoseUnit.SECONDS }) this / 2 else this

    // --- Cardio ---

    private fun cardio(spec: WorkoutSpec): WorkoutPlan {
        val fitting = possible.filter { it.cardio?.kind == spec.cardio && it.cardio.format == spec.format }
        val level = player.level(Pattern.CARDIO) + if (spec.intensity == Intensity.LIGHT) 0 else 1
        val exercise = fitting.filter { it.level <= level }.maxByOrNull { it.level + random.nextDouble() } ?: fitting.minByOrNull { it.level }
            ?: possible.filter { it.cardio?.kind == spec.cardio }.minByOrNull { it.level }
            ?: checkNotNull(book.find("march_cardio"))
        val minutes = spec.meters?.let { estimateMinutes(spec.cardio, it) } ?: spec.minutes
        return WorkoutPlan(spec.title, spec, listOf(PlanItem(exercise.id, 1, minutes, rest = 0)))
    }

    // --- HIIT ---

    private fun hiit(spec: WorkoutSpec): WorkoutPlan {
        val muscles = muscles(spec)
        val counted = spec.hiit.work == 0
        val light = spec.intensity == Intensity.LIGHT
        val suitable = possible.filter { e ->
            (!light || ExerciseTag.LOW_IMPACT in e.tags) && (!counted || e.dose.unit == DoseUnit.REPS) &&
                e.level <= player.level(e.pattern).coerceAtLeast(if (light) 1 else 2) && (spec.target == Target.FULL_BODY || e.worked.main.any { it in muscles })
        }
        val quick = suitable.filter { ExerciseTag.HIIT in it.tags }
        // Too few: calm bodyweight exercises work in intervals too.
        val pool = if (quick.size >= MIN_HIIT) quick else quick + suitable.filter { it.pattern.isStrength && it.needs.isEmpty() && it !in quick }
        val warmUp = warmUp(spec, muscles)
        val coolDown = coolDown(spec, muscles)
        val wanted = when {
            spec.hiit == HiitFormat.TABATA -> 4
            spec.minutes <= 10 -> 4
            spec.minutes <= 20 -> 5
            else -> 6
        }
        val picked = mutableListOf<Exercise>()
        repeat(wanted) {
            pool.filter { it !in picked }.maxByOrNull { e ->
                // Neighbors should train different things, so one can rest while the other works.
                val before = picked.lastOrNull()
                var fit = random.nextDouble() * 1.5
                if (before != null && before.worked.main.any { it in e.worked.main }) fit -= 1.0
                if (before != null && before.pattern == e.pattern) fit -= 0.7
                fit -= 0.4 * picked.count { it.pattern == e.pattern }
                if (e.needs.isNotEmpty()) fit += 0.5
                fit
            }?.let { picked += it }
        }
        val items = picked.map { e ->
            val amount = if (counted) (amount(e, Intensity.LIGHT, emptyList()) * if (spec.intensity == Intensity.HARD) 1.2 else 0.9).roundToInt().coerceAtLeast(3) else spec.hiit.work
            PlanItem(e.id, 1, if (counted) amount.coerceAtMost(EMOM_MAX_REPS / if (e.dose.perSide) 2 else 1) else amount, rest = spec.hiit.rest)
        }
        val one = WorkoutPlan(spec.title, spec, items, warmUp, coolDown, rounds = 1)
        val limit = spec.minutes * 60
        var rounds = 1
        while (rounds < 90 && one.copy(rounds = rounds + 1).seconds(book) <= limit) rounds++
        return one.copy(rounds = rounds)
    }

    // --- Flexibility and balance ---

    private fun flexibility(spec: WorkoutSpec): WorkoutPlan {
        val tagged = possible.filter { spec.flex.tag in it.tags }
        val pool = tagged.filter { e -> e.worked.main.any { it in spec.area.muscles } && (spec.area != FlexArea.SPLITS || ExerciseTag.SPLITS in e.tags) }
            .ifEmpty { possible.filter { ExerciseTag.STRETCH in it.tags && (if (spec.area == FlexArea.SPLITS) ExerciseTag.SPLITS in it.tags else it.worked.main.any { m -> m in spec.area.muscles }) } }
            .filter { it.level <= if (spec.intensity == Intensity.LIGHT) 1 else if (spec.intensity == Intensity.HARD) 3 else 2 }
            .ifEmpty { tagged.ifEmpty { possible.filter { ExerciseTag.STRETCH in it.tags } } }
        val hold = if (spec.intensity == Intensity.HARD) 45 else 30
        fun item(e: Exercise): PlanItem = when (e.dose.unit) {
            DoseUnit.REPS -> PlanItem(e.id, 1, (e.dose.low + e.dose.high) / 2, rest = CHANGE)
            else -> PlanItem(e.id, 1, hold.coerceIn(minOf(e.dose.low, 30), maxOf(e.dose.high, 30)), rest = CHANGE)
        }
        val opening = pool.filter { it.id in OPENING }
        val closing = pool.filter { it.id in CLOSING }
        val middle = pool.filter { it !in opening && it !in closing }.shuffled(random)
        val spread = middle.sortedBy { e -> middle.filter { it.worked.main == e.worked.main }.indexOf(e) }
        val limit = spec.minutes * 60
        val end = if (spec.flex == FlexStyle.YOGA || spec.flex == FlexStyle.BEFORE_BED) closing.take(1).map { item(it) } else emptyList()
        var body = opening.take(1).map { item(it) }

        fun plan(list: List<PlanItem>) = WorkoutPlan(spec.title, spec, list + end)
        (spread + opening.drop(1) + if (end.isEmpty()) closing else closing.drop(1)).forEach { e ->
            if (plan(body + item(e)).seconds(book) <= limit) body = body + item(e)
        }
        val maxSets = if (spec.intensity == Intensity.LIGHT) 2 else 3
        var result = plan(body)
        for (sets in 2..maxSets + 2) {
            result.items.indices.forEach { i ->
                val next = result.replace(i, result.items[i].copy(sets = sets))
                if (next.seconds(book) <= limit) result = next
            }
        }
        // Few exercises and lots of time: hold longer.
        while (true) {
            val next = result.copy(items = result.items.map { if (book.find(it.exerciseId)?.dose?.unit == DoseUnit.SECONDS) it.copy(amount = it.amount + 15) else it })
            if (next == result || next.items.any { it.amount > 120 } || next.seconds(book) > limit) break
            result = next
        }
        // From standing to lying, so nobody gets up and down all the time.
        return result.copy(items = result.items.sortedBy { item -> POSITIONS.indexOf(item.exerciseId).let { if (it < 0) 0 else it } })
    }

    private fun balance(spec: WorkoutSpec): WorkoutPlan {
        val light = spec.intensity == Intensity.LIGHT
        val level = if (light) 1 else maxOf(player.level(Pattern.BALANCE), player.level(Pattern.AGILITY))
        val pool = possible.filter { e ->
            e.level <= maxOf(2, player.level(e.pattern)) && when (spec.balance) {
                BalanceKind.MIXED -> e.pattern == Pattern.BALANCE || (e.pattern == Pattern.AGILITY && (ExerciseTag.FOOTWORK in e.tags || ExerciseTag.REACTION in e.tags || ExerciseTag.JUMP in e.tags))
                BalanceKind.BALANCE -> e.pattern == Pattern.BALANCE
                BalanceKind.FOOTWORK -> ExerciseTag.FOOTWORK in e.tags
                BalanceKind.JUMPS -> ExerciseTag.JUMP in e.tags
                BalanceKind.REACTION -> ExerciseTag.REACTION in e.tags || e.id == "bag_punches"
            }
        }
        val picked = mutableListOf<Exercise>()
        repeat(MAX_EXERCISES) { n ->
            val wanted = if (n % 2 == 0) Pattern.BALANCE else Pattern.AGILITY
            pool.filter { it !in picked }.maxByOrNull { e ->
                -0.8 * abs(level - e.level) + (if (light && ExerciseTag.LOW_IMPACT in e.tags) 1.0 else 0.0) + (if (spec.balance == BalanceKind.MIXED && e.pattern == wanted) 1.5 else 0.0) + (if (e.needs.isNotEmpty()) 0.5 else 0.0) + random.nextDouble() * 1.5
            }?.let { picked += it }
        }
        val muscles = setOf(Muscle.CALVES, Muscle.GLUTES, Muscle.FRONT_THIGHS)
        val start = WorkoutPlan(spec.title, spec, emptyList(), warmUp(spec, muscles), coolDown(spec, muscles))
        return fill(start, picked.take(4), picked.drop(4), spec.copy(goal = TrainingGoal.ENDURANCE)).copy(spec = spec)
    }

    // --- Changing a plan ---

    /** Exercises that can take the place of [exercise] in [spec], best first. */
    fun alternatives(exercise: Exercise, spec: WorkoutSpec, taken: Set<String>): List<Exercise> {
        val related = setOfNotNull(book.easier(exercise)) + book.harder(exercise)
        return possible
            .filter { it.id != exercise.id && it.id !in taken && (it.cardio == null) == (exercise.cardio == null) }
            .filter { e ->
                e in related || when {
                    spec.type == TrainingType.HIIT -> ExerciseTag.HIIT in e.tags
                    spec.type == TrainingType.CARDIO -> e.cardio?.kind?.places?.contains(spec.place) == true
                    spec.type == TrainingType.CALISTHENICS && !e.isCalisthenics -> false
                    else -> e.pattern.isStrength == exercise.pattern.isStrength && e.worked.main.any { it in exercise.worked.main }
                }
            }
            .filter { !(spec.type == TrainingType.HIIT && spec.hiit.work == 0) || it.dose.unit == DoseUnit.REPS }
            .sortedByDescending { e ->
                (if (e in related) 2.0 else 0.0) + e.worked.main.count { it in exercise.worked.main } * 1.0 - 0.7 * abs(e.level - exercise.level) + (if (e.needs.isNotEmpty()) 0.3 else 0.0)
            }
    }

    /** Puts [exercise] in the place of item [index], keeping its sets and rest. */
    fun replace(plan: WorkoutPlan, index: Int, exercise: Exercise): WorkoutPlan {
        val old = plan.items[index]
        return plan.replace(index, itemFor(plan, exercise, old.sets).copy(rest = old.rest, withNext = old.withNext))
    }

    fun itemFor(plan: WorkoutPlan, exercise: Exercise, sets: Int = 3): PlanItem {
        val spec = plan.spec
        return when {
            spec.type == TrainingType.HIIT && spec.hiit.work > 0 -> PlanItem(exercise.id, 1, spec.hiit.work, rest = spec.hiit.rest)
            spec.type == TrainingType.CARDIO -> PlanItem(exercise.id, 1, plan.items.firstOrNull()?.amount ?: spec.minutes, rest = 0)
            else -> item(exercise, spec, sets)
        }
    }

    /** Updates weights and repetitions of a saved workout to the player's progress since then. */
    fun refresh(plan: WorkoutPlan): WorkoutPlan = plan.copy(
        items = plan.items.map { old ->
            val e = book.find(old.exerciseId) ?: return@map old
            if (plan.isHiit || !e.hasWeight || e.dose.unit != DoseUnit.REPS) return@map old
            val range = RepRange(old.upTo?.let { top -> minOf(old.amount, top) } ?: old.amount, old.upTo ?: (old.amount + 2))
            val low = maxOf(1, minOf(range.low, range.high - 2))
            val next = Progression.next(e, RepRange(low, range.high), player.history[e.id].orEmpty(), player.today, player.step)
            old.copy(amount = next.amount, upTo = range.high, weightKg = next.weightKg ?: old.weightKg)
        },
    )

    companion object {
        private const val MIN_EXERCISES = 3
        private const val MAX_EXERCISES = 10
        private const val MIN_HIIT = 5
        private const val MAX_SETS = 5
        private const val CHANGE = 6
        private const val EMOM_MAX_REPS = 15
        private val GYM_FIRST = Exercise.LOADED + setOf(Equipment.PULL_UP_BAR, Equipment.DIP_BARS, Equipment.RINGS)
        private val MOBILITY = listOf("arm_circles", "hip_circles", "leg_swings", "ankle_rocks", "cat_cow", "lunge_rotation", "deep_squat", "thread_needle")
        private val COOL_DOWN = listOf(
            "quad_stretch", "hip_flexor", "hamstring", "calf_stretch", "figure_four", "butterfly", "childs_pose", "lat_stretch", "door_chest",
            "shoulder_cross", "triceps_stretch", "biceps_stretch", "wrist_stretch", "cobra", "spinal_twist", "knees_to_chest",
        )
        private val OPENING = setOf("cat_cow", "neck_stretch", "arm_circles")
        private val CLOSING = setOf("rest_pose", "legs_up_wall")
        private val POSITIONS = listOf(
            // On hands and knees to start with, then standing
            "cat_cow", "neck_stretch", "arm_circles", "hip_circles", "leg_swings", "ankle_rocks", "band_pass", "shoulder_cross", "triceps_stretch",
            "biceps_stretch", "wrist_stretch", "door_chest", "standing_side_bend", "chair_pose", "warrior_one", "warrior_two", "triangle", "tree_pose",
            "quad_stretch", "calf_stretch", "hamstring", "deep_squat",
            // Kneeling
            "down_dog", "low_lunge", "lunge_rotation", "hip_flexor", "half_split", "front_split", "pigeon", "thread_needle", "frog", "lat_stretch", "childs_pose",
            // Sitting
            "foam_calves", "foam_glutes", "butterfly", "straddle", "forward_fold",
            // Lying
            "foam_front", "foam_back", "cobra", "figure_four", "knees_to_chest", "spinal_twist", "legs_up_wall", "rest_pose",
        )

        /** Rough time for a distance at an easy pace. */
        fun estimateMinutes(kind: CardioKind, meters: Int): Int {
            val kmh = when (kind) {
                CardioKind.WALK -> 5.0
                CardioKind.RUN, CardioKind.TREADMILL -> 8.5
                CardioKind.RIDE -> 18.0
                CardioKind.BIKE -> 25.0
                CardioKind.ROWER -> 11.0
                CardioKind.ELLIPTICAL -> 8.0
                CardioKind.SWIM -> 2.0
                else -> 6.0
            }
            return (meters / 1_000.0 / kmh * 60).roundToInt().coerceAtLeast(1)
        }
    }
}
