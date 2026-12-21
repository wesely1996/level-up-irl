package com.levelupirl.designsystem

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.levelupirl.domain.avatar.AvatarConfig
import kotlinx.coroutines.delay

/** The book-nook attic with its decorations, the character idling on the rug and the pet beside them. */
@Composable
fun BookNookScene(avatar: AvatarConfig, equipped: Set<String>, modifier: Modifier = Modifier, animate: Boolean = true) {
    val context = LocalContext.current
    val room = remember(equipped) { AvatarArt.room(context, equipped).asImageBitmap() }
    val hero = remember(avatar, equipped) { AvatarArt.avatar(context, avatar, equipped).asImageBitmap() }
    val pet = remember(equipped) { AvatarArt.pet(context, equipped)?.asImageBitmap() }
    // Four slow steps instead of a 60 fps animation: only read while drawing, and paused in the background.
    val step = remember { mutableIntStateOf(0) }
    if (animate) {
        LaunchedEffect(Unit) {
            if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
            while (true) {
                delay(400)
                withInfiniteAnimationFrameNanos { step.intValue = (step.intValue + 1) % 4 }
            }
        }
    }
    Canvas(modifier.semantics { contentDescription = "Your character in the book nook" }) {
        val cell = minOf(size.width / AvatarArt.ROOM_WIDTH, size.height / AvatarArt.ROOM_HEIGHT).toInt().coerceAtLeast(1)
        val ox = ((size.width - cell * AvatarArt.ROOM_WIDTH) / 2).toInt()
        val oy = ((size.height - cell * AvatarArt.ROOM_HEIGHT) / 2).toInt()
        fun draw(img: ImageBitmap, x: Int, y: Int) = drawImage(
            img, dstOffset = IntOffset(ox + x * cell, oy + y * cell),
            dstSize = IntSize(img.width * cell, img.height * cell), filterQuality = FilterQuality.None,
        )
        draw(room, 0, 0)
        val lift = step.intValue / 2
        draw(hero, AvatarArt.STAND_X, AvatarArt.FLOOR_Y - hero.height - lift)
        pet?.let { draw(it, AvatarArt.STAND_X + 40, AvatarArt.FLOOR_Y - it.height - (if (step.intValue == 1) 1 else 0)) }
    }
}

/** Just the character (with worn cosmetics), crisp at any size. */
@Composable
fun AvatarImage(avatar: AvatarConfig, equipped: Set<String>, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val context = LocalContext.current
    val hero = remember(avatar, equipped) { AvatarArt.avatar(context, avatar, equipped).asImageBitmap() }
    Canvas(modifier.then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)) {
        val cell = minOf(size.width / hero.width, size.height / hero.height).toInt().coerceAtLeast(1)
        val ox = ((size.width - cell * hero.width) / 2).toInt()
        val oy = ((size.height - cell * hero.height) / 2).toInt()
        drawImage(hero, dstOffset = IntOffset(ox, oy), dstSize = IntSize(hero.width * cell, hero.height * cell), filterQuality = FilterQuality.None)
    }
}
