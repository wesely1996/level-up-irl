package com.levelupirl.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.domain.stats.Stat
import kotlin.math.roundToInt

/**
 * Small multiples: one sparkline per stat (never several series in one plot), each
 * labelled with the stat name and current value, so color is never the only cue.
 */
@Composable
fun StatTrends(days: Int = 30) {
    val repo = LocalContext.current.container.repository
    val history by remember { repo.statHistory(days) }.collectAsStateWithLifecycle(emptyMap())
    if (history.values.all { it.size < 2 }) return

    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("Stat trends · $days days")
        Stat.entries.forEach { stat ->
            val points = history[stat].orEmpty()
            if (points.size < 2) return@forEach
            val first = points.first().second
            val last = points.last().second
            val delta = (last - first).roundToInt()
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stat.abbreviation, style = MaterialTheme.typography.labelLarge, color = LevelUpColors.Ink, modifier = Modifier.width(44.dp))
                Sparkline(
                    points.map { it.second },
                    lerp(stat.color(), LevelUpColors.Ink, 0.3f),
                    Modifier
                        .weight(1f)
                        .height(26.dp)
                        .semantics { contentDescription = "${stat.displayName} went from ${first.roundToInt()} to ${last.roundToInt()}" },
                )
                Text(
                    "${last.roundToInt()} (${if (delta >= 0) "+" else ""}$delta)",
                    style = MaterialTheme.typography.labelMedium,
                    color = LevelUpColors.Ink,
                    modifier = Modifier.width(78.dp).padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Sparkline(values: List<Double>, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val min = values.min()
        val max = values.max()
        val span = (max - min).takeIf { it > 0.5 } ?: 1.0
        val stepX = size.width / (values.size - 1)
        fun y(v: Double) = (size.height - 4f) - ((v - min) / span * (size.height - 8f)).toFloat()
        // Baseline at the period's starting value.
        drawLine(LevelUpColors.ParchmentShade, Offset(0f, y(values.first())), Offset(size.width, y(values.first())), strokeWidth = 2f)
        val path = Path().apply {
            values.forEachIndexed { i, v -> if (i == 0) moveTo(0f, y(v)) else lineTo(i * stepX, y(v)) }
        }
        drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, radius = 4.dp.toPx(), center = Offset(size.width, y(values.last())))
    }
}
