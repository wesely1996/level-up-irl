package com.levelupirl.domain.training

import com.levelupirl.domain.stats.SubStat
import kotlinx.serialization.Serializable
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * A running workout. Nothing here counts time: everything is worked out from saved start times, so it stays right
 * when the phone sleeps, the app is closed or the phone restarts. All times are in milliseconds since 1970.
 *
 * Every function returns a new session; [now] always comes from the caller.
 */
@Serializable
data class Session(
    val plan: WorkoutPlan,
    val startedAt: Long,
    /** Index of the current step in [Timeline.steps]; the number of steps when everything is done. */
    val index: Int = 0,
    /** When the current step started, moved forward by pauses. */
    val stepAt: Long = startedAt,
    /** Seconds added to or taken from the current step. */
    val extra: Int = 0,
    val pausedAt: Long? = null,
    val pausedMs: Long = 0,
    /** Paused by the app, because nothing happened for a long time. */
    val pausedByApp: Boolean = false,
    val finishedAt: Long? = null,
    val done: List<DoneSet> = emptyList(),
    /** Only ticks, no timers. */
    val simple: Boolean = false,
    /** Ticked items in simple mode. */
    val ticked: Set<Int> = emptySet(),
    /** Finished rounds of [HiitFormat.MOST_ROUNDS]. */
    val rounds: Int = 0,
    /** Measured by GPS or typed in, for the current or last cardio block. */
    val meters: Double? = null,
    /** The running step is recorded with GPS. */
    val gps: Boolean = false,
    /** Last time the player did something. */
    val touchedAt: Long = startedAt,
) {
    val isPaused: Boolean get() = pausedAt != null
    val isFinished: Boolean get() = finishedAt != null

    fun steps(book: ExerciseBook): List<Step> = Timeline.steps(plan, book)

    fun step(steps: List<Step>): Step? = steps.getOrNull(index)

    /** Seconds since the current step began, without pauses. */
    fun elapsed(now: Long): Int = (((pausedAt ?: now) - stepAt) / 1_000).coerceAtLeast(0).toInt()

    fun length(step: Step): Int? = step.seconds?.let { (it + extra).coerceAtLeast(1) }

    /** Seconds left in the current step, or null when it has no end. */
    fun left(step: Step, now: Long): Int? = length(step)?.let { len -> (len - ((pausedAt ?: now) - stepAt) / 1_000.0).let { ceil(it).toInt() }.coerceIn(0, len) }

    /** Seconds of real training time, without pauses. */
    fun activeSeconds(now: Long): Int = (((finishedAt ?: pausedAt ?: now) - startedAt - pausedMs) / 1_000).coerceAtLeast(0).toInt()

    /** Moves past every timed step that has ended by [now], and pauses a workout nobody is doing any more. */
    fun catchUp(steps: List<Step>, now: Long): Session {
        if (simple || isPaused || isFinished) return this
        var s = this
        while (true) {
            val step = s.step(steps) ?: return s.finish(s.stepAt)
            val length = s.length(step)
            if (length == null) {
                val limit = s.idleLimit(step)
                return if (now - s.stepAt >= limit) s.copy(pausedAt = s.stepAt + limit, pausedByApp = true) else s
            }
            val end = s.stepAt + length * 1_000L
            if (now < end) return s
            s = s.complete(step, null).goTo(s.index + 1, end)
        }
    }

    private fun idleLimit(step: Step): Long = when {
        step.goalMeters != null -> MAX_CARDIO_MS
        step.goalSeconds != null -> maxOf(MAX_CARDIO_MS / 2, step.goalSeconds * 2_000L)
        else -> IDLE_MS
    }

    /** The player ends the current step, with what was really done. */
    fun next(steps: List<Step>, now: Long, result: DoneSet? = null): Session {
        val step = step(steps) ?: return finish(now)
        return resume(now).let { it.complete(step, result, it.elapsed(now)).goTo(index + 1, now) }.finishIfOver(steps, now).copy(touchedAt = now)
    }

    /** Leaves out the current step without counting it. A skipped set also skips the rest after it. */
    fun skip(steps: List<Step>, now: Long): Session {
        val step = step(steps) ?: return finish(now)
        var to = index + 1
        if (step.isTraining && steps.getOrNull(to)?.kind == StepKind.REST) to++
        return resume(now).goTo(to, now).finishIfOver(steps, now).copy(touchedAt = now)
    }

    /** Leaves out everything that is left of the current exercise, or of the warm-up. */
    fun skipExercise(steps: List<Step>, now: Long): Session {
        val step = step(steps) ?: return finish(now)
        val frame = step.kind == StepKind.WARM_UP || step.kind == StepKind.COOL_DOWN
        var to = index + 1
        while (to < steps.size && (if (frame) steps[to].kind == step.kind else steps[to].item == step.item && steps[to].kind != StepKind.COOL_DOWN)) to++
        return resume(now).goTo(to, now).finishIfOver(steps, now).copy(touchedAt = now)
    }

    /** One step back. Its result is forgotten, so it can be entered again. */
    fun back(steps: List<Step>, now: Long): Session {
        // Rests are only pauses between things, so going back goes to the thing itself.
        var to = index - 1
        while (to > 0 && steps[to].kind == StepKind.REST) to--
        if (to < 0) return this
        return resume(now).copy(done = done.filter { it.step < to }, finishedAt = null).goTo(to, now).copy(touchedAt = now)
    }

    fun addTime(seconds: Int): Session = copy(extra = extra + seconds)

    fun pause(now: Long): Session = if (isPaused || isFinished) this else copy(pausedAt = now, touchedAt = now)

    fun resume(now: Long): Session {
        val since = pausedAt ?: return this
        val gap = (now - since).coerceAtLeast(0)
        return copy(pausedAt = null, pausedByApp = false, pausedMs = pausedMs + gap, stepAt = stepAt + gap, touchedAt = now)
    }

    fun finish(now: Long): Session = if (isFinished) this else resume(now).copy(finishedAt = now)

    /** Ends early, keeping a cardio block that was running. */
    fun stop(steps: List<Step>, now: Long): Session {
        val step = step(steps)
        val cardio = step != null && step.isTraining && (step.kind == StepKind.CARDIO || plan.spec.type == TrainingType.CARDIO)
        val s = if (cardio && elapsed(now) >= MIN_PART) complete(checkNotNull(step), null, elapsed(now)) else this
        return s.finish(now)
    }

    /** Adds a lighter set before the real ones; the step stays the same. */
    fun warmUp(set: DoneSet, now: Long): Session = resume(now).let { it.copy(done = it.done + set.copy(warmUp = true, step = index), stepAt = now, touchedAt = now) }

    fun roundDone(now: Long): Session = copy(rounds = rounds + 1, touchedAt = now)

    fun tick(item: Int): Session = copy(ticked = if (item in ticked) ticked - item else ticked + item)

    fun withMeters(value: Double?): Session = copy(meters = value)

    /** Corrects a set after it was entered. */
    fun correct(index: Int, set: DoneSet): Session = copy(done = done.mapIndexed { i, old -> if (i == index) set else old })

    private fun goTo(to: Int, at: Long) = copy(index = to, stepAt = at, extra = 0)

    private fun finishIfOver(steps: List<Step>, now: Long) = if (index >= steps.size) finish(now) else this

    private fun complete(step: Step, result: DoneSet?, seconds: Int? = null): Session {
        val item = plan.items.getOrNull(step.item)
        val set: DoneSet? = when {
            result != null -> result
            !step.isTraining || item == null -> null
            step.kind == StepKind.ROUNDS -> null
            step.exerciseId == null -> null
            // A tap ends a hold early; the real time counts.
            else -> {
                val length = length(step)
                val time = if (seconds != null && length != null) minOf(seconds, length) else seconds ?: length ?: 0
                val reps = if (plan.isHiit && plan.spec.hiit == HiitFormat.EVERY_MINUTE) item.amount else null
                if (time < 1) null else DoneSet(step.exerciseId, step.item, reps = reps, seconds = if (reps == null) time else null)
            }
        }
        return if (set == null) this else copy(done = done + set.copy(step = index))
    }

    companion object {
        /** A set doesn't take longer than this. */
        const val IDLE_MS = 20 * 60_000L

        /** Long bike rides exist, but a day doesn't. */
        const val MAX_CARDIO_MS = 6 * 3_600_000L
        private const val MIN_PART = 60
    }
}

/** What a finished session is worth: one activity with minutes and trained skills. */
data class WorkoutResult(
    val activityId: String,
    val seconds: Int,
    val gains: Map<SubStat, Double>,
    val sets: List<DoneSet>,
    /** Kilograms times repetitions; both hands count. */
    val liftedKg: Double,
    val meters: Double?,
) {
    val minutes: Int get() = (seconds / 60.0).roundToInt().coerceAtLeast(1)

    companion object {
        private val STRENGTH_LIKE = setOf(TrainingType.STRENGTH, TrainingType.CALISTHENICS)

        /** Null when nothing was trained, for example after only the warm-up. */
        fun of(session: Session, book: ExerciseBook, now: Long): WorkoutResult? {
            val plan = session.plan
            val sets = when {
                session.simple -> session.ticked.sorted().mapNotNull { i -> plan.items.getOrNull(i)?.let { i to it } }.flatMap { (i, item) -> planned(item, i, book, plan) }
                plan.spec.hiit == HiitFormat.MOST_ROUNDS && plan.isHiit -> List(session.rounds) { plan.items.withIndex().toList() }.flatten()
                    .map { (i, item) -> DoneSet(item.exerciseId, i, reps = item.amount) }
                // Fast and easy parts together are one run, ride or swim.
                plan.spec.type == TrainingType.CARDIO && plan.items.size == 1 ->
                    session.done.take(1).map { it.copy(seconds = session.activeSeconds(now), meters = session.meters) }
                else -> session.done
            }.filter { book.find(it.exerciseId) != null }
            if (sets.none { !it.warmUp }) return null

            val seconds = if (session.simple) {
                // Only ticks: use the planned length, for the ticked share.
                val all = plan.items.sumOf { weight(it, book) }.coerceAtLeast(1)
                val done = session.ticked.sumOf { i -> plan.items.getOrNull(i)?.let { weight(it, book) } ?: 0 }
                plan.seconds(book) * done / all
            } else {
                session.activeSeconds(now)
            }

            val gains = mutableMapOf<SubStat, Double>()
            val shares = sets.filter { !it.warmUp }.groupBy { it.exerciseId }.mapValues { (id, list) ->
                val e = checkNotNull(book.find(id))
                list.sumOf { s -> s.seconds ?: ((s.reps ?: 0) * 3 + 40) * (if (e.dose.perSide) 2 else 1) }.toDouble()
            }
            val total = shares.values.sum().coerceAtLeast(1.0)
            shares.forEach { (id, share) ->
                checkNotNull(book.find(id)).pattern.gainPerMinute.forEach { (sub, perMinute) -> gains.merge(sub, perMinute * seconds / 60.0 * share / total, Double::plus) }
            }
            return WorkoutResult(
                activityId = activity(plan, sets, book),
                seconds = seconds.coerceAtLeast(1),
                gains = gains,
                sets = sets,
                liftedKg = sets.sumOf { lifted(it, book) },
                meters = sets.mapNotNull { it.meters }.takeIf { it.isNotEmpty() }?.sum() ?: session.meters,
            )
        }

        fun lifted(set: DoneSet, book: ExerciseBook): Double {
            val e = book.find(set.exerciseId) ?: return 0.0
            val sides = if (e.dose.perSide) 2 else 1
            return (set.weightKg ?: 0.0) * (set.reps ?: 0) * sides * if (e.perHand) 2 else 1
        }

        private fun weight(item: PlanItem, book: ExerciseBook) = book.find(item.exerciseId)?.let { item.sets * (Timeline.setSeconds(item, it) + item.rest) } ?: 0

        private fun planned(item: PlanItem, index: Int, book: ExerciseBook, plan: WorkoutPlan): List<DoneSet> {
            val e = book.find(item.exerciseId) ?: return emptyList()
            val sets = if (plan.isHiit) plan.rounds else item.sets
            return when (e.dose.unit) {
                DoseUnit.MINUTES -> listOf(DoneSet(e.id, index, seconds = item.amount * 60))
                DoseUnit.SECONDS -> List(sets) { DoneSet(e.id, index, seconds = item.amount) }
                DoseUnit.REPS -> List(sets) { if (plan.isHiit && plan.spec.hiit.work > 0) DoneSet(e.id, index, seconds = item.amount) else DoneSet(e.id, index, reps = item.amount, weightKg = item.weightKg) }
            }
        }

        private fun activity(plan: WorkoutPlan, sets: List<DoneSet>, book: ExerciseBook): String = when (plan.spec.type) {
            in STRENGTH_LIKE -> "strength_workout"
            TrainingType.FLEXIBILITY -> "yoga"
            TrainingType.CARDIO -> sets.firstNotNullOfOrNull { book.find(it.exerciseId)?.activityId } ?: "sports"
            else -> "sports"
        }
    }
}
