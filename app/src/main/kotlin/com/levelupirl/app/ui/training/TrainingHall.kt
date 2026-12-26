package com.levelupirl.app.ui.training

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.levelupirl.app.ui.ScenePanel
import com.levelupirl.app.ui.ScreenColumn
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.app.ui.TileGrid
import com.levelupirl.data.repo.ActiveProgram
import com.levelupirl.data.repo.BodyInfo
import com.levelupirl.data.repo.WorkoutTotals
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.training.Calories
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.WorkoutPlan
import com.levelupirl.domain.training.WorkoutSpec
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Where the training hall leads to. */
class TrainingLinks(
    val play: () -> Unit = {},
    val new: (TrainingType?) -> Unit = {},
    val preview: () -> Unit = {},
    val sport: () -> Unit = {},
    val programs: () -> Unit = {},
    val routines: () -> Unit = {},
    val exercises: () -> Unit = {},
    val history: () -> Unit = {},
    val statistics: () -> Unit = {},
    val equipment: () -> Unit = {},
    val body: () -> Unit = {},
)

internal const val SAFETY_NOTE = "Stop when something hurts sharply. If you're new to training or have a health condition, ask your doctor first."

/** What the training hall shows. Loaded all at once, so nothing moves under the player's finger. */
private class HallState(val body: BodyInfo?, val program: ActiveProgram?, val suggestion: WorkoutSpec, val week: WorkoutTotals)

@Composable
private fun rememberHall(): HallState? {
    val container = LocalContext.current.container
    val workouts = container.workouts
    val hall by remember {
        combine(workouts.body, workouts.program, workouts.history) { body, program, _ ->
            val today = container.time.today()
            val monday = LocalDate.ofEpochDay(today).with(DayOfWeek.MONDAY).toEpochDay()
            HallState(body, program, workouts.suggestion(container.settings.workoutSpec ?: WorkoutSpec()), workouts.totals(monday, today))
        }
    }.collectAsStateWithLifecycle(null)
    return hall
}

/** The entrance to everything about physical training. */
@Composable
fun TrainingHall(links: TrainingLinks, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val scope = rememberMainScope()
    val running by container.player.running.collectAsStateWithLifecycle()
    val book = rememberBook()
    LaunchedEffect(Unit) { scope.launch { container.player.restore() } }
    val hall = rememberHall() ?: return

    ScreenColumn {
        TitleBanner("Training hall", Modifier.fillMaxWidth())
        val r = running
        if (r != null) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle(r.plan.title, icon = r.plan.spec.type.icon)
                val done = if (r.session.simple) r.session.ticked.size else r.session.done.map { it.item }.distinct().size
                InkText("In progress: $done of ${r.plan.items.size} exercises", modifier = Modifier.padding(vertical = 6.dp))
                PixelButton("Continue your workout", onClick = links.play, modifier = Modifier.fillMaxWidth())
            }
        } else {
            ScenePanel("gym", 206, 92, "A small gym with dumbbells and a punching bag")
            BodyCard(hall.body, onAdd = links.body)
            Today(hall) { plan ->
                container.draft.value = plan
                links.preview()
            }
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("New workout", Modifier.padding(bottom = 6.dp), icon = "target")
            TileGrid(TrainingType.entries) { type, modifier -> ChoiceTile(type.label, type.icon, false, modifier, choice = false) { links.new(type) } }
            PixelButton("I played a sport", onClick = links.sport, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
        ThisWeek(hall.week)
        PixelPanel(Modifier.fillMaxWidth()) {
            TileGrid(
                listOf(
                    Triple("Programs", "tab_quests", links.programs),
                    Triple("My workouts", "journaling", links.routines),
                    Triple("Exercises", "lessons", links.exercises),
                    Triple("History", "study_history", links.history),
                    Triple("Statistics", "study_math", links.statistics),
                    Triple("Equipment", "strength", links.equipment),
                    Triple("Body", "tab_hero", links.body),
                ),
            ) { (label, icon, open), modifier -> ChoiceTile(label, icon, false, modifier, choice = false, onClick = open) }
            InkText("${book.all.size} exercises", faded = true, modifier = Modifier.padding(top = 6.dp))
        }
        InkTextOnWood(SAFETY_NOTE)
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

/** Asks players from before version 2.0 for their weight, once. */
@Composable
private fun BodyCard(body: BodyInfo?, onAdd: () -> Unit) {
    val container = LocalContext.current.container
    var answered by rememberSaveable { mutableStateOf(container.settings.flag(FLAG_ASKED_BODY)) }
    if (answered || body == null || body.kg != null) return
    fun done() {
        container.settings.setFlag(FLAG_ASKED_BODY)
        answered = true
    }
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("Calorie counter", icon = "tab_hero")
        InkText("With your weight and height, workouts can show about how much energy they took. You can skip this.", modifier = Modifier.padding(vertical = 6.dp))
        ButtonRow {
            PixelButton("Add", onClick = { done(); onAdd() }, modifier = Modifier.weight(1f))
            PixelButton("Not now", onClick = ::done, modifier = Modifier.weight(1f))
        }
    }
}

internal const val FLAG_ASKED_BODY = "asked_body"

/** The program's next workout, or a suggestion. */
@Composable
private fun Today(hall: HallState, onShow: (WorkoutPlan) -> Unit) {
    val container = LocalContext.current.container
    val workouts = container.workouts
    val scope = rememberMainScope()

    hall.program?.let { active ->
        val next = active.progress.spec ?: return@let
        val day = active.progress.nextDay(LocalDate.ofEpochDay(container.time.today()))
        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle(active.program.name, icon = active.program.icon)
            InkText("Week ${active.progress.week + 1} of ${active.program.weeks} · workout ${active.progress.slot + 1} of ${active.progress.perWeek}", faded = true)
            InkText("${dayName(day, container.time.today())}: ${next.title}, ${next.minutes} min", modifier = Modifier.padding(vertical = 6.dp))
            PixelButton("Show the workout", onClick = { scope.launch { workouts.programPlan()?.let(onShow) } }, modifier = Modifier.fillMaxWidth())
        }
    }
    val s = hall.suggestion
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle(if (hall.program == null) "Today's suggestion" else "Something else")
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
            PixelIcon(if (s.type == TrainingType.CARDIO) s.cardio.icon else s.type.icon, Modifier.size(44.dp).padding(end = 8.dp))
            InkText("${s.title}, ${s.minutes} min\n${s.intensity.label} · ${s.place.label}")
        }
        PixelButton("Show me", onClick = { scope.launch { onShow(workouts.build(s)) } }, modifier = Modifier.fillMaxWidth())
    }
}

internal fun dayName(day: LocalDate, today: Long): String = when (day.toEpochDay() - today) {
    0L -> "Today"
    1L -> "Tomorrow"
    else -> day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
}

@Composable
private fun ThisWeek(w: WorkoutTotals) {
    val showCalories = rememberShowCalories()
    if (w.workouts == 0) return
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("This week", Modifier.padding(bottom = 6.dp))
        Numbers(
            listOfNotNull(
                "${w.workouts}" to if (w.workouts == 1) "workout" else "workouts",
                "${w.seconds / 60}" to "minutes",
                ("~${Calories.round(w.kcal)}" to "kcal").takeIf { showCalories && w.kcal > 0 },
            ),
        )
    }
}
