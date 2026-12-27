package com.levelupirl.app.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.levelupirl.app.ui.ScreenColumn
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.data.db.DatedSet
import com.levelupirl.data.settings.Settings
import com.levelupirl.designsystem.BodyMap
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.training.DoneSet
import com.levelupirl.domain.training.DoseUnit
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Exercise
import com.levelupirl.domain.training.ExerciseTag
import com.levelupirl.domain.training.Muscle
import com.levelupirl.domain.training.OwnExercise
import com.levelupirl.domain.training.Pattern
import com.levelupirl.domain.training.Progression
import com.levelupirl.domain.training.Record
import com.levelupirl.domain.training.RecordKind
import com.levelupirl.domain.training.Records
import com.levelupirl.domain.training.Units
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class Kind(val label: String, val fits: (Exercise) -> Boolean) {
    ALL("All", { true }),
    STRENGTH("Strength", { it.pattern.isStrength }),
    CALISTHENICS("Calisthenics", { it.isCalisthenics }),
    CARDIO("Cardio", { it.pattern == Pattern.CARDIO }),
    INTERVALS("HIIT", { ExerciseTag.HIIT in it.tags }),
    FLEXIBILITY("Flexibility", { it.pattern == Pattern.MOBILITY }),
    BALANCE("Balance & agility", { it.pattern == Pattern.BALANCE || it.pattern == Pattern.AGILITY }),
    OWN("My own", { it.own }),
}

/** All exercises with search and filters. Opens one, or adds it to a workout when [onPick] is set. */
@Composable
fun LibraryScreen(onOpen: (String) -> Unit, onNew: () -> Unit, onBack: () -> Unit, onPick: ((Exercise) -> Unit)? = null) {
    val container = LocalContext.current.container
    val book = rememberBook()
    val owned by remember { container.workouts.equipment }.collectAsStateWithLifecycle(emptyMap())
    var search by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(Kind.ALL) }
    var muscle by rememberSaveable { mutableStateOf<Muscle?>(null) }
    var level by rememberSaveable { mutableIntStateOf(0) }
    var onlyMine by rememberSaveable { mutableStateOf(false) }
    var filters by rememberSaveable { mutableStateOf(false) }
    val mine = owned.values.flatten().toSet() + Equipment.PARK
    val words = search.lowercase().split(' ').filter { it.isNotBlank() }
    val found = remember(book, words, kind, muscle, level, onlyMine, mine) {
        book.all.filter { e ->
            val text = "${e.name} ${e.worked.main.joinToString(" ") { it.label }}".lowercase()
            words.all { it in text } && kind.fits(e) && (muscle == null || muscle in e.worked.main) && (level == 0 || e.level == level) && (!onlyMine || mine.containsAll(e.needs))
        }.sortedBy { it.name }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { TitleBanner(if (onPick == null) "Exercises" else "Add an exercise", Modifier.fillMaxWidth()) }
        item {
            PixelPanel(Modifier.fillMaxWidth()) {
                PixelTextField(search, { search = it.take(40) }, "Search by name or muscle")
                PixelChoiceRow(Kind.entries.filter { k -> k != Kind.OWN || book.all.any { it.own } }, kind, { it.label }, { kind = it }, Modifier.padding(top = 8.dp))
                if (filters) {
                    InkText("Muscle", faded = true, modifier = Modifier.padding(top = 8.dp))
                    PixelChoiceRow(listOf(null) + Muscle.entries, muscle, { it?.label ?: "Any" }, { muscle = it })
                    InkText("Difficulty", faded = true, modifier = Modifier.padding(top = 8.dp))
                    PixelChoiceRow(listOf(0, 1, 2, 3), level, { if (it == 0) "Any" else levelName(it) }, { level = it })
                    SwitchRow("Only with my equipment", onlyMine, { onlyMine = it }, Modifier.padding(top = 6.dp))
                }
                PixelButton(if (filters) "Fewer filters" else "More filters", onClick = { filters = !filters }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }
        item { InkTextOnWood(if (found.size == 1) "1 exercise" else "${found.size} exercises") }
        items(found, key = { it.id }) { e ->
            PixelPanel(Modifier.fillMaxWidth()) {
                ExerciseLine(e, "${e.worked.main.joinToString { it.label }} · ${levelName(e.level).lowercase()}") { onPick?.invoke(e) ?: onOpen(e.id) }
            }
        }
        item { PixelButton("Make my own exercise", onClick = onNew, modifier = Modifier.fillMaxWidth()) }
        item { PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth()) }
    }
}

internal fun levelName(level: Int) = when (level) {
    1 -> "Beginner"
    2 -> "Average"
    else -> "Strong"
}

/** One exercise: how it's done, its easier and harder variants, and what the player did so far. */
@Composable
fun ExerciseScreen(id: String, onOpen: (String) -> Unit, onEdit: (String) -> Unit, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val book = rememberBook()
    val settings = rememberSettings()
    val exercise = book.find(id) ?: return
    val loaded by remember(id) { container.workouts.setsOf(id) }.collectAsStateWithLifecycle(null)
    var deleting by rememberSaveable { mutableStateOf(false) }
    val scope = rememberMainScope()
    val history = loaded ?: return

    ScreenColumn {
        TitleBanner(exercise.name, Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(exercise.icon, Modifier.size(64.dp).padding(end = 10.dp))
                MuscleChips(exercise.worked)
            }
            InkText(
                "${levelName(exercise.level)} · " + if (exercise.needs.isEmpty()) "no equipment" else exercise.needs.joinToString(", ") { it.displayName.lowercase() },
                faded = true, modifier = Modifier.padding(top = 8.dp),
            )
            InkText(exercise.how, modifier = Modifier.padding(top = 6.dp))
            if (exercise.worked.main.isNotEmpty()) BodyMap(exercise.worked.main, Modifier.padding(top = 12.dp), exercise.worked.helping)
        }
        if (exercise.steps.isNotEmpty()) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle("How to")
                exercise.steps.forEachIndexed { i, step -> InkText("${i + 1}. $step", modifier = Modifier.padding(top = 4.dp)) }
                if (ExerciseTag.HEAVY in exercise.tags) InkText("Use a rack with safety bars, or have someone spot you.", faded = true, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (exercise.mistakes.isNotEmpty()) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle("Common mistakes")
                exercise.mistakes.forEach { InkText("• $it", modifier = Modifier.padding(top = 4.dp)) }
            }
        }
        val easier = book.easier(exercise)
        val harder = book.harder(exercise)
        if (easier != null || harder.isNotEmpty()) {
            PixelPanel(Modifier.fillMaxWidth()) {
                easier?.let { ExerciseLine(it, "Easier variant") { onOpen(it.id) } }
                harder.forEach { ExerciseLine(it, "Harder variant") { onOpen(it.id) } }
            }
        }
        MyProgress(exercise, history, settings)
        if (exercise.own) {
            ButtonRow {
                PixelButton("Change", onClick = { onEdit(exercise.id) }, modifier = Modifier.weight(1f))
                PixelButton("Delete", onClick = { deleting = true }, modifier = Modifier.weight(1f))
            }
        }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
    if (deleting) {
        PixelDialog(onDismiss = { deleting = false }, title = "Delete this exercise?") {
            InkText("Your old workouts keep it, but new ones don't use it any more.")
            PixelButton("Delete", onClick = { deleting = false; scope.launch { container.workouts.deleteOwnExercise(exercise.id); onBack() } }, modifier = Modifier.fillMaxWidth())
            PixelButton("Keep it", onClick = { deleting = false }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Personal bests, a chart and the last workouts with this exercise. */
@Composable
private fun MyProgress(exercise: Exercise, history: List<DatedSet>, settings: Settings) {
    if (history.isEmpty()) return
    val container = LocalContext.current.container
    val body by remember { container.workouts.body }.collectAsStateWithLifecycle(null)
    val sets = history.map { it.set.let { s -> DoneSet(s.exerciseId, s.item, s.reps, s.seconds, s.weightKg, s.meters, s.warmUp) } to it.day }
    val real = sets.filter { !it.first.warmUp }
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("Your records", icon = "target")
        Records.best(exercise.id, real.map { it.first }).forEach { InkText("${it.kind.label}: ${recordValue(it, exercise, settings.units)}", modifier = Modifier.padding(top = 4.dp)) }
        if (body?.adult == true) {
            real.mapNotNull { (s, _) -> s.weightKg?.let { kg -> s.reps?.let { Progression.oneRepMax(kg, it) } } }.maxOrNull()?.let {
                InkText("Estimated most for one repetition: ${settings.units.weight(it)}", modifier = Modifier.padding(top = 4.dp))
                InkText("Worked out from your sets. Don't test it without a spotter.", faded = true)
            }
        }
    }
    val best = real.groupBy { it.second }.toSortedMap().mapNotNull { (day, list) -> list.mapNotNull { main(it.first, settings.units) }.maxOrNull()?.let { day to it } }
    PixelPanel(Modifier.fillMaxWidth()) {
        val unit = real.firstNotNullOfOrNull { mainUnit(it.first, settings.units) }.orEmpty()
        SectionTitle("Your progress")
        if (best.size >= 2) LineChart(best, unit, "Best of each day", Modifier.padding(vertical = 6.dp))
        real.groupBy { it.second }.toList().take(8).forEach { (day, list) ->
            InkText(shortDate(day), faded = true, modifier = Modifier.padding(top = 6.dp))
            InkText(list.joinToString(", ") { setLabel(it.first, exercise, settings.units) })
        }
    }
}

/** What the chart shows: weight, or repetitions, or seconds, or distance. */
private fun main(set: DoneSet, units: Units): Double? = when {
    set.weightKg != null -> units.fromKg(set.weightKg!!)
    set.meters != null -> units.fromMeters(set.meters!!)
    set.reps != null -> set.reps!!.toDouble()
    else -> set.seconds?.toDouble()
}

private fun mainUnit(set: DoneSet, units: Units): String? = when {
    set.weightKg != null -> units.weight
    set.meters != null -> units.far
    set.reps != null -> "reps"
    set.seconds != null -> "s"
    else -> null
}

/** "2 × 20 kg × 10", "12", "45 s" or "5.02 km in 28:10". */
internal fun setLabel(set: DoneSet, exercise: Exercise?, units: Units): String {
    val weight = set.weightKg?.let { if (exercise != null) weightLabel(exercise, it, units) else units.weight(it) }
    val meters = set.meters
    val seconds = set.seconds
    return when {
        meters != null -> units.distance(meters) + if (seconds != null) " in ${Units.clock(seconds)}" else ""
        set.reps != null -> listOfNotNull(weight, "${set.reps}").joinToString(" × ")
        seconds != null -> if (seconds >= 120) Units.clock(seconds) else "$seconds s"
        else -> ""
    }
}

internal fun recordValue(record: Record, exercise: Exercise, units: Units): String = when (record.kind) {
    RecordKind.WEIGHT -> weightLabel(exercise, record.value, units) + (record.reps?.let { " × $it" } ?: "")
    RecordKind.REPS -> "${record.value.toInt()}"
    RecordKind.HOLD -> Units.clock(record.value.toInt())
    RecordKind.DISTANCE -> units.distance(record.value)
    RecordKind.PACE -> units.pace(record.value * 1_000, 1_000).orEmpty()
}

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

internal fun shortDate(day: Long): String = LocalDate.ofEpochDay(day).format(DAY)

/** Makes or changes the player's own exercise. A null [id] starts a new one. */
@Composable
fun OwnExerciseScreen(id: String?, onDone: () -> Unit) {
    val workouts = LocalContext.current.container.workouts
    val scope = rememberMainScope()
    var loaded by rememberSaveable { mutableStateOf(id == null) }
    var name by rememberSaveable { mutableStateOf("") }
    var pattern by rememberSaveable { mutableStateOf(Pattern.PUSH) }
    var muscles by rememberSaveable { mutableStateOf(emptyList<Muscle>()) }
    var needs by rememberSaveable { mutableStateOf(emptyList<Equipment>()) }
    var unit by rememberSaveable { mutableStateOf(DoseUnit.REPS) }
    var perSide by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(id) {
        if (loaded || id == null) return@LaunchedEffect
        workouts.ownExercise(id)?.let { e ->
            name = e.name; pattern = e.pattern; muscles = e.main.toList(); needs = e.needs.toList(); unit = e.unit; perSide = e.perSide; note = e.note
        }
        loaded = true
    }
    if (!loaded) return

    ScreenColumn {
        TitleBanner(if (id == null) "My own exercise" else "Change my exercise", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            PixelTextField(name, { name = it.take(40) }, "Name")
            SectionTitle("What kind is it?", Modifier.padding(top = 10.dp, bottom = 6.dp))
            PixelChoiceRow(OwnExercise.PATTERNS, pattern, { it.label }, { pattern = it })
            SectionTitle("Which muscles work?", Modifier.padding(top = 10.dp, bottom = 6.dp))
            MuscleChoice(muscles.toSet()) { muscles = it.toList() }
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("What do you count?")
            PixelChoiceRow(listOf(DoseUnit.REPS, DoseUnit.SECONDS), unit, { if (it == DoseUnit.REPS) "Repetitions" else "Seconds" }, { unit = it }, Modifier.padding(top = 6.dp))
            SwitchRow("One side after the other", perSide, { perSide = it }, Modifier.padding(top = 6.dp))
            SectionTitle("What do you need for it?", Modifier.padding(top = 10.dp, bottom = 6.dp))
            MultiChoice(Equipment.entries, needs.toSet(), { it.displayName }, { needs = if (it in needs) needs - it else needs + it })
            PixelTextField(note, { note = it.take(200) }, "How it's done (optional)", Modifier.padding(top = 10.dp))
        }
        InkTextOnWood("New workouts can use it like all the others.")
        PixelButton(
            "Save", enabled = name.isNotBlank() && muscles.isNotEmpty(),
            onClick = {
                scope.launch {
                    workouts.saveOwnExercise(OwnExercise(id.orEmpty(), name, pattern, muscles.toSet(), needs.toSet(), unit, perSide, note))
                    onDone()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        PixelButton("Cancel", onClick = onDone, modifier = Modifier.fillMaxWidth())
    }
}
