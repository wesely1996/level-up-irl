package com.levelupirl.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.levelupirl.app.container
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.PixelUnit
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.goals.GoalMetric
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.domain.goals.GoalSpec
import com.levelupirl.domain.goals.GoalSuggestions
import com.levelupirl.domain.stats.StatCategory

/**
 * Shown whenever the current week or month has no goal yet. Weekly goals are
 * picked every week and monthly goals every month, so this can't be skipped.
 */
@Composable
fun GoalPickerScreen(period: GoalPeriod) {
    val container = LocalContext.current.container
    var suggestions by remember(period) { mutableStateOf<List<GoalSpec>>(emptyList()) }
    var selected by remember(period) { mutableIntStateOf(0) }
    var custom by rememberSaveable(period) { mutableStateOf(false) }
    LaunchedEffect(period) { suggestions = container.repository.goalSuggestions(period) }
    val what = if (period == GoalPeriod.WEEK) "week" else "month"

    ScreenColumn {
        TitleBanner("Plan your $what", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
            Text(
                "\"A new $what begins! These goals aim at your weakest and fading stats. Each one becomes small daily quests.\"",
                style = MaterialTheme.typography.bodyMedium,
                color = LevelUpColors.Parchment,
            )
        }
        if (!custom) {
            suggestions.forEachIndexed { i, spec ->
                PixelPanel(
                    Modifier
                        .fillMaxWidth()
                        .border(if (i == selected) PixelUnit else 0.dp, LevelUpColors.Gold)
                        .clickable(role = Role.RadioButton) { selected = i },
                    style = if (i == selected) PanelStyle.Gold else PanelStyle.Parchment,
                ) {
                    Text(spec.title, style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.Ink)
                    spec.stat?.let { InkText("Trains ${it.displayName}", faded = true) }
                }
            }
            PixelButton(
                "Seal the goal",
                enabled = suggestions.isNotEmpty(),
                onClick = { container.launch { setGoal(period, suggestions[selected]) } },
                modifier = Modifier.fillMaxWidth(),
            )
            PixelButton("Write my own", onClick = { custom = true }, modifier = Modifier.fillMaxWidth())
        } else {
            CustomGoalForm(period, onCancel = { custom = false }) { spec -> container.launch { setGoal(period, spec) } }
        }
    }
}

@Composable
private fun CustomGoalForm(period: GoalPeriod, onCancel: () -> Unit, onSet: (GoalSpec) -> Unit) {
    var category by rememberSaveable { mutableStateOf(StatCategory.PHYSICAL) }
    var activityId by rememberSaveable { mutableStateOf("strength_workout") }
    var byDays by rememberSaveable { mutableStateOf(false) }
    var targetText by rememberSaveable { mutableStateOf("") }
    val activities = ActivityCatalog.all.filter { GoalSuggestions.statOf(it.id)?.category == category }
    val activity = ActivityCatalog.find(activityId)
    val target = targetText.toIntOrNull()?.takeIf { it in 1..100_000 }
    val maxDays = if (period == GoalPeriod.WEEK) 7 else 31

    PixelPanel(Modifier.fillMaxWidth()) {
        Column {
            SectionTitle("Your own goal")
            PixelChoiceRow(StatCategory.entries, category, { it.label() }, {
                category = it
                activityId = ActivityCatalog.all.first { a -> GoalSuggestions.statOf(a.id)?.category == it }.id
            }, Modifier.padding(vertical = 6.dp))
            PixelChoiceRow(listOf(false, true), byDays, { if (it) "Active days" else "Amount" }, { byDays = it })
            if (!byDays) {
                InkText("Activity", faded = true, modifier = Modifier.padding(top = 6.dp))
                PixelChoiceRow(activities, activity ?: activities.first(), { it.name }, { activityId = it.id })
            }
            PixelTextField(
                targetText,
                { targetText = it.filter(Char::isDigit).take(6) },
                if (byDays) "Days with a ${category.label().lowercase()} activity (max $maxDays)" else "Target (${activity?.unit?.label})",
                Modifier.padding(top = 6.dp),
                keyboardType = KeyboardType.Number,
            )
        }
    }
    val valid = target != null && (!byDays || target <= maxDays)
    PixelButton("Seal the goal", enabled = valid, onClick = {
        val spec = if (byDays) {
            GoalSpec("${category.label()} activity on $target days", GoalMetric.ACTIVE_DAYS, target!!, category = category)
        } else {
            val a = activity!!
            GoalSpec("${a.name}: $target ${a.unit.label}", GoalMetric.ACTIVITY_AMOUNT, target!!, listOf(a.id), stat = GoalSuggestions.statOf(a.id))
        }
        onSet(spec)
    }, modifier = Modifier.fillMaxWidth())
    PixelButton("Back to suggestions", onClick = onCancel, modifier = Modifier.fillMaxWidth())
}
