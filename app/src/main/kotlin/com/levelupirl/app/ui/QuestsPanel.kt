package com.levelupirl.app.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.designsystem.CoinAmount
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelBar
import com.levelupirl.designsystem.PixelCheckbox
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.domain.goals.Quests

/** Weekly/monthly goals with progress, and today's quests derived from them. */
@Composable
fun GoalsAndQuests() {
    val repo = LocalContext.current.container.repository
    val goals by remember { repo.currentGoals() }.collectAsStateWithLifecycle(emptyList())
    if (goals.isEmpty()) return

    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("Goals")
        goals.forEach { g ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(g.period.label, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded, modifier = Modifier.padding(end = 8.dp))
                InkText(g.goal.title, modifier = Modifier.weight(1f))
                if (g.reached) Text("✓", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Leaf)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelBar(g.progress / g.goal.target.toFloat(), if (g.reached) LevelUpColors.Leaf else LevelUpColors.Gold, Modifier.weight(1f))
                InkText(" ${g.progress.coerceAtMost(g.goal.target)}/${g.goal.target}", faded = true)
            }
            if (!g.reached) InkText("Reward on completion: ${Quests.goalCoins(g.period)} coins", faded = true)
        }
    }
    val quests = goals.mapNotNull { it.quest }
    if (quests.isNotEmpty()) {
        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("Today's quests")
            InkText("Completed automatically as you log activities.", faded = true)
            quests.forEach { q ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelCheckbox(q.done)
                    InkText("${q.title}  (${q.progress.coerceAtMost(q.target)}/${q.target})", modifier = Modifier.weight(1f).padding(start = 10.dp))
                    CoinAmount(Quests.QUEST_COINS, prefix = "+")
                }
            }
        }
    }
}
