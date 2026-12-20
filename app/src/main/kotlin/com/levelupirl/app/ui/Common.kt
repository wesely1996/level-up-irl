package com.levelupirl.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatCategory

internal fun Stat.color(): Color = when (this) {
    Stat.STR -> LevelUpColors.Str
    Stat.DEX -> LevelUpColors.Dex
    Stat.INT -> LevelUpColors.Int
    Stat.WIS -> LevelUpColors.Wis
    Stat.CHA -> LevelUpColors.Cha
    Stat.EQ -> LevelUpColors.Eq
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

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Ink, modifier = modifier)
}
