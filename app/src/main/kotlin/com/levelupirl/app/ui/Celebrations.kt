package com.levelupirl.app.ui

import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.sound.Sound
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelFont
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.domain.achievements.Achievements
import com.levelupirl.domain.cosmetics.RoomTier
import com.levelupirl.domain.economy.Economy

/** Shows a level-up scroll (with a fanfare) the first time a new level is seen. */
@Composable
fun LevelUpWatcher() {
    val container = LocalContext.current.container
    val player by container.repository.player.collectAsStateWithLifecycle(null)
    val level = player?.level ?: return
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(level) {
        val seen = container.settings.int("seen_level", 0)
        if (seen == 0) container.settings.setInt("seen_level", level) // first launch: nothing to celebrate
        else if (level > seen) { shown = level; container.sound(Sound.LEVEL_UP) }
    }
    if (shown > 0) {
        val previousTier = RoomTier.forLevel(container.settings.int("seen_level", 1))
        val tier = RoomTier.forLevel(shown)
        PixelDialog(onDismiss = {}, title = "Level up!") {
            Text(
                "$shown",
                fontFamily = PixelFont, fontWeight = FontWeight.Bold, fontSize = 72.sp,
                color = LevelUpColors.GoldDark, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            InkText("You reached level $shown and earned ${Economy.levelUpCoins(shown)} bonus coins.")
            if (tier != previousTier) InkText("Your room grew into a ${tier.label.lowercase()}!")
            PixelButton("Onward!", onClick = {
                container.settings.setInt("seen_level", shown)
                shown = 0
            }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Unlocked and locked badges. */
@Composable
fun BadgesPanel() {
    val repo = LocalContext.current.container.repository
    val unlocked by repo.achievements.collectAsStateWithLifecycle(emptyList())
    val ids = unlocked.map { it.id }.toSet()
    var expanded by remember { mutableStateOf(false) }
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("Badges ${ids.size} / ${Achievements.all.size}")
        val list = if (expanded) Achievements.all else Achievements.all.sortedByDescending { it.id in ids }.take(4)
        FlowRow(Modifier.fillMaxWidth()) {
            list.forEach { a ->
                val got = a.id in ids
                Text(
                    (if (got) "★ " else "☆ ") + a.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (got) LevelUpColors.Ink else LevelUpColors.InkFaded,
                    modifier = Modifier.padding(end = 10.dp, top = 4.dp),
                )
            }
        }
        if (expanded) {
            Achievements.all.filter { it.id !in ids }.take(3).forEach {
                InkText("Next: ${it.name}: ${it.description} (+${it.coins} coins)", faded = true, modifier = Modifier.padding(top = 2.dp))
            }
        }
        PixelButton(if (expanded) "Show less" else "All badges", onClick = { expanded = !expanded }, modifier = Modifier.padding(top = 6.dp))
    }
}
