package com.levelupirl.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.levelupirl.designsystem.DefaultAvatar
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelSpriteImage
import com.levelupirl.designsystem.StatRow
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatAggregator
import com.levelupirl.domain.stats.StatScale
import com.levelupirl.domain.stats.SubStat
import kotlin.math.roundToInt

internal fun Stat.color(): Color = when (this) {
    Stat.STR -> LevelUpColors.Str
    Stat.DEX -> LevelUpColors.Dex
    Stat.INT -> LevelUpColors.Int
    Stat.WIS -> LevelUpColors.Wis
    Stat.CHA -> LevelUpColors.Cha
    Stat.EQ -> LevelUpColors.Eq
}

/**
 * Phase 0 character sheet: avatar + six stats, each expandable into sub-stats.
 * Values are the untested default (average adult) until the assessment exists.
 */
@Composable
fun CharacterSheetScreen(onOpenSettings: () -> Unit) {
    val subValues: Map<SubStat, Double> = emptyMap() // filled by the assessment in phase 2
    var expanded by rememberSaveable { mutableStateOf<Stat?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TitleBanner("Character Sheet - Level 1", Modifier.fillMaxWidth())

        PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
            PixelSpriteImage(DefaultAvatar, Modifier.fillMaxWidth().height(180.dp))
        }

        PixelPanel(Modifier.fillMaxWidth()) {
            Text(
                "Average adult = ${StatScale.AVERAGE.roundToInt()} · tap a stat for details",
                style = MaterialTheme.typography.labelMedium,
                color = LevelUpColors.InkFaded,
                modifier = Modifier.align(Alignment.End),
            )
            Spacer(Modifier.size(6.dp))
            Stat.entries.forEach { stat ->
                val value = StatAggregator.aggregate(stat, subValues).roundToInt()
                StatRow(
                    label = stat.abbreviation,
                    value = value,
                    color = stat.color(),
                    modifier = Modifier
                        .clickable { expanded = if (expanded == stat) null else stat }
                        .padding(vertical = 4.dp),
                )
                if (expanded == stat) {
                    Column(Modifier.padding(start = 16.dp, bottom = 6.dp)) {
                        Text(stat.displayName, style = MaterialTheme.typography.labelLarge, color = LevelUpColors.Ink)
                        stat.subStats.forEach { sub ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    sub.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LevelUpColors.InkFaded,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    (subValues[sub] ?: StatScale.AVERAGE).roundToInt().toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LevelUpColors.Ink,
                                )
                            }
                        }
                    }
                }
            }
        }

        PixelButton(
            "Start Quick Assessment\n(coming soon)",
            onClick = {},
            enabled = false,
            modifier = Modifier.fillMaxWidth(),
        )
        PixelButton("Settings", onClick = onOpenSettings, modifier = Modifier.fillMaxWidth())
    }
}
