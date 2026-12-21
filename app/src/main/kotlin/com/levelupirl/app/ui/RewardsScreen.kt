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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.sound.Sound
import com.levelupirl.data.db.RewardEntity
import com.levelupirl.data.repo.GameRepository.RedeemResult
import com.levelupirl.designsystem.CoinAmount
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.PixelAsset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RewardsScreen() {
    val container = LocalContext.current.container
    val repo = container.repository
    val coins by repo.coins.collectAsStateWithLifecycle(0L)
    val rewards by repo.rewards.collectAsStateWithLifecycle(emptyList())
    val history by repo.recentRedemptions.collectAsStateWithLifecycle(emptyList())
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var buying by remember { mutableStateOf<RewardEntity?>(null) }
    var toArchive by remember { mutableStateOf<RewardEntity?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    ScreenColumn {
        // The sign on the stall is the screen's title.
        PixelAsset(
            "scenes/shop.png",
            Modifier.fillMaxWidth().aspectRatio(288f / 124f).semantics { heading() },
            contentDescription = "Reward Shop",
            integerScale = false,
        )
        PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Your purse", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Parchment, modifier = Modifier.weight(1f))
                PixelPanel { CoinAmount(coins) }
            }
        }

        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("Real-life rewards", icon = "chest")
            if (rewards.isEmpty()) InkText("Set prices for treats you enjoy, like a chocolate bar or an hour of gaming, and earn them by training.", faded = true)
            rewards.forEach { reward ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(onLongClickLabel = "Remove reward", onLongClick = { toArchive = reward }, onClick = {})
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(reward.title, style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.Ink)
                        if (!reward.repeatable) InkText("one-time", faded = true)
                    }
                    CoinAmount(reward.price, Modifier.padding(end = 8.dp))
                    PixelButton("Buy", enabled = coins >= reward.price, onClick = { buying = reward })
                }
            }
            if (rewards.isNotEmpty()) InkText("Long-press a reward to remove it", faded = true, modifier = Modifier.padding(top = 4.dp))
        }
        PixelButton("+ New reward", onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth())

        CosmeticsShop()

        if (history.isNotEmpty()) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle("Recently claimed")
                val format = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
                history.forEach { r ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        InkText(r.title, modifier = Modifier.weight(1f))
                        InkText(format.format(Date(r.at)), faded = true)
                    }
                }
            }
        }
    }

    if (showAdd) AddRewardDialog(onDismiss = { showAdd = false }) { title, price, repeatable ->
        container.launch { addReward(title, price, repeatable) }
        showAdd = false
    }
    buying?.let { reward ->
        PixelDialog(onDismiss = { buying = null }, title = "Claim reward?") {
            InkText("Spend ${reward.price} coins on \"${reward.title}\"? Enjoy it, you earned it!")
            PixelButton("Claim", onClick = {
                container.appScope.launch {
                    message = when (val r = repo.redeem(reward.id)) {
                        RedeemResult.Success -> { container.sound(Sound.COIN); "Enjoy your ${reward.title}!" }
                        is RedeemResult.NotEnoughCoins -> "You need ${r.missing} more coins."
                        RedeemResult.NotFound -> "That reward no longer exists."
                    }
                }
                buying = null
            }, modifier = Modifier.fillMaxWidth())
            PixelButton("Not now", onClick = { buying = null }, modifier = Modifier.fillMaxWidth())
        }
    }
    toArchive?.let { reward ->
        PixelDialog(onDismiss = { toArchive = null }, title = "Remove reward?") {
            InkText("\"${reward.title}\" will be removed from the shop.")
            PixelButton("Remove", onClick = { container.launch { archiveReward(reward.id) }; toArchive = null }, modifier = Modifier.fillMaxWidth())
            PixelButton("Keep", onClick = { toArchive = null }, modifier = Modifier.fillMaxWidth())
        }
    }
    message?.let { text ->
        PixelDialog(onDismiss = { message = null }, title = "Reward shop") {
            InkText(text)
            PixelButton("OK", onClick = { message = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AddRewardDialog(onDismiss: () -> Unit, onAdd: (String, Long, Boolean) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var priceText by rememberSaveable { mutableStateOf("100") }
    var repeatable by rememberSaveable { mutableStateOf(true) }
    val price = priceText.toLongOrNull()?.takeIf { it in 1..1_000_000 }

    PixelDialog(onDismiss = onDismiss, title = "New reward") {
        PixelTextField(title, { title = it.take(40) }, "Reward (e.g. 1 hour of gaming)")
        PixelTextField(priceText, { priceText = it.filter(Char::isDigit).take(7) }, "Price in coins", keyboardType = KeyboardType.Number)
        InkText("A steady day of training earns about 100–150 coins.", faded = true)
        PixelChoiceRow(listOf(true, false), repeatable, { if (it) "Repeatable" else "One-time" }, { repeatable = it })
        PixelButton(
            "Add reward",
            enabled = title.isNotBlank() && price != null,
            onClick = { onAdd(title, price!!, repeatable) },
            modifier = Modifier.fillMaxWidth(),
        )
        PixelButton("Cancel", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}
