package com.levelupirl.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.levelupirl.app.sound.Sound
import com.levelupirl.data.db.HabitEntity
import com.levelupirl.designsystem.CoinAmount
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelCheckbox
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.economy.Difficulty
import com.levelupirl.domain.economy.Economy
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.stats.subStatOrNull

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HabitsScreen() {
    val container = LocalContext.current.container
    val repo = container.repository
    val habits by repo.habits.collectAsStateWithLifecycle(emptyList())
    val today by repo.todayFlow.collectAsStateWithLifecycle(repo.today())
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var toArchive by remember { mutableStateOf<HabitEntity?>(null) }

    ScreenColumn {
        TitleBanner("Daily Quests & Habits", Modifier.fillMaxWidth())
        GoalsAndQuests()
        PixelPanel(Modifier.fillMaxWidth()) {
            if (habits.isEmpty()) {
                InkText("No habits yet. Add one below: small daily actions like \"Drink water\" or \"20 push-ups\".")
            }
            habits.forEach { habit ->
                val done = habit.lastCompletedDay == today
                val subStat = subStatOrNull(habit.subStat)
                val difficulty = Difficulty.valueOf(habit.difficulty)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            role = Role.Checkbox,
                            onClickLabel = if (done) "Undo" else "Complete",
                            onLongClickLabel = "Remove habit",
                            onLongClick = { toArchive = habit },
                            onClick = {
                                if (!done) container.sound(Sound.CHECK)
                                container.launch { if (done) uncompleteHabit(habit.id) else completeHabit(habit.id) }
                            },
                        )
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PixelCheckbox(done)
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(habit.name, style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.Ink)
                        InkText(
                            (subStat?.let { "+${it.parent.abbreviation} ${it.displayName} · " } ?: "") + "streak ${habit.streak}" +
                                if (habit.bestStreak > habit.streak) " (best ${habit.bestStreak})" else "",
                            faded = true,
                        )
                    }
                    CoinAmount(Economy.habitCoins(difficulty, if (done) habit.streak else habit.streak + 1), prefix = "+")
                }
            }
            if (habits.isNotEmpty()) InkText("Tap to check off · long-press to remove", faded = true, modifier = Modifier.padding(top = 6.dp))
        }
        PixelButton("+ New habit", onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth())
    }

    if (showAdd) AddHabitDialog(onDismiss = { showAdd = false }) { name, sub, difficulty ->
        container.launch { addHabit(name, sub, difficulty) }
        showAdd = false
    }
    toArchive?.let { habit ->
        PixelDialog(onDismiss = { toArchive = null }, title = "Remove habit?") {
            InkText("\"${habit.name}\" will be removed. Coins and stats you earned with it stay.")
            PixelButton("Remove", onClick = { container.launch { archiveHabit(habit.id) }; toArchive = null }, modifier = Modifier.fillMaxWidth())
            PixelButton("Keep", onClick = { toArchive = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AddHabitDialog(onDismiss: () -> Unit, onAdd: (String, SubStat, Difficulty) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var stat by rememberSaveable { mutableStateOf(Stat.STR) }
    var sub by rememberSaveable { mutableStateOf(Stat.STR.subStats.first()) }
    var difficulty by rememberSaveable { mutableStateOf(Difficulty.MEDIUM) }

    PixelDialog(onDismiss = onDismiss, title = "New habit") {
        PixelTextField(name, { name = it.take(40) }, "Name")
        InkText("Which stat does it train?", faded = true)
        PixelChoiceRow(Stat.entries, stat, { it.abbreviation }, { stat = it; sub = it.subStats.first() })
        PixelChoiceRow(stat.subStats, sub, { it.displayName }, { sub = it })
        InkText("Difficulty (more coins for harder habits)", faded = true)
        PixelChoiceRow(Difficulty.entries, difficulty, { "${it.label} · ${it.baseCoins}" }, { difficulty = it })
        PixelButton("Add habit", enabled = name.isNotBlank(), onClick = { onAdd(name, sub, difficulty) }, modifier = Modifier.fillMaxWidth())
        PixelButton("Cancel", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}
