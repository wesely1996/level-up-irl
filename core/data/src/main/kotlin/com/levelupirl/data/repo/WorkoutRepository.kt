package com.levelupirl.data.repo

import androidx.room.withTransaction
import com.levelupirl.data.db.AwardEntity
import com.levelupirl.data.db.BodyWeightEntity
import com.levelupirl.data.db.DatedSet
import com.levelupirl.data.db.EquipmentEntity
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.db.OwnExerciseEntity
import com.levelupirl.data.db.ProfileEntity
import com.levelupirl.data.db.ProgramEntity
import com.levelupirl.data.db.RoutePointEntity
import com.levelupirl.data.db.RoutineEntity
import com.levelupirl.data.db.SessionEntity
import com.levelupirl.data.db.WorkoutEntity
import com.levelupirl.data.db.WorkoutSetEntity
import com.levelupirl.data.settings.SettingsStore
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.training.Body
import com.levelupirl.domain.training.BodyLimits
import com.levelupirl.domain.training.Calories
import com.levelupirl.domain.training.CardioKind
import com.levelupirl.domain.training.DoneSet
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.ExerciseBook
import com.levelupirl.domain.training.Intensity
import com.levelupirl.domain.training.Muscle
import com.levelupirl.domain.training.OwnExercise
import com.levelupirl.domain.training.PastSets
import com.levelupirl.domain.training.Place
import com.levelupirl.domain.training.PlayerFitness
import com.levelupirl.domain.training.Program
import com.levelupirl.domain.training.ProgramProgress
import com.levelupirl.domain.training.Record
import com.levelupirl.domain.training.Records
import com.levelupirl.domain.training.RecentWorkout
import com.levelupirl.domain.training.Route
import com.levelupirl.domain.training.RoutePoint
import com.levelupirl.domain.training.Session
import com.levelupirl.domain.training.Suggest
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.WorkoutBuilder
import com.levelupirl.domain.training.WorkoutChoices
import com.levelupirl.domain.training.WorkoutPlan
import com.levelupirl.domain.training.WorkoutResult
import com.levelupirl.domain.training.WorkoutSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** What the app knows about the player's body. */
data class BodyInfo(val kg: Double?, val heightCm: Double?, val age: Int, val male: Boolean, val adult: Boolean) {
    /** For the calorie counter; null without a weight. */
    fun body(): Body? = kg?.let { Body(it, heightCm, age, male) }
}

/** A program with the player's progress. */
data class ActiveProgram(val row: Long, val program: Program, val progress: ProgramProgress)

data class Routine(val id: Long, val name: String, val plan: WorkoutPlan)

/** Totals over a number of days. */
data class WorkoutTotals(
    val workouts: Int = 0,
    val seconds: Int = 0,
    val kcal: Double = 0.0,
    val liftedKg: Double = 0.0,
    val meters: Double = 0.0,
    /** Finished sets per main muscle. */
    val sets: Map<Muscle, Int> = emptyMap(),
)

/** Everything about physical training: weight, equipment, workouts, programs and routes. */
class WorkoutRepository(
    private val db: LevelUpDatabase,
    private val game: GameRepository,
    private val settings: SettingsStore,
    private val time: TimeProvider = TimeProvider.System,
) {
    private val dao = db.workoutDao()

    // ---- Body --------------------------------------------------------------

    val weights: Flow<List<BodyWeightEntity>> = dao.observeWeights()

    val body: Flow<BodyInfo?> = combine(db.profileDao().observe(), dao.observeWeights()) { profile, weights ->
        profile?.let { bodyInfo(it, weights.firstOrNull()?.kg) }
    }

    private fun bodyInfo(profile: ProfileEntity, kg: Double?): BodyInfo {
        val age = LocalDate.ofEpochDay(time.today()).year - profile.birthYear
        // Only the birth year is known, so in doubt the player hasn't had this year's birthday yet.
        return BodyInfo(kg, profile.heightCm, age, profile.sex == Sex.MALE.name, adult = age - 1 >= ADULT_AGE)
    }

    private suspend fun bodyInfo(): BodyInfo? = db.profileDao().get()?.let { bodyInfo(it, dao.latestWeight()?.kg) }

    suspend fun saveWeight(kg: Double) {
        require(kg in BodyLimits.KG)
        dao.upsertWeights(listOf(BodyWeightEntity(time.today(), kg)))
    }

    suspend fun saveHeight(cm: Double?) = db.withTransaction {
        require(cm == null || cm in BodyLimits.CM)
        db.profileDao().get()?.let { db.profileDao().upsert(it.copy(heightCm = cm)) }
    }

    suspend fun deleteWeight(day: Long) = dao.deleteWeight(day)

    /** Forgets weight and height. Calories of old workouts stay, but not the weight they were worked out with. */
    suspend fun deleteBody() = db.withTransaction {
        dao.clearWeights()
        saveHeight(null)
        dao.all().filter { it.bodyKg != null }.forEach { dao.update(it.copy(bodyKg = null)) }
    }

    // ---- Equipment ---------------------------------------------------------

    val equipment: Flow<Map<Place, Set<Equipment>>> = dao.observeEquipment().map { it.byPlace() }

    private fun List<EquipmentEntity>.byPlace() = listOf(Place.HOME, Place.GYM).associateWith { place ->
        Equipment.parse(filter { it.place == place.name }.map { it.name })
    }

    suspend fun setEquipment(place: Place, equipment: Set<Equipment>) = db.withTransaction {
        dao.clearEquipment(place.name)
        dao.upsertEquipment(equipment.map { EquipmentEntity(place.name, it.name) })
    }

    suspend fun changeEquipment(place: Place, change: (Set<Equipment>) -> Set<Equipment>) = db.withTransaction {
        setEquipment(place, change(dao.equipment().byPlace().getValue(place)))
    }

    private val preparing = Mutex()

    /** Fills the two lists once, and moves what versions before 2.0 kept in the settings. */
    suspend fun prepare() {
        if (settings.flag(FLAG_PREPARED)) return
        preparing.withLock {
            if (settings.flag(FLAG_PREPARED)) return
            db.withTransaction {
                if (dao.equipment().isEmpty()) {
                    val old = Equipment.parse(settings.oldEquipment())
                    // "I go to a gym" used to tick everything a gym has.
                    val gym = old.containsAll(OLD_GYM)
                    setEquipment(Place.HOME, if (gym) emptySet() else old)
                    setEquipment(Place.GYM, if (gym) old + Equipment.GYM else Equipment.GYM)
                }
                settings.oldWorkout()?.let { LegacyWorkout.decode(it, time.nowMillis()) }?.let { if (dao.session() == null) saveSession(it) }
            }
            settings.setFlag(FLAG_PREPARED)
            settings.forgetOldTraining()
        }
    }

    suspend fun choices(): WorkoutChoices {
        prepare()
        return dao.equipment().byPlace().let { WorkoutChoices(it.getValue(Place.HOME), it.getValue(Place.GYM), book()) }
    }

    // ---- Exercises ---------------------------------------------------------

    val book: Flow<ExerciseBook> = dao.observeOwnExercises().map { it.toBook() }

    suspend fun book(): ExerciseBook = dao.allOwnExercises().toBook()

    private fun List<OwnExerciseEntity>.toBook(): ExerciseBook {
        val (deleted, there) = partition { it.deleted }
        fun List<OwnExerciseEntity>.exercises() = mapNotNull { decode(OwnExercise.serializer(), it.data)?.toExercise() }
        return ExerciseBook(there.exercises(), deleted.exercises())
    }

    suspend fun ownExercise(id: String): OwnExercise? = dao.allOwnExercises().firstOrNull { it.id == id }?.let { decode(OwnExercise.serializer(), it.data) }

    /** Saves a new exercise (blank id) or changes one. Returns its id. */
    suspend fun saveOwnExercise(exercise: OwnExercise): String {
        val id = exercise.id.ifBlank { OwnExercise.PREFIX + time.nowMillis().toString(36) }
        dao.upsertOwnExercises(listOf(OwnExerciseEntity(id, json.encodeToString(OwnExercise.serializer(), exercise.copy(id = id, name = exercise.name.trim(), note = exercise.note.trim())))))
        return id
    }

    suspend fun deleteOwnExercise(id: String) = db.withTransaction {
        dao.allOwnExercises().firstOrNull { it.id == id }?.let { dao.upsertOwnExercises(listOf(it.copy(deleted = true))) }
    }

    fun setsOf(exerciseId: String): Flow<List<DatedSet>> = dao.observeSetsOf(exerciseId)

    // ---- Building workouts -------------------------------------------------

    private suspend fun fitness(): PlayerFitness {
        val measured = game.measured()
        val from = time.today() - HISTORY_DAYS
        val history = dao.datedSetsSince(from).groupBy { it.set.exerciseId }.mapValues { (_, sets) ->
            sets.groupBy { it.set.workoutId }.values.map { one -> PastSets(one.first().day, one.map { it.set.toDone() }) }
        }
        return PlayerFitness(
            scores = measured.scores, willpower = measured.willpower, maxes = measured.maxes, history = history,
            adult = bodyInfo()?.adult ?: false, step = settings.current().stepKg, today = time.today(),
        )
    }

    suspend fun builder(spec: WorkoutSpec): WorkoutBuilder {
        val choices = choices()
        return WorkoutBuilder(book(), choices.equipment(choices.fix(spec)), fitness())
    }

    suspend fun build(spec: WorkoutSpec): WorkoutPlan {
        val fixed = choices().fix(spec)
        return builder(fixed).build(fixed)
    }

    /** A saved workout with today's weights. */
    suspend fun refresh(plan: WorkoutPlan): WorkoutPlan = plan.cleaned(book()).let { builder(it.spec).refresh(it) }

    /** Today's suggestion from skills, past days and the last choices. */
    suspend fun suggestion(base: WorkoutSpec): WorkoutSpec {
        val workouts = dao.since(time.today() - RECENT_DAYS)
        val recent = workouts.mapNotNull { w ->
            val intensity = if (w.feeling == FELT_HARD) Intensity.HARD else enumOrNull<Intensity>(w.intensity) ?: Intensity.MODERATE
            RecentWorkout(w.day, enumOrNull<TrainingType>(w.type) ?: return@mapNotNull null, intensity, w.muscleSet())
        }
        // Too hard once means easier now; too easy has to happen twice before it gets harder.
        val felt = workouts.filter { it.intensity == base.intensity.name }.take(2).map { it.feeling }
        val intensity = when {
            felt.firstOrNull() == FELT_HARD -> Intensity.entries[maxOf(base.intensity.ordinal - 1, 0)]
            felt == listOf(FELT_EASY, FELT_EASY) -> Intensity.entries[minOf(base.intensity.ordinal + 1, Intensity.entries.lastIndex)]
            else -> base.intensity
        }
        return Suggest.pick(base.copy(intensity = intensity), game.measured().scores, recent, time.today(), choices())
    }

    /** Active calories for a plan, or null without a weight. */
    suspend fun estimateKcal(plan: WorkoutPlan): Double? {
        val body = bodyInfo()?.body() ?: return null
        val book = book()
        return Calories.of(plan, body, plan.seconds(book), book, plan.spec.meters?.toDouble())
    }

    // ---- The running workout -----------------------------------------------

    suspend fun session(): Session? = dao.session()?.let { decode(Session.serializer(), it.data) }

    suspend fun saveSession(session: Session?) {
        if (session == null) dao.clearSession() else dao.upsertSession(SessionEntity(data = json.encodeToString(Session.serializer(), session)))
    }

    /** Throws the running workout away. */
    suspend fun discardSession() = db.withTransaction {
        dao.clearSession()
        dao.deleteRoute(RoutePointEntity.RUNNING)
    }

    /**
     * Saves a workout that is over and pays its reward, all at once. Returns the workout's id, or null when
     * nothing was trained; the session is gone either way.
     */
    suspend fun finish(session: Session): Long? = db.withTransaction {
        val now = session.finishedAt ?: time.nowMillis()
        val book = book()
        val plan = session.plan
        val route = if (session.gps) route(RoutePointEntity.RUNNING, plan, book) else null
        val measured = if (route != null && route.meters >= MIN_ROUTE_METERS) session.withMeters(route.meters) else session
        val result = WorkoutResult.of(measured, book, now)
        if (result == null) {
            discardSession()
            return@withTransaction null
        }
        val body = bodyInfo()?.body()
        val row = activeProgram()?.takeIf { it.program.id == plan.programId && it.progress.done == plan.programStep }
        val worked = result.sets.mapNotNull { book.find(it.exerciseId) }.flatMap { it.worked.main }.toSet()
        val id = dao.insert(
            WorkoutEntity(
                day = time.today(), startedAt = session.startedAt, endedAt = now, title = plan.title, type = plan.spec.type.name,
                activityId = result.activityId, place = plan.spec.place.name, intensity = plan.spec.intensity.name,
                plan = json.encodeToString(WorkoutPlan.serializer(), plan), seconds = result.seconds,
                kcal = body?.let { Calories.of(plan, it, result.seconds, book, result.meters) }, bodyKg = body?.kg,
                meters = result.meters, liftedKg = result.liftedKg, muscles = worked.sortedBy { it.ordinal }.joinToString(",") { it.name },
                programRow = row?.row, programStep = row?.let { plan.programStep }, splits = route?.splits.orEmpty().joinToString(","),
            ),
        )
        dao.insertSets(result.sets.mapIndexed { i, set -> set.toEntity(id, i) })
        dao.clearSession()
        if (route == null) dao.deleteRoute(RoutePointEntity.RUNNING) else dao.keepRoute(id)
        updateRecords(id)
        row?.let { finishStep(it, plan) }
        game.rewardWorkout(result, id)
        id
    }

    private suspend fun updateRecords(id: Long) {
        val workout = dao.get(id) ?: return
        dao.update(workout.copy(records = records(id).size))
    }

    /** Personal bests this workout beat. */
    suspend fun records(id: Long): List<Record> {
        val workout = dao.get(id) ?: return emptyList()
        val sets = dao.sets(id).map { it.toDone() }
        val before = dao.setsBefore(sets.map { it.exerciseId }.distinct(), workout.startedAt).filter { it.workoutId != id }.map { it.toDone() }
        return Records.broken(before, sets)
    }

    /** Adds what the player says after the workout: the distance on the machine, and how it felt. */
    suspend fun complete(id: Long, meters: Double?, feeling: Int?) = db.withTransaction {
        val workout = dao.get(id) ?: return@withTransaction
        val plan = workout.workoutPlan()
        val book = book()
        val body = bodyInfo()?.body()
        val kcal = if (meters != workout.meters && plan != null && body != null) Calories.of(plan, body, workout.seconds, book, meters) else workout.kcal
        dao.update(workout.copy(meters = meters, feeling = feeling, kcal = kcal))
        if (meters != workout.meters) {
            val sets = dao.sets(id)
            sets.firstOrNull { book.find(it.exerciseId)?.cardio != null }?.let { dao.insertSets(listOf(it.copy(meters = meters))) }
            updateRecords(id)
        }
    }

    // ---- History -----------------------------------------------------------

    val history: Flow<List<WorkoutEntity>> = dao.observeAll()

    fun workout(id: Long): Flow<WorkoutEntity?> = dao.observe(id)

    fun sets(id: Long): Flow<List<DoneSet>> = dao.observeSets(id).map { list -> list.map { it.toDone() } }

    /** Deletes a workout. One from today also gives its reward back, like undoing it. */
    suspend fun delete(id: Long) = db.withTransaction {
        val workout = dao.get(id) ?: return@withTransaction
        val award = db.awardDao().find(AwardEntity.SOURCE_ACTIVITY, id, time.today())
        if (award != null && workout.day == time.today()) game.undoAward(award.id) else game.removeWorkout(id, program = false)
    }

    /** The XP and coins a workout gave. */
    suspend fun reward(id: Long): AwardEntity? = dao.get(id)?.let { db.awardDao().find(AwardEntity.SOURCE_ACTIVITY, id, it.day) }

    fun plan(workout: WorkoutEntity): WorkoutPlan? = workout.workoutPlan()

    private fun WorkoutEntity.workoutPlan(): WorkoutPlan? = plan?.let { decode(WorkoutPlan.serializer(), it) }

    /** Totals from [from] until [to], both included. */
    suspend fun totals(from: Long, to: Long): WorkoutTotals {
        val workouts = dao.all().filter { it.day in from..to }
        val ids = workouts.map { it.id }.toSet()
        val book = book()
        val sets = mutableMapOf<Muscle, Int>()
        dao.datedSetsSince(from).filter { it.set.workoutId in ids && !it.set.warmUp }.forEach { s ->
            book.find(s.set.exerciseId)?.worked?.main?.forEach { sets.merge(it, 1, Int::plus) }
        }
        return WorkoutTotals(workouts.size, workouts.sumOf { it.seconds }, workouts.sumOf { it.kcal ?: 0.0 }, workouts.sumOf { it.liftedKg }, workouts.sumOf { it.meters ?: 0.0 }, sets)
    }

    // ---- Own workouts ------------------------------------------------------

    val routines: Flow<List<Routine>> = dao.observeRoutines().map { rows -> rows.mapNotNull { it.toRoutine() } }

    suspend fun routine(id: Long): Routine? = dao.routine(id)?.toRoutine()

    private fun RoutineEntity.toRoutine() = decode(WorkoutPlan.serializer(), plan)?.let { Routine(id, name, it.copy(title = name, routineId = id)) }

    /** Saves a workout to do again. With an [id], it replaces that one. */
    suspend fun saveRoutine(name: String, plan: WorkoutPlan, id: Long? = null): Long {
        val clean = plan.copy(title = name.trim(), programId = null, programStep = null, routineId = null)
        val row = RoutineEntity(id ?: 0, name.trim(), json.encodeToString(WorkoutPlan.serializer(), clean), time.nowMillis())
        val new = dao.upsertRoutine(row)
        return id ?: new
    }

    suspend fun deleteRoutine(id: Long) = dao.deleteRoutine(id)

    // ---- Programs ----------------------------------------------------------

    val program: Flow<ActiveProgram?> = dao.observeActiveProgram().map { it?.toActive() }

    /** Ids of programs that were finished at least once. */
    val finishedPrograms: Flow<Set<String>> = dao.observePrograms().map { rows -> rows.filter { it.status == ProgramEntity.STATUS_FINISHED }.map { it.programId }.toSet() }

    suspend fun activeProgram(): ActiveProgram? = dao.activeProgram()?.toActive()

    private fun ProgramEntity.toActive(): ActiveProgram? {
        val progress = decode(ProgramProgress.serializer(), progress) ?: return null
        return ActiveProgram(id, progress.program ?: return null, progress)
    }

    /** Starts a program. One runs at a time, so another one stops. */
    suspend fun startProgram(programId: String, weekdays: Set<Int>) = db.withTransaction {
        val program = checkNotNull(Program.find(programId))
        require(weekdays.size in program.days)
        stopProgram()
        val progress = ProgramProgress(programId, time.today(), weekdays)
        dao.upsertProgram(ProgramEntity(programId = programId, progress = json.encodeToString(ProgramProgress.serializer(), progress)))
    }

    suspend fun stopProgram() = db.withTransaction { dao.activeProgram()?.let { dao.upsertProgram(it.copy(status = ProgramEntity.STATUS_STOPPED)) } }

    suspend fun changeProgramDays(weekdays: Set<Int>) = db.withTransaction {
        val row = dao.activeProgram() ?: return@withTransaction
        val active = row.toActive() ?: return@withTransaction
        // The number of days decides the plan, so only which days can change.
        require(weekdays.size == active.progress.perWeek)
        dao.upsertProgram(row.copy(progress = json.encodeToString(ProgramProgress.serializer(), active.progress.copy(weekdays = weekdays))))
    }

    /** The next workout of the running program, or null when there is none. */
    suspend fun programPlan(): WorkoutPlan? {
        val active = activeProgram() ?: return null
        val spec = choices().fix(active.progress.spec ?: return null)
        val builder = builder(spec)
        val plan = active.progress.repeat?.let { builder.again(spec, it) } ?: builder.build(spec)
        return plan.copy(programId = active.program.id, programStep = active.progress.done)
    }

    private suspend fun finishStep(active: ActiveProgram, plan: WorkoutPlan) {
        val next = active.progress.finished(time.today(), plan.items.map { it.exerciseId })
        val status = if (next.isFinished) ProgramEntity.STATUS_FINISHED else ProgramEntity.STATUS_ACTIVE
        dao.upsertProgram(ProgramEntity(active.row, active.program.id, json.encodeToString(ProgramProgress.serializer(), next), status))
    }

    // ---- Routes ------------------------------------------------------------

    val routeCount: Flow<Int> = dao.observeRouteCount()

    /** Positions of the running workout. */
    suspend fun runningPoints(): List<RoutePoint> = dao.route(RoutePointEntity.RUNNING).map { it.toPoint() }

    suspend fun forgetRunningPoints() = dao.deleteRoute(RoutePointEntity.RUNNING)

    suspend fun addPoints(points: List<RoutePoint>) =
        dao.upsertPoints(points.map { RoutePointEntity(RoutePointEntity.RUNNING, it.time, it.lat, it.lon, it.accuracy, it.start) })

    fun routeFlow(workoutId: Long): Flow<List<RoutePoint>> = dao.observeRoute(workoutId).map { list -> list.map { it.toPoint() } }

    private suspend fun route(workoutId: Long, plan: WorkoutPlan, book: ExerciseBook): Route {
        val kind = plan.exercises(book).firstNotNullOfOrNull { it.cardio?.kind } ?: CardioKind.WALK
        return Route.of(dao.route(workoutId).map { it.toPoint() }, kind, splitMeters())
    }

    /** One kilometer or one mile. */
    fun splitMeters(): Double = settings.current().units.toMeters(1.0)

    suspend fun deleteRoute(workoutId: Long) = dao.deleteRoute(workoutId)

    suspend fun deleteAllRoutes() = dao.deleteAllRoutes()

    companion object {
        const val ADULT_AGE = 18
        const val FELT_EASY = 1
        const val FELT_RIGHT = 2
        const val FELT_HARD = 3
        private const val HISTORY_DAYS = 180L
        private const val RECENT_DAYS = 14L
        private const val MIN_ROUTE_METERS = 50.0
        private const val FLAG_PREPARED = "training_2_0"

        /** What "I go to a gym" ticked before version 2.0. */
        private val OLD_GYM = Equipment.GYM - setOf(
            Equipment.CABLES, Equipment.FOAM_ROLLER, Equipment.ELLIPTICAL, Equipment.STAIR_CLIMBER, Equipment.PUNCHING_BAG,
        )
        internal val json = Json { ignoreUnknownKeys = true }

        internal fun <T> decode(serializer: KSerializer<T>, text: String): T? = runCatching { json.decodeFromString(serializer, text) }.getOrNull()
    }
}

/** Main muscles of a saved workout. */
fun WorkoutEntity.muscleSet(): Set<Muscle> = Muscle.parse(muscles.split(','))

private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? = enumValues<T>().firstOrNull { it.name == name }

private fun WorkoutSetEntity.toDone() = DoneSet(exerciseId, item, reps, seconds, weightKg, meters, warmUp)

private fun DoneSet.toEntity(workoutId: Long, position: Int) = WorkoutSetEntity(0, workoutId, position, exerciseId, item, reps, seconds, weightKg, meters, warmUp)

private fun RoutePointEntity.toPoint() = RoutePoint(time, lat, lon, accuracy, start)
