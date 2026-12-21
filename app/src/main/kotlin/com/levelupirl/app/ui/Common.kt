package com.levelupirl.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelAsset
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatCategory

internal fun Stat.color(): Color = when (this) {
    Stat.STR -> LevelUpColors.Str
    Stat.DEX -> LevelUpColors.Dex
    Stat.INT -> LevelUpColors.Int
    Stat.WIS -> LevelUpColors.Wis
    Stat.CHA -> LevelUpColors.Cha
}

/** The stat's color, dark enough to read as text on parchment. */
internal fun Stat.textColor(): Color = when (this) {
    Stat.STR -> LevelUpColors.StrText
    Stat.DEX -> LevelUpColors.DexText
    Stat.INT -> LevelUpColors.IntText
    Stat.WIS -> LevelUpColors.WisText
    Stat.CHA -> LevelUpColors.ChaText
}

internal fun StatCategory.label(): String = when (this) {
    StatCategory.PHYSICAL -> "Physical"
    StatCategory.MENTAL -> "Mental"
    StatCategory.CREATIVE_SOCIAL -> "Creative & social"
}

internal fun StatCategory.stats(): String = Stat.entries.filter { it.category == this }.joinToString("/") { it.abbreviation }

/** Standard scrollable screen body on the wooden background. */
@Composable
internal fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
internal fun InkText(text: String, modifier: Modifier = Modifier, faded: Boolean = false) {
    Text(
        text,
        style = if (faded) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
        color = if (faded) LevelUpColors.InkFaded else LevelUpColors.Ink,
        modifier = modifier,
    )
}

/** A quiet remark directly on the wooden wall. */
@Composable
internal fun InkTextOnWood(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.ParchmentShade, modifier = Modifier.padding(horizontal = 6.dp))
}

/** Tiles of equal size, three in a row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> TileGrid(items: List<T>, tile: @Composable (T, Modifier) -> Unit) {
    val perRow = 3
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = perRow,
    ) {
        items.forEach { tile(it, Modifier.weight(1f).fillMaxRowHeight()) }
        // Empty places, so the tiles of the last row aren't stretched.
        repeat((perRow - items.size % perRow) % perRow) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier, icon: String? = null, color: Color = LevelUpColors.Ink) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        icon?.let { PixelIcon(it, Modifier.size(36.dp).padding(end = 8.dp)) }
        Text(text, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

/** A framed picture across the screen, such as the gym on the test pages. */
@Composable
internal fun ScenePanel(path: String, width: Int, height: Int, description: String) {
    PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
        PixelAsset("scenes/$path.png", Modifier.fillMaxWidth().aspectRatio(width / height.toFloat()), description, integerScale = false)
    }
}
