package com.levelupirl.app.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.ui.InkText
import com.levelupirl.app.ui.InkTextOnWood
import com.levelupirl.app.ui.ScreenColumn
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.data.db.WorkoutEntity
import com.levelupirl.data.repo.WorkoutTotals
import com.levelupirl.designsystem.BodyMap
import com.levelupirl.designsystem.Icons
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelUnit
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.training.Calories
import com.levelupirl.domain.training.TrainingType
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

/** A calendar of training days, and all workouts below it. */
@Composable
fun HistoryScreen(onOpen: (Long) -> Unit, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val all by remember { container.workouts.history }.collectAsStateWithLifecycle(null)
    val today = container.time.today()
    var monthsBack by rememberSaveable { mutableIntStateOf(0) }
    var day by rememberSaveable { mutableStateOf<Long?>(null) }
    val month = YearMonth.from(LocalDate.ofEpochDay(today)).minusMonths(monthsBack.toLong())
    val list = all ?: return
    val days = list.map { it.day }.toSet()
    val shown = day?.let { d -> list.filter { it.day == d } } ?: list
    val showCalories = rememberShowCalories()
    val units = rememberSettings().units

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { TitleBanner("Workout history", Modifier.fillMaxWidth()) }
        item {
            PixelPanel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelButton("<", onClick = { monthsBack++; day = null }, modifier = Modifier.semantics { contentDescription = "Month before" })
                    Text(month.format(MONTH), style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    PixelButton(">", enabled = monthsBack > 0, onClick = { monthsBack--; day = null }, modifier = Modifier.semantics { contentDescription = "Month after" })
                }
                Calendar(month, days, today, day) { day = if (day == it) null else it }
            }
        }
        item {
            InkTextOnWood(
                when {
                    list.isEmpty() -> "No workouts yet. Your first one will show up here."
                    day != null -> "${shortDate(day!!)}. Tap the day again to see everything."
                    else -> if (list.size == 1) "1 workout" else "${list.size} workouts"
                },
            )
        }
        items(shown, key = { it.id }) { w ->
            PixelPanel(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Open this workout") { onOpen(w.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(w.icon, Modifier.size(44.dp).padding(end = 8.dp))
                    Column(Modifier.weight(1f)) {
                        InkText(w.title)
                        val facts = listOfNotNull(
                            shortDate(w.day), "${(w.seconds + 30) / 60} min", w.meters?.let { units.distance(it) },
                            w.kcal?.takeIf { showCalories }?.let { "~${Calories.round(it)} kcal" },
                        )
                        InkText(facts.joinToString(" · "), faded = true)
                    }
                    if (w.records > 0) PixelIcon("target", Modifier.size(28.dp), "New record")
                }
            }
        }
        item { PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth()) }
    }
}

private val WorkoutEntity.icon: String
    get() {
        val type = TrainingType.entries.firstOrNull { it.name == type }
        return if (type == null || type == TrainingType.CARDIO) Icons.forActivity(activityId) else type.icon
    }

@Composable
private fun Calendar(month: YearMonth, trained: Set<Long>, today: Long, chosen: Long?, onDay: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su").forEach {
            Text(it, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        }
    }
    val first = month.atDay(1)
    val cells = List(first.dayOfWeek.value - 1) { null } + (0 until month.lengthOfMonth()).map { first.plusDays(it.toLong()).toEpochDay() }
    cells.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { i ->
                val d = week.getOrNull(i)
                val there = d != null && d in trained
                Box(
                    Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                        .background(if (there) LevelUpColors.Gold else Color.Transparent)
                        .then(if (d != null && (d == today || d == chosen)) Modifier.border(PixelUnit, if (d == chosen) LevelUpColors.WoodDark else LevelUpColors.InkFaded) else Modifier)
                        .then(if (there) Modifier.clickable(role = Role.Button, onClickLabel = "Show this day") { onDay(d) } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    d?.let { Text("${LocalDate.ofEpochDay(it).dayOfMonth}", style = MaterialTheme.typography.labelMedium, color = if (there) LevelUpColors.Ink else LevelUpColors.InkFaded) }
                }
            }
        }
    }
}

private enum class Period(val label: String, val days: Int) { WEEK("7 days", 7), MONTH("30 days", 30), YEAR("12 months", 365) }

/** Totals and the sets per muscle. */
@Composable
fun StatisticsScreen(onBack: () -> Unit) {
    val container = LocalContext.current.container
    val units = rememberSettings().units
    val showCalories = rememberShowCalories()
    var period by rememberSaveable { mutableStateOf(Period.WEEK) }
    val today = container.time.today()
    val history by remember { container.workouts.history }.collectAsStateWithLifecycle(emptyList())
    val totals by produceState<Triple<Period, WorkoutTotals, WorkoutTotals>?>(null, period, history) {
        val from = today - period.days + 1
        value = Triple(period, container.workouts.totals(from, today), container.workouts.totals(from - period.days, from - 1))
    }

    ScreenColumn {
        TitleBanner("Statistics", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) { PixelChoiceRow(Period.entries, period, { it.label }, { period = it }) }
        // Until the numbers of a new choice are there, the old ones keep their own words.
        val (shown, now, before) = totals ?: return@ScreenColumn
        PixelPanel(Modifier.fillMaxWidth()) {
            Numbers(
                listOfNotNull(
                    "${now.workouts}" to if (now.workouts == 1) "workout" else "workouts",
                    "${now.seconds / 60}" to "minutes",
                    ("~${Calories.round(now.kcal)}" to "active kcal").takeIf { showCalories && now.kcal > 0 },
                ),
            )
            if (now.liftedKg > 0) InkText("Lifted: ${units.fromKg(now.liftedKg).roundToLong()} ${units.weight}", modifier = Modifier.padding(top = 8.dp))
            if (now.meters > 0) InkText("Distance: ${units.distance(now.meters)}", modifier = Modifier.padding(top = 4.dp))
            if (before.workouts > 0) {
                InkText("The ${shown.label} before: ${before.workouts} ${if (before.workouts == 1) "workout" else "workouts"}, ${before.seconds / 60} minutes", faded = true, modifier = Modifier.padding(top = 8.dp))
            }
            if (shown == Period.WEEK) InkText("Health advice for adults: at least 150 minutes of moderate activity a week.", faded = true, modifier = Modifier.padding(top = 4.dp))
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("Sets per muscle", Modifier.padding(bottom = 8.dp))
            val rows = now.sets.toList().sortedByDescending { it.second }
            if (rows.isEmpty()) InkText("No sets in this time.", faded = true)
            if (rows.isNotEmpty()) {
                val most = now.sets.filterValues { it * 2 >= rows.first().second }.keys
                BodyMap(most, helping = now.sets.keys - most)
                InkText("Gold: trained most. Pale gold: trained less.", faded = true, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
            }
            BarRows(rows.map { it.first.label to it.second }, "sets")
            val missing = com.levelupirl.domain.training.Muscle.entries.filter { it !in now.sets }
            if (rows.isNotEmpty() && missing.isNotEmpty() && shown != Period.WEEK) InkText("Not trained: ${missing.joinToString { it.label.lowercase() }}", faded = true, modifier = Modifier.padding(top = 8.dp))
        }
        InkTextOnWood("Progress of a single exercise is on its page under Exercises.")
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}
