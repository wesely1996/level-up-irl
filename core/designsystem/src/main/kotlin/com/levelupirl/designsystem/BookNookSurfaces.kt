package com.levelupirl.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val PlankDark = Color(0xFF4A2D18)
private val PlankSeam = Color(0xFF38210F)
private val PlankGrain = Color(0xFF523219)
private val PlankLight = Color(0xFF67422A)

/** The wooden wall behind every screen: planks with staggered joints, nails and a little grain. */
fun Modifier.woodPlanks(): Modifier = drawBehind {
    val px = PixelUnit.toPx()
    val plank = 18 * px
    val length = 72 * px
    drawRect(LevelUpColors.Wood)
    var row = 0
    var y = 0f
    while (y < size.height) {
        if (row % 3 == 1) drawRect(PlankDark.copy(alpha = 0.35f), Offset(0f, y), Size(size.width, plank))
        drawRect(PlankLight, Offset(0f, y + px), Size(size.width, px))
        // Grain: short dashes whose place depends only on the row, so the wall never changes.
        for (i in 0 until 5) {
            val gx = ((row * 53 + i * 47) % 128) * px
            val gy = y + (4 + (row * 7 + i * 5) % 12) * px
            drawRect(PlankGrain, Offset(gx, gy), Size((8 + (row + i * 3) % 9) * px, px))
        }
        var x = (row * 29 % 72) * px - length
        while (x < size.width) {
            drawRect(PlankSeam, Offset(x, y), Size(px, plank))
            listOf(x - 3 * px, x + 3 * px).forEach { nail -> drawRect(PlankSeam, Offset(nail, y + 8 * px), Size(px, px)) }
            x += length
        }
        drawRect(PlankSeam, Offset(0f, y), Size(size.width, px))
        y += plank
        row++
    }
}

/** A red pin through the top edge of a [PixelPanel], as on a notice board. */
fun Modifier.pinned(): Modifier = drawWithContent {
    drawContent()
    val px = PixelUnit.toPx()
    val x = size.width / 2 - 2 * px
    val y = -px
    drawRect(LevelUpColors.ParchmentShade, Offset(x + px, y + px), Size(4 * px, 4 * px))
    drawRect(Color(0xFF7E2219), Offset(x, y), Size(4 * px, 4 * px))
    drawRect(LevelUpColors.Str, Offset(x, y), Size(3 * px, 3 * px))
    drawRect(Color(0xFFF2A79B), Offset(x + px, y + px), Size(px, px))
}

private val Leather = Color(0xFF7A3B22)
private val LeatherLight = Color(0xFF9A5230)

/** An open book: leather cover, page edges, a shaded inner margin and a red ribbon. */
@Composable
fun BookPage(
    modifier: Modifier = Modifier,
    /** Small buttons in the top corner, beside the ribbon. */
    corner: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = Box(modifier) {
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val px = PixelUnit.toPx()
                val (w, h) = size
                drawRect(LevelUpColors.WoodDark, Offset(px, 0f), Size(w - 2 * px, h))
                drawRect(LevelUpColors.WoodDark, Offset(0f, px), Size(w, h - 2 * px))
                drawRect(Leather, Offset(px, px), Size(w - 2 * px, h - 2 * px))
                drawRect(LeatherLight, Offset(px, px), Size(w - 2 * px, px))
                // Page block, with the edges of the pages below showing at the right and bottom.
                val left = 3 * px; val top = 3 * px
                val pw = w - 6 * px; val ph = h - 6 * px
                drawRect(LevelUpColors.WoodDark, Offset(left, top), Size(pw, ph))
                drawRect(LevelUpColors.ParchmentShade, Offset(left, top), Size(pw - px, ph - px))
                drawRect(LevelUpColors.InkFaded.copy(alpha = 0.5f), Offset(left, top), Size(pw - 2 * px, ph - 2 * px))
                drawRect(LevelUpColors.Parchment, Offset(left, top), Size(pw - 3 * px, ph - 3 * px))
                // The page curves down into the spine on the left.
                listOf(0.5f, 0.3f, 0.15f).forEachIndexed { i, alpha ->
                    drawRect(LevelUpColors.InkFaded.copy(alpha = alpha), Offset(left + i * px, top), Size(px, ph - 3 * px))
                }
                // Ribbon.
                val rx = w - 14 * px
                drawRect(Color(0xFF8E2A22), Offset(rx, 0f), Size(4 * px, 14 * px))
                drawRect(LevelUpColors.Str, Offset(rx, 0f), Size(3 * px, 14 * px))
                drawRect(LevelUpColors.Parchment, Offset(rx + px, 13 * px), Size(2 * px, px))
            }
            .padding(start = 24.dp, end = 22.dp, top = 24.dp, bottom = 24.dp),
        content = content,
    )
    Row(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 44.dp), content = corner)
}
