package com.levelupirl.app.training

import com.levelupirl.app.sound.Sound
import com.levelupirl.data.repo.TimeProvider
import com.levelupirl.data.repo.WorkoutRepository
import com.levelupirl.data.settings.SettingsStore
import com.levelupirl.domain.training.CardioKind
import com.levelupirl.domain.training.DoneSet
import com.levelupirl.domain.training.DoseUnit
import com.levelupirl.domain.training.Exercise
import com.levelupirl.domain.training.ExerciseBook
import com.levelupirl.domain.training.Route
import com.levelupirl.domain.training.RoutePoint
import com.levelupirl.domain.training.Session
import com.levelupirl.domain.training.Step
import com.levelupirl.domain.training.StepKind
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.Units
import com.levelupirl.domain.training.WorkoutPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A workout in progress with everything the screen and the notification need. */
data class RunningWorkout(val session: Session, val steps: List<Step>, val book: ExerciseBook, val route: Route? = null) {
    val plan: WorkoutPlan get() = session.plan
    val step: Step? get() = session.step(steps)
    val exercise: Exercise? get() = step?.exerciseId?.let { book.find(it) }

    /** The next step that isn't a rest. */
    val upcoming: Step? get() = steps.drop(session.index + 1).firstOrNull { it.kind != StepKind.REST }

    /** What the player does on, for walks, runs, rides and machines. */
    val cardio: CardioKind? get() = if (plan.spec.type == TrainingType.CARDIO) plan.exercises(book).firstNotNullOfOrNull { it.cardio?.kind } else null
}

/**
 * Runs the one workout that can be in progress: moves on when a timer ends, gives cues, saves every change and
 * hands the finished workout to the [workouts] repository. Only used from the main thread, like [scope].
 */
class WorkoutPlayer(
    private val workouts: WorkoutRepository,
    private val settings: SettingsStore,
    private val time: TimeProvider,
    private val scope: CoroutineScope,
    private val cues: Cues,
    private val gps: GpsSource,
    /** Keeps the app alive while a workout runs, for example with a notification. */
    private val keepAlive: () -> Unit,
    private val onSaved: suspend () -> Unit,
) {
    /** A workout that is over. [id] is null when nothing was trained, so nothing was saved. */
    data class Finished(val id: Long?)

    private val _running = MutableStateFlow<RunningWorkout?>(null)
    val running: StateFlow<RunningWorkout?> = _running.asStateFlow()

    private val _now = MutableStateFlow(time.nowMillis())

    /** Moves on once a second while a timer is running. */
    val now: StateFlow<Long> = _now.asStateFlow()

    private val _finished = MutableStateFlow<Finished?>(null)
    val finished: StateFlow<Finished?> = _finished.asStateFlow()

    /** So a change that is still being saved can't bring back a finished workout. */
    private val saving = Mutex()
    private var timer: Job? = null
    private var cuedIndex = -1
    private var elapsed = 0

    private val points = mutableListOf<RoutePoint>()
    private var unsaved = mutableListOf<RoutePoint>()
    private var gpsOn = false
    private var newPart = true
    private var splits = 0

    // --- Starting and ending ---

    /** Starts [plan]. Throws away another workout that was still running. */
    suspend fun start(plan: WorkoutPlan, withGps: Boolean = false) {
        stopEverything()
        val book = workouts.book()
        val clean = plan.cleaned(book)
        val started = Session(clean, time.nowMillis(), simple = settings.current().simpleWorkouts && !withGps, gps = withGps)
        saving.withLock {
            workouts.discardSession()
            workouts.saveSession(started)
            _finished.value = null
            _running.value = RunningWorkout(started, started.steps(book), book)
        }
        afterChange(cue = true)
    }

    /** Brings back a workout after the app was closed. Without cues for what happened in the meantime. */
    suspend fun restore() {
        if (_running.value != null) return
        workouts.prepare()
        val saved = workouts.session() ?: return
        val book = workouts.book()
        if (_running.value != null) return
        val steps = saved.steps(book)
        points += if (saved.gps) workouts.runningPoints() else emptyList()
        _running.value = RunningWorkout(saved.catchUp(steps, time.nowMillis()), steps, book)
        measure()
        splits = _running.value?.route?.splits?.size ?: 0
        afterChange(cue = false)
    }

    /** Ends the workout now and saves what was done. */
    fun finish() = act { steps, now -> stop(steps, now) }

    /** Throws the workout away. */
    fun discard() {
        stopEverything()
        scope.launch { saving.withLock { workouts.discardSession(); _running.value = null } }
    }

    /** A restored backup replaced everything, so the running workout is gone too. */
    fun forget() {
        scope.launch { stopEverything(); _running.value = null }
    }

    fun seenFinished() { _finished.value = null }

    // --- What the player taps. [shown] is the step on the screen: a tap that comes after it ended does nothing. ---

    fun next(shown: Int, result: DoneSet? = null) = act(shown) { steps, now -> next(steps, now, result) }
    fun skip(shown: Int) = act(shown) { steps, now -> skip(steps, now) }
    fun skipExercise(shown: Int) = act(shown) { steps, now -> skipExercise(steps, now) }
    fun addTime(shown: Int, seconds: Int) = act(shown) { _, _ -> addTime(seconds) }
    fun warmUpSet(shown: Int, set: DoneSet) = act(shown) { _, now -> warmUp(set, now) }
    fun back() = act { steps, now -> back(steps, now) }
    fun roundDone() = act { _, now -> roundDone(now) }
    fun tick(item: Int) = act { _, _ -> tick(item) }
    fun correct(index: Int, set: DoneSet) = act { _, _ -> correct(index, set) }

    fun togglePause() {
        newPart = true
        act { _, now -> if (isPaused) resume(now) else pause(now) }
    }

    /** Changes the plan in the middle of a workout, for example to swap an exercise that hasn't started. */
    fun changePlan(plan: WorkoutPlan) {
        val r = _running.value ?: return
        _running.value = r.copy(session = r.session.copy(plan = plan), steps = r.session.copy(plan = plan).steps(r.book))
        save()
    }

    private fun act(shown: Int? = null, change: Session.(List<Step>, Long) -> Session) {
        val r = _running.value ?: return
        if (r.session.isFinished) return
        val now = time.nowMillis()
        val caughtUp = r.session.catchUp(r.steps, now)
        _running.value = r.copy(session = if (shown == null || shown == caughtUp.index) caughtUp.change(r.steps, now) else caughtUp)
        afterChange(cue = true)
    }

    private fun afterChange(cue: Boolean) {
        val r = _running.value ?: return
        _now.value = time.nowMillis()
        if (r.session.index != cuedIndex) {
            cuedIndex = r.session.index
            elapsed = r.session.elapsed(_now.value)
            if (cue) announce(r)
        }
        timer?.cancel()
        if (r.session.isFinished) {
            save(r)
            return
        }
        save()
        updateGps(r.session)
        if (r.session.simple) return
        keepAlive()
        if (!r.session.isPaused) timer = scope.launch { runTimer() }
    }

    // --- Time ---

    private suspend fun runTimer() {
        while (true) {
            val s = _running.value?.session ?: return
            // Wakes up right after each full second of the step.
            delay(1_000 - Math.floorMod(time.nowMillis() - s.stepAt, 1_000L) + 10)
            tick()
        }
    }

    /** Looks at the clock. Normally called once a second, but any other rhythm gives the same workout. */
    internal fun tick() {
        val r = _running.value ?: return
        val now = time.nowMillis()
        val s = r.session.catchUp(r.steps, now)
        _now.value = now
        if (s.index != r.session.index || s.isPaused != r.session.isPaused || s.isFinished) {
            _running.value = r.copy(session = s)
            afterChange(cue = true)
            return
        }
        val step = r.step ?: return
        val before = elapsed
        elapsed = s.elapsed(now)
        val left = s.left(step, now)
        if (left != null) {
            if (left in 1..3 && elapsed != before) cues.play(Sound.TICK)
            if (left == 10 && elapsed != before && (s.length(step) ?: 0) >= 30 && step.isTraining) cues.say("10 seconds left")
        }
        step.goalSeconds?.let { goal ->
            if (goal in (before + 1)..elapsed) {
                cues.play(Sound.GOAL, vibrate = true)
                cues.say("${goal / 60} minutes done")
            }
        }
    }

    private fun announce(r: RunningWorkout) {
        val step = r.step
        if (r.session.isFinished || step == null) {
            cues.play(Sound.LEVEL_UP, vibrate = true)
            cues.say("Workout done. Well done!")
            return
        }
        when (step.kind) {
            StepKind.REST, StepKind.EASY -> cues.play(Sound.REST, vibrate = true)
            StepKind.WARM_UP, StepKind.COOL_DOWN -> cues.play(Sound.CHECK)
            else -> cues.play(Sound.GO, vibrate = true)
        }
        cues.say(StepText.spoken(r))
    }

    // --- Saving ---

    private fun save(ended: RunningWorkout? = null) {
        if (ended != null) {
            gps.stop()
            gpsOn = false
        }
        val positions = unsaved
        if (ended != null) unsaved = mutableListOf()
        scope.launch {
            saving.withLock {
                val r = _running.value ?: return@withLock
                if (ended == null) {
                    if (!r.session.isFinished) workouts.saveSession(r.session)
                    return@withLock
                }
                if (positions.isNotEmpty()) workouts.addPoints(positions)
                val id = workouts.finish(ended.session)
                stopEverything()
                _running.value = null
                _finished.value = Finished(id)
                onSaved()
            }
        }
    }

    private fun stopEverything() {
        timer?.cancel()
        gps.stop()
        gpsOn = false
        points.clear()
        unsaved = mutableListOf()
        splits = 0
        cuedIndex = -1
        cues.release()
    }

    // --- GPS ---

    private fun updateGps(session: Session) {
        // Standing still pauses the time but not the GPS, which has to notice when it goes on.
        val wanted = session.gps && (!session.isPaused || session.pausedByApp)
        if (wanted && !gpsOn) {
            newPart = true
            gps.start(::onPoint)
        }
        if (!wanted && gpsOn) gps.stop()
        gpsOn = wanted
    }

    internal fun onPoint(point: RoutePoint) {
        if (_running.value == null) return
        val p = point.copy(start = newPart)
        newPart = false
        points += p
        unsaved += p
        if (unsaved.size >= SAVE_EVERY) {
            val batch = unsaved
            unsaved = mutableListOf()
            scope.launch { saving.withLock { if (_running.value != null) workouts.addPoints(batch) } }
        }
        measure()
        checkStanding()
    }

    private fun measure() {
        val r = _running.value ?: return
        val kind = r.cardio ?: return
        if (points.isEmpty()) return
        val route = Route.of(points, kind, workouts.splitMeters(), time.nowMillis())
        val before = r.route?.meters ?: 0.0
        _running.value = r.copy(route = route, session = r.session.withMeters(route.meters))
        val goal = r.step?.goalMeters
        if (goal != null && before < goal && route.meters >= goal) {
            cues.play(Sound.GOAL, vibrate = true)
            cues.say("${StepText.spokenDistance(goal.toDouble(), settings.current().units)} done")
        } else if (route.splits.size > splits) {
            cues.play(Sound.GOAL)
            cues.say(StepText.spokenSplit(route.splits, settings.current().units))
        }
        splits = route.splits.size
    }

    /** Pauses a steady run at a traffic light. Intervals go on, because their timers lead the way. */
    private fun checkStanding() {
        val r = _running.value ?: return
        if (r.step?.kind != StepKind.CARDIO || r.session.isFinished) return
        // With a bad signal nobody knows if the player stands or runs through a tunnel.
        if (points.last().accuracy > Route.MAX_ACCURACY) return
        val now = time.nowMillis()
        val standing = r.route?.standing ?: return
        if (standing && !r.session.isPaused) {
            val since = maxOf(now - Route.STANDING_SECONDS * 1_000L, r.session.stepAt)
            _running.value = r.copy(session = r.session.pause(since).copy(pausedByApp = true))
            afterChange(cue = false)
        } else if (!standing && r.session.isPaused && r.session.pausedByApp) {
            _running.value = r.copy(session = r.session.resume(now))
            afterChange(cue = false)
        }
    }

    /** No position for a while, or none at all yet. */
    fun signalLost(now: Long): Boolean = points.lastOrNull()?.let { now - it.time > SIGNAL_LOST_MS } ?: true

    private companion object {
        const val SAVE_EVERY = 10
        const val SIGNAL_LOST_MS = 5_000L
    }
}

/** Words for the steps of a workout, for the notification and the voice. */
object StepText {
    /** "Set 2 of 3", "Round 1 of 4" or nothing. */
    fun counter(r: RunningWorkout, step: Step): String? = when {
        step.rounds > 1 && step.kind != StepKind.ROUNDS -> "Round ${(step.round + 1).coerceAtMost(step.rounds)} of ${step.rounds}"
        step.kind == StepKind.SET && step.sets > 1 -> "Set ${step.set + 1} of ${step.sets}"
        step.side > 0 -> "Side ${step.side}"
        else -> null
    }

    /** The big word above the clock. */
    fun phase(r: RunningWorkout, step: Step): String = when (step.kind) {
        StepKind.WARM_UP -> "Warm-up"
        StepKind.COOL_DOWN -> "Cool-down"
        StepKind.REST -> {
            val before = r.steps.takeWhile { it !== step }
            when {
                before.none { it.isTraining } -> "Get ready"
                before.last().side == 1 -> "Change sides"
                else -> "Rest"
            }
        }
        StepKind.EASY -> if (r.cardio == CardioKind.RUN) "Walk" else "Easy"
        StepKind.WORK -> when {
            r.cardio == CardioKind.RUN -> "Run"
            r.cardio != null -> "Fast"
            else -> "Work"
        }
        StepKind.CARDIO -> r.cardio?.label ?: "Go"
        StepKind.ROUNDS -> "As many rounds as you can"
        StepKind.SET -> "Go"
    }

    fun title(r: RunningWorkout): String {
        val step = r.step ?: return "Workout done"
        return when (step.kind) {
            StepKind.REST -> phase(r, step)
            StepKind.EASY, StepKind.WORK -> if (r.cardio != null) phase(r, step) else r.exercise?.name ?: phase(r, step)
            StepKind.ROUNDS -> r.plan.title
            else -> r.exercise?.name ?: phase(r, step)
        }
    }

    fun detail(r: RunningWorkout): String {
        val step = r.step ?: return ""
        if (step.kind == StepKind.REST) return r.upcoming?.let { next -> "Next: ${next.exerciseId?.let { r.book.find(it) }?.name ?: r.plan.title}" } ?: ""
        val item = r.plan.items.getOrNull(step.item)
        val reps = item?.takeIf { step.kind == StepKind.SET && r.exercise?.dose?.unit == DoseUnit.REPS }?.let { "${it.amount} reps" }
        return listOfNotNull(counter(r, step), reps).joinToString(" · ").ifEmpty { r.plan.title }
    }

    fun spoken(r: RunningWorkout): String {
        val step = r.step ?: return ""
        val name = r.exercise?.name.orEmpty()
        val item = r.plan.items.getOrNull(step.item)
        return when (step.kind) {
            StepKind.REST -> {
                val next = r.upcoming?.exerciseId?.let { r.book.find(it) }?.name
                phase(r, step) + if (next != null) ". Next: $next" else ""
            }
            StepKind.SET -> if (step.side == 2) "Other side" else name + if (r.exercise?.dose?.unit == DoseUnit.REPS && item != null) ", ${item.amount} repetitions" else ""
            StepKind.WORK -> if (r.cardio != null) phase(r, step) else name
            StepKind.EASY, StepKind.ROUNDS -> phase(r, step)
            StepKind.WARM_UP, StepKind.COOL_DOWN -> if (step.side == 2) "Other side" else name
            StepKind.CARDIO -> name
        }
    }

    fun spokenDistance(meters: Double, units: Units): String {
        val value = Units.number(units.fromMeters(meters))
        val unit = if (units == Units.METRIC) "kilometer" else "mile"
        return "$value $unit${if (value == "1") "" else "s"}"
    }

    fun spokenSplit(splits: List<Int>, units: Units): String {
        val last = splits.last()
        return "${spokenDistance(units.toMeters(splits.size.toDouble()), units)}. Last one in ${last / 60} minutes ${last % 60}"
    }
}
