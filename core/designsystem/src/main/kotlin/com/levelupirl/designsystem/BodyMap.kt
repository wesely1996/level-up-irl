package com.levelupirl.designsystem

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.training.Muscle

/** The figures of the body map in grey, and which muscle each of their pixels belongs to (see tools/art/body_map.py). */
object BodyMapArt {
    const val WIDTH = 108
    const val HEIGHT = 223

    enum class Side(val label: String, internal val file: String) { FRONT("Front", "front"), BACK("Back", "back") }

    /** The numbers in the red channel of `body/<sex>_<side>_muscles.png`. They start at 1, 0 is no muscle. */
    val muscles: List<Muscle> = listOf(
        Muscle.CHEST, Muscle.SHOULDERS, Muscle.BICEPS, Muscle.TRICEPS, Muscle.FOREARMS, Muscle.ABS, Muscle.SIDE_ABS, Muscle.UPPER_BACK, Muscle.LATS,
        Muscle.LOWER_BACK, Muscle.GLUTES, Muscle.FRONT_THIGHS, Muscle.BACK_THIGHS, Muscle.INNER_THIGHS, Muscle.CALVES,
    )

    /** The plain grey of the muscles in the art, the anchor for recoloring. */
    private const val GREY = 0xFFBCB3A7.toInt()

    private fun pixels(bitmap: Bitmap) = IntArray(bitmap.width * bitmap.height).also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }

    private fun file(sex: Sex, side: Side) = "body/${sex.name.lowercase()}_${side.file}"

    /** For each pixel the number of its muscle. */
    internal fun regions(context: Context, sex: Sex, side: Side): IntArray =
        pixels(checkNotNull(AvatarArt.asset(context, "${file(sex, side)}_muscles.png")) { "missing body map" }).also { px -> px.indices.forEach { px[it] = px[it] shr 16 and 0xFF } }

    /** One side of a figure with these muscles colored. */
    fun figure(context: Context, sex: Sex, side: Side, colors: Map<Muscle, Color>): Bitmap {
        val art = checkNotNull(AvatarArt.asset(context, "${file(sex, side)}.png")) { "missing body map" }
        val targets = colors.entries.associate { (muscle, color) -> muscles.indexOf(muscle) + 1 to color.toArgb() }
        val colored = Recolor.apply(pixels(art), regions(context, sex, side), targets, targets.mapValues { GREY })
        return Bitmap.createBitmap(colored, art.width, art.height, Bitmap.Config.ARGB_8888)
    }

    /** The muscle at this pixel, or else the closest one at most [reach] pixels away. */
    fun muscleAt(regions: IntArray, x: Int, y: Int, reach: Int): Muscle? {
        var best = 0
        var distance = reach * reach + 1
        for (j in maxOf(0, y - reach)..minOf(HEIGHT - 1, y + reach)) for (i in maxOf(0, x - reach)..minOf(WIDTH - 1, x + reach)) {
            val away = (i - x) * (i - x) + (j - y) * (j - y)
            val number = regions[j * WIDTH + i]
            if (number != 0 && away < distance) { best = number; distance = away }
        }
        return muscles.getOrNull(best - 1)
    }
}

/** Whose body the map shows: the one of the character. */
val LocalBodySex = compositionLocalOf { Sex.MALE }

/**
 * Front and back of a body, with the [main] muscles in gold and the [helping] ones in pale gold, the colors of the muscle names next to it.
 * With [onTap], muscles can be tapped. For screen readers, the names have to say and do the same, so the map only tells them that it's there.
 */
@Composable
fun BodyMap(main: Set<Muscle>, modifier: Modifier = Modifier, helping: Set<Muscle> = emptySet(), pixel: Dp = 1.dp, onTap: ((Muscle) -> Unit)? = null) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sex = LocalBodySex.current
    val tap by rememberUpdatedState(onTap)
    val colors = remember(main, helping) { helping.associateWith { LevelUpColors.GoldLight } + main.associateWith { LevelUpColors.Gold } }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // Whole screen pixels, so all pixels of the art have the same size.
        val cell = with(density) { minOf(pixel.roundToPx(), (constraints.maxWidth - GAP.roundToPx()) / (2 * BodyMapArt.WIDTH)).coerceAtLeast(1) }
        val reach = with(density) { REACH.roundToPx() } / cell
        Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
            BodyMapArt.Side.entries.forEach { side ->
                val figure = remember(sex, side, colors) { BodyMapArt.figure(context, sex, side, colors).asImageBitmap() }
                val regions = remember(sex, side) { BodyMapArt.regions(context, sex, side) }
                Column(
                    if (onTap == null) Modifier.clearAndSetSemantics {} else Modifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(
                        Modifier
                            .size(with(density) { (BodyMapArt.WIDTH * cell).toDp() }, with(density) { (BodyMapArt.HEIGHT * cell).toDp() })
                            .then(
                                if (onTap == null) Modifier else Modifier
                                    .semantics { contentDescription = "Body map, ${side.label.lowercase()}. The names below do the same." }
                                    .pointerInput(regions, cell) {
                                        detectTapGestures { at -> BodyMapArt.muscleAt(regions, (at.x / cell).toInt(), (at.y / cell).toInt(), reach)?.let { tap?.invoke(it) } }
                                    },
                            ),
                    ) { drawImage(figure, dstSize = IntSize(figure.width * cell, figure.height * cell), filterQuality = FilterQuality.None) }
                    Text(side.label, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded)
                }
            }
        }
    }
}

private val GAP = 12.dp

/** How far next to a muscle a finger may land. */
private val REACH = 10.dp
