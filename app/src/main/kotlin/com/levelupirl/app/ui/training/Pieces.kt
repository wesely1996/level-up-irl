package com.levelupirl.app.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.ui.InkText
import com.levelupirl.data.repo.BodyInfo
import com.levelupirl.data.settings.Settings
import com.levelupirl.designsystem.BodyMap
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.MinTouchTarget
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelFontBold
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.PixelUnit
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Exercise
import com.levelupirl.domain.training.ExerciseBook
import com.levelupirl.domain.training.Muscle
import com.levelupirl.domain.training.Pattern
import com.levelupirl.domain.training.PlanItem
import com.levelupirl.domain.training.Units
import com.levelupirl.domain.training.Worked
import com.levelupirl.domain.training.WorkoutPlan
import com.levelupirl.domain.training.doseLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** A scrolling page with buttons that stay at the bottom. */
@Composable
internal fun PageWithButtons(buttons: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
        )
        ButtonBar(buttons)
    }
}

@Composable
internal fun ButtonBar(buttons: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().background(LevelUpColors.WoodDark).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp), content = buttons,
)

/** Buttons of equal width next to each other. */
@Composable
internal fun ButtonRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

/** Large letters, readable from the floor. */
@Composable
internal fun BigText(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = LevelUpColors.Ink) =
    Text(
        text, style = TextStyle(fontFamily = PixelFontBold, fontSize = size, lineHeight = size), color = color,
        textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth(),
    )

/** Options of which several can be chosen. */
@Composable
internal fun <T> MultiChoice(options: List<T>, chosen: Set<T>, label: (T) -> String, onToggle: (T) -> Unit, modifier: Modifier = Modifier, enabled: (T) -> Boolean = { true }) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { option ->
            val on = option in chosen
            Box(
                Modifier
                    .defaultMinSize(minHeight = MinTouchTarget)
                    .background(if (on) LevelUpColors.Gold else LevelUpColors.ParchmentShade)
                    .border(PixelUnit, if (on) LevelUpColors.WoodDark else LevelUpColors.InkFaded)
                    .semantics { selected = on; role = Role.Checkbox }
                    .clickable(enabled = on || enabled(option)) { onToggle(option) }
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label(option), style = MaterialTheme.typography.labelMedium, color = if (on || enabled(option)) LevelUpColors.Ink else LevelUpColors.InkFaded) }
        }
    }
}

/** A picture with a name to choose or open something, three in a row in a TileGrid. */
@Composable
internal fun ChoiceTile(label: String, icon: String, on: Boolean, modifier: Modifier = Modifier, choice: Boolean = true, onClick: () -> Unit) {
    Column(
        modifier
            .background(if (on) LevelUpColors.Gold else LevelUpColors.ParchmentShade)
            .border(PixelUnit, if (on) LevelUpColors.WoodDark else LevelUpColors.InkFaded)
            .semantics(mergeDescendants = true) { if (choice) selected = on }
            .clickable(role = if (choice) Role.RadioButton else Role.Button, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PixelIcon(icon, Modifier.size(44.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.Ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Which muscles do the work (gold) and which help (pale gold). */
@Composable
internal fun MuscleChips(worked: Worked, modifier: Modifier = Modifier, helping: Boolean = true) {
    FlowRow(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = "Trains ${worked.main.joinToString { it.label }}" +
                if (helping && worked.helping.isNotEmpty()) ". Also ${worked.helping.joinToString { it.label }}" else ""
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        worked.main.sortedBy { it.ordinal }.forEach { MuscleChip(it, LevelUpColors.Gold) }
        if (helping) worked.helping.sortedBy { it.ordinal }.forEach { MuscleChip(it, LevelUpColors.GoldLight) }
    }
}

/** Muscles to choose on the body or by name, at most [max]. */
@Composable
internal fun MuscleChoice(chosen: Set<Muscle>, max: Int = Muscle.entries.size, onChange: (Set<Muscle>) -> Unit) {
    // Not a local function: references to it count as equal, so Compose would keep the one with the old choice.
    val toggle: (Muscle) -> Unit = { muscle ->
        if (muscle in chosen) onChange(chosen - muscle) else if (chosen.size < max) onChange(chosen + muscle)
    }
    BodyMap(chosen, Modifier.padding(bottom = 8.dp), pixel = 1.4.dp, onTap = toggle)
    MultiChoice(Muscle.entries, chosen, { it.label }, toggle, enabled = { chosen.size < max })
}

@Composable
private fun MuscleChip(muscle: Muscle, color: Color) =
    Text(muscle.label, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.Ink, modifier = Modifier.background(color).padding(horizontal = 8.dp, vertical = 3.dp))

/** Two to four numbers with what they mean. */
@Composable
internal fun Numbers(items: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (value, label) ->
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, style = MaterialTheme.typography.headlineSmall, color = LevelUpColors.GoldText, textAlign = TextAlign.Center)
                Text(label, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded, textAlign = TextAlign.Center)
            }
        }
    }
}

/** One exercise of a workout with its amount. A [number] takes the place of the picture. */
@Composable
internal fun ExerciseLine(exercise: Exercise, detail: String, modifier: Modifier = Modifier, extra: String? = null, number: Int? = null, faded: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open ${exercise.name}", onClick = onClick) else Modifier)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (number == null) {
            PixelIcon(exercise.icon, Modifier.size(42.dp).padding(end = 8.dp))
        } else {
            Box(Modifier.padding(end = 10.dp).size(32.dp).background(LevelUpColors.ParchmentShade), contentAlignment = Alignment.Center) {
                Text("$number", style = MaterialTheme.typography.labelLarge, color = LevelUpColors.Ink)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(exercise.name, style = MaterialTheme.typography.bodyLarge, color = if (faded) LevelUpColors.InkFaded else LevelUpColors.Ink)
            if (detail.isNotEmpty()) InkText(detail, faded = true)
        }
        extra?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = LevelUpColors.GoldText, modifier = Modifier.padding(start = 8.dp)) }
    }
}

/** The equipment, the machine or the closest thing there is a picture of. */
internal val Exercise.icon: String
    get() = cardio?.kind?.icon
        ?: (needs.firstOrNull { it in Exercise.LOADED } ?: needs.firstOrNull { it != Equipment.BENCH } ?: needs.firstOrNull())?.icon
        ?: when (pattern) {
            Pattern.PUSH -> "push_ups"
            Pattern.CORE -> "sit_ups"
            Pattern.BALANCE, Pattern.AGILITY -> "stat_dex"
            Pattern.MOBILITY -> "yoga"
            else -> "stat_str"
        }

/** "2 × 20 kg" for a pair of dumbbells, "60 kg" for a bar. */
internal fun weightLabel(exercise: Exercise, kg: Double, units: Units): String = (if (exercise.perHand) "2 × " else "") + units.weight(kg)

/** "3 × 8–12 · rest 90 s" */
internal fun itemDetail(item: PlanItem, exercise: Exercise, plan: WorkoutPlan, units: Units): String {
    val dose = plan.spec.meters?.takeIf { exercise.cardio != null }?.let { units.distance(it.toDouble()) } ?: item.doseLabel(exercise, plan)
    val rest = when {
        plan.isHiit || exercise.cardio != null || item.rest == 0 -> null
        item.withNext -> "then right on"
        else -> "rest ${item.rest} s"
    }
    return listOfNotNull(dose, rest).joinToString(" · ")
}

@Composable
internal fun rememberSettings(): Settings {
    val store = LocalContext.current.container.settings
    val settings by store.settings.collectAsStateWithLifecycle(store.current())
    return settings
}

@Composable
internal fun rememberBook(): ExerciseBook {
    val workouts = LocalContext.current.container.workouts
    val book by remember { workouts.book }.collectAsStateWithLifecycle(ExerciseBook.DEFAULT)
    return book
}

/** Calories need a weight. Players under 18 only see them after switching them on. */
@Composable
internal fun rememberShowCalories(): Boolean {
    val workouts = LocalContext.current.container.workouts
    val body by remember { workouts.body }.collectAsStateWithLifecycle(null)
    val b = body ?: return false
    return b.kg != null && (rememberSettings().showCalories ?: b.adult)
}

/** Minus and plus around a value. Tapping the value allows typing it. */
@Composable
internal fun RowScope.Stepper(value: String, unit: String, name: String, onStep: (Int) -> Unit, onType: ((Double) -> Unit)? = null) {
    var typing by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
        StepSign("−", "Less $name") { onStep(-1) }
        Column(
            Modifier.weight(1f).then(if (onType != null) Modifier.clickable(onClickLabel = "Type the $name") { typing = true } else Modifier),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = TextStyle(fontFamily = PixelFontBold, fontSize = if (value.length > 4) 22.sp else 30.sp), color = LevelUpColors.Ink, maxLines = 1)
            InkText(unit, faded = true)
        }
        StepSign("+", "More $name") { onStep(1) }
    }
    if (typing && onType != null) {
        PixelDialog(onDismiss = { typing = false }, title = name) { NumberEntry(unit, onCancel = { typing = false }) { onType(it); typing = false } }
    }
}

@Composable
internal fun NumberEntry(unit: String, onCancel: () -> Unit, start: String = "", onSave: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf(start) }
    val number = Units.parse(text)?.takeIf { it >= 0 }
    PixelTextField(text, { text = it.take(8) }, unit, keyboardType = KeyboardType.Decimal)
    PixelButton("OK", enabled = number != null, onClick = { number?.let(onSave) }, modifier = Modifier.fillMaxWidth())
    PixelButton("Cancel", onClick = onCancel, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun StepSign(sign: String, label: String, onClick: () -> Unit) = Box(
    Modifier.size(MinTouchTarget).background(LevelUpColors.ParchmentShade).border(PixelUnit, LevelUpColors.InkFaded)
        .semantics { contentDescription = label }
        .clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
) { Text(sign, style = MaterialTheme.typography.headlineSmall, color = LevelUpColors.Ink) }

/** On or off, with what it does. */
@Composable
internal fun SwitchRow(label: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink, modifier = Modifier.weight(1f).padding(end = 8.dp))
        PixelChoiceRow(listOf(true, false), on, { if (it) "On" else "Off" }, onChange)
    }
}

/** For work that ends by going to another page, which only the main thread may do. */
@Composable
internal fun rememberMainScope(): CoroutineScope = rememberCoroutineScope { Dispatchers.Main.immediate }

@Composable
internal fun rememberBody(): State<BodyInfo?> {
    val workouts = LocalContext.current.container.workouts
    return remember { workouts.body }.collectAsStateWithLifecycle(null)
}
