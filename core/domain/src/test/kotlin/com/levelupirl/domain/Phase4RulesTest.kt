package com.levelupirl.domain

import com.levelupirl.domain.achievements.Achievements
import com.levelupirl.domain.achievements.Journey
import com.levelupirl.domain.cosmetics.CosmeticCatalog
import com.levelupirl.domain.cosmetics.CosmeticSlot
import com.levelupirl.domain.cosmetics.RoomTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4RulesTest {
    @Test fun catalogIdsUniqueAndEverySlotHasAnItem() {
        assertEquals(CosmeticCatalog.all.size, CosmeticCatalog.all.map { it.id }.toSet().size)
        assertEquals(CosmeticSlot.entries.toSet(), CosmeticCatalog.all.map { it.slot }.toSet())
    }

    @Test fun roomGrowsWithLevel() {
        assertEquals(RoomTier.ATTIC, RoomTier.forLevel(1))
        assertEquals(RoomTier.STUDY, RoomTier.forLevel(9))
        assertEquals(RoomTier.TOWER, RoomTier.forLevel(40))
    }

    @Test fun achievements() {
        assertTrue(Achievements.earnedBy(Journey()).isEmpty())
        val j = Journey(level = 10, activitiesLogged = 1, bestStreak = 8, testsTaken = 20, totalTests = 20)
        assertEquals(
            setOf("first_step", "streak_7", "level_5", "level_10", "first_test", "full_check"),
            Achievements.earnedBy(j),
        )
        assertEquals(Achievements.all.size, Achievements.all.map { it.id }.toSet().size)
    }
}
