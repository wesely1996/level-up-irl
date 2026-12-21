package com.levelupirl.designsystem

import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.cosmetics.CosmeticCatalog
import com.levelupirl.domain.cosmetics.CosmeticSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CosmeticSpritesTest {
    @Test fun everyAvatarItemChangesTheSpriteAndKeepsItRectangular() {
        val plain = CosmeticSprites.avatar(AvatarConfig(), emptySet())
        CosmeticCatalog.all.filter { it.slot.onAvatar }.forEach { item ->
            val dressed = CosmeticSprites.avatar(AvatarConfig(), setOf(item.id))
            assertNotEquals(item.id, plain.rows, dressed.rows)
            dressed.rows.forEach { assertEquals(item.id, AvatarSprites.WIDTH, it.length) }
            val keys = dressed.rows.joinToString("").toSet() - '.'
            assertTrue(item.id, dressed.palette.keys.containsAll(keys))
        }
    }

    @Test fun everyPetHasASprite() {
        CosmeticCatalog.all.filter { it.slot == CosmeticSlot.PET }.forEach { pet ->
            val s = CosmeticSprites.pets[pet.id]!!
            s.rows.forEach { assertEquals(pet.id, s.width, it.length) }
        }
    }

    @Test fun allAvatarItemsTogether() {
        val all = CosmeticCatalog.all.filter { it.slot.onAvatar }.map { it.id }.toSet()
        val s = CosmeticSprites.avatar(AvatarConfig(), all)
        val keys = s.rows.joinToString("").toSet() - '.'
        assertTrue(s.palette.keys.containsAll(keys))
    }
}
