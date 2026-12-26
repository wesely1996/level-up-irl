package com.levelupirl.app.ui.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.ui.InkText
import com.levelupirl.app.ui.InkTextOnWood
import com.levelupirl.app.ui.ScreenColumn
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.data.repo.Routine
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelBar
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelCheckbox
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.training.Program
import com.levelupirl.domain.training.ProgramProgress
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.WorkoutPlan
import com.levelupirl.domain.training.WorkoutSpec
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** All training programs, the running one first. */
@Composable
fun ProgramsScreen(onOpen: (String) -> Unit, onBack: () -> Unit) {
    val workouts = LocalContext.current.container.workouts
    val programs by remember { workouts.program.map { listOfNotNull(it) } }.collectAsStateWithLifecycle(null)
    val finished by remember { workouts.finishedPrograms }.collectAsStateWithLifecycle(emptySet())
    val active = (programs ?: return).firstOrNull()
    ScreenColumn {
        TitleBanner("Programs", Modifier.fillMaxWidth())
        InkTextOnWood("A plan for several weeks. The next workout always waits in the training hall, and a missed day costs nothing.")
        Program.ALL.sortedByDescending { it.id == active?.program?.id }.forEach { p ->
            PixelPanel(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Open ${p.name}") { onOpen(p.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(p.icon, Modifier.size(52.dp).padding(end = 10.dp))
                    Column(Modifier.weight(1f)) {
                        SectionTitle(p.name)
                        InkText(p.about)
                        InkText(facts(p), faded = true)
                    }
                    if (p.id in finished) PixelCheckbox(true)
                }
                active?.takeIf { it.program.id == p.id }?.let {
                    PixelBar(it.progress.done / it.progress.total.toFloat(), LevelUpColors.Leaf, Modifier.fillMaxWidth().padding(top = 8.dp))
                    InkText("Running: ${it.progress.done} of ${it.progress.total} workouts done", faded = true)
                }
            }
        }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

private fun facts(p: Program): String =
    "${p.weeks} weeks · ${p.days.joinToString(" or ")} days a week · ${p.place.label.lowercase()}" + if (p.needs.isEmpty()) "" else " · needs ${p.needs.joinToString { it.displayName.lowercase() }}"

/** Two letters, so a week fits in one row. */
private fun weekday(day: Int) = DayOfWeek.of(day).getDisplayName(TextStyle.SHORT, Locale.ENGLISH).take(2)

/** One program: what it's about, on which days, start and stop. */
@Composable
fun ProgramScreen(id: String, onStarted: () -> Unit, onBack: () -> Unit) {
    val program = Program.find(id) ?: return
    val container = LocalContext.current.container
    val workouts = container.workouts
    val scope = rememberMainScope()
    val programs by remember { workouts.program.map { listOfNotNull(it) } }.collectAsStateWithLifecycle(null)
    val places by remember { workouts.equipment }.collectAsStateWithLifecycle(null)
    val active = (programs ?: return).firstOrNull()
    val equipment = places ?: return
    val mine = active?.takeIf { it.program.id == id }
    var days by rememberSaveable(mine?.row) { mutableStateOf((mine?.progress?.weekdays ?: ProgramProgress.suggestedDays(program.days.first())).toList()) }
    var asking by rememberSaveable { mutableStateOf(false) }
    val missing = program.needs - (equipment[program.place] ?: program.needs)

    fun start() { scope.launch { workouts.startProgram(id, days.toSet()); onStarted() } }

    ScreenColumn {
        TitleBanner(program.name, Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText(program.about)
            InkText(facts(program), faded = true, modifier = Modifier.padding(top = 4.dp))
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("The weeks", Modifier.padding(bottom = 4.dp))
            val perWeek = days.size.takeIf { it in program.days } ?: program.days.first()
            val weeks = (0 until program.weeks).map { week -> (0 until perWeek).map { program.spec(week * perWeek + it, perWeek) } }
            weeks.forEachIndexed { week, specs ->
                val lighter = week > 0 && specs.first().intensity < weeks[week - 1].first().intensity
                InkText("${week + 1}. " + specs.map { "${it.title} ${it.minutes} min" }.distinct().joinToString(", ") + if (lighter) " (lighter)" else "", modifier = Modifier.padding(top = 3.dp))
            }
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("On which days?")
            if (program.days.size > 1 && mine == null) {
                PixelChoiceRow(program.days, days.size.takeIf { it in program.days } ?: program.days.first(), { "$it days" }, { days = ProgramProgress.suggestedDays(it).toList() }, Modifier.padding(top = 6.dp))
            }
            MultiChoice((1..7).toList(), days.toSet(), ::weekday, { days = if (it in days) days - it else days + it }, Modifier.padding(top = 6.dp))
            val wanted = mine?.let { listOf(it.progress.perWeek) } ?: program.days
            if (days.size !in wanted) InkText("Choose ${wanted.joinToString(" or ")} days.", modifier = Modifier.padding(top = 6.dp))
        }
        if (missing.isNotEmpty()) InkTextOnWood("You need: ${missing.joinToString { it.displayName.lowercase() }}. Add it in the equipment room first.")
        if (mine == null) {
            PixelButton(
                "Start this program", enabled = days.size in program.days && missing.isEmpty(),
                onClick = { if (active != null) asking = true else start() }, modifier = Modifier.fillMaxWidth(),
            )
        } else {
            PixelButton("Save the days", enabled = days.size == mine.progress.perWeek && days.toSet() != mine.progress.weekdays, onClick = { scope.launch { workouts.changeProgramDays(days.toSet()) } }, modifier = Modifier.fillMaxWidth())
            PixelButton("Stop this program", onClick = { asking = true }, modifier = Modifier.fillMaxWidth())
        }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
    if (asking) {
        val other = active?.program?.name
        PixelDialog(onDismiss = { asking = false }, title = if (mine != null) "Stop the program?" else "Change the program?") {
            InkText(if (mine != null) "Your workouts stay in the history, but the program starts from the beginning next time." else "\"$other\" stops then. Your workouts stay in the history.")
            PixelButton(if (mine != null) "Stop it" else "Start the new one", onClick = { asking = false; if (mine != null) scope.launch { workouts.stopProgram() } else start() }, modifier = Modifier.fillMaxWidth())
            PixelButton("Keep going", onClick = { asking = false }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Workouts the player saved or built. */
@Composable
fun RoutinesScreen(onShow: () -> Unit, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val workouts = container.workouts
    val scope = rememberMainScope()
    val book = rememberBook()
    val saved by remember { workouts.routines }.collectAsStateWithLifecycle(null)
    var deleting by remember { mutableStateOf<Routine?>(null) }
    var building by rememberSaveable { mutableStateOf(false) }
    val routines = saved ?: return

    fun open(plan: WorkoutPlan) { container.draft.value = plan; onShow() }

    ScreenColumn {
        TitleBanner("My workouts", Modifier.fillMaxWidth())
        if (routines.isEmpty()) {
            PixelPanel(Modifier.fillMaxWidth()) { InkText("Nothing saved yet. Tap \"Save\" on any workout to keep it here, or build your own from single exercises.") }
        }
        routines.forEach { routine ->
            PixelPanel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(routine.plan.spec.type.icon, Modifier.size(44.dp).padding(end = 8.dp))
                    Column(Modifier.weight(1f)) {
                        InkText(routine.name)
                        InkText("${routine.plan.items.size} exercises · ${routine.plan.minutes(book)} min", faded = true)
                    }
                }
                ButtonRow(Modifier.padding(top = 6.dp)) {
                    PixelButton("Open", onClick = { scope.launch { open(workouts.refresh(routine.plan)) } }, modifier = Modifier.weight(1f))
                    PixelButton("Delete", onClick = { deleting = routine }, modifier = Modifier.weight(1f))
                }
            }
        }
        PixelButton("Build a new one", onClick = { building = true }, modifier = Modifier.fillMaxWidth())
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
    if (building) {
        PixelDialog(onDismiss = { building = false }, title = "What kind?") {
            listOf(TrainingType.STRENGTH to "Sets with rests", TrainingType.HIIT to "Intervals by the clock", TrainingType.FLEXIBILITY to "Stretching and yoga").forEach { (type, label) ->
                PixelButton(label, onClick = { building = false; open(WorkoutPlan("My workout", WorkoutSpec(type), emptyList(), rounds = if (type == TrainingType.HIIT) 3 else 1)) }, modifier = Modifier.fillMaxWidth())
            }
            PixelButton("Cancel", onClick = { building = false }, modifier = Modifier.fillMaxWidth())
        }
    }
    deleting?.let { routine ->
        PixelDialog(onDismiss = { deleting = null }, title = "Delete \"${routine.name}\"?") {
            InkText("Workouts you did with it stay in the history.")
            PixelButton("Delete", onClick = { deleting = null; scope.launch { workouts.deleteRoutine(routine.id) } }, modifier = Modifier.fillMaxWidth())
            PixelButton("Keep it", onClick = { deleting = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}
