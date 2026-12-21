package com.levelupirl.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextAlign
import com.levelupirl.designsystem.Icons
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelIcon
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.sound.Sound
import com.levelupirl.data.db.AwardEntity
import com.levelupirl.designsystem.CoinAmount
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.activity.ActivityType
import com.levelupirl.domain.stats.StatCategory
import kotlin.math.roundToLong

private const val TILES_PER_ROW = 3

private fun ActivityType.category(): StatCategory = gainPerUnit.maxBy { it.value }.key.parent.category

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityLogScreen() {
    val container = LocalContext.current.container
    val repo = container.repository
    val todays by remember { repo.todaysAwards() }.collectAsStateWithLifecycle(emptyList())
    var category by rememberSaveable { mutableStateOf(StatCategory.PHYSICAL) }
    var logging by remember { mutableStateOf<ActivityType?>(null) }

    ScreenColumn {
        TitleBanner("Activity Log", Modifier.fillMaxWidth())

        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("Today")
            if (todays.isEmpty()) InkText("Nothing logged yet today. Every bit of training counts!", faded = true)
            todays.forEach { award -> AwardRow(award, onUndo = { container.launch { undoAward(award.id) } }) }
        }

        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("Log an activity")
            PixelChoiceRow(StatCategory.entries, category, { it.label() }, { category = it }, Modifier.padding(vertical = 6.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = TILES_PER_ROW,
            ) {
                val activities = ActivityCatalog.all.filter { it.category() == category }
                activities.forEach { activity ->
                    ActivityTile(activity, Modifier.weight(1f).fillMaxRowHeight()) { logging = activity }
                }
                // Empty places, so the tiles of the last row aren't stretched.
                repeat((TILES_PER_ROW - activities.size % TILES_PER_ROW) % TILES_PER_ROW) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

    logging?.let { activity ->
        LogDialog(activity, onDismiss = { logging = null }) { amount ->
            container.sound(Sound.COIN)
            container.launch { logActivity(activity.id, amount) }
            logging = null
        }
    }
}

@Composable
private fun ActivityTile(activity: ActivityType, modifier: Modifier, onClick: () -> Unit) {
    PixelPanel(
        modifier.clickable(role = Role.Button, onClickLabel = "Log ${activity.name}", onClick = onClick),
        style = PanelStyle.Wood,
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            PixelIcon(Icons.forActivity(activity.id), Modifier.size(40.dp))
            Text(
                activity.name,
                style = MaterialTheme.typography.labelMedium,
                color = LevelUpColors.Parchment,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun AwardRow(award: AwardEntity, onUndo: () -> Unit) {
    val isActivity = award.source == AwardEntity.SOURCE_ACTIVITY
    val activity = if (isActivity) ActivityCatalog.find(award.label) else null
    val title = activity?.let { "${it.name} · ${award.amount} ${it.unit.label}" } ?: "Habit: ${award.label}"
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(activity?.let { Icons.forActivity(it.id) } ?: "tab_quests", Modifier.size(34.dp).padding(end = 8.dp))
        Column(Modifier.weight(1f)) {
            InkText(title)
            InkText("+${award.xp} XP", faded = true)
        }
        CoinAmount(award.coins, prefix = "+")
        if (isActivity) {
            Text(
                "✕",
                style = MaterialTheme.typography.titleMedium,
                color = LevelUpColors.StrText,
                modifier = Modifier
                    .clickable(role = Role.Button, onClickLabel = "Undo") { onUndo() }
                    .padding(start = 12.dp, end = 4.dp),
            )
        }
    }
}

@Composable
private fun LogDialog(activity: ActivityType, onDismiss: () -> Unit, onLog: (Int) -> Unit) {
    var amountText by rememberSaveable { mutableStateOf(activity.defaultAmount.toString()) }
    val amount = amountText.toIntOrNull()?.takeIf { it in 1..1000 }

    PixelDialog(onDismiss = onDismiss, title = activity.name) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            PixelButton("−", onClick = { amountText = ((amount ?: 1) - step(activity)).coerceAtLeast(1).toString() })
            PixelTextField(
                amountText,
                { amountText = it.filter(Char::isDigit).take(4) },
                activity.unit.label,
                Modifier.weight(1f),
                keyboardType = KeyboardType.Number,
            )
            PixelButton("+", onClick = { amountText = ((amount ?: 0) + step(activity)).coerceAtMost(1000).toString() })
        }
        if (amount != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                InkText("Earns +${(activity.xpPerUnit * amount).roundToLong()} XP")
                CoinAmount((activity.coinsPerUnit * amount).roundToLong(), prefix = "+")
            }
            InkText("Training has diminishing returns within one day, so consistency beats cramming.", faded = true)
        }
        PixelButton("Log it", enabled = amount != null, onClick = { onLog(amount!!) }, modifier = Modifier.fillMaxWidth())
        PixelButton("Cancel", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

private fun step(activity: ActivityType): Int = if (activity.defaultAmount >= 20) 5 else 1
