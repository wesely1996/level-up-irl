package com.levelupirl.app.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.levelupirl.app.ui.ScreenColumn
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.training.BodyLimits
import com.levelupirl.domain.training.Units
import kotlinx.coroutines.launch

internal const val BODY_PRIVACY = "Only used on this phone, for the calorie counter. They are part of your backup files and of Android's own backup, like the rest of your game."

/** Text of the weight and height fields, and what it means. Empty fields are fine: both can stay unknown. */
class BodyInput(val weight: String = "", val height: String = "", val inches: String = "") {
    fun kg(units: Units): Double? = Units.parse(weight)?.let { units.toKg(it) }?.takeIf { it in BodyLimits.KG }

    fun cm(units: Units): Double? {
        val first = Units.parse(height) ?: return null
        val cm = if (units == Units.METRIC) first else (first * 12 + (Units.parse(inches) ?: 0.0)) * Units.CM_PER_INCH
        return cm.takeIf { it in BodyLimits.CM }
    }

    /** Something was typed that can't be right. */
    fun weightWrong(units: Units) = weight.isNotBlank() && kg(units) == null
    fun heightWrong(units: Units) = (height.isNotBlank() || inches.isNotBlank()) && cm(units) == null
    fun isFine(units: Units) = !weightWrong(units) && !heightWrong(units)
}

/** Fields for weight and height with a choice of units. */
@Composable
fun ColumnScope.BodyFields(weight: String, height: String, inches: String, onChange: (weight: String, height: String, inches: String) -> Unit) {
    val store = LocalContext.current.container.settings
    val units = rememberSettings().units
    val input = BodyInput(weight, height, inches)
    PixelChoiceRow(Units.entries, units, { it.label }, { u ->
        store.update { it.withUnits(u) }
        onChange("", "", "") // the numbers meant something else
    })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        PixelTextField(weight, { onChange(it.take(6), height, inches) }, "Weight in ${units.weight}", Modifier.weight(1f), KeyboardType.Decimal)
        if (units == Units.METRIC) {
            PixelTextField(height, { onChange(weight, it.take(5), inches) }, "Height in cm", Modifier.weight(1f), KeyboardType.Decimal)
        } else {
            PixelTextField(height, { onChange(weight, it.take(1), inches) }, "Feet", Modifier.weight(0.5f), KeyboardType.Number)
            PixelTextField(inches, { onChange(weight, height, it.take(4)) }, "Inches", Modifier.weight(0.5f), KeyboardType.Decimal)
        }
    }
    if (input.weightWrong(units)) InkText("Please check the weight.")
    if (input.heightWrong(units)) InkText("Please check the height.")
}

/** Weight and height: change, look back, delete. */
@Composable
fun BodyScreen(onBack: () -> Unit) {
    val container = LocalContext.current.container
    val workouts = container.workouts
    val scope = rememberCoroutineScope()
    val settings = rememberSettings()
    val units = settings.units
    val body by rememberBody()
    val weights by remember { workouts.weights }.collectAsStateWithLifecycle(emptyList())
    var weight by rememberSaveable { mutableStateOf("") }
    var height by rememberSaveable { mutableStateOf("") }
    var inches by rememberSaveable { mutableStateOf("") }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val input = BodyInput(weight, height, inches)
    val b = body ?: return

    ScreenColumn {
        TitleBanner("Body", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            Numbers(listOf((b.kg?.let { units.weight(it) } ?: "–") to "weight", (b.heightCm?.let { units.height(it) } ?: "–") to "height"), Modifier.padding(bottom = 8.dp))
            androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BodyFields(weight, height, inches) { w, h, i -> weight = w; height = h; inches = i }
                PixelButton(
                    "Save", enabled = input.isFine(units) && (input.kg(units) != null || input.cm(units) != null),
                    onClick = {
                        val kg = input.kg(units)
                        val cm = input.cm(units)
                        scope.launch { kg?.let { workouts.saveWeight(it) }; cm?.let { workouts.saveHeight(it) } }
                        weight = ""; height = ""; inches = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                InkText(BODY_PRIVACY, faded = true)
            }
        }
        if (b.kg != null) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SwitchRow("Show calories", settings.showCalories ?: b.adult, { on -> container.settings.update { it.copy(showCalories = on) } })
                InkText("Averages for adults aged 19 to 59, so real numbers can be quite different. It counts only what the training adds to resting.", faded = true)
            }
        }
        if (weights.size >= 2) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle("Your weight over time")
                LineChart(weights.sortedBy { it.day }.map { it.day to units.fromKg(it.kg) }, units.weight, "Your weight", Modifier.padding(top = 6.dp))
            }
        }
        if (b.kg != null || b.heightCm != null) PixelButton("Delete weight and height", onClick = { deleting = true }, modifier = Modifier.fillMaxWidth())
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
    if (deleting) {
        PixelDialog(onDismiss = { deleting = false }, title = "Delete both?") {
            InkText("All saved weights and your height go away. New workouts don't count calories then.")
            PixelButton("Delete", onClick = { deleting = false; scope.launch { workouts.deleteBody() } }, modifier = Modifier.fillMaxWidth())
            PixelButton("Keep them", onClick = { deleting = false }, modifier = Modifier.fillMaxWidth())
        }
    }
}
