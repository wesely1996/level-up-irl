package com.levelupirl.designsystem

import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.avatar.HairStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarSpritesTest {
    @Test fun everyStyleHasTheSameSize() {
        HairStyle.entries.forEach { style ->
            val rows = AvatarSprites.rows(style)
            assertEquals(AvatarSprites.HEIGHT, rows.size)
            rows.forEachIndexed { i, row -> assertEquals("$style row $i", AvatarSprites.WIDTH, row.length) }
        }
    }

    @Test fun everyKeyHasAColor() {
        HairStyle.entries.forEach { style ->
            val sprite = AvatarSprites.build(AvatarConfig(hairStyle = style))
            val keys = sprite.rows.joinToString("").toSet() - '.'
            assertTrue("$style missing ${keys - sprite.palette.keys}", sprite.palette.keys.containsAll(keys))
        }
    }

    @Test fun bodyIsSymmetric() {
        // Below the hair, the silhouette mirrors left/right.
        AvatarSprites.rows(HairStyle.BALD).drop(24).forEachIndexed { i, row ->
            val mask = row.map { it != '.' }
            assertEquals("row ${i + 24}: '$row'", mask, mask.reversed())
        }
    }
}
