package com.levelupirl.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.sound.Sound
import com.levelupirl.data.db.AwardEntity
import com.levelupirl.designsystem.CoinAmount
import com.levelupirl.designsystem.Icons
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelCheckbox
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Workout
import com.levelupirl.domain.training.WorkoutFocus
import com.levelupirl.domain.training.WorkoutItem
import kotlinx.coroutines.launch

private val LENGTHS = listOf(15, 20, 30, 45, 60)

/** Builds a workout for the player's equipment and level, and logs it when done. */
@Composable
fun TrainingScreen(onOpenEquipment: () -> Unit, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val settings by container.settings.settings.collectAsStateWithLifecycle(container.settings.current())
    val scope = rememberCoroutineScope()
    var workout by remember { mutableStateOf(container.settings.workout) }
    // A running workout without any equipment, though there is some, was made with "Just my body".
    var bodyOnly by rememberSaveable {
        mutableStateOf(workout?.items?.none { it.exercise.needs.isNotEmpty() } == true && settings.equipment.isNotEmpty())
    }
    var logged by remember { mutableStateOf<AwardEntity?>(null) }
    val equipment = if (bodyOnly) emptySet() else settings.equipment

    fun keep(w: Workout?) {
        workout = w
        container.settings.workout = w // survives leaving the screen and closing the app
    }

    ScreenColumn {
        TitleBanner("Training room", Modifier.fillMaxWidth())
        val current = workout
        if (current == null) {
            ScenePanel("gym", 206, 92, "A small gym with dumbbells and a punching bag")
            WorkoutSetup(settings.equipment, bodyOnly, { bodyOnly = it }, onOpenEquipment) { focus, minutes ->
                scope.launch { keep(container.repository.workoutGenerator(equipment).generate(focus, minutes)) }
            }
        } else {
            RunningWorkout(
                current,
                onToggle = { keep(current.toggle(it)) },
                onSwap = { index -> scope.launch { keep(container.repository.workoutGenerator(equipment).swap(current, index)) } },
            )
            val done = current.items.count { it.done }
            PixelButton(
                if (current.finished) "Finish and log it" else "Finish with $done of ${current.items.size} done",
                enabled = done > 0,
                onClick = {
                    val log = current.log() ?: return@PixelButton
                    keep(null)
                    container.sound(Sound.COIN)
                    container.launch { logged = logWorkout(log) }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            PixelButton("Make a different workout", onClick = { keep(null) }, modifier = Modifier.fillMaxWidth())
        }
        InkTextOnWood("Stop when something hurts sharply. If you're new to training or have a health condition, ask your doctor first.")
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }

    logged?.let { award ->
        PixelDialog(onDismiss = { logged = null }, title = "Workout done!") {
            InkText("Logged as ${ActivityCatalog.find(award.label)?.name ?: "training"}, ${award.amount} min.")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                InkText("+${award.xp} XP")
                CoinAmount(award.coins, prefix = "+")
            }
            InkText("Rest these muscles for a day. They grow while you recover.", faded = true)
            PixelButton("Great", onClick = { logged = null; onBack() }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun WorkoutSetup(
    owned: Set<Equipment>,
    bodyOnly: Boolean,
    onBodyOnly: (Boolean) -> Unit,
    onOpenEquipment: () -> Unit,
    onCreate: (WorkoutFocus, Int) -> Unit,
) {
    val repo = LocalContext.current.container.repository
    var recommended by remember { mutableStateOf<WorkoutFocus?>(null) }
    var chosen by rememberSaveable { mutableStateOf<WorkoutFocus?>(null) }
    var minutes by rememberSaveable { mutableIntStateOf(30) }
    LaunchedEffect(Unit) { recommended = repo.recommendedFocus() }
    val focus = chosen ?: recommended ?: return

    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("What do you want to train?", icon = "target")
        PixelChoiceRow(WorkoutFocus.entries, focus, { it.label }, { chosen = it }, Modifier.padding(vertical = 6.dp))
        if (focus == recommended) InkText("The coach's pick for you today.", faded = true)
        InkText("How long? (minutes)", faded = true, modifier = Modifier.padding(top = 6.dp))
        PixelChoiceRow(LENGTHS, minutes, { "$it" }, { minutes = it }, Modifier.padding(top = 4.dp))
    }
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("Equipment", icon = "strength")
        if (owned.isEmpty()) {
            InkText("The equipment room is empty, so your workouts use only your body, a chair and a backpack. That works too!", modifier = Modifier.padding(vertical = 4.dp))
        } else {
            PixelChoiceRow(listOf(false, true), bodyOnly, { if (it) "Just my body" else "My equipment" }, onBodyOnly, Modifier.padding(vertical = 6.dp))
            if (!bodyOnly) InkText(owned.joinToString(", ") { it.displayName }, faded = true)
        }
        PixelButton("Open the equipment room", onClick = onOpenEquipment, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
    PixelButton("Create my workout", onClick = { onCreate(focus, minutes) }, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun RunningWorkout(workout: Workout, onToggle: (Int) -> Unit, onSwap: (Int) -> Unit) {
    var details by rememberSaveable { mutableStateOf<Int?>(null) }
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("${workout.focus.label} · about ${workout.minutes} min", icon = "plank")
        InkText(warmUp(workout.focus), faded = true, modifier = Modifier.padding(top = 4.dp))
        workout.items.forEachIndexed { i, item ->
            ExerciseRow(item, onToggle = { onToggle(i) }, onDetails = { details = i })
        }
        InkText(restHint(workout), faded = true, modifier = Modifier.padding(top = 4.dp))
        if (workout.focus != WorkoutFocus.BALANCE_MOBILITY) InkText("Cool-down, 2 min: walk slowly and breathe out long.", faded = true)
    }
    details?.let { index ->
        val item = workout.items.getOrNull(index) ?: return@let
        PixelDialog(onDismiss = { details = null }, title = item.exercise.name) {
            Text(item.doseLabel(), style = MaterialTheme.typography.titleMedium, color = LevelUpColors.GoldText)
            InkText(item.exercise.how)
            if (item.exercise.needs.isNotEmpty()) InkText("You need: ${item.exercise.needs.joinToString(", ") { it.displayName.lowercase() }}", faded = true)
            if (item.exercise.needs.any { it in WEIGHTS }) InkText("Pick a weight you could lift 2 or 3 more times.", faded = true)
            if (!item.done) PixelButton("Swap for another exercise", onClick = { details = null; onSwap(index) }, modifier = Modifier.fillMaxWidth())
            PixelButton("Got it", onClick = { details = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}

private val WEIGHTS = setOf(Equipment.DUMBBELLS, Equipment.KETTLEBELL, Equipment.BARBELL, Equipment.MACHINES)

@Composable
private fun ExerciseRow(item: WorkoutItem, onToggle: () -> Unit, onDetails: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PixelCheckbox(
            item.done,
            Modifier
                .semantics { contentDescription = item.exercise.name }
                .toggleable(value = item.done, role = Role.Checkbox, onValueChange = { onToggle() })
                .padding(vertical = 10.dp)
                .padding(end = 10.dp),
        )
        Row(
            Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "How to do ${item.exercise.name}", onClick = onDetails).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.exercise.name, style = MaterialTheme.typography.bodyLarge, color = if (item.done) LevelUpColors.InkFaded else LevelUpColors.Ink)
                InkText(item.doseLabel(), faded = true)
            }
            PixelIcon(icon(item), Modifier.size(34.dp))
        }
    }
}

/** The equipment's picture, or that of the closest activity. */
private fun icon(item: WorkoutItem): String =
    item.exercise.needs.firstOrNull()?.icon ?: item.exercise.activityId?.let { Icons.forActivity(it) } ?: when (item.exercise.pattern.name) {
        "PUSH" -> "push_ups"
        "CORE" -> "sit_ups"
        "BALANCE", "MOBILITY" -> "yoga"
        "AGILITY" -> "running"
        else -> "stat_str"
    }

private fun warmUp(focus: WorkoutFocus) = when (focus) {
    WorkoutFocus.BALANCE_MOBILITY -> "Warm-up, 2 min: walk around and circle your arms, hips and ankles."
    WorkoutFocus.CARDIO_AGILITY -> "Warm-up, 4 min: start very easy, then get a little faster."
    else -> "Warm-up, 4 min: march in place, circle your arms, then do a few easy squats and wall push-ups."
}

private fun restHint(workout: Workout) = when (workout.focus) {
    WorkoutFocus.CIRCUIT -> "Do one set of everything in a row, rest ${Workout.CIRCUIT_REST} s between exercises, and start again."
    WorkoutFocus.BALANCE_MOBILITY -> "Take it slowly, and breathe out as you sink into each stretch."
    WorkoutFocus.CARDIO_AGILITY -> "Rest about 40 s between sets, so you stay fast."
    else -> "Rest about a minute between sets. Tap an exercise to see how it's done or to swap it."
}
