package com.levelupirl.designsystem

import androidx.compose.ui.graphics.Color
import com.levelupirl.domain.avatar.AvatarConfig

/**
 * Cosmetic overlays (original placeholder art) aligned to the avatar grid, plus pets.
 * Avatar sprites get [TOP_PAD] empty rows on top so tall hats fit.
 */
object CosmeticSprites {
    const val TOP_PAD = 8
    private val o = Color(0xFF241509)

    /** Overlay rows at an (x, y) offset in the padded avatar grid. */
    private class Overlay(val x: Int, val y: Int, val rows: List<String>, val palette: Map<Char, Color>)

    private val overlays: Map<String, Overlay> = mapOf(
        "hat_beanie" to Overlay(
            8, TOP_PAD + 1,
            listOf(
                "......oooo......",
                "....ookkkkoo....",
                "...okkkkkkkko...",
                "..okkkkkkkkkko..",
                "..okkkkkkkkkKo..",
                ".oKkKkKkKkKkKko.",
                ".oKKKKKKKKKKKKo.",
                "..oooooooooooo..",
            ),
            mapOf('o' to o, 'k' to Color(0xFFC0473A), 'K' to Color(0xFF8E2E26)),
        ),
        "hat_wizard" to Overlay(
            6, 0,
            listOf(
                "...........oo.......",
                "..........opo.......",
                ".........oppo.......",
                "........opppo.......",
                "........oppspo......",
                ".......oppppo.......",
                ".......opppppo......",
                "......opppsppo......",
                "......oppppppo......",
                ".....oppppppppo.....",
                ".....oPPPPPPPPo.....",
                "..oooppppppppppooo..",
                ".oppppppppppppppppo.",
                "..oooooooooooooooo..",
            ),
            mapOf('o' to o, 'p' to Color(0xFF6A4A9E), 'P' to Color(0xFFE0B54A), 's' to Color(0xFFFFE08A)),
        ),
        "hat_crown" to Overlay(
            9, TOP_PAD - 1,
            listOf(
                ".o....o....o..",
                "ogo..ogo..ogo.",
                "oggooggggooggo",
                "ogggggrgggggo.",
                "ogGgGgGgGgGgo.",
                ".ooooooooooo..",
            ),
            mapOf('o' to o, 'g' to Color(0xFFE8B53A), 'G' to Color(0xFFB07A1E), 'r' to Color(0xFFC0473A)),
        ),
        "face_glasses" to Overlay(
            10, TOP_PAD + 10,
            listOf(
                ".oooo..oooo.",
                "o....oo....o",
                "o....oo....o",
                ".oooo..oooo.",
            ),
            mapOf('o' to Color(0xFF3A2A1A)),
        ),
        "face_monocle" to Overlay(
            16, TOP_PAD + 10,
            listOf(
                ".oooo.",
                "o....o",
                "o....o",
                ".oooo.",
                "....y.",
                ".....y",
                ".....y",
            ),
            mapOf('o' to Color(0xFFB07A1E), 'y' to Color(0xFFE8B53A)),
        ),
        "neck_scarf" to Overlay(
            10, TOP_PAD + 19,
            listOf(
                "..oooooooo..",
                ".offfffffffo",
                ".oFfFfFfFfFo",
                "..oooooffoo.",
                ".......ffo..",
                ".......fFo..",
                ".......ffo..",
                ".......ooo..",
            ),
            mapOf('o' to o, 'f' to Color(0xFF5E8C3A), 'F' to Color(0xFF3F6A2A)),
        ),
        "neck_amulet" to Overlay(
            12, TOP_PAD + 20,
            listOf(
                "y......y",
                ".y....y.",
                "..y..y..",
                "...oo...",
                "..oaao..",
                "..oAao..",
                "...oo...",
            ),
            mapOf('o' to o, 'y' to Color(0xFFE8B53A), 'a' to Color(0xFFF0A030), 'A' to Color(0xFFC06A10)),
        ),
    )

    /** Avatar with equipped avatar cosmetics, on a grid padded for hats. */
    fun avatar(config: AvatarConfig, equipped: Set<String>): PixelSprite {
        val base = AvatarSprites.build(config)
        val grid = (List(TOP_PAD) { ".".repeat(AvatarSprites.WIDTH) } + base.rows).map { it.toCharArray() }
        val palette = base.palette.toMutableMap()
        var key = 'A'
        equipped.mapNotNull { overlays[it] }.forEach { ov ->
            // Remap overlay keys to fresh chars so palettes never clash.
            val remap = ov.palette.keys.associateWith { (key++).also { while (key in palette || key == '.') key++ } }
            ov.palette.forEach { (c, color) -> palette[remap.getValue(c)] = color }
            ov.rows.forEachIndexed { dy, row ->
                row.forEachIndexed { dx, c ->
                    val y = ov.y + dy; val x = ov.x + dx
                    if (c != '.' && y in grid.indices && x in 0 until AvatarSprites.WIDTH) grid[y][x] = remap.getValue(c)
                }
            }
        }
        return PixelSprite(grid.map { String(it) }, palette)
    }

    val pets: Map<String, PixelSprite> = mapOf(
        "pet_cat" to PixelSprite(
            listOf(
                ".o...o......",
                "oco.oco.....",
                "occcccco....",
                "oceccecco...",
                "occcpccco..o",
                ".occccco..oc",
                "..occcccooco",
                "..occCcCccco",
                "..occcccccco",
                "..oo.oo.oo.o",
            ),
            mapOf('o' to o, 'c' to Color(0xFFD08A3A), 'C' to Color(0xFF9E6228), 'e' to Color(0xFF2E5E2A), 'p' to Color(0xFFE88A9A)),
        ),
        "pet_owl" to PixelSprite(
            listOf(
                ".o......o.",
                ".oooooooo.",
                "obbbbbbbbo",
                "owwbbbbwwo",
                "owebbbbewo",
                "obbbyybbbo",
                "obBbbbbBbo",
                "obBBbbBBbo",
                ".obbbbbbo.",
                "..yo..oy..",
            ),
            mapOf('o' to o, 'b' to Color(0xFF8A6A4A), 'B' to Color(0xFF6A4E34), 'w' to Color.White, 'e' to o, 'y' to Color(0xFFE8A83A)),
        ),
        "pet_slime" to PixelSprite(
            listOf(
                "...oooo...",
                "..oggggo..",
                ".oglggggo.",
                "oggggggggo",
                "ogeggggego",
                "oggggmgggo",
                "oGggggggGo",
                ".oooooooo.",
            ),
            mapOf('o' to Color(0xFF1E4A2A), 'g' to Color(0xFF6CC46A), 'G' to Color(0xFF3E8E4A), 'l' to Color(0xFFC8F0C0), 'e' to o, 'm' to o),
        ),
    )
}
