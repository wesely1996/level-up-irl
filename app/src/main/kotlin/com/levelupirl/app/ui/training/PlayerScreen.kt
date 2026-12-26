package com.levelupirl.app.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.training.RunningWorkout
import com.levelupirl.app.training.SetInput
import com.levelupirl.app.training.StepText
import com.levelupirl.app.training.WorkoutPlayer
import com.levelupirl.app.ui.InkText
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.data.settings.Settings
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelBar
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelCheckbox
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.training.Calories
import com.levelupirl.domain.training.CardioKind
import com.levelupirl.domain.training.DoneSet
import com.levelupirl.domain.training.DoseUnit
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Exercise
import com.levelupirl.domain.training.ExerciseTag
import com.levelupirl.domain.training.Plates
import com.levelupirl.domain.training.Progression
import com.levelupirl.domain.training.Route
import com.levelupirl.domain.training.Step
import com.levelupirl.domain.training.StepKind
import com.levelupirl.domain.training.Units
import com.levelupirl.domain.training.WorkoutBuilder
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/** The running workout: one big thing at a time, made for a phone lying on the floor. */
@Composable
fun PlayerScreen(onLeave: () -> Unit) {
    val player = LocalContext.current.container.player
    val running by player.running.collectAsStateWithLifecycle()
    // After a workout, MainActivity opens its summary. This is for one that was thrown away or never there.
    LaunchedEffect(Unit) {
        player.restore()
        player.running.first { it == null }
        if (player.finished.value == null) onLeave()
    }
    val r = running ?: return
    if (r.session.isFinished) return
    KeepScreenOn(!r.session.isPaused && !r.session.simple)

    var menu by rememberSaveable { mutableStateOf(false) }
    if (r.session.simple) SimplePlayer(r, player, onMenu = { menu = true }) else TimedPlayer(r, player, onMenu = { menu = true })
    if (menu) PixelDialog(onDismiss = { menu = false }, title = "Workout") { PlayerMenu(r, player, onLeave, onClose = { menu = false }) }
}

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun TimedPlayer(r: RunningWorkout, player: WorkoutPlayer, onMenu: () -> Unit) {
    val settings = rememberSettings()
    val now by player.now.collectAsStateWithLifecycle()
    val step = r.step ?: return
    val index = r.session.index
    // What the player is entering for this set; starts anew with every set.
    var input by remember(index, r.exercise?.id) { mutableStateOf(SetInput.of(r, settings.barKg)) }
    val counting = step.kind == StepKind.SET && r.exercise?.dose?.unit == DoseUnit.REPS

    PageWithButtons(
        buttons = {
            if (r.session.isPaused) {
                PixelButton("Go on", onClick = player::togglePause, modifier = Modifier.fillMaxWidth())
                ButtonRow { PixelButton("Menu", onClick = onMenu, modifier = Modifier.weight(1f)) }
                return@PageWithButtons
            }
            when {
                counting -> PixelButton("Set done", onClick = { player.next(index, input.toSet(r)) }, modifier = Modifier.fillMaxWidth())
                step.kind == StepKind.CARDIO -> PixelButton("Finish", onClick = { player.next(index) }, modifier = Modifier.fillMaxWidth())
                step.kind == StepKind.ROUNDS -> PixelButton("Round done", onClick = player::roundDone, modifier = Modifier.fillMaxWidth())
                step.kind == StepKind.REST -> ButtonRow {
                    PixelButton("− 15 s", onClick = { player.addTime(index, -15) }, modifier = Modifier.weight(1f))
                    PixelButton("+ 15 s", onClick = { player.addTime(index, 15) }, modifier = Modifier.weight(1f))
                }
            }
            ButtonRow {
                PixelButton("Pause", onClick = player::togglePause, modifier = Modifier.weight(1f))
                if (step.kind != StepKind.CARDIO) {
                    PixelButton(if (step.kind == StepKind.REST) "Skip rest" else "Skip", onClick = { player.skip(index) }, modifier = Modifier.weight(1f))
                }
                PixelButton("Menu", onClick = onMenu, modifier = Modifier.weight(1f))
            }
        },
    ) {
        Header(r, step, now)
        if (r.session.isPaused) PausedPanel(r)
        when {
            counting -> SetPanels(r, step, player, input, settings) { input = it }
            step.kind == StepKind.REST -> RestPanels(r, step, now, player, settings)
            step.kind == StepKind.ROUNDS -> RoundsPanel(r, step, now)
            step.kind == StepKind.CARDIO -> CardioPanel(r, step, now, player, settings)
            else -> ClockPanel(r, step, now, settings)
        }
    }
}

@Composable
private fun Header(r: RunningWorkout, step: Step, now: Long) {
    val body by rememberBody()
    val training = r.steps.count { it.isTraining }.coerceAtLeast(1)
    val done = r.steps.take(r.session.index).count { it.isTraining }
    val seconds = r.session.activeSeconds(now)
    val kcal = if (rememberShowCalories()) body?.body()?.let { Calories.of(r.plan, it, seconds, r.book, r.session.meters) } else null
    val where = when {
        step.kind == StepKind.WARM_UP || step.kind == StepKind.COOL_DOWN -> StepText.phase(r, step)
        step.rounds > 1 -> StepText.counter(r, step).orEmpty()
        r.plan.items.size > 1 && step.kind != StepKind.ROUNDS -> "Exercise ${step.item + 1} of ${r.plan.items.size}"
        else -> r.plan.spec.intensity.label
    }
    PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
        Text(r.plan.title, style = MaterialTheme.typography.titleMedium, color = LevelUpColors.GoldLight, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOfNotNull(where, Units.clock(seconds), kcal?.let { Calories.round(it) }?.takeIf { it > 0 }?.let { "~$it kcal" }).forEach {
                Text(it, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.Parchment)
            }
        }
        PixelBar(done / training.toFloat(), LevelUpColors.Leaf, Modifier.fillMaxWidth())
    }
}

@Composable
private fun PausedPanel(r: RunningWorkout) = PixelPanel(Modifier.fillMaxWidth()) {
    BigText("Paused", 34.sp, Modifier.padding(vertical = 10.dp), LevelUpColors.IntText)
    val why = when {
        !r.session.pausedByApp -> null
        r.session.gps -> "You're standing still. It goes on by itself when you move."
        else -> "Nothing happened for a while, so the time stopped."
    }
    why?.let { InkText(it, modifier = Modifier.padding(bottom = 6.dp)) }
}

// --- Sets with repetitions ---

@Composable
private fun SetPanels(r: RunningWorkout, step: Step, player: WorkoutPlayer, input: SetInput, settings: Settings, onInput: (SetInput) -> Unit) {
    val exercise = r.exercise ?: return
    val item = r.plan.items[step.item]
    val done = r.session.done.withIndex().filter { it.value.item == step.item }
    PixelPanel(Modifier.fillMaxWidth()) {
        ExerciseHead(exercise)
        if (r.steps.getOrNull(r.session.index + 1)?.let { it.kind != StepKind.REST && it.item != step.item && it.isTraining } == true) {
            InkText("Superset: go straight on to the next exercise.", faded = true, modifier = Modifier.padding(top = 6.dp))
        }
        Column(Modifier.padding(top = 10.dp)) {
            DoneSets(done, exercise, player, settings)
            SetRow("Set ${step.set + 1} of ${step.sets}", "now", now = true)
            Row(Modifier.fillMaxWidth().background(LevelUpColors.GoldLight).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (exercise.hasWeight) WeightStepper(input.weightKg, exercise, settings) { onInput(input.copy(weightKg = it)) }
                Stepper("${input.reps}", if (exercise.dose.perSide) "reps / side" else "reps", "repetitions", { onInput(input.copy(reps = (input.reps + it).coerceIn(0, 300))) }, { onInput(input.copy(reps = it.toInt().coerceIn(0, 300))) })
            }
            for (n in step.set + 1 until step.sets) SetRow("Set ${n + 1}", "", faded = true)
        }
        val goal = if (item.upTo != null && item.upTo!! > item.amount) "${item.amount} to ${item.upTo}" else "${item.amount}"
        InkText("Aim for $goal. ${if (exercise.hasWeight && item.weightKg == null) "First time: start light and find a weight that fits." else ""}", faded = true, modifier = Modifier.padding(top = 8.dp))
        LastTime(exercise, settings)
        if (item.note.isNotEmpty()) InkText("Note: ${item.note}", modifier = Modifier.padding(top = 4.dp))
    }
    val weight = input.weightKg
    if (weight != null && exercise.hasWeight && step.set == 0 && done.none { !it.value.warmUp }) WarmUpSets(weight, exercise, done.count { it.value.warmUp }, settings) { kg, reps ->
        player.warmUpSet(r.session.index, DoneSet(exercise.id, step.item, reps = reps, weightKg = kg))
    }
    if (Equipment.BARBELL in exercise.needs && weight != null) PlatesPanel(weight, settings)
    HowTo(exercise)
}

@Composable
private fun ExerciseHead(exercise: Exercise) = Row(verticalAlignment = Alignment.CenterVertically) {
    PixelIcon(exercise.icon, Modifier.size(64.dp).padding(end = 10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(exercise.name, style = MaterialTheme.typography.headlineSmall, color = LevelUpColors.Ink)
        MuscleChips(exercise.worked)
    }
}

/** Finished sets. Tapping one corrects it. */
@Composable
private fun DoneSets(done: List<IndexedValue<DoneSet>>, exercise: Exercise, player: WorkoutPlayer, settings: Settings) {
    var correcting by remember { mutableIntStateOf(-1) }
    var n = 0
    done.forEach { (index, set) ->
        val name = if (set.warmUp) "Warm-up" else "Set ${++n}"
        SetRow(name, setLabel(set, exercise, settings.units), checked = true) { correcting = index }
    }
    val old = done.firstOrNull { it.index == correcting }?.value ?: return
    PixelDialog(onDismiss = { correcting = -1 }, title = "Correct this set") {
        var set by remember(correcting) { mutableStateOf(old) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (exercise.hasWeight) WeightStepper(set.weightKg, exercise, settings) { set = set.copy(weightKg = it) }
            if (set.reps != null) Stepper("${set.reps}", "reps", "repetitions", { set = set.copy(reps = ((set.reps ?: 0) + it).coerceIn(0, 300)) })
        }
        PixelButton("Save", onClick = { player.correct(correcting, set); correcting = -1 }, modifier = Modifier.fillMaxWidth())
        PixelButton("Cancel", onClick = { correcting = -1 }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SetRow(name: String, text: String, checked: Boolean = false, now: Boolean = false, faded: Boolean = false, onClick: (() -> Unit)? = null) {
    val color = if (faded) LevelUpColors.InkFaded else LevelUpColors.Ink
    Row(
        Modifier.fillMaxWidth()
            .background(if (now) LevelUpColors.GoldLight else Color.Transparent)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Correct this set", onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelCheckbox(checked, Modifier.padding(end = 10.dp))
        Text(name, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.weight(1f))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

@Composable
private fun LastTime(exercise: Exercise, settings: Settings) {
    val workouts = LocalContext.current.container.workouts
    val history by remember(exercise.id) { workouts.setsOf(exercise.id) }.collectAsStateWithLifecycle(emptyList())
    val last = history.firstOrNull()?.set?.workoutId ?: return
    val sets = history.filter { it.set.workoutId == last && !it.set.warmUp }.map { DoneSet(it.set.exerciseId, 0, it.set.reps, it.set.seconds, it.set.weightKg, it.set.meters) }
    if (sets.isEmpty()) return
    InkText("Last time: ${sets.joinToString(", ") { setLabel(it, exercise, settings.units) }}", faded = true, modifier = Modifier.padding(top = 4.dp))
}

/** Lighter sets before the first real one, for heavy lifts. */
@Composable
private fun WarmUpSets(weight: Double, exercise: Exercise, done: Int, settings: Settings, onDone: (Double, Int) -> Unit) {
    val step = settings.stepKg ?: 2.5
    val floor = if (Equipment.BARBELL in exercise.needs) settings.barKg else step
    val sets = Progression.WARM_UP_SETS.map { (share, reps) -> maxOf((weight * share / step).roundToInt() * step, floor) to reps }.filter { it.first < weight }.distinct()
    val (kg, reps) = sets.getOrNull(done) ?: return
    PixelPanel(Modifier.fillMaxWidth()) {
        InkText("Warm-up set, if you like: ${weightLabel(exercise, kg, settings.units)} × $reps")
        PixelButton("Warm-up set done", onClick = { onDone(kg, reps) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
}

/** Which plates go on each side of the bar. */
@Composable
private fun PlatesPanel(weightKg: Double, settings: Settings) {
    val units = settings.units
    val bar = units.fromKg(settings.barKg)
    val total = units.fromKg(weightKg)
    val result = Plates.forWeight(total, bar, if (units == Units.METRIC) Plates.KG else Plates.LB) ?: return
    PixelPanel(Modifier.fillMaxWidth()) {
        InkText("On each side of the bar (${Units.number(bar)} ${units.weight})", faded = true)
        Text(
            if (result.perSide.isEmpty()) "Nothing, just the bar" else result.perSide.joinToString(" + ") { if (it == 1.25) "1.25" else Units.number(it) } + " ${units.weight}",
            style = MaterialTheme.typography.headlineSmall, color = LevelUpColors.GoldText,
        )
        if (result.missing > 0.05) InkText("${Units.number(result.missing)} ${units.weight} can't be reached with normal plates.", faded = true)
    }
}

@Composable
private fun HowTo(exercise: Exercise) = PixelPanel(Modifier.fillMaxWidth()) {
    SectionTitle("How to")
    if (exercise.steps.isEmpty()) InkText(exercise.how, modifier = Modifier.padding(top = 4.dp))
    exercise.steps.forEachIndexed { i, step -> InkText("${i + 1}. $step", modifier = Modifier.padding(top = 4.dp)) }
    if (ExerciseTag.HEAVY in exercise.tags) InkText("Use a rack with safety bars, or have someone spot you.", faded = true, modifier = Modifier.padding(top = 6.dp))
}

// --- Rests, holds and intervals ---

@Composable
private fun RestPanels(r: RunningWorkout, step: Step, now: Long, player: WorkoutPlayer, settings: Settings) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Countdown(r, step, now, LevelUpColors.IntText, LevelUpColors.Int)
    }
    val next = r.upcoming
    val exercise = next?.exerciseId?.let { r.book.find(it) }
    if (next != null && exercise != null) {
        val item = r.plan.items.getOrNull(next.item)
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText("Next", faded = true)
            val amount = when {
                next.kind == StepKind.SET && item != null && next.seconds == null -> "${item.amount} reps"
                else -> next.seconds?.let { "$it s" }
            }
            ExerciseLine(exercise, listOfNotNull(StepText.counter(r, next), amount).joinToString(" · "), extra = (r.session.done.lastOrNull { it.item == next.item && !it.warmUp }?.weightKg ?: item?.weightKg)?.let { weightLabel(exercise, it, settings.units) })
            InkText(exercise.how, faded = true)
        }
        val weight = r.session.done.lastOrNull { it.item == next.item && !it.warmUp }?.weightKg ?: item?.weightKg
        if (Equipment.BARBELL in exercise.needs && weight != null) PlatesPanel(weight, settings)
    }
    // A slip of the finger is easiest to correct right after the set.
    val last = r.session.done.withIndex().lastOrNull()?.takeIf { it.value.item == step.item && it.value.reps != null }
    val lastExercise = last?.let { r.book.find(it.value.exerciseId) }
    if (last != null && lastExercise != null && !r.plan.isHiit) PixelPanel(Modifier.fillMaxWidth()) {
        InkText("Your last set. Tap it to correct it.", faded = true)
        DoneSets(listOf(last), lastExercise, player, settings)
    }
}

/** The word, the big number and the bar. */
@Composable
private fun ColumnScope.Countdown(r: RunningWorkout, step: Step, now: Long, wordColor: Color, barColor: Color) {
    val left = r.session.left(step, now) ?: 0
    val length = r.session.length(step) ?: 1
    BigText(StepText.phase(r, step).uppercase(), 32.sp, Modifier.padding(top = 14.dp), wordColor)
    BigText(if (left < 60) "$left" else Units.clock(left), if (left < 60) 150.sp else 100.sp, Modifier.padding(vertical = 8.dp).semantics { contentDescription = "$left seconds left" })
    PixelBar(left / length.toFloat(), barColor, Modifier.fillMaxWidth())
}

@Composable
private fun ClockPanel(r: RunningWorkout, step: Step, now: Long, settings: Settings) {
    val calm = step.kind == StepKind.EASY || step.kind == StepKind.WARM_UP || step.kind == StepKind.COOL_DOWN
    PixelPanel(Modifier.fillMaxWidth()) {
        Countdown(r, step, now, if (calm) LevelUpColors.IntText else LevelUpColors.DexText, if (calm) LevelUpColors.Int else LevelUpColors.Dex)
        r.exercise?.let { e ->
            BigText(e.name, 26.sp, Modifier.padding(top = 16.dp, bottom = 8.dp))
            val item = r.plan.items.getOrNull(step.item)
            val parts = listOfNotNull(
                "Side ${step.side} of 2".takeIf { step.side > 0 },
                "Set ${step.set + 1} of ${step.sets}".takeIf { step.kind == StepKind.SET && step.sets > 1 },
                item?.let { "${it.amount} reps, then rest" }.takeIf { step.kind == StepKind.WORK && r.plan.isHiit && r.plan.spec.hiit.work == 0 },
            )
            if (parts.isNotEmpty()) BigText(parts.joinToString(" · "), 20.sp, Modifier.padding(bottom = 8.dp), LevelUpColors.GoldText)
            if (r.cardio == null) Box(Modifier.align(Alignment.CenterHorizontally)) { MuscleChips(e.worked) }
            Text(e.how, style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
        }
    }
    if (r.session.gps) GpsPanel(r, now, settings)
    r.steps.getOrNull(r.session.index + 1)?.let { after ->
        val next = r.upcoming ?: return@let
        val name = if (r.cardio != null) StepText.phase(r, next) else next.exerciseId?.let { r.book.find(it) }?.name ?: return@let
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText(if (after.kind == StepKind.REST) "Next, after ${after.seconds} s rest" else "Next", faded = true)
            InkText(name + (next.seconds?.let { ", ${if (it >= 60) Units.clock(it) else "$it s"}" } ?: ""))
        }
    }
}

@Composable
private fun RoundsPanel(r: RunningWorkout, step: Step, now: Long) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Countdown(r, step, now, LevelUpColors.DexText, LevelUpColors.Dex)
        BigText("${r.session.rounds} ${if (r.session.rounds == 1) "round" else "rounds"} done", 24.sp, Modifier.padding(top = 14.dp), LevelUpColors.GoldText)
    }
    PixelPanel(Modifier.fillMaxWidth()) {
        r.plan.items.forEachIndexed { i, item ->
            r.book.find(item.exerciseId)?.let { ExerciseLine(it, it.how, extra = "${item.amount}" + if (it.dose.perSide) " / side" else "", number = i + 1) }
        }
    }
}

// --- Walks, runs, rides and machines ---

@Composable
private fun CardioPanel(r: RunningWorkout, step: Step, now: Long, player: WorkoutPlayer, settings: Settings) {
    val elapsed = r.session.elapsed(now)
    val goal = step.goalSeconds
    val meters = step.goalMeters
    PixelPanel(Modifier.fillMaxWidth()) {
        BigText(StepText.phase(r, step).uppercase(), 32.sp, Modifier.padding(top = 14.dp), LevelUpColors.DexText)
        BigText(Units.clock(elapsed), if (elapsed < 3_600) 100.sp else 78.sp, Modifier.padding(vertical = 8.dp))
        val share = if (meters != null) (r.session.meters ?: 0.0) / meters else elapsed / (goal ?: 1).toDouble()
        PixelBar(share.toFloat(), LevelUpColors.Dex, Modifier.fillMaxWidth())
        InkText(
            when {
                meters != null -> "Goal: ${settings.units.distance(meters.toDouble())}. Tap Finish when you're there."
                goal != null && elapsed >= goal -> "Goal reached! Finish, or go on as long as you like."
                else -> "Goal: ${(goal ?: 0) / 60} min. Going on longer or stopping earlier is fine."
            },
            faded = true, modifier = Modifier.padding(top = 8.dp),
        )
        r.exercise?.let { InkText(it.how, modifier = Modifier.padding(top = 8.dp)) }
    }
    if (r.session.gps) GpsPanel(r, now, settings, player)
}

@Composable
private fun GpsPanel(r: RunningWorkout, now: Long, settings: Settings, player: WorkoutPlayer = LocalContext.current.container.player) {
    val route = r.route
    PixelPanel(Modifier.fillMaxWidth()) {
        Numbers(
            listOf(
                settings.units.distance(route?.meters ?: 0.0) to "distance",
                (route?.let { paceOrSpeed(it, r, settings.units) } ?: "–") to if (r.cardio == CardioKind.RIDE) "speed" else "pace",
            ),
        )
        if (player.signalLost(now) && !r.session.isPaused) InkText("Waiting for the GPS signal. It works best under the open sky.", faded = true, modifier = Modifier.padding(top = 6.dp))
        route?.splits?.takeIf { it.isNotEmpty() }?.let { InkText("Last ${settings.units.far}: ${Units.clock(it.last())}", modifier = Modifier.padding(top = 6.dp)) }
    }
}

private fun paceOrSpeed(route: Route, r: RunningWorkout, units: Units): String? =
    if (r.cardio == CardioKind.RIDE) units.speed(route.meters, route.movingSeconds) else units.pace(route.meters, route.movingSeconds)

// --- Without timers ---

@Composable
private fun SimplePlayer(r: RunningWorkout, player: WorkoutPlayer, onMenu: () -> Unit) {
    val settings = rememberSettings()
    val done = r.session.ticked.size
    PageWithButtons(buttons = {
        PixelButton(if (done == r.plan.items.size) "Finish and log it" else "Finish with $done of ${r.plan.items.size} done", enabled = done > 0, onClick = player::finish, modifier = Modifier.fillMaxWidth())
        PixelButton("Menu", onClick = onMenu, modifier = Modifier.fillMaxWidth())
    }) {
        TitleBanner(r.plan.title, Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            if (r.plan.isHiit) InkText(r.plan.spec.hiit.how + if (r.plan.rounds > 1) " ${r.plan.rounds} rounds." else "")
            r.plan.items.forEachIndexed { i, item ->
                val exercise = r.book.find(item.exerciseId) ?: return@forEachIndexed
                val ticked = i in r.session.ticked
                Row(
                    Modifier.fillMaxWidth().semantics { contentDescription = exercise.name }.toggleable(ticked, role = Role.Checkbox) { player.tick(i) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PixelCheckbox(ticked, Modifier.padding(end = 10.dp))
                    ExerciseLine(exercise, itemDetail(item, exercise, r.plan, settings.units), extra = item.weightKg?.let { weightLabel(exercise, it, settings.units) }, faded = ticked)
                }
                InkText(exercise.how, faded = true, modifier = Modifier.padding(start = 38.dp, bottom = 6.dp))
            }
        }
    }
}

// --- Menu ---

@Composable
internal fun ColumnScope.PlayerMenu(r: RunningWorkout, player: WorkoutPlayer, onLeave: () -> Unit, onClose: () -> Unit) {
    val index = r.session.index
    var asking by rememberSaveable { mutableStateOf(false) }
    var swapping by rememberSaveable { mutableStateOf(false) }
    // An exercise can be swapped until its first set is done.
    val item = (r.step?.takeIf { it.isTraining } ?: r.upcoming)?.item ?: -1
    val exercise = r.plan.items.getOrNull(item)?.let { r.book.find(it.exerciseId) }
    val swappable = exercise != null && exercise.cardio == null && r.session.done.none { it.item == item && !it.warmUp } && !r.session.simple
    if (asking) {
        InkText("What you did so far isn't saved then.")
        PixelButton("Delete this workout", onClick = { onClose(); player.discard() }, modifier = Modifier.fillMaxWidth())
        PixelButton("Keep it", onClick = { asking = false }, modifier = Modifier.fillMaxWidth())
        return
    }
    if (swapping && exercise != null) {
        val workouts = LocalContext.current.container.workouts
        val builder by produceState<WorkoutBuilder?>(null) { value = workouts.builder(r.plan.spec) }
        val b = builder ?: return
        InkText("Instead of ${exercise.name}:")
        b.alternatives(exercise, r.plan.spec, r.plan.items.map { it.exerciseId }.toSet()).take(8).forEach { e ->
            ExerciseLine(e, e.worked.main.joinToString { it.label }) { player.changePlan(b.replace(r.plan, item, e)); onClose() }
        }
        PixelButton("Back", onClick = { swapping = false }, modifier = Modifier.fillMaxWidth())
        return
    }
    if (!r.session.simple) {
        if (swappable) PixelButton("Swap ${exercise.name}", onClick = { swapping = true }, modifier = Modifier.fillMaxWidth())
        PixelButton("One step back", enabled = index > 0, onClick = { player.back(); onClose() }, modifier = Modifier.fillMaxWidth())
        val frame = r.step?.kind == StepKind.WARM_UP || r.step?.kind == StepKind.COOL_DOWN
        if (frame || r.plan.items.size > 1) {
            PixelButton(if (frame) "Skip the ${StepText.phase(r, r.step!!).lowercase()}" else "Skip this exercise", onClick = { player.skipExercise(index); onClose() }, modifier = Modifier.fillMaxWidth())
        }
        PixelButton("Finish now and save", onClick = { onClose(); player.finish() }, modifier = Modifier.fillMaxWidth())
    }
    PixelButton("Delete this workout", onClick = { asking = true }, modifier = Modifier.fillMaxWidth())
    PixelButton("Leave it running", onClick = { onClose(); onLeave() }, modifier = Modifier.fillMaxWidth())
    PixelButton("Close", onClick = onClose, modifier = Modifier.fillMaxWidth())
}
