package com.levelupirl.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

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
fun PixelSpriteImage(sprite: PixelSprite, modifier: Modifier = Modifier, contentDescription: String? = null) {
    Canvas(modifier.then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)) {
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


/** Renders the sprite to a bitmap at an integer [scale], e.g. for home-screen widgets. */
fun PixelSprite.toBitmap(scale: Int): android.graphics.Bitmap {
    val bmp = android.graphics.Bitmap.createBitmap(width * scale, height * scale, android.graphics.Bitmap.Config.ARGB_8888)
    rows.forEachIndexed { y, row ->
        row.forEachIndexed { x, c ->
            val color = palette[c] ?: return@forEachIndexed
            val argb = android.graphics.Color.argb(
                (color.alpha * 255).toInt(), (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt(),
            )
            for (dy in 0 until scale) for (dx in 0 until scale) bmp.setPixel(x * scale + dx, y * scale + dy, argb)
        }
    }
    return bmp
}
