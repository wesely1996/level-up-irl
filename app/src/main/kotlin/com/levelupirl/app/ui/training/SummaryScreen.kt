package com.levelupirl.app.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.ui.InkText
import com.levelupirl.app.ui.ScenePanel
import com.levelupirl.app.ui.ScreenColumn
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.data.db.AwardEntity
import com.levelupirl.data.db.WorkoutEntity
import com.levelupirl.data.repo.WorkoutRepository
import com.levelupirl.data.repo.muscleSet
import com.levelupirl.designsystem.BodyMap
import com.levelupirl.designsystem.CoinAmount
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.training.Calories
import com.levelupirl.domain.training.CardioKind
import com.levelupirl.domain.training.DoneSet
import com.levelupirl.domain.training.ExerciseBook
import com.levelupirl.domain.training.Muscle
import com.levelupirl.domain.training.Record
import com.levelupirl.domain.training.Route
import com.levelupirl.domain.training.RoutePoint
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.Units
import com.levelupirl.domain.training.Worked
import kotlinx.coroutines.launch

/** A finished workout: right after it, and later from the history. */
@Composable
fun SummaryScreen(id: Long, justDone: Boolean, onRepeat: () -> Unit, onClose: () -> Unit) {
    val container = LocalContext.current.container
    val workouts = container.workouts
    val scope = rememberMainScope()
    val settings = rememberSettings()
    val units = settings.units
    val book = rememberBook()
    val showCalories = rememberShowCalories()
    val loaded by remember(id) { workouts.workout(id) }.collectAsStateWithLifecycle(null)
    val loadedSets by remember(id) { workouts.sets(id) }.collectAsStateWithLifecycle(null)
    val loadedPoints by remember(id) { workouts.routeFlow(id) }.collectAsStateWithLifecycle(null)
    // In a list, because having no reward isn't the same as not knowing it yet.
    val awards by produceState<List<AwardEntity>?>(null, id) { value = listOfNotNull(workouts.reward(id)) }
    val loadedRecords by produceState<List<Record>?>(null, loaded) { value = workouts.records(id) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    // Everything or nothing, so no button moves while the player reaches for it.
    val w = loaded ?: return
    val sets = loadedSets ?: return
    val points = loadedPoints ?: return
    val award = (awards ?: return).firstOrNull()
    val records = loadedRecords ?: return
    val plan = remember(w.plan) { workouts.plan(w) }
    val kind = plan?.exercises(book)?.firstNotNullOfOrNull { it.cardio?.kind }

    ScreenColumn {
        TitleBanner(if (justDone) "Workout done!" else w.title, Modifier.fillMaxWidth())
        if (justDone) ScenePanel("gym", 206, 92, "A small gym with dumbbells and a punching bag")
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText(if (justDone) w.title else shortDate(w.day), modifier = Modifier.padding(bottom = 6.dp))
            val real = sets.filter { !it.warmUp }
            Numbers(
                listOfNotNull(
                    "${(w.seconds + 30) / 60}" to "minutes",
                    w.meters?.let { units.distance(it) to "distance" },
                    ("${real.size}" to if (plan?.isHiit == true) "intervals" else "sets").takeIf { kind == null && real.isNotEmpty() },
                    w.kcal?.takeIf { showCalories }?.let { "~${Calories.round(it)}" to "kcal" },
                ),
            )
            val meters = w.meters
            if (meters != null && meters >= 100) {
                val seconds = if (w.splits.isNotEmpty() || kind == null) w.seconds else real.firstOrNull()?.seconds ?: w.seconds
                val text = if (kind == CardioKind.RIDE || kind == CardioKind.BIKE) units.speed(meters, seconds) else units.pace(meters, seconds)
                text?.let { InkText("On average $it", modifier = Modifier.padding(top = 6.dp)) }
            }
            if (w.liftedKg > 0) InkText("Lifted all together: ${units.weight(w.liftedKg)}", modifier = Modifier.padding(top = 6.dp))
            award?.let { a ->
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Text("+${a.xp} XP", style = MaterialTheme.typography.headlineSmall, color = LevelUpColors.DexText)
                    CoinAmount(a.coins, prefix = "+")
                }
            }
        }
        if (records.isNotEmpty()) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle(if (records.size == 1) "New record!" else "New records!", icon = "target")
                records.forEach { r ->
                    val e = book.find(r.exerciseId) ?: return@forEach
                    InkText("${e.name}, ${r.kind.label.lowercase()}: ${recordValue(r, e, units)}", modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        if (justDone && kind?.hasDistance == true && w.splits.isEmpty()) Distance(w, units) { scope.launch { workouts.complete(id, it, w.feeling) } }
        if (w.type != WorkoutEntity.TYPE_LOGGED) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle("How hard was it?", Modifier.padding(bottom = 6.dp))
                PixelChoiceRow<Int?>(FEELINGS.keys.toList(), w.feeling, { FEELINGS.getValue(it!!) }, { scope.launch { workouts.complete(id, w.meters, it) } })
                InkText("\"Pick for me\" and the suggestions use this.", faded = true, modifier = Modifier.padding(top = 6.dp))
            }
        }
        RoutePanel(points, w, kind, units)
        Trained(w, sets, book)
        SetList(sets, book, units)
        if (plan != null) {
            ButtonRow {
                PixelButton("Do it again", onClick = {
                    scope.launch { container.draft.value = workouts.refresh(plan.copy(programId = null, programStep = null)); onRepeat() }
                }, modifier = Modifier.weight(1f))
                PixelButton("Delete", onClick = { deleting = true }, modifier = Modifier.weight(1f))
            }
        } else {
            PixelButton("Delete", onClick = { deleting = true }, modifier = Modifier.fillMaxWidth())
        }
        PixelButton(if (justDone) "Great" else "Back", onClick = onClose, modifier = Modifier.fillMaxWidth())
    }
    if (deleting) {
        PixelDialog(onDismiss = { deleting = false }, title = "Delete this workout?") {
            InkText(if (w.day == container.time.today()) "Its XP and coins go away too." else "You keep the XP and coins.")
            PixelButton("Delete", onClick = { deleting = false; onClose(); container.launch { workouts.delete(id) } }, modifier = Modifier.fillMaxWidth())
            PixelButton("Keep it", onClick = { deleting = false }, modifier = Modifier.fillMaxWidth())
        }
    }
}

private val FEELINGS = mapOf(WorkoutRepository.FELT_EASY to "Too easy", WorkoutRepository.FELT_RIGHT to "Just right", WorkoutRepository.FELT_HARD to "Too hard")

/** For machines and pools, or without GPS. */
@Composable
private fun Distance(w: WorkoutEntity, units: Units, onSave: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val meters = Units.parse(text)?.takeIf { it > 0 && it <= MAX_DISTANCE }?.let { units.toMeters(it) }
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle(if (w.meters == null) "How far was it?" else "Correct the distance")
        PixelTextField(text, { text = it.take(7) }, "Distance in ${units.far} (optional)", keyboardType = KeyboardType.Decimal)
        PixelButton("Save the distance", enabled = meters != null, onClick = { meters?.let(onSave); text = "" }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}

private const val MAX_DISTANCE = 500.0

@Composable
private fun RoutePanel(points: List<RoutePoint>, w: WorkoutEntity, kind: CardioKind?, units: Units) {
    val workouts = LocalContext.current.container.workouts
    val scope = rememberMainScope()
    if (points.isEmpty() || kind == null) return
    val route = remember(points) { Route.of(points, kind, workouts.splitMeters()) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("Your route")
        RouteLine(route.line)
        InkText("From green to gold.", faded = true)
        val splits = w.splits.split(',').mapNotNull { it.toIntOrNull() }
        if (splits.isNotEmpty()) {
            SectionTitle("Time per ${units.far}", Modifier.padding(top = 10.dp))
            splits.forEachIndexed { i, s -> InkText("${i + 1} ${units.far}: ${Units.clock(s)}", modifier = Modifier.padding(top = 2.dp)) }
        }
        PixelButton(if (deleting) "Yes, delete the route" else "Delete the route", onClick = { if (deleting) scope.launch { workouts.deleteRoute(w.id) } else deleting = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}

@Composable
private fun Trained(w: WorkoutEntity, sets: List<DoneSet>, book: ExerciseBook) {
    val main = w.muscleSet()
    if (main.isEmpty()) return
    val helping = sets.mapNotNull { book.find(it.exerciseId) }.flatMap { it.worked.helping }.toSet() - main
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("You trained", Modifier.padding(bottom = 6.dp))
        MuscleChips(Worked(main, helping))
        BodyMap(main, Modifier.padding(top = 10.dp), helping)
        if (w.type == TrainingType.STRENGTH.name || w.type == TrainingType.CALISTHENICS.name || w.type == TrainingType.HIIT.name) {
            val part = when {
                Muscle.UPPER.count { it in main } == 0 -> "Your legs grow"
                Muscle.LOWER.count { it in main } == 0 -> "These muscles grow"
                else -> "Your body grows"
            }
            InkText("$part while you rest. Give them an easier day tomorrow.".let { if (part == "Your body grows") "Your body grows while you rest. Take it easier tomorrow." else it }, faded = true, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun SetList(sets: List<DoneSet>, book: ExerciseBook, units: Units) {
    if (sets.isEmpty()) return
    PixelPanel(Modifier.fillMaxWidth()) {
        sets.groupBy { it.exerciseId }.forEach { (id, list) ->
            val exercise = book.find(id)
            Column(Modifier.padding(vertical = 4.dp)) {
                InkText(exercise?.name ?: "Deleted exercise")
                InkText(list.joinToString(", ") { (if (it.warmUp) "warm-up " else "") + setLabel(it, exercise, units) }, faded = true)
            }
        }
    }
}
