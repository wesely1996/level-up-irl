package com.levelupirl.app.ui.training

import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.levelupirl.app.container
import com.levelupirl.app.ui.InkText
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.app.ui.TileGrid
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.training.BalanceKind
import com.levelupirl.domain.training.Calories
import com.levelupirl.domain.training.CardioFormat
import com.levelupirl.domain.training.CardioKind
import com.levelupirl.domain.training.ExerciseBook
import com.levelupirl.domain.training.FlexArea
import com.levelupirl.domain.training.HiitFormat
import com.levelupirl.domain.training.Intensity
import com.levelupirl.domain.training.Muscle
import com.levelupirl.domain.training.Place
import com.levelupirl.domain.training.Target
import com.levelupirl.domain.training.TrainingGoal
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.Units
import com.levelupirl.domain.training.WorkoutBuilder
import com.levelupirl.domain.training.WorkoutChoices
import com.levelupirl.domain.training.WorkoutPlan
import com.levelupirl.domain.training.WorkoutSpec
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val SpecSaver = Saver<WorkoutSpec, String>({ Json.encodeToString(WorkoutSpec.serializer(), it) }, { Json.decodeFromString(WorkoutSpec.serializer(), it) })

/** All choices for a new workout on one page. Only what is possible with the player's equipment is offered. */
@Composable
fun NewWorkoutScreen(type: TrainingType?, onShow: () -> Unit, onOpenEquipment: () -> Unit, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val workouts = container.workouts
    val scope = rememberCoroutineScope()
    val settings = rememberSettings()
    val showCalories = rememberShowCalories()
    val book = rememberBook()
    val equipment by produceState<WorkoutChoices?>(null) { workouts.equipment.collect { value = workouts.choices() } }
    val choices = equipment ?: return
    var spec by rememberSaveable(stateSaver = SpecSaver) {
        val last = container.settings.workoutSpec ?: WorkoutSpec()
        mutableStateOf(if (type == null) last else last.copy(type = type, meters = null, interval = null))
    }
    val fixed = choices.fix(spec)
    var draft by remember { mutableStateOf<Pair<WorkoutPlan, Double?>?>(null) }
    LaunchedEffect(fixed, choices) {
        val plan = workouts.build(fixed)
        draft = plan to workouts.estimateKcal(plan)
    }
    // Every change starts from what is really shown, so hidden leftovers never come back.
    fun change(new: WorkoutSpec) { spec = new }

    PageWithButtons(
        buttons = {
            val ready = draft
            Text(
                ready?.let { (plan, kcal) -> summary(plan, kcal.takeIf { showCalories }, book) }.orEmpty(),
                style = MaterialTheme.typography.labelLarge, color = LevelUpColors.GoldLight, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            PixelButton(
                "Show my workout", enabled = ready != null && ready.first.items.isNotEmpty(),
                onClick = {
                    container.settings.workoutSpec = fixed
                    container.draft.value = draft?.first
                    onShow()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        TitleBanner("New workout", Modifier.fillMaxWidth())
        PixelButton("Pick for me", onClick = { scope.launch { spec = workouts.suggestion(fixed) } }, modifier = Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("What do you want to do?", Modifier.padding(bottom = 6.dp))
            TileGrid(TrainingType.entries) { t, modifier ->
                ChoiceTile(t.label, t.icon, t == fixed.type, modifier) { change(fixed.copy(type = t, meters = null, interval = null)) }
            }
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            val places = choices.places(fixed.type)
            if (places.size > 1) {
                SectionTitle("Where?")
                PixelChoiceRow(places, fixed.place, { it.label }, { change(fixed.copy(place = it)) }, Modifier.padding(top = 6.dp, bottom = 10.dp))
            }
            when (fixed.type) {
                TrainingType.STRENGTH, TrainingType.CALISTHENICS, TrainingType.HIIT -> Muscles(fixed, choices, ::change)
                TrainingType.CARDIO -> CardioKinds(fixed, choices, ::change)
                TrainingType.FLEXIBILITY -> Flexibility(fixed, choices, ::change)
                TrainingType.BALANCE -> {
                    SectionTitle("What exactly?")
                    PixelChoiceRow(BalanceKind.entries, fixed.balance, { it.label }, { change(fixed.copy(balance = it)) }, Modifier.padding(top = 6.dp))
                }
            }
            if (fixed.place == Place.HOME || fixed.place == Place.GYM) EquipmentChoice(fixed, choices, ::change, onOpenEquipment)
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("How hard?")
            PixelChoiceRow(Intensity.entries, fixed.intensity, { it.label }, {
                change(fixed.copy(intensity = it, hiit = if (fixed.hiit.work > 0 && fixed.hiit != HiitFormat.TABATA) HiitFormat.forIntensity(it) else fixed.hiit))
            }, Modifier.padding(top = 6.dp))
            InkText(effort(fixed), faded = true, modifier = Modifier.padding(top = 6.dp))
            if (fixed.type == TrainingType.STRENGTH) {
                SectionTitle("Goal", Modifier.padding(top = 10.dp))
                PixelChoiceRow(TrainingGoal.entries, fixed.goal, { it.label }, { change(fixed.copy(goal = it)) }, Modifier.padding(top = 6.dp))
            }
            if (fixed.type == TrainingType.HIIT) {
                SectionTitle("Rhythm", Modifier.padding(top = 10.dp))
                PixelChoiceRow(HiitFormat.entries, fixed.hiit, { it.label }, { change(fixed.copy(hiit = it)) }, Modifier.padding(top = 6.dp))
                InkText(fixed.hiit.how, faded = true, modifier = Modifier.padding(top = 6.dp))
            }
        }
        PixelPanel(Modifier.fillMaxWidth()) { Length(fixed, settings.units, ::change) }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

/** "6 exercises · 43 min · about 145 kcal" */
internal fun summary(plan: WorkoutPlan, kcal: Double?, book: ExerciseBook): String = listOfNotNull(
    "${plan.items.size} exercises".takeIf { plan.items.size > 1 },
    "${plan.minutes(book)} min",
    kcal?.let { "about ${Calories.round(it)} kcal" },
).joinToString(" · ")

@Composable
private fun ColumnScope.Muscles(spec: WorkoutSpec, choices: WorkoutChoices, change: (WorkoutSpec) -> Unit) {
    SectionTitle("Which muscles?")
    PixelChoiceRow(choices.targets(spec.type), spec.target, { it.label }, { change(spec.copy(target = it)) }, Modifier.padding(top = 6.dp))
    if (spec.target == Target.MUSCLES) {
        InkText("Pick up to ${WorkoutSpec.MAX_MUSCLES}", faded = true, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        MultiChoice(
            Muscle.entries, spec.muscles, { it.label },
            onToggle = { m -> (if (m in spec.muscles) spec.muscles - m else spec.muscles + m).takeIf { it.isNotEmpty() }?.let { change(spec.copy(muscles = it)) } },
            enabled = { spec.muscles.size < WorkoutSpec.MAX_MUSCLES },
        )
    }
    if (spec.target == Target.SKILL) {
        InkText("Which skill?", faded = true, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        PixelChoiceRow(choices.skills(spec), spec.skill, { it.label }, { change(spec.copy(skill = it)) })
        InkText("Your workout starts where you are now and leads there step by step.", faded = true, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun ColumnScope.CardioKinds(spec: WorkoutSpec, choices: WorkoutChoices, change: (WorkoutSpec) -> Unit) {
    SectionTitle("What do you do?", Modifier.padding(bottom = 6.dp))
    TileGrid(choices.cardioKinds(spec)) { kind, modifier -> ChoiceTile(kind.label, kind.icon, kind == spec.cardio, modifier) { change(spec.copy(cardio = kind, meters = null)) } }
    val formats = choices.formats(spec)
    if (formats.size > 1) PixelChoiceRow(formats, spec.format, { it.label }, { change(spec.copy(format = it)) }, Modifier.padding(top = 10.dp))
}

@Composable
private fun ColumnScope.Flexibility(spec: WorkoutSpec, choices: WorkoutChoices, change: (WorkoutSpec) -> Unit) {
    SectionTitle("What exactly?")
    PixelChoiceRow(choices.flexStyles(), spec.flex, { it.label }, { change(spec.copy(flex = it)) }, Modifier.padding(top = 6.dp))
    SectionTitle("For which area?", Modifier.padding(top = 10.dp))
    PixelChoiceRow(FlexArea.entries, spec.area, { it.label }, { change(spec.copy(area = it)) }, Modifier.padding(top = 6.dp))
}

@Composable
private fun ColumnScope.EquipmentChoice(spec: WorkoutSpec, choices: WorkoutChoices, change: (WorkoutSpec) -> Unit, onOpen: () -> Unit) {
    if (spec.type == TrainingType.FLEXIBILITY || spec.type == TrainingType.CARDIO) return
    val owned = choices.equipment(spec.copy(bodyOnly = false))
    if (spec.place == Place.HOME && spec.type != TrainingType.CALISTHENICS && owned.isNotEmpty()) {
        SectionTitle("Equipment", Modifier.padding(top = 10.dp))
        PixelChoiceRow(listOf(false, true), spec.bodyOnly, { if (it) "Just my body" else "My equipment" }, { change(spec.copy(bodyOnly = it)) }, Modifier.padding(top = 6.dp))
    }
    val text = when {
        spec.place == Place.HOME && spec.bodyOnly -> null
        owned.isEmpty() -> "Your equipment room is empty, so this uses only your body, a chair and a backpack."
        spec.place == Place.GYM -> "Uses what your gym has: ${owned.count()} kinds of equipment."
        else -> "Uses ${owned.sortedBy { it.ordinal }.joinToString(", ") { it.displayName.lowercase() }}."
    }
    text?.let { InkText(it, faded = true, modifier = Modifier.padding(top = 8.dp)) }
    PixelButton("Change equipment", onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
}

@Composable
private fun ColumnScope.Length(spec: WorkoutSpec, units: Units, change: (WorkoutSpec) -> Unit) {
    val byDistance = spec.type == TrainingType.CARDIO && spec.cardio.hasDistance && spec.format == CardioFormat.STEADY
    if (byDistance) {
        PixelChoiceRow(listOf(false, true), spec.meters != null, { if (it) "By distance" else "By time" }, { on ->
            change(if (on) distance(spec, distances(units, spec.cardio)[1]) else spec.copy(meters = null, minutes = 30))
        }, Modifier.padding(bottom = 10.dp))
    }
    val meters = spec.meters
    if (byDistance && meters != null) {
        SectionTitle("How far?")
        PixelChoiceRow(distances(units, spec.cardio), meters, { units.distance(it.toDouble()) }, { change(distance(spec, it)) }, Modifier.padding(top = 6.dp))
    } else {
        SectionTitle("How long? (minutes)")
        PixelChoiceRow(WorkoutSpec.LENGTHS, spec.minutes, { "$it" }, { change(spec.copy(minutes = it)) }, Modifier.padding(top = 6.dp))
    }
}

private fun distance(spec: WorkoutSpec, meters: Int) = spec.copy(meters = meters, minutes = WorkoutBuilder.estimateMinutes(spec.cardio, meters))

private fun distances(units: Units, kind: CardioKind): List<Int> = when {
    kind == CardioKind.SWIM -> listOf(250, 500, 1_000, 1_500, 2_000, 3_000)
    units == Units.METRIC -> WorkoutSpec.DISTANCES
    else -> listOf(1.0, 2.0, 3.0, 5.0, 10.0, 13.1, 26.2).map { units.toMeters(it).toInt() }
}

/** What the chosen intensity means in this kind of workout. */
private fun effort(spec: WorkoutSpec): String = when (spec.type) {
    TrainingType.STRENGTH -> when (spec.intensity) {
        Intensity.LIGHT -> "Stop when at least 4 more would still be possible."
        Intensity.MODERATE -> "Stop when 2 or 3 more would still be possible."
        Intensity.HARD -> "Stop when 1 or 2 more would still be possible."
    }
    TrainingType.CALISTHENICS -> when (spec.intensity) {
        Intensity.LIGHT -> "Easier variants, far from your limit."
        Intensity.MODERATE -> "Variants at your level. Stop 2 or 3 before your limit."
        Intensity.HARD -> "Harder variants and more sets."
    }
    TrainingType.CARDIO -> when (spec.intensity) {
        Intensity.LIGHT -> "You can talk in full sentences."
        Intensity.MODERATE -> "You can talk in short sentences."
        Intensity.HARD -> "Only single words are possible."
    }
    TrainingType.HIIT -> when (spec.intensity) {
        Intensity.LIGHT -> "Without jumps, kind to your joints."
        Intensity.MODERATE -> "Quick, but with good form until the end."
        Intensity.HARD -> "Give almost everything in each interval."
    }
    TrainingType.FLEXIBILITY -> "A clear pull is fine, pain never is."
    TrainingType.BALANCE -> when (spec.intensity) {
        Intensity.LIGHT -> "Slow and close to something to hold on to."
        Intensity.MODERATE -> "At your level."
        Intensity.HARD -> "Harder positions, higher jumps, quicker feet."
    }
}
