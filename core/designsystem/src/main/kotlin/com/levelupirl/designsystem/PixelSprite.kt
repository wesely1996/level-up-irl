package com.levelupirl.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color

/**
 * A tiny sprite described as text rows; each char maps to a palette color and
 * '.' is transparent. Keeps early art in code (no image assets) and makes
 * palette swaps for the character creator trivial.
 */
class PixelSprite(val rows: List<String>, val palette: Map<Char, Color>) {
    val width = rows.maxOf { it.length }
    val height = rows.size

    fun recolor(swaps: Map<Char, Color>) = PixelSprite(rows, palette + swaps)
}

@Composable
fun PixelSpriteImage(sprite: PixelSprite, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val cell = minOf(size.width / sprite.width, size.height / sprite.height).toInt().toFloat()
        val ox = (size.width - cell * sprite.width) / 2
        val oy = (size.height - cell * sprite.height) / 2
        sprite.rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                val color = sprite.palette[c] ?: return@forEachIndexed
                drawRect(color, Offset(ox + x * cell, oy + y * cell), Size(cell, cell))
            }
        }
    }
}

/** Default adventurer avatar (original art), 16×20. h=hair s=skin e=eyes j=jacket t=shirt p=pants b=boots o=outline */
val DefaultAvatar = PixelSprite(
    rows = listOf(
        "....oooooooo....",
        "...ohhhhhhhho...",
        "..ohhhhhhhhhho..",
        "..ohhsssssshho..",
        "..ohsssssssssho.",
        "..osseesseessso.",
        "..osssssssssso..",
        "...osssmmsssso..",
        "....ossssssoo...",
        "...ojjjttttjjo..",
        "..ojjjjttttjjjo.",
        "..ojsjjttttjjso.",
        "..osojjttttjjoso",
        "...o.ojjjjjjo.o.",
        ".....oppppppo...",
        ".....opppoppo...",
        ".....opppoppo...",
        ".....opppoppo...",
        "....obbbo.obbbo.",
        "....ooooo.ooooo.",
    ),
    palette = mapOf(
        'o' to Color(0xFF241509),
        'h' to Color(0xFF6B3E1F),
        's' to Color(0xFFF0C29A),
        'e' to Color(0xFF241509),
        'm' to Color(0xFFC77D63),
        'j' to Color(0xFF5E7A3A),
        't' to Color(0xFFE8DCC0),
        'p' to Color(0xFF3B4A6B),
        'b' to Color(0xFF4A2E1A),
    ),
)
