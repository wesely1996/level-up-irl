package com.levelupirl.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.cosmetics.CosmeticCatalog
import com.levelupirl.domain.cosmetics.CosmeticSlot
import com.levelupirl.domain.cosmetics.RoomTier

/**
 * The player's book nook (original placeholder art): the room grows with [tier],
 * equipped furniture appears in it, and the avatar idles on the rug.
 */
object BookNook {
    const val W = 96
    const val H = 64

    private val wall = Color(0xFFE6D2AE)
    private val wallShade = Color(0xFFD2BB92)
    private val wood = LevelUpColors.Wood
    private val woodDark = LevelUpColors.WoodDark
    private val woodLight = LevelUpColors.WoodLight

    /** Background with walls, floor and furniture, without the avatar and pet. */
    fun room(tier: RoomTier, equipped: Set<String>): PixelCanvas {
        val c = PixelCanvas(W, H)
        // Wall
        when (tier) {
            RoomTier.ATTIC -> {
                c.rect(0, 0, W, 46, wall)
                for (i in 0 until 14) { c.hLine(0, i, 14 - i, woodDark); c.hLine(W - 14 + i, i, 14 - i, woodDark) }
            }
            RoomTier.STUDY -> {
                c.rect(0, 0, W, 46, wall)
                for (x in 0 until W step 6) c.vLine(x, 0, 34, wallShade)
                c.rect(0, 34, W, 12, woodLight); c.hLine(0, 34, W, woodDark)
            }
            RoomTier.LIBRARY -> {
                c.rect(0, 0, W, 46, Color(0xFF6E4A2E))
                for (x in 2 until W step 12) c.box(x, 30, 10, 14, Color(0xFF7E5636), woodDark)
                c.rect(0, 0, W, 4, woodDark)
            }
            RoomTier.TOWER -> {
                c.rect(0, 0, W, 46, Color(0xFF8E8478))
                for (y in 0 until 46 step 6) {
                    c.hLine(0, y, W, Color(0xFF6E665C))
                    for (x in (if (y / 6 % 2 == 0) 0 else 5) until W step 10) c.vLine(x, y, 6, Color(0xFF6E665C))
                }
            }
        }
        // Window (every tier but the attic gets a bigger one)
        val wx = 8; val wy = 6; val ww = if (tier == RoomTier.ATTIC) 14 else 20; val wh = 18
        c.box(wx - 1, wy - 1, ww + 2, wh + 2, woodLight, woodDark)
        c.rect(wx + 1, wy + 1, ww - 2, wh - 2, Color(0xFF9CC4DE))
        c.rect(wx + 1, wy + 1 + (wh - 2) / 2, ww - 2, (wh - 2) / 2, Color(0xFF7FAED0))
        c.vLine(wx + ww / 2, wy, wh, woodDark); c.hLine(wx, wy + wh / 2, ww, woodDark)
        c.rect(wx - 2, wy + wh + 1, ww + 4, 2, woodLight)
        // Floor planks
        c.rect(0, 46, W, H - 46, wood)
        for (y in 46 until H step 4) c.hLine(0, y, W, woodDark)
        for (y in 46 until H step 4) for (x in (y * 7 % 20) until W step 20) c.vLine(x, y, 4, woodDark)
        c.hLine(0, 46, W, woodDark)

        fun has(id: String) = id in equipped
        // Rug
        when {
            has("rug_royal") -> { c.ellipse(48.0, 58.0, 22.0, 5.0, Color(0xFF5E1E1E)); c.ellipse(48.0, 58.0, 20.0, 4.0, Color(0xFFA83030)); c.ellipse(48.0, 58.0, 13.0, 2.4, Color(0xFFE0B54A)) }
            has("rug_round") -> { c.ellipse(48.0, 58.0, 22.0, 5.0, Color(0xFFB89A6A)); c.ellipse(48.0, 58.0, 20.0, 4.0, Color(0xFFE6D2A6)); c.ellipse(48.0, 58.0, 12.0, 2.4, Color(0xFFCFB78A)) }
        }
        // Shelf (right)
        if (has("shelf_books") || has("shelf_trophies")) {
            c.box(74, 14, 20, 40, Color(0xFF7E5636), woodDark)
            val bookColors = listOf(Color(0xFFA83A30), Color(0xFF3D6A9E), Color(0xFF5E8C3A), Color(0xFFD9A93E), Color(0xFF6E4A8E), Color(0xFF2F8578))
            for (shelf in 0 until 4) {
                val y = 15 + shelf * 10
                c.hLine(75, y + 9, 18, woodDark)
                if (has("shelf_trophies") && shelf == 0) {
                    c.rect(78, y + 4, 4, 5, LevelUpColors.Gold); c.rect(86, y + 3, 3, 6, Color(0xFFC0C0C8))
                } else {
                    var x = 76
                    var i = shelf * 2
                    while (x < 92) {
                        val h = 5 + (i * 3) % 4; val w = 2 + i % 2
                        c.rect(x, y + 9 - h, w, h, bookColors[i % bookColors.size]); x += w + if (i % 5 == 4) 2 else 0; i++
                    }
                }
            }
        }
        // Seat (left)
        if (has("seat_armchair")) {
            c.box(2, 38, 22, 16, Color(0xFF8A4E2A), woodDark)
            c.box(2, 34, 22, 8, Color(0xFF9E5E34), woodDark)
            c.box(6, 44, 14, 6, Color(0xFF5E8C3A), woodDark)
            c.rect(3, 54, 2, 3, woodDark); c.rect(21, 54, 2, 3, woodDark)
        } else if (has("seat_beanbag")) {
            c.ellipse(13.0, 52.0, 10.0, 6.0, woodDark); c.ellipse(13.0, 52.0, 9.0, 5.0, Color(0xFF3D6A9E)); c.ellipse(11.0, 50.0, 4.0, 2.0, Color(0xFF5A86BA))
        }
        // Plant (on the window sill)
        when {
            has("plant_fern") -> { c.box(wx + ww - 7, wy + wh - 3, 6, 5, Color(0xFFB0643A), woodDark); for (i in 0 until 5) c.vLine(wx + ww - 7 + i + (i % 2), wy + wh - 8 + (i % 3), 5 - i % 3, LevelUpColors.Leaf) }
            has("plant_cactus") -> { c.box(wx + ww - 6, wy + wh - 2, 5, 4, Color(0xFFB0643A), woodDark); c.rect(wx + ww - 4, wy + wh - 8, 2, 6, Color(0xFF4E8A4A)); c.rect(wx + ww - 6, wy + wh - 6, 1, 3, Color(0xFF4E8A4A)) }
        }
        // Light
        when {
            has("light_lantern") -> { c.vLine(64, 0, 5, woodDark); c.box(61, 5, 7, 8, Color(0xFFFFD27A), woodDark); c.rect(63, 7, 3, 4, Color(0xFFFFF0B0)) }
            has("light_candles") -> listOf(40, 44, 48).forEachIndexed { i, x -> c.rect(x, 26 - i, 2, 4 + i, Color(0xFFF3E3C3)); c.rect(x, 24 - i, 2, 2, Color(0xFFFFB030)) }
        }
        return c
    }

    fun pet(equipped: Set<String>): PixelSprite? =
        equipped.firstOrNull { CosmeticCatalog.find(it)?.slot == CosmeticSlot.PET }?.let { CosmeticSprites.pets[it] }
}

/** The room with the avatar idling (a 1-pixel breathing bob) and the pet beside them. */
@Composable
fun BookNookScene(avatar: AvatarConfig, equipped: Set<String>, tier: RoomTier, modifier: Modifier = Modifier) {
    val room = remember(tier, equipped) { BookNook.room(tier, equipped).toImageBitmap() }
    val hero = remember(avatar, equipped) {
        val s = CosmeticSprites.avatar(avatar, equipped)
        PixelCanvas(s.width, s.height).apply { sprite(s, 0, 0) }.toImageBitmap()
    }
    val pet = remember(equipped) { BookNook.pet(equipped)?.let { p -> PixelCanvas(p.width, p.height).apply { sprite(p, 0, 0) }.toImageBitmap() } }
    val bob by rememberInfiniteTransition(label = "idle").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "bob",
    )
    Canvas(modifier.semantics { contentDescription = "Your character in their ${tier.label.lowercase()}" }) {
        val cell = minOf(size.width / BookNook.W, size.height / BookNook.H).toInt().coerceAtLeast(1)
        val ox = ((size.width - cell * BookNook.W) / 2).toInt()
        val oy = ((size.height - cell * BookNook.H) / 2).toInt()
        fun draw(img: androidx.compose.ui.graphics.ImageBitmap, x: Int, y: Int) = drawImage(
            img, dstOffset = IntOffset(ox + x * cell, oy + y * cell),
            dstSize = IntSize(img.width * cell, img.height * cell), filterQuality = FilterQuality.None,
        )
        draw(room, 0, 0)
        val lift = if (bob < 0.5f) 0 else 1
        draw(hero, 32, 61 - hero.height - lift)
        pet?.let { draw(it, 66, 61 - it.height - (if (bob in 0.25f..0.5f) 1 else 0)) }
    }
}

