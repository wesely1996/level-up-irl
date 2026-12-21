package com.levelupirl.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/** A bundled pixel-art image from `assets/<path>`, scaled crisply to fit. */
@Composable
fun PixelAsset(path: String, modifier: Modifier = Modifier, contentDescription: String? = null, integerScale: Boolean = true) {
    val context = LocalContext.current
    val img = remember(path) { AvatarArt.asset(context, path)?.asImageBitmap() } ?: return
    Canvas(modifier.then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)) {
        val raw = minOf(size.width / img.width, size.height / img.height)
        val scale = if (integerScale && raw >= 1f) raw.toInt().toFloat() else raw
        val w = (img.width * scale).toInt(); val h = (img.height * scale).toInt()
        drawImage(
            img, dstOffset = IntOffset(((size.width - w) / 2).toInt(), ((size.height - h) / 2).toInt()),
            dstSize = IntSize(w, h), filterQuality = FilterQuality.None,
        )
    }
}

/** Icon names in `assets/icons/`. */
object Icons {
    const val TAB_HERO = "tab_hero"
    const val TAB_QUESTS = "tab_quests"
    const val TAB_LOG = "tab_log"
    const val TAB_SHOP = "tab_shop"

    /** The icon for an activity id, by kind of activity. */
    fun forActivity(id: String): String = when (id) {
        "running", "cycling", "swimming", "sports", "jumping_jacks" -> "running"
        "yoga", "plank" -> "meditation"
        "reading", "study_science", "study_history", "study_geography", "study_math" -> "reading"
        "puzzles", "memory_training" -> "puzzles"
        "coding" -> "coding"
        "drawing" -> "drawing"
        "music" -> "music"
        "writing", "journaling" -> "journaling"
        "socializing", "public_speaking", "helping", "language_learning" -> "socializing"
        else -> "strength"
    }
}

@Composable
fun PixelIcon(name: String, modifier: Modifier = Modifier, contentDescription: String? = null) =
    PixelAsset("icons/$name.png", modifier, contentDescription, integerScale = false)
