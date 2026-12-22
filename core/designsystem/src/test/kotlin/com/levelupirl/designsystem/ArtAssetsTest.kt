package com.levelupirl.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.cosmetics.CosmeticCatalog
import com.levelupirl.domain.cosmetics.CosmeticSlot
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.training.Equipment
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/** Checks the bundled art on the JVM (no Android needed). */
class ArtAssetsTest {
    private val assets = File("src/main/assets")
    private fun image(path: String) = ImageIO.read(File(assets, path)) ?: error("missing $path")

    @Test fun everyHairStyleHasArtAndAMatchingMaterialMap() {
        listOf("short", "long", "spiky", "bald").forEach { s ->
            val art = image("avatar/$s.png"); val mat = image("avatar/${s}_mat.png")
            assertEquals(AvatarArt.WIDTH, art.width); assertEquals(AvatarArt.SPRITE_HEIGHT, art.height)
            assertEquals(art.width, mat.width); assertEquals(art.height, mat.height)
            for (y in 0 until art.height) for (x in 0 until art.width) {
                val opaque = art.getRGB(x, y) ushr 24 != 0
                val material = mat.getRGB(x, y) shr 16 and 0xFF
                if (opaque) assertTrue("$s ($x,$y) has no material", material in 1..8)
            }
        }
    }

    @Test fun everyCosmeticHasArtOfTheRightSize() {
        CosmeticCatalog.all.forEach { item ->
            val img = image("cosmetics/${item.id}.png")
            when {
                item.slot.onAvatar -> { assertEquals(item.id, AvatarArt.WIDTH, img.width); assertEquals(item.id, AvatarArt.HEIGHT, img.height) }
                item.slot == CosmeticSlot.PET -> assertTrue(item.id, img.width in 8..40 && img.height in 8..40)
                else -> { assertEquals(item.id, AvatarArt.ROOM_WIDTH, img.width); assertEquals(item.id, AvatarArt.ROOM_HEIGHT, img.height) }
            }
        }
        val room = image("room/attic.png")
        assertEquals(AvatarArt.ROOM_WIDTH, room.width); assertEquals(AvatarArt.ROOM_HEIGHT, room.height)
    }

    @Test fun defaultCharacterIsTheOriginalArt() =
        assertTrue(AvatarPalette.targets(AvatarConfig()).isEmpty())

    @Test fun recolorChangesOnlyTheTargetMaterialAndKeepsShading() {
        val art = image("avatar/short.png"); val mat = image("avatar/short_mat.png")
        val n = art.width * art.height
        val px = IntArray(n) { art.getRGB(it % art.width, it / art.width) }
        val m = IntArray(n) { mat.getRGB(it % art.width, it / art.width) shr 16 and 0xFF }
        val blonde = AvatarPalette.targets(AvatarConfig(hairColor = 2))
        val out = Recolor.apply(px, m, blonde, AvatarPalette.reference)
        for (i in 0 until n) {
            if (m[i] == Material.HAIR) assertNotEquals(px[i], out[i]) else assertEquals(px[i], out[i])
        }
        val hair = (0 until n).filter { m[it] == Material.HAIR }
        val lightest = hair.maxBy { (px[it] shr 16 and 0xFF) + (px[it] shr 8 and 0xFF) }
        val darkest = hair.minBy { (px[it] shr 16 and 0xFF) + (px[it] shr 8 and 0xFF) }
        assertTrue((out[lightest] shr 8 and 0xFF) > (out[darkest] shr 8 and 0xFF))
        assertArrayEquals(px, Recolor.apply(px, m, emptyMap(), AvatarPalette.reference))
    }

    @Test fun everyActivityAndStatHasItsOwnIcon() {
        val icons = ActivityCatalog.all.map { Icons.forActivity(it.id) }
        assertEquals(icons.size, icons.toSet().size)
        (icons + Stat.entries.map { Icons.forStat(it) }).forEach { name ->
            val img = image("icons/$name.png")
            assertTrue(name, img.width in 12..36 && img.height in 12..36)
        }
    }

    @Test fun allEquipmentHasItsOwnIcon() {
        assertEquals(Equipment.entries.size, Equipment.entries.map { it.icon }.toSet().size)
        Equipment.entries.forEach { e ->
            val img = image("icons/${e.icon}.png")
            assertTrue(e.name, img.width in 20..40 && img.height in 14..36)
        }
    }

    @Test fun textColorsAreReadableOnParchment() {
        fun contrast(a: Color, b: Color): Double {
            val (hi, lo) = listOf(a.luminance() + 0.05, b.luminance() + 0.05).sortedDescending()
            return hi / lo
        }
        with(LevelUpColors) {
            listOf(Ink, InkFaded, GoldText, StrText, DexText, IntText, WisText, ChaText).forEach {
                assertTrue("$it ${contrast(it, Parchment)}", contrast(it, Parchment) >= 4.5)
            }
        }
    }
}
