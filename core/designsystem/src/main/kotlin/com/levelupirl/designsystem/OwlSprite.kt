package com.levelupirl.designsystem

import androidx.compose.ui.graphics.Color

/** The Book Nook Coach: an owl in a wizard hat (original placeholder art). */
val OwlCoach = PixelSprite(
    rows = listOf(
        "..........oo..........",
        ".........oppo.........",
        "........opspo.........",
        ".......oppppo.........",
        "......opppppo.........",
        ".....opppppppo........",
        "..ooooppppppppooo.....",
        ".oppppppppppppppppo...",
        "..oooooooooooooooo....",
        "...obbbbbbbbbbbbo.....",
        "..obwwwbbbbbbwwwbo....",
        "..owweewbbbbweewwo....",
        "..owweewbbbbweewwo....",
        "..obwwwbbyybbwwwbo....",
        "..obbbbbbyybbbbbbo....",
        "..obBbBbbbbbbBbBbo....",
        "..obBBbBbbbbBbBBbo....",
        "..obbBBbbbbbbBBbbo..oo",
        "...obbbbbbbbbbbbo..oPPo",
        "....obbbbbbbbbbo..oPpPo",
        ".....oooyoooyooo...oooo",
    ).map { it.padEnd(23, '.').take(23) },
    palette = mapOf(
        'o' to Color(0xFF241509), 'p' to Color(0xFF6A4A9E), 's' to Color(0xFFFFE08A),
        'b' to Color(0xFF9A7650), 'B' to Color(0xFF6E5236), 'w' to Color(0xFFF3E3C3),
        'e' to Color(0xFF241509), 'y' to Color(0xFFE8A83A), 'P' to Color(0xFFA83A30),
    ),
)
