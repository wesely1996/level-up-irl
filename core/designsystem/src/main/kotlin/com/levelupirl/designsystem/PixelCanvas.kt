package com.levelupirl.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb

/** A tiny raster for composing pixel art in code (rooms, previews). Draw once, show as a bitmap. */
class PixelCanvas(val width: Int, val height: Int) {
    private val pixels = IntArray(width * height)

    fun set(x: Int, y: Int, color: Color) {
        if (x in 0 until width && y in 0 until height && color.alpha > 0f) pixels[y * width + x] = color.toArgb()
    }

    fun rect(x: Int, y: Int, w: Int, h: Int, color: Color) {
        for (yy in y until y + h) for (xx in x until x + w) set(xx, yy, color)
    }

    fun hLine(x: Int, y: Int, w: Int, color: Color) = rect(x, y, w, 1, color)
    fun vLine(x: Int, y: Int, h: Int, color: Color) = rect(x, y, 1, h, color)

    /** Outlined rectangle. */
    fun box(x: Int, y: Int, w: Int, h: Int, fill: Color, outline: Color) {
        rect(x, y, w, h, outline)
        rect(x + 1, y + 1, w - 2, h - 2, fill)
    }

    fun ellipse(cx: Double, cy: Double, rx: Double, ry: Double, color: Color) {
        for (y in (cy - ry).toInt()..(cy + ry).toInt()) for (x in (cx - rx).toInt()..(cx + rx).toInt()) {
            val dx = (x + 0.5 - cx) / rx; val dy = (y + 0.5 - cy) / ry
            if (dx * dx + dy * dy <= 1.0) set(x, y, color)
        }
    }

    fun sprite(sprite: PixelSprite, x: Int, y: Int) {
        sprite.rows.forEachIndexed { dy, row ->
            row.forEachIndexed { dx, c -> sprite.palette[c]?.let { set(x + dx, y + dy, it) } }
        }
    }

    fun toImageBitmap(): ImageBitmap {
        val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, width, 0, 0, width, height)
        return bmp.asImageBitmap()
    }
}
