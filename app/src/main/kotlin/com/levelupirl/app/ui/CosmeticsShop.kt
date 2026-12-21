package com.levelupirl.app.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.sound.Sound
import com.levelupirl.data.repo.GameRepository.BuyResult
import com.levelupirl.designsystem.AvatarArt
import com.levelupirl.designsystem.CoinAmount
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelUnit
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.cosmetics.CosmeticCatalog
import com.levelupirl.domain.cosmetics.CosmeticItem
import com.levelupirl.domain.cosmetics.CosmeticSlot
import kotlinx.coroutines.launch

/** Cosmetics for the avatar and the book nook. Tap to buy (then it's equipped), tap owned items to equip or take off. */
@Composable
fun CosmeticsShop() {
    val context = LocalContext.current
    val container = context.container
    val repo = container.repository
    val player by repo.player.collectAsStateWithLifecycle(null)
    val inventory by repo.inventory.collectAsStateWithLifecycle(emptyList())
    val p = player ?: return
    var buying by remember { mutableStateOf<CosmeticItem?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("Cosmetics", icon = "tab_shop")
        InkText("Outfits, pets and furniture for your book nook. Owned items: tap to wear or take off.", faded = true)
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CosmeticCatalog.all.forEach { item ->
                val owned = inventory.firstOrNull { it.itemId == item.id }
                val locked = p.level < item.levelRequired
                Column(
                    Modifier
                        .width(96.dp)
                        .border(PixelUnit, if (owned?.equipped == true) LevelUpColors.Gold else LevelUpColors.ParchmentShade)
                        .clickable(role = Role.Button, enabled = !locked || owned != null) {
                            if (owned != null) container.launch { toggleEquipped(item.id) } else buying = item
                        }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        remember(item, p.avatar) { preview(context, item, p.avatar) },
                        contentDescription = item.name,
                        filterQuality = FilterQuality.None,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                    )
                    Text(item.name, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.Ink, textAlign = TextAlign.Center, maxLines = 2)
                    when {
                        owned?.equipped == true -> InkText("Equipped", faded = true)
                        owned != null -> InkText("Owned", faded = true)
                        locked -> InkText("Level ${item.levelRequired}", faded = true)
                        else -> CoinAmount(item.price)
                    }
                }
            }
        }
    }

    buying?.let { item ->
        PixelDialog(onDismiss = { buying = null }, title = item.name) {
            Image(remember(item, p.avatar) { preview(context, item, p.avatar) }, item.name, filterQuality = FilterQuality.None, modifier = Modifier.fillMaxWidth().height(140.dp))
            InkText("Buy for ${item.price} coins? It's equipped right away.")
            PixelButton("Buy", onClick = {
                buying = null
                container.appScope.launch {
                    message = when (val r = repo.buyCosmetic(item.id)) {
                        BuyResult.Success -> { container.sound(Sound.COIN); null }
                        is BuyResult.NotEnoughCoins -> "You need ${r.missing} more coins."
                        is BuyResult.LevelTooLow -> "Unlocks at level ${r.required}."
                        BuyResult.AlreadyOwned -> "You already own this."
                        BuyResult.NotFound -> "This item is no longer available."
                    }
                }
            }, modifier = Modifier.fillMaxWidth())
            PixelButton("Not now", onClick = { buying = null }, modifier = Modifier.fillMaxWidth())
        }
    }
    message?.let { text ->
        PixelDialog(onDismiss = { message = null }, title = "Shop") {
            InkText(text)
            PixelButton("OK", onClick = { message = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Try-on preview: avatar items on your avatar, pets alone, decorations close up in the room. */
private fun preview(context: Context, item: CosmeticItem, avatar: AvatarConfig): ImageBitmap = when {
    item.slot.onAvatar -> AvatarArt.avatar(context, avatar, setOf(item.id))
    item.slot == CosmeticSlot.PET -> AvatarArt.asset(context, "cosmetics/${item.id}.png")!!
    else -> closeUp(AvatarArt.room(context, setOf(item.id)), AvatarArt.asset(context, "cosmetics/${item.id}.png")!!)
}.asImageBitmap()

/** The part of the [room] around the visible pixels of the decoration [layer]. */
private fun closeUp(room: Bitmap, layer: Bitmap): Bitmap {
    val w = layer.width; val h = layer.height
    val px = IntArray(w * h).also { layer.getPixels(it, 0, w, 0, 0, w, h) }
    val visible = px.indices.filter { px[it] ushr 24 > 60 }
    if (visible.isEmpty()) return room
    val left = visible.minOf { it % w }; val right = visible.maxOf { it % w }
    val top = visible.first() / w; val bottom = visible.last() / w
    val side = (maxOf(right - left, bottom - top) + 14).coerceIn(44, h)
    val x = ((left + right - side) / 2).coerceIn(0, w - side)
    val y = ((top + bottom - side) / 2).coerceIn(0, h - side)
    return Bitmap.createBitmap(room, x, y, side, side)
}
