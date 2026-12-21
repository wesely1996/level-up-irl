package com.levelupirl.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.repo.GameRepository
import com.levelupirl.data.repo.GameRepository.BuyResult
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.stats.Sex
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CosmeticsRepositoryTest {
    private lateinit var db: LevelUpDatabase
    private lateinit var repo: GameRepository

    @Before fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = GameRepository(db, FakeTime())
        repo.createProfile("Ari", 1996, Sex.MALE, AvatarConfig())
    }

    @After fun tearDown() = db.close()

    @Test fun buyingSpendsCoinsEquipsAndSwapsWithinSlot() = runTest {
        assertTrue(repo.buyCosmetic("hat_beanie") is BuyResult.NotEnoughCoins)
        repo.logActivity("strength_workout", 1200) // level 5 and plenty of coins
        val before = repo.coins.first()
        assertEquals(BuyResult.Success, repo.buyCosmetic("hat_beanie"))
        assertEquals(before - 150, repo.coins.first())
        assertEquals(BuyResult.AlreadyOwned, repo.buyCosmetic("hat_beanie"))
        assertEquals(BuyResult.Success, repo.buyCosmetic("hat_wizard"))
        val equipped = repo.inventory.first().filter { it.equipped }.map { it.itemId }
        assertEquals(listOf("hat_wizard"), equipped)
        repo.toggleEquipped("hat_beanie")
        assertEquals(listOf("hat_beanie"), repo.inventory.first().filter { it.equipped }.map { it.itemId })
    }

    @Test fun levelGate() = runTest {
        repo.logActivity("reading", 30)
        assertEquals(BuyResult.LevelTooLow(15), repo.buyCosmetic("hat_crown"))
    }

    @Test fun firstActivityUnlocksBadgeAndPaysOnce() = runTest {
        repo.logActivity("reading", 10)
        repo.logActivity("reading", 10)
        val badges = repo.achievements.first().map { it.id }
        assertEquals(listOf("first_step"), badges)
        // 5 + 5 coins from reading + 20 for the badge
        assertEquals(30L, repo.coins.first())
    }
}
