package com.levelupirl.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Size of one "art pixel" on screen. Everything is drawn on this grid. */
val PixelUnit: Dp = 3.dp

/** Minimum height of anything tappable (accessibility guideline). */
val MinTouchTarget: Dp = 48.dp

enum class PanelStyle(val fill: Color, val border: Color, val highlight: Color) {
    Parchment(LevelUpColors.Parchment, LevelUpColors.WoodDark, LevelUpColors.ParchmentShade),
    Wood(LevelUpColors.Wood, LevelUpColors.WoodDark, LevelUpColors.WoodLight),
    Gold(LevelUpColors.Gold, LevelUpColors.WoodDark, LevelUpColors.GoldDark),
}

/** Draws a pixel-art frame: notched corners, 1-px dark outline and an inner shade. */
private fun DrawScope.pixelFrame(style: PanelStyle, px: Float) {
    val w = size.width
    val h = size.height
    // Fill, with notched corners.
    drawRect(style.fill, Offset(px, 2 * px), Size(w - 2 * px, h - 4 * px))
    drawRect(style.fill, Offset(2 * px, px), Size(w - 4 * px, h - 2 * px))
    // Outline.
    drawRect(style.border, Offset(2 * px, 0f), Size(w - 4 * px, px))
    drawRect(style.border, Offset(2 * px, h - px), Size(w - 4 * px, px))
    drawRect(style.border, Offset(0f, 2 * px), Size(px, h - 4 * px))
    drawRect(style.border, Offset(w - px, 2 * px), Size(px, h - 4 * px))
    drawRect(style.border, Offset(px, px), Size(px, px))
    drawRect(style.border, Offset(w - 2 * px, px), Size(px, px))
    drawRect(style.border, Offset(px, h - 2 * px), Size(px, px))
    drawRect(style.border, Offset(w - 2 * px, h - 2 * px), Size(px, px))
    // Inner bottom/right shade for depth.
    drawRect(style.highlight, Offset(2 * px, h - 2 * px), Size(w - 4 * px, px))
    drawRect(style.highlight, Offset(w - 2 * px, 2 * px), Size(px, h - 4 * px))
    // Brass corner plates, like the book-nook furniture.
    if (style != PanelStyle.Gold) {
        val s = 3 * px
        listOf(Offset(px, px), Offset(w - px - s, px), Offset(px, h - px - s), Offset(w - px - s, h - px - s)).forEach { o ->
            drawRect(LevelUpColors.Brass, o, Size(s, s))
            drawRect(LevelUpColors.BrassLight, o, Size(px, px))
            drawRect(LevelUpColors.WoodDark, Offset(o.x + px, o.y + px), Size(px, px))
        }
    }
}

@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    style: PanelStyle = PanelStyle.Parchment,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .drawBehind { pixelFrame(style, PixelUnit.toPx()) }
            .padding(horizontal = PixelUnit * 5, vertical = PixelUnit * 4),
        content = content,
    )
}

@Composable
fun PixelButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = MinTouchTarget)
            .drawBehind { pixelFrame(if (enabled) PanelStyle.Gold else PanelStyle.Parchment, PixelUnit.toPx()) }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = PixelUnit * 6, vertical = PixelUnit * 4),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) LevelUpColors.Ink else LevelUpColors.InkFaded,
            textAlign = TextAlign.Center,
        )
    }
}

/** Wooden sign with gold lettering on top of each screen. */
@Composable
fun TitleBanner(text: String, modifier: Modifier = Modifier) {
    PixelPanel(modifier = modifier, style = PanelStyle.Wood) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.headlineSmall,
            color = LevelUpColors.GoldLight,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        )
    }
}

/**
 * Segmented pixel bar. [fraction] above 1 is allowed (stats have no cap); the bar
 * simply shows full and the number tells the truth.
 */
@Composable
fun PixelBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.height(PixelUnit * 4)) {
        val px = PixelUnit.toPx()
        drawRect(LevelUpColors.WoodDark)
        drawRect(LevelUpColors.ParchmentShade, Offset(px, px), Size(size.width - 2 * px, size.height - 2 * px))
        val fillWidth = (size.width - 2 * px) * fraction.coerceIn(0f, 1f)
        drawRect(color, Offset(px, px), Size(fillWidth, size.height - 2 * px))
        drawRect(Color.White.copy(alpha = 0.3f), Offset(px, px), Size(fillWidth, px))
    }
}

@Composable
fun StatRow(
    label: String,
    value: Int,
    color: Color,
    modifier: Modifier = Modifier,
    barMax: Int = 200,
    trailing: String = value.toString(),
    icon: String? = null,
) {
    // Read as one item by screen readers: "STR, 101".
    Row(modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        icon?.let { PixelIcon(it, Modifier.size(32.dp).padding(end = 6.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge, color = LevelUpColors.Ink, modifier = Modifier.width(if (icon == null) 56.dp else 46.dp))
        PixelBar(value / barMax.toFloat(), color, Modifier.weight(1f))
        Text(
            trailing,
            style = MaterialTheme.typography.labelLarge,
            color = LevelUpColors.Ink,
            textAlign = TextAlign.End,
            modifier = Modifier.width(48.dp),
        )
    }
}

@Preview
@Composable
private fun ComponentsPreview() {
    LevelUpTheme {
        Column(Modifier.background(LevelUpColors.Wood).padding(16.dp)) {
            TitleBanner("Character Sheet - Level 1")
            PixelPanel(Modifier.padding(top = 8.dp)) {
                StatRow("STR", 100, LevelUpColors.Str)
                StatRow("DEX", 132, LevelUpColors.Dex)
            }
            PixelButton("Start Quick Assessment", onClick = {}, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
