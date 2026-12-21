package com.levelupirl.domain.training

import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.training.Pattern.*
import com.levelupirl.domain.willpower.TaskPrescriber
import com.levelupirl.domain.willpower.Willpower
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/** What a workout is for. [slots] lists what to include, most important first. */
enum class WorkoutFocus(val label: String, val slots: List<Pattern>, val subStats: Set<SubStat>) {
    FULL_BODY("Full body", listOf(SQUAT, PUSH, HINGE, PULL, CORE, AGILITY), emptySet()),
    UPPER_BODY("Upper body", listOf(PUSH, PULL, PUSH, PULL, CORE), setOf(SubStat.UPPER_BODY)),
    LOWER_BODY("Legs", listOf(SQUAT, HINGE, SQUAT, HINGE, BALANCE, SQUAT), setOf(SubStat.LOWER_BODY)),
    CORE_ONLY("Core", listOf(CORE, CORE, CORE, CORE, HINGE), setOf(SubStat.CORE)),
    CIRCUIT("Endurance circuit", listOf(SQUAT, PUSH, AGILITY, HINGE, PULL, CORE, AGILITY), setOf(SubStat.MUSCULAR_ENDURANCE)),
    CARDIO_AGILITY("Cardio & agility", listOf(CARDIO, AGILITY, AGILITY, AGILITY), setOf(SubStat.CARDIO, SubStat.AGILITY, SubStat.REACTION)),
    BALANCE_MOBILITY("Balance & stretching", listOf(BALANCE, MOBILITY, MOBILITY, BALANCE, MOBILITY, MOBILITY, MOBILITY, BALANCE), setOf(SubStat.BALANCE)),
    ;

    companion object {
        /** Trains the weakest measured physical skill; the whole body when nothing stands out or was measured. */
        fun recommended(scores: Map<SubStat, Double>): WorkoutFocus {
            val physical = scores.filterKeys { it.parent == Stat.STR || it.parent == Stat.DEX }
            val weakest = physical.minByOrNull { it.value } ?: return FULL_BODY
            if (physical.values.max() - weakest.value < 5) return FULL_BODY
            return entries.first { weakest.key in it.subStats }
        }
    }
}

/** One exercise of a workout: [sets] times [amount] (reps, seconds or minutes, see the exercise's dose). */
data class WorkoutItem(val exercise: Exercise, val sets: Int, val amount: Int, val done: Boolean = false) {
    fun doseLabel(): String {
        val side = if (exercise.dose.perSide) " per side" else ""
        return when (exercise.dose.unit) {
            DoseUnit.REPS -> "$sets × $amount$side"
            DoseUnit.SECONDS -> "$sets × $amount s$side"
            DoseUnit.MINUTES -> "$amount min"
        }
    }

    internal fun seconds(rest: Int): Int {
        val sides = if (exercise.dose.perSide) 2 else 1
        return when (exercise.dose.unit) {
            DoseUnit.REPS -> sets * (amount * SECONDS_PER_REP * sides + rest)
            DoseUnit.SECONDS -> sets * (amount * sides + rest)
            DoseUnit.MINUTES -> amount * 60
        }
    }

    private companion object {
        const val SECONDS_PER_REP = 3
    }
}

/** What to log for the finished part of a workout. */
data class WorkoutLog(val activityId: String, val minutes: Int, val gains: Map<SubStat, Double>)

data class Workout(val focus: WorkoutFocus, val items: List<WorkoutItem>) {
    private val warmUpSeconds get() = if (focus == WorkoutFocus.BALANCE_MOBILITY) 120 else 240
    private val coolDownSeconds get() = if (focus == WorkoutFocus.BALANCE_MOBILITY) 0 else 120

    val restSeconds: (Exercise) -> Int = { if (focus == WorkoutFocus.CIRCUIT) CIRCUIT_REST else it.pattern.restSeconds }

    private val itemSeconds get() = items.sumOf { it.seconds(restSeconds(it.exercise)) }

    /** Estimated length including rests, warm-up and cool-down. */
    val minutes: Int get() = ((itemSeconds + warmUpSeconds + coolDownSeconds) / 60.0).roundToInt()

    val finished: Boolean get() = items.all { it.done }

    fun toggle(index: Int): Workout = copy(items = items.mapIndexed { i, item -> if (i == index) item.copy(done = !item.done) else item })

    /** The ticked exercises as one activity log, or null when nothing was done. */
    fun log(): WorkoutLog? {
        val done = items.filter { it.done }
        if (done.isEmpty()) return null
        val stretch = minutes * 60.0 / itemSeconds // warm-up and cool-down count with the exercises they belong to
        val gains = mutableMapOf<SubStat, Double>()
        var total = 0.0
        done.forEach { item ->
            val m = item.seconds(restSeconds(item.exercise)) / 60.0 * stretch
            total += m
            item.exercise.pattern.gainPerMinute.forEach { (sub, perMinute) -> gains.merge(sub, perMinute * m, Double::plus) }
        }
        val activity = done.firstNotNullOfOrNull { it.exercise.activityId } ?: when (focus) {
            WorkoutFocus.BALANCE_MOBILITY -> "yoga"
            WorkoutFocus.CARDIO_AGILITY -> "sports"
            else -> "strength_workout"
        }
        return WorkoutLog(activity, total.roundToInt().coerceAtLeast(1), gains)
    }

    /** One line of text, to keep a running workout when the app closes. */
    fun encode(): String = focus.name + "|" + items.joinToString(";") { "${it.exercise.id},${it.sets},${it.amount},${if (it.done) 1 else 0}" }

    companion object {
        const val CIRCUIT_REST = 20

        fun decode(text: String): Workout? = runCatching {
            val (focus, items) = text.split('|')
            Workout(
                WorkoutFocus.valueOf(focus),
                items.split(';').map { line ->
                    val (id, sets, amount, done) = line.split(',')
                    WorkoutItem(checkNotNull(Exercises.find(id)), sets.toInt(), amount.toInt(), done == "1")
                },
            )
        }.getOrNull()
    }
}

/**
 * Builds workouts from the equipment at hand, the player's level in each skill and hidden willpower.
 *
 * @param equipment what can be used today; bodyweight exercises are always possible
 * @param scores measured sub-stats; skills without a score start at beginner level
 * @param maxes measured maximum per exercise id, in reps or seconds
 */
class WorkoutGenerator(
    private val equipment: Set<Equipment>,
    private val scores: Map<SubStat, Double>,
    private val willpower: Double,
    private val maxes: Map<String, Int> = emptyMap(),
    private val random: Random = Random.Default,
) {
    private val possible = Exercises.possibleWith(equipment)
    private val effort = (Willpower.intensity(willpower) - Willpower.MIN_INTENSITY) / (Willpower.MAX_INTENSITY - Willpower.MIN_INTENSITY)

    fun generate(focus: WorkoutFocus, minutes: Int): Workout {
        val picked = mutableListOf<Exercise>()
        fun pickInto(list: MutableList<Exercise>, slot: Pattern) {
            pick(slot, focus, (picked + list).map { it.id }.toSet())?.let { list += it }
        }
        focus.slots.forEach { pickInto(picked, it) }
        // Long workouts go through the slots again with other exercises.
        val extras = mutableListOf<Exercise>()
        repeat(2) { focus.slots.filter { it != CARDIO }.forEach { pickInto(extras, it) } }

        val main = picked.firstOrNull { it.pattern == CARDIO }
        val empty = Workout(focus, emptyList())
        val overhead = empty.minutes
        if (main != null) {
            val share = if (main.solo) 1.0 else CARDIO_SHARE
            val block = WorkoutItem(main, 1, ((minutes - overhead) * share).roundToInt().coerceAtLeast(5))
            val drills = if (main.solo) emptyList() else picked.filter { it != main }
            return fill(Workout(focus, listOf(block)), drills, extras.takeUnless { main.solo }.orEmpty(), minutes, minItems = 2)
        }
        return fill(empty, picked, extras, minutes, minItems = 3)
    }

    /** The same workout with exercise [index] replaced by another one for the same purpose, if there is one. */
    fun swap(workout: Workout, index: Int): Workout {
        val old = workout.items[index]
        val other = pick(old.exercise.pattern, workout.focus, workout.items.map { it.exercise.id }.toSet(), anyLevel = true) ?: return workout
        val item = if (other.dose.unit == DoseUnit.MINUTES) WorkoutItem(other, 1, old.amount) else WorkoutItem(other, old.sets, amount(other))
        return workout.copy(items = workout.items.toMutableList().also { it[index] = item })
    }

    /** Adds as many [exercises] as fit, then more sets while there is time, then [extras]. */
    private fun fill(start: Workout, exercises: List<Exercise>, extras: List<Exercise>, minutes: Int, minItems: Int): Workout {
        var w = start
        for (e in exercises) {
            val next = w.plus(e)
            if (next.minutes > minutes && w.items.size >= minItems) break
            w = next
        }
        // Too long even with the fewest exercises: shorten the last ones.
        while (w.minutes > minutes) {
            val i = w.items.indexOfLast { it.sets > 1 }
            if (i < 0) break
            w = w.copy(items = w.items.toMutableList().also { it[i] = it[i].copy(sets = it[i].sets - 1) })
        }
        w = addSets(w, minutes)
        for (e in extras) {
            val next = w.plus(e)
            if (next.minutes <= minutes) w = addSets(next, minutes)
        }
        return w
    }

    private fun Workout.plus(e: Exercise) = copy(items = items + WorkoutItem(e, if (e.pattern == MOBILITY) 1 else 2, amount(e)))

    private fun addSets(start: Workout, minutes: Int): Workout {
        var w = start
        var grew = true
        while (grew) {
            grew = false
            w.items.forEachIndexed { i, item ->
                if (item.exercise.dose.unit == DoseUnit.MINUTES || item.sets >= maxSets(item.exercise)) return@forEachIndexed
                val next = w.copy(items = w.items.toMutableList().also { it[i] = item.copy(sets = item.sets + 1) })
                if (next.minutes <= minutes) { w = next; grew = true }
            }
        }
        return w
    }

    private fun maxSets(e: Exercise) = if (e.pattern == MOBILITY || e.pattern == BALANCE) 3 else 4

    /**
     * Prefers exercises at the player's level and ones that use the player's equipment, with some
     * variety. Never harder than the player's level.
     */
    private fun pick(pattern: Pattern, focus: WorkoutFocus, exclude: Set<String>, anyLevel: Boolean = false): Exercise? {
        val level = level(pattern, focus)
        return possible
            .filter { it.pattern == pattern && it.id !in exclude && it.level <= level }
            .maxByOrNull { e ->
                val fit = when {
                    anyLevel -> 0.0
                    // A swim or a ride suits every level: the pace makes it hard, not the exercise.
                    pattern == CARDIO -> -0.5 * abs(level - e.level)
                    else -> -1.5 * abs(level - e.level)
                }
                fit + (if (e.needs.isNotEmpty()) 1.0 else 0.0) + random.nextDouble() * 2.0
            }
    }

    private fun level(pattern: Pattern, focus: WorkoutFocus): Int {
        val score = scores[pattern.subStat] ?: return 1
        val level = when {
            score < 95 -> 1
            score < 115 -> 2
            else -> 3
        }
        // A circuit is long and hardly has rests, so its exercises are easier.
        return if (focus == WorkoutFocus.CIRCUIT) (level - 1).coerceAtLeast(1) else level
    }

    private fun amount(e: Exercise): Int {
        val dose = e.dose
        maxes[e.id]?.takeIf { it > 0 }?.let { max ->
            // Measured directly, so it can match the player's own limit.
            return TaskPrescriber.repetitions(max, willpower).repsPerSet.coerceAtMost(dose.high)
        }
        val raw = dose.low + (dose.high - dose.low) * (MIN_EFFORT + (1 - MIN_EFFORT) * effort)
        return if (dose.unit == DoseUnit.SECONDS) (raw / 5).roundToInt() * 5 else raw.roundToInt()
    }

    private companion object {
        const val CARDIO_SHARE = 0.65
        const val MIN_EFFORT = 0.25
    }
}
