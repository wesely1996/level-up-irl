package com.levelupirl.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.data.repo.PlayerState
import com.levelupirl.designsystem.BookNookScene
import com.levelupirl.domain.cosmetics.RoomTier
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.remember
import com.levelupirl.designsystem.CoinAmount
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelBar
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.StatRow
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.assessment.TestBattery
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatScale
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CharacterSheetScreen(onOpenSettings: () -> Unit, onEditAvatar: () -> Unit, onOpenAssessment: () -> Unit) {
    val repo = LocalContext.current.container.repository
    val player by repo.player.collectAsStateWithLifecycle(null)
    val tested by repo.latestTestResults.collectAsStateWithLifecycle(emptyMap())
    val inventory by repo.inventory.collectAsStateWithLifecycle(emptyList())
    val equipped = remember(inventory) { inventory.filter { it.equipped }.map { it.itemId }.toSet() }
    val p = player ?: return
    var expanded by rememberSaveable { mutableStateOf<Stat?>(null) }

    ScreenColumn {
        TitleBanner("Character Sheet - Level ${p.level}", Modifier.fillMaxWidth())

        PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
            BookNookScene(p.avatar, equipped, RoomTier.forLevel(p.level), Modifier.fillMaxWidth().height(230.dp))
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(p.name, style = MaterialTheme.typography.headlineSmall, color = LevelUpColors.Parchment)
                    Text("Level ${p.level} · ${RoomTier.forLevel(p.level).label}", style = MaterialTheme.typography.labelLarge, color = LevelUpColors.Parchment)
                    PixelBar(p.levelProgress, LevelUpColors.Gold, Modifier.width(160.dp))
                    Text(
                        "${(p.levelProgress * 100).roundToInt()}% to level ${p.level + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = LevelUpColors.ParchmentShade,
                    )
                }
                val coins by animateIntAsState(p.coins.toInt(), tween(600), label = "coins")
                PixelPanel(style = PanelStyle.Parchment) { CoinAmount(coins.toLong()) }
            }
        }

        DecayWarnings(p)

        PixelPanel(Modifier.fillMaxWidth()) {
            Text(
                "Average adult = ${StatScale.AVERAGE.roundToInt()} · tap a stat for details",
                style = MaterialTheme.typography.labelMedium,
                color = LevelUpColors.InkFaded,
                modifier = Modifier.align(Alignment.End),
            )
            Spacer(Modifier.size(6.dp))
            Stat.entries.forEach { stat ->
                StatRow(
                    label = stat.abbreviation,
                    value = p.stat(stat).roundToInt(),
                    color = stat.color(),
                    modifier = Modifier
                        .clickable(role = Role.Button, onClickLabel = "Show ${stat.displayName} details") {
                            expanded = if (expanded == stat) null else stat
                        }
                        .padding(vertical = 4.dp),
                )
                if (expanded == stat) {
                    Column(Modifier.padding(start = 16.dp, bottom = 6.dp)) {
                        Text(stat.displayName, style = MaterialTheme.typography.labelLarge, color = LevelUpColors.Ink)
                        stat.subStats.forEach { sub ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InkText(sub.displayName, faded = true, modifier = Modifier.weight(1f))
                                InkText(String.format(Locale.US, "%.1f", p.subStats[sub] ?: StatScale.AVERAGE))
                            }
                        }
                    }
                }
            }
        }

        StatTrends()

        BadgesPanel()

        PixelButton(
            if (tested.isEmpty()) "Start Quick Assessment\n(push-ups, quizzes, puzzles)" else "Assessment & retests (${tested.size}/${TestBattery.all.size})",
            onClick = onOpenAssessment,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelButton("Edit character", onClick = onEditAvatar, modifier = Modifier.weight(1f))
            PixelButton("Settings", onClick = onOpenSettings, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun DecayWarnings(p: PlayerState) {
    if (p.decayWarnings.isEmpty()) return
    PixelPanel(Modifier.fillMaxWidth()) {
        Text("Stat trends", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Str)
        p.decayWarnings.forEach { (category, daysLeft) ->
            val text = if (daysLeft == 0) {
                "${category.label()} stats (${category.stats()}) are fading −1 a day! Log a ${category.label().lowercase()} activity to stop it."
            } else {
                "${category.label()} stats (${category.stats()}) start fading tomorrow. Train today to keep them."
            }
            InkText(text, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
