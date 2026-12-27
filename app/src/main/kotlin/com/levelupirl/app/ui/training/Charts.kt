package com.levelupirl.app.ui.training

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.levelupirl.app.ui.InkText
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.domain.training.RoutePoint
import com.levelupirl.domain.training.Units
import kotlin.math.cos

/** One value over time. Days are spaced by date; the first, last and extreme values are written next to it. */
@Composable
internal fun LineChart(points: List<Pair<Long, Double>>, unit: String, title: String, modifier: Modifier = Modifier) {
    val low = points.minOf { it.second }
    val high = points.maxOf { it.second }
    val first = points.first()
    val last = points.last()
    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "$title went from ${Units.number(first.second)} to ${Units.number(last.second)} $unit"
        },
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.height(110.dp).padding(end = 6.dp), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
                InkText(Units.number(high), faded = true)
                if (high > low) InkText(Units.number(low), faded = true)
            }
            Canvas(Modifier.weight(1f).height(110.dp).padding(vertical = 8.dp)) {
                val span = (high - low).takeIf { it > 0 } ?: 1.0
                val days = (last.first - first.first).coerceAtLeast(1)
                val inset = 5.dp.toPx()
                fun at(p: Pair<Long, Double>) = Offset(
                    inset + (size.width - 2 * inset) * (p.first - first.first) / days,
                    if (high > low) (size.height * (1 - (p.second - low) / span)).toFloat() else size.height / 2,
                )
                listOf(0f, size.height).forEach { drawLine(LevelUpColors.ParchmentShade, Offset(0f, it), Offset(size.width, it), 1.dp.toPx()) }
                val path = Path().apply { points.forEachIndexed { i, p -> at(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
                drawPath(path, LevelUpColors.IntText, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                if (points.size <= 20) points.forEach { drawCircle(LevelUpColors.IntText, 3.dp.toPx(), at(it)) }
                drawCircle(LevelUpColors.Parchment, 6.dp.toPx(), at(last))
                drawCircle(LevelUpColors.IntText, 4.dp.toPx(), at(last))
            }
            val height = if (high > low) (1 - 2 * (last.second - low) / (high - low)).toFloat() else 0f
            Box(Modifier.height(110.dp).padding(start = 6.dp), contentAlignment = BiasAlignment(-1f, height)) {
                Text("${Units.number(last.second)} $unit", style = MaterialTheme.typography.labelLarge, color = LevelUpColors.Ink)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            InkText(shortDate(first.first), faded = true)
            InkText(shortDate(last.first), faded = true)
        }
    }
}

/** Amounts next to each other, longest first. */
@Composable
internal fun BarRows(rows: List<Pair<String, Int>>, unit: String, modifier: Modifier = Modifier) {
    val most = rows.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        rows.forEach { (name, value) ->
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "$name: $value $unit" }, verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.Ink, modifier = Modifier.width(92.dp))
                Box(Modifier.weight(1f).height(14.dp)) {
                    Box(Modifier.fillMaxWidth((value / most.toFloat()).coerceAtLeast(0.01f)).fillMaxHeight().background(LevelUpColors.GoldDark))
                }
                Text("$value", style = MaterialTheme.typography.labelMedium, color = LevelUpColors.Ink, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
            }
        }
    }
}

/** The way that was run, walked or ridden, as a line without a map: maps need the internet. */
@Composable
internal fun RouteLine(parts: List<List<RoutePoint>>, modifier: Modifier = Modifier) {
    val all = parts.flatten()
    if (all.size < 2) return
    // Degrees of longitude get shorter away from the equator.
    val stretch = cos(Math.toRadians(all.map { it.lat }.average()))
    val xs = all.map { it.lon * stretch }
    val ys = all.map { -it.lat }
    val width = (xs.max() - xs.min()).coerceAtLeast(1e-6)
    val height = (ys.max() - ys.min()).coerceAtLeast(1e-6)
    Canvas(modifier.fillMaxWidth().aspectRatio(1.4f).semantics { contentDescription = "The line of your route" }) {
        val pad = 14.dp.toPx()
        val scale = minOf((size.width - 2 * pad) / width, (size.height - 2 * pad) / height)
        val left = (size.width - width * scale) / 2
        val top = (size.height - height * scale) / 2
        fun at(p: RoutePoint) = Offset((left + (p.lon * stretch - xs.min()) * scale).toFloat(), (top + (-p.lat - ys.min()) * scale).toFloat())
        parts.filter { it.size > 1 }.forEach { part ->
            val path = Path().apply { part.forEachIndexed { i, p -> at(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
            drawPath(path, LevelUpColors.StrText, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        fun end(p: RoutePoint, fill: androidx.compose.ui.graphics.Color) {
            drawCircle(LevelUpColors.WoodDark, 7.dp.toPx(), at(p))
            drawCircle(fill, 4.5.dp.toPx(), at(p))
        }
        end(all.first(), LevelUpColors.Leaf)
        end(all.last(), LevelUpColors.Gold)
    }
}
