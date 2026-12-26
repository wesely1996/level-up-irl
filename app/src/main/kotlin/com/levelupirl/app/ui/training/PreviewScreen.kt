package com.levelupirl.app.ui.training

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.ui.InkText
import com.levelupirl.app.ui.InkTextOnWood
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.data.settings.Settings
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.training.Calories
import com.levelupirl.domain.training.DoseUnit
import com.levelupirl.domain.training.Exercise
import com.levelupirl.domain.training.ExerciseBook
import com.levelupirl.domain.training.ExerciseTag
import com.levelupirl.domain.training.HiitFormat
import com.levelupirl.domain.training.PlanItem
import com.levelupirl.domain.training.Units
import com.levelupirl.domain.training.WorkoutBuilder
import com.levelupirl.domain.training.WorkoutPlan
import kotlinx.coroutines.launch

/** The workout before it starts: look at it, change it, save it. */
@Composable
fun PreviewScreen(onStarted: () -> Unit, onAddExercise: () -> Unit, onOpenExercise: (String) -> Unit, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val workouts = container.workouts
    val scope = rememberMainScope()
    val settings = rememberSettings()
    val showCalories = rememberShowCalories()
    val book = rememberBook()
    val draft by container.draft.collectAsStateWithLifecycle()
    val plan = draft ?: return // after the app was closed; MainActivity leads back
    val kcal by produceState<Double?>(null, plan) { value = workouts.estimateKcal(plan) }
    var opened by rememberSaveable { mutableIntStateOf(-1) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var safety by rememberSaveable { mutableStateOf(false) }
    var useGps by rememberSaveable { mutableStateOf(container.gps.isAllowed()) }
    var gpsProblem by rememberSaveable { mutableStateOf<String?>(null) }
    var replacing by rememberSaveable { mutableStateOf(false) }
    val canUseGps = plan.exercises(book).any { it.cardio?.kind?.hasRoute == true }

    fun set(new: WorkoutPlan) { container.draft.value = new }
    fun start(replace: Boolean = false) {
        if (!container.settings.flag(FLAG_SAFETY)) { safety = true; return }
        if (!replace && container.player.running.value != null) { replacing = true; return }
        scope.launch {
            container.player.start(plan, withGps = canUseGps && useGps && container.gps.isAllowed())
            onStarted()
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        useGps = container.gps.isAllowed()
        gpsProblem = if (useGps) null else "Measuring needs the precise location. You can allow it in Android's settings for this app, or enter the distance after the workout."
    }

    PageWithButtons(buttons = { PixelButton("Start", enabled = plan.items.isNotEmpty(), onClick = { start() }, modifier = Modifier.fillMaxWidth()) }) {
        TitleBanner(plan.title, Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText(headline(plan), modifier = Modifier.padding(bottom = 6.dp))
            Numbers(
                listOfNotNull(
                    "${plan.minutes(book)}" to "minutes",
                    when {
                        plan.isHiit && plan.spec.hiit == HiitFormat.MOST_ROUNDS -> null
                        plan.isHiit -> "${plan.rounds}" to if (plan.rounds == 1) "round" else "rounds"
                        plan.exercises(book).any { it.cardio != null } -> null
                        else -> "${plan.items.sumOf { it.sets }}" to "sets"
                    },
                    kcal?.takeIf { showCalories }?.let { "~${Calories.round(it)}" to "kcal" },
                ),
            )
        }
        PlanPanel(plan, book, settings.units, ::set) { opened = it }
        if (canUseGps) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SwitchRow("Measure with GPS", useGps, { on ->
                    gpsProblem = null
                    if (on && !container.gps.isAllowed()) {
                        permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    } else {
                        useGps = on
                    }
                })
                InkText("Distance, pace and your route. The route stays on this phone.", faded = true)
                if (useGps && !container.gps.isOn()) InkText("GPS is off. Switch on the location in your phone's settings.", modifier = Modifier.padding(top = 4.dp))
                gpsProblem?.let { InkText(it, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
        HowToRun(settings, canUseGps && useGps)
        ButtonRow {
            PixelButton("Add", onClick = onAddExercise, modifier = Modifier.weight(1f))
            PixelButton("Shuffle", onClick = { scope.launch { set(workouts.build(plan.spec).copy(programId = plan.programId, programStep = plan.programStep)) } }, modifier = Modifier.weight(1f))
            PixelButton("Save", enabled = plan.items.isNotEmpty(), onClick = { naming = true }, modifier = Modifier.weight(1f))
        }
        InkTextOnWood("Tap an exercise to see how it's done, or to swap, change or remove it.")
        InkTextOnWood(SAFETY_NOTE)
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }

    plan.items.getOrNull(opened)?.let { item ->
        val exercise = book.find(item.exerciseId) ?: return@let
        PixelDialog(onDismiss = { opened = -1 }, title = exercise.name) {
            ItemEditor(plan, opened, exercise, book, settings, onChange = ::set, onMove = { opened = it }, onOpen = { opened = -1; onOpenExercise(exercise.id) }, onClose = { opened = -1 })
        }
    }
    if (naming) {
        PixelDialog(onDismiss = { naming = false }, title = "Save as my workout") {
            NameEntry(plan.title, onCancel = { naming = false }) { name ->
                naming = false
                scope.launch { val id = workouts.saveRoutine(name, plan, plan.routineId); set(plan.copy(title = name, routineId = id)) }
            }
        }
    }
    if (replacing) {
        PixelDialog(onDismiss = { replacing = false }, title = "Start a new workout?") {
            InkText("\"${container.player.running.collectAsStateWithLifecycle().value?.plan?.title}\" is still running. What you did in it isn't saved when you start this one.")
            PixelButton("Start this one", onClick = { replacing = false; start(replace = true) }, modifier = Modifier.fillMaxWidth())
            PixelButton("Go back to the other", onClick = { replacing = false; onStarted() }, modifier = Modifier.fillMaxWidth())
        }
    }
    if (safety) {
        PixelDialog(onDismiss = { safety = false }, title = "Before your first workout") {
            SafetyQuestions(onDone = { container.settings.setFlag(FLAG_SAFETY); safety = false; start() })
        }
    }
}

internal const val FLAG_SAFETY = "safety_seen"

/** "Strength · Gym · Moderate" */
internal fun headline(plan: WorkoutPlan): String = listOf(plan.spec.type.label, plan.spec.place.label, plan.spec.intensity.label).joinToString(" · ")

@Composable
private fun PlanPanel(plan: WorkoutPlan, book: ExerciseBook, units: Units, onChange: (WorkoutPlan) -> Unit, onOpen: (Int) -> Unit) {
    PixelPanel(Modifier.fillMaxWidth()) {
        if (plan.isHiit) SectionTitle(plan.spec.hiit.how, Modifier.padding(bottom = 4.dp))
        Frame("Warm-up", plan.warmUp, book)
        if (plan.items.isEmpty()) InkText("Nothing here yet. Add your first exercise.", modifier = Modifier.padding(vertical = 8.dp))
        plan.items.forEachIndexed { i, item ->
            val exercise = book.find(item.exerciseId) ?: return@forEachIndexed
            ExerciseLine(
                exercise,
                if (plan.isHiit && plan.spec.hiit.work > 0) exercise.worked.main.joinToString { it.label } else itemDetail(item, exercise, plan, units),
                extra = item.weightKg?.let { weightLabel(exercise, it, units) },
                number = (i + 1).takeIf { plan.isHiit },
            ) { onOpen(i) }
        }
        if (plan.isHiit) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // Here the plan's rounds are minutes.
            val timed = plan.spec.hiit == HiitFormat.MOST_ROUNDS
            InkText(if (timed) "For this long:" else "All of this, over again:", modifier = Modifier.weight(1f))
            Stepper("${plan.rounds}", if (timed) "minutes" else if (plan.rounds == 1) "round" else "rounds", if (timed) "minutes" else "rounds", { onChange(plan.copy(rounds = (plan.rounds + it).coerceIn(1, 60))) })
        }
        Frame("Cool-down", plan.coolDown, book)
    }
}

/** "Warm-up, 4 min: march in place, arm circles" */
@Composable
private fun Frame(name: String, items: List<PlanItem>, book: ExerciseBook) {
    val exercises = items.mapNotNull { book.find(it.exerciseId) }
    if (exercises.isEmpty()) return
    val seconds = items.sumOf { i -> i.amount * if (book.find(i.exerciseId)?.dose?.let { it.perSide && it.unit == DoseUnit.SECONDS } == true) 2 else 1 }
    InkText("$name, ${(seconds + 30) / 60} min: ${exercises.joinToString(", ") { it.name.lowercase() }}", faded = true, modifier = Modifier.padding(vertical = 4.dp))
}

@Composable
private fun HowToRun(settings: Settings, gps: Boolean) {
    val store = LocalContext.current.container.settings
    PixelPanel(Modifier.fillMaxWidth()) {
        if (!gps) {
            PixelChoiceRow(listOf(false, true), settings.simpleWorkouts, { if (it) "Just a list" else "With timers" }, { on -> store.update { it.copy(simpleWorkouts = on) } })
            if (settings.simpleWorkouts) InkText("Tick off each exercise. No timers and no sounds.", faded = true, modifier = Modifier.padding(top = 4.dp))
        }
        if (gps || !settings.simpleWorkouts) SwitchRow("Spoken cues", settings.spokenCues, { on -> store.update { it.copy(spokenCues = on) } }, Modifier.padding(top = 4.dp))
    }
}

/** Asked once. The answers aren't saved anywhere. */
@Composable
internal fun ColumnScope.SafetyQuestions(onDone: () -> Unit) {
    var yes by rememberSaveable { mutableStateOf(emptySet<Int>().toList()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    if (!asked) {
        InkText("Does any of this apply to you?")
        SAFETY_QUESTIONS.forEachIndexed { i, question ->
            SwitchYesNo(question, i in yes) { on -> yes = if (on) yes + i else yes - i }
        }
        InkText("Your answers aren't saved.", faded = true)
        PixelButton("Next", onClick = { if (yes.isEmpty()) onDone() else asked = true }, modifier = Modifier.fillMaxWidth())
    } else {
        InkText("Please talk to a doctor before you start. Ask which training is right for you, and begin with light workouts.")
        InkText("This app can't judge your health. It isn't a medical device.", faded = true)
        PixelButton("I understand", onClick = onDone, modifier = Modifier.fillMaxWidth())
    }
}

private val SAFETY_QUESTIONS = listOf(
    "A heart problem, or high blood pressure",
    "Chest pain, dizziness or fainting during exercise",
    "An injury, a recent operation or a pregnancy",
)

@Composable
private fun SwitchYesNo(question: String, yes: Boolean, onChange: (Boolean) -> Unit) = Column(Modifier.fillMaxWidth()) {
    InkText(question, modifier = Modifier.padding(bottom = 4.dp))
    PixelChoiceRow(listOf(false, true), yes, { if (it) "Yes" else "No" }, onChange)
}

@Composable
internal fun NameEntry(start: String, onCancel: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(start) }
    PixelTextField(name, { name = it.take(40) }, "Name")
    PixelButton("Save", enabled = name.isNotBlank(), onClick = { onSave(name.trim()) }, modifier = Modifier.fillMaxWidth())
    PixelButton("Cancel", onClick = onCancel, modifier = Modifier.fillMaxWidth())
}

/** Everything about one exercise of the plan: how it's done, how much, swap, move, remove. */
@Composable
internal fun ColumnScope.ItemEditor(
    plan: WorkoutPlan,
    index: Int,
    exercise: Exercise,
    book: ExerciseBook,
    settings: Settings,
    onChange: (WorkoutPlan) -> Unit,
    onMove: (Int) -> Unit,
    onOpen: () -> Unit,
    onClose: () -> Unit,
) {
    val workouts = LocalContext.current.container.workouts
    val item = plan.items[index]
    var swapping by rememberSaveable(index, exercise.id) { mutableStateOf(false) }
    if (swapping) {
        val builder by produceState<WorkoutBuilder?>(null) { value = workouts.builder(plan.spec) }
        val b = builder ?: return
        val others = remember(b, exercise) { b.alternatives(exercise, plan.spec, plan.items.map { it.exerciseId }.toSet()).take(12) }
        InkText(if (others.isEmpty()) "There's no similar exercise for your equipment." else "Swap for:")
        others.forEach { e ->
            val note = when {
                e.id == exercise.easier -> "easier"
                e.easier == exercise.id -> "harder"
                else -> e.worked.main.joinToString { it.label }
            }
            ExerciseLine(e, note) { onChange(b.replace(plan, index, e)); swapping = false }
        }
        PixelButton("Back", onClick = { swapping = false }, modifier = Modifier.fillMaxWidth())
        return
    }

    MuscleChips(exercise.worked)
    InkText(exercise.how)
    if (ExerciseTag.HEAVY in exercise.tags) InkText("Use a rack with safety bars, or have someone spot you.", faded = true)
    fun set(new: PlanItem) = onChange(plan.replace(index, new))
    val cardio = exercise.cardio != null
    // In timed intervals the clock decides how much, and on a run by distance the distance.
    if (if (plan.isHiit) plan.spec.hiit.work == 0 else !cardio || plan.spec.meters == null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!cardio && !plan.isHiit) Stepper("${item.sets}", if (item.sets == 1) "set" else "sets", "sets", { set(item.copy(sets = (item.sets + it).coerceIn(1, 10))) })
            val step = if (exercise.dose.unit == DoseUnit.SECONDS || cardio) 5 else 1
            val unit = when (exercise.dose.unit) {
                DoseUnit.REPS -> "reps"
                DoseUnit.SECONDS -> "seconds"
                DoseUnit.MINUTES -> "minutes"
            }
            Stepper("${item.amount}", unit + if (exercise.dose.perSide) " / side" else "", unit, { d ->
                val amount = (item.amount + d * step).coerceIn(1, 300)
                set(item.copy(amount = amount, upTo = item.upTo?.let { maxOf(it, amount) }))
            })
        }
        if (!cardio && !plan.isHiit) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stepper("${item.rest}", "s rest", "rest", { set(item.copy(rest = (item.rest + it * 15).coerceIn(0, 300))) })
                if (exercise.hasWeight) WeightStepper(item.weightKg, exercise, settings, { set(item.copy(weightKg = it)) })
            }
            if (index < plan.items.lastIndex) {
                SwitchRow("Superset: go straight on to the next exercise", item.withNext, { set(item.copy(withNext = it)) })
            }
        }
    }
    Note(item.note) { set(item.copy(note = it)) }
    PixelButton("Swap for another", onClick = { swapping = true }, modifier = Modifier.fillMaxWidth())
    if (plan.items.size > 1) {
        ButtonRow {
            PixelButton("Up", enabled = index > 0, onClick = { onChange(plan.move(index, -1)); onMove(index - 1) }, modifier = Modifier.weight(1f))
            PixelButton("Down", enabled = index < plan.items.lastIndex, onClick = { onChange(plan.move(index, 1)); onMove(index + 1) }, modifier = Modifier.weight(1f))
            PixelButton("Remove", onClick = { onClose(); onChange(plan.remove(index)) }, modifier = Modifier.weight(1.3f))
        }
    }
    ButtonRow {
        PixelButton("Steps", onClick = onOpen, modifier = Modifier.weight(1f))
        PixelButton("Done", onClick = onClose, modifier = Modifier.weight(1f))
    }
}

/** Weight in the player's unit, changed by the smallest step they have. */
@Composable
internal fun androidx.compose.foundation.layout.RowScope.WeightStepper(kg: Double?, exercise: Exercise, settings: Settings, onChange: (Double?) -> Unit) {
    val step = settings.stepKg ?: 2.5
    Stepper(
        kg?.let { Units.number(settings.units.fromKg(it)) } ?: "–",
        settings.units.weight + if (exercise.perHand) " / hand" else "",
        "weight",
        onStep = { d -> onChange(((kg ?: 0.0) + d * step).coerceIn(0.0, MAX_KG).takeIf { it > 0 }) },
        onType = { onChange(settings.units.toKg(it).coerceIn(0.0, MAX_KG).takeIf { v -> v > 0 }) },
    )
}

private const val MAX_KG = 600.0

@Composable
private fun Note(note: String, onChange: (String) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    if (!editing) {
        if (note.isNotEmpty()) InkText("Note: $note")
        PixelButton(if (note.isEmpty()) "Add a note" else "Change the note", onClick = { editing = true }, modifier = Modifier.fillMaxWidth())
        return
    }
    var text by rememberSaveable { mutableStateOf(note) }
    PixelTextField(text, { text = it.take(120) }, "Note, such as the seat height")
    PixelButton("Save the note", onClick = { onChange(text.trim()); editing = false }, modifier = Modifier.fillMaxWidth())
}
