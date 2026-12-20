package com.levelupirl.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.levelupirl.app.LevelUpApp
import com.levelupirl.app.ui.assessment.AssessmentScreen
import com.levelupirl.app.ui.assessment.TestScreen
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.LevelUpTheme
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.avatar.HairStyle
import com.levelupirl.domain.economy.Difficulty
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.stats.SubStat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Test application that skips WorkManager scheduling. */
class TestLevelUpApp : LevelUpApp() {
    override fun scheduleBackgroundWork() = Unit
}

/**
 * Smoke-tests that every screen composes with real data, and writes screenshots to
 * build/screenshots (Robolectric native graphics) for visual review.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h860dp-xxhdpi", application = TestLevelUpApp::class)
class ScreensRenderTest {
    @get:Rule val compose = createComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<LevelUpApp>()

    private fun seed() = runBlocking {
        val repo = app.container.repository
        repo.createProfile("Nikola", 1996, Sex.MALE, AvatarConfig(HairStyle.SHORT, 0, 1, 0, 0))
        val water = repo.addHabit("Drink 2 L of water", SubStat.SELF_REGULATION, Difficulty.EASY)
        repo.addHabit("50 push-ups", SubStat.UPPER_BODY, Difficulty.HARD)
        repo.addHabit("Read 30 minutes", SubStat.LANGUAGE, Difficulty.MEDIUM)
        repo.completeHabit(water)
        repo.logActivity("strength_workout", 45)
        repo.logActivity("reading", 30)
        repo.logActivity("drawing", 20)
        repo.addReward("Chocolate bar", 80, repeatable = true)
        repo.addReward("1 hour of gaming", 200, repeatable = true)
        repo.addReward("New board game", 1500, repeatable = false)
    }

    private fun render(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            LevelUpTheme { Box(Modifier.fillMaxSize().background(LevelUpColors.Wood)) { content() } }
        }
        compose.waitForIdle()
        snapshot(name)
    }

    /** Room delivers queries on its own threads, which Compose's idling doesn't track. */
    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun snapshot(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun onboarding() = render("01-onboarding") { OnboardingScreen() }

    @Test fun characterSheet() {
        seed()
        render("02-character-sheet") { MainScreen(onOpenSettings = {}, onEditAvatar = {}) }
        waitForText("Nikola")
        snapshot("02-character-sheet")
        compose.onNodeWithText("STR").performClick()
        compose.waitForIdle()
        snapshot("03-character-sheet-substats")
    }

    @Test fun habits() {
        seed()
        render("04-habits") { MainScreen(onOpenSettings = {}, onEditAvatar = {}) }
        compose.onNodeWithText("Habits").performClick()
        waitForText("50 push-ups")
        snapshot("04-habits")
    }

    @Test fun activityLog() {
        seed()
        render("05-log") { MainScreen(onOpenSettings = {}, onEditAvatar = {}) }
        compose.onNodeWithText("Log").performClick()
        waitForText("Strength workout · 45")
        snapshot("05-log")
    }

    @Test fun shop() {
        seed()
        render("06-shop") { MainScreen(onOpenSettings = {}, onEditAvatar = {}) }
        compose.onNodeWithText("Shop").performClick()
        waitForText("Chocolate bar")
        snapshot("06-shop")
    }

    @Test fun settings() {
        seed()
        render("07-settings") { SettingsScreen(onBack = {}) }
    }

    @Test fun assessmentBattery() {
        seed()
        runBlocking { app.container.repository.recordTestResult("push_ups_max", 31.0) }
        render("08-assessment") { AssessmentScreen(onStartTest = {}, onBack = {}) }
        waitForText("scored")
        snapshot("08-assessment")
    }

    @Test fun testIntro() {
        seed()
        render("09-test-intro") { TestScreen("push_ups_max", onDone = {}, onNextTest = {}) }
    }

    @Test fun quizQuestion() {
        seed()
        render("10-quiz") { TestScreen("quiz_science", onDone = {}, onNextTest = {}) }
        compose.onNodeWithText("I'm ready, start").performClick()
        waitForText("Question 1 / 10")
        snapshot("10-quiz")
    }

    @Test fun emotionFaces() {
        seed()
        render("11-emotions") { TestScreen("emotion_faces", onDone = {}, onNextTest = {}) }
        compose.onNodeWithText("I'm ready, start").performClick()
        waitForText("How does this person feel?")
        snapshot("11-emotions")
    }

    @Test fun completingASelfReportTestSavesTheScore() {
        seed()
        render("12-likert") { TestScreen("social_self", onDone = {}, onNextTest = {}) }
        compose.onNodeWithText("I'm ready, start").performClick()
        compose.waitForIdle()
        snapshot("12-likert")
        // Answer 5 to positive items and 1 to reverse-coded ones would be max; answer 3 throughout → raw 3.0
        repeat(5) {
            compose.onNodeWithText("3").performClick()
            compose.waitForIdle()
        }
        waitForText("Result")
        snapshot("13-result")
        val result = runBlocking { app.container.repository.latestTestResults.first().getValue("social_self") }
        assertEquals(3.0, result.raw, 1e-9)
    }
}
