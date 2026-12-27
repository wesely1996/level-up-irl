package com.levelupirl.app.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.levelupirl.app.TestLevelUpApp
import com.levelupirl.data.db.AwardEntity
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.home.HomeSection
import com.levelupirl.domain.home.HomeThing
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Place
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId

/** What the player has at home, and what to do with it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h860dp-xxhdpi", application = TestLevelUpApp::class)
class HomeScreensTest : ScreenTest() {
    private val home get() = app.container.home

    private fun seed(vararg things: HomeThing) = runBlocking {
        app.clock.set(LocalDate.of(2027, 3, 10).atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        app.container.repository.createProfile("Robin", 1990, Sex.MALE, AvatarConfig())
        app.container.workouts.setEquipment(Place.HOME, setOf(Equipment.DUMBBELLS, Equipment.BANDS))
        things.forEach { home.set(it, true) }
    }

    @Test fun overview() {
        seed(HomeThing.COLORED_PENCILS, HomeThing.WATERCOLORS, HomeThing.SCISSORS_GLUE, HomeThing.GUITAR, HomeThing.CARDS, HomeThing.STOVE, HomeThing.OVEN, HomeThing.NOVELS)
        var opened: HomeSection? = null
        show { HomeThingsScreen(onOpen = { opened = it }, onOpenIdeas = {}, onBack = {}) }
        waitForText("ideas are possible")
        snapshot("50-home")
        tap("Arts & crafts\n3")
        assertEquals(HomeSection.ARTS, opened)
        waitForText("Workouts\n2")
    }

    @Test fun tickingThingsAndAddingOwnOnes() {
        seed()
        show { HomeSectionScreen(HomeSection.ARTS, onOpenIdeas = {}, onBack = {}) }
        listOf("Watercolors", "Colored pencils", "Modeling clay", "Watercolors").forEach { tap(it) }
        waitFor { home.things.first().things == setOf(HomeThing.COLORED_PENCILS, HomeThing.CLAY) }
        waitForText("Show 5 ideas")
        compose.onNodeWithText("Drawing").performScrollTo()
        compose.waitForIdle()
        snapshot("51-home-arts")
        compose.onNodeWithText("Add").performScrollTo().assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("Glitter")
        tap("Add")
        waitForText("Glitter")
        waitForText("Show 6 ideas")
        compose.onNodeWithText("Back").performScrollTo()
        compose.waitForIdle()
        snapshot("51-home-arts-own")
        tap("✕")
        waitFor { home.things.first().own.isEmpty() }
    }

    @Test fun ideasForToday() {
        seed(HomeThing.COLORED_PENCILS, HomeThing.GUITAR, HomeThing.CARDS, HomeThing.STOVE, HomeThing.HOUSEPLANTS, HomeThing.GLOBE, HomeThing.HAND_TOOLS)
        var opened: String? = null
        show { IdeasScreen(null, onOpen = { opened = it }, onBack = {}) }
        waitForText(" min · ")
        snapshot("52-ideas")
        tap("Other ideas")
        tap("Music")
        waitForText("Three chords, one song")
        waitForText("With one more thing")
        snapshot("52-ideas-music")
        tap("Three chords, one song")
        assertEquals("three_chords", opened)
    }

    @Test fun doingAnIdeaCountsAsTraining() {
        seed(HomeThing.CARVING_KNIFE)
        var closed = false
        show { IdeaScreen("carve", onBack = { closed = true }) }
        waitForText("Stay safe")
        snapshot("53-idea")
        tap("I did it", scroll = false)
        waitForText("Earns +60 XP")
        tap("Log it")
        assertTrue(closed)
        waitFor { app.container.repository.todaysAwards().first().any { it.source == AwardEntity.SOURCE_ACTIVITY && it.label == "crafts" && it.amount == 60 } }
    }
}
