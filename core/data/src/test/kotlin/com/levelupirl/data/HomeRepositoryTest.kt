package com.levelupirl.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.levelupirl.data.backup.BackupManager
import com.levelupirl.data.db.HomeThingEntity
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.repo.GameRepository
import com.levelupirl.data.repo.HomeRepository
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.home.HomeSection
import com.levelupirl.domain.home.HomeThing
import com.levelupirl.domain.stats.Sex
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeRepositoryTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LevelUpDatabase::class.java).allowMainThreadQueries().build()
    private val home = HomeRepository(db)

    @After fun tearDown() = db.close()

    @Test fun thingsAreAddedAndRemoved() = runTest {
        home.set(HomeThing.GUITAR, true)
        home.set(HomeThing.GUITAR, true)
        home.set(HomeThing.CHESS, true)
        home.set(HomeThing.CHESS, false)
        assertEquals(setOf(HomeThing.GUITAR), home.things.first().things)
    }

    @Test fun ownThingsAreCleanedAndNeverDoubled() = runTest {
        home.addOwn(HomeSection.MUSIC, "  My   banjo ")
        home.addOwn(HomeSection.MUSIC, "my banjo")
        home.addOwn(HomeSection.MUSIC, "   ")
        home.addOwn(HomeSection.ARTS, "x".repeat(100))
        val own = home.things.first().own
        assertEquals(listOf("My banjo", "x".repeat(40)), own.map { it.name })
        home.removeOwn(own.first().id)
        assertEquals(1, home.things.first().own.size)
    }

    @Test fun backupsKeepThem() = runTest {
        GameRepository(db, FakeTime()).createProfile("Robin", 1990, Sex.MALE, AvatarConfig())
        home.set(HomeThing.GUITAR, true)
        home.addOwn(HomeSection.MUSIC, "Banjo")
        val before = home.things.first()
        val text = BackupManager(db).export(0)
        home.set(HomeThing.DRUMS, true)
        BackupManager(db).import(text)
        assertEquals(before, home.things.first())
    }

    @Test fun thingsOfNewerVersionsAreIgnored() = runTest {
        db.homeDao().insertAll(listOf(HomeThingEntity("HOVERBOARD"), HomeThingEntity("own_1", "GARAGE", "Rocket")))
        assertEquals(0, home.things.first().let { it.things.size + it.own.size })
    }
}
