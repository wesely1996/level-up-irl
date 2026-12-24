package com.levelupirl.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** A small picture to tap, without a frame. [label] is read aloud by screen readers. */
@Composable
fun PixelIconButton(sprite: PixelSprite, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.size(MinTouchTarget).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        PixelSpriteImage(sprite, Modifier.size(26.dp), contentDescription = label)
    }
}

val TrashSprite = PixelSprite(
    rows = listOf(
        "...ooooo...",
        "...o...o...",
        "ooooooooooo",
        "olllgggggdo",
        "ooooooooooo",
        ".olgggggdo.",
        ".olsgsgsdo.",
        ".olsgsgsdo.",
        ".olsgsgsdo.",
        ".olsgsgsdo.",
        ".olgggggdo.",
        ".ooooooooo.",
    ),
    palette = mapOf(
        'o' to LevelUpColors.WoodDark,
        'g' to Color(0xFFA9A296),
        'l' to Color(0xFFD3CDBF),
        'd' to Color(0xFF7D766B),
        's' to Color(0xFF5E574E),
    ),
)

val WarningSprite = PixelSprite(
    rows = listOf(
        "......o......",
        ".....oyo.....",
        ".....oyo.....",
        "....olyyo....",
        "....olxyo....",
        "...olyxyyo...",
        "...olyxyyo...",
        "..olyyxyydo..",
        "..olyyyyydo..",
        ".olyyyxyyydo.",
        "olyyyyyyyyydo",
        "ooooooooooooo",
    ),
    palette = mapOf(
        'o' to LevelUpColors.WoodDark,
        'y' to LevelUpColors.Gold,
        'l' to Color(0xFFFFE08A),
        'd' to LevelUpColors.GoldDark,
        'x' to LevelUpColors.WoodDark,
    ),
)
