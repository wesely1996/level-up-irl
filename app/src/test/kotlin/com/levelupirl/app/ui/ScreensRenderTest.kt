package com.levelupirl.app.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.levelupirl.app.LevelUpApp
import com.levelupirl.data.db.StatSnapshotEntity
import com.levelupirl.data.db.InventoryEntity
import com.levelupirl.data.coach.LessonReporter
import com.levelupirl.data.db.LessonEntity
import com.sun.net.httpserver.HttpServer
import com.levelupirl.domain.cosmetics.CosmeticCatalog
import com.levelupirl.domain.goals.GoalMetric
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.domain.goals.GoalSpec
import com.levelupirl.domain.progression.XpCurve
import com.levelupirl.domain.coach.LessonText
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.stats.StatCategory
import com.levelupirl.app.ui.assessment.AssessmentScreen
import com.levelupirl.app.ui.assessment.TestScreen
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.levelupirl.designsystem.LevelUpTheme
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.woodPlanks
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
import java.net.InetSocketAddress
import java.time.LocalDate
import java.util.concurrent.LinkedBlockingQueue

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
        repo.createProfile("Robin", 1990, Sex.MALE, AvatarConfig(HairStyle.SHORT, 0, 1, 0, 0))
        val water = repo.addHabit("Drink 2 L of water", SubStat.CARDIO, Difficulty.EASY)
        repo.addHabit("50 push-ups", SubStat.UPPER_BODY, Difficulty.HARD)
        repo.addHabit("Read 30 minutes", SubStat.LANGUAGE, Difficulty.MEDIUM)
        repo.completeHabit(water)
        repo.logActivity("strength_workout", 45)
        repo.logActivity("reading", 30)
        repo.logActivity("drawing", 20)
        repo.addReward("Chocolate bar", 80, repeatable = true)
        repo.addReward("1 hour of gaming", 200, repeatable = true)
        repo.addReward("New board game", 1500, repeatable = false)
        repo.setGoal(GoalPeriod.WEEK, GoalSpec("Reading: 180 min", GoalMetric.ACTIVITY_AMOUNT, 180, listOf("reading"), stat = Stat.INT))
        repo.setGoal(GoalPeriod.MONTH, GoalSpec("Train your body on 16 days", GoalMetric.ACTIVE_DAYS, 16, category = StatCategory.PHYSICAL))
        // Ten days of history for the trend chart.
        val today = repo.today()
        app.container.database.goalDao().upsertSnapshots(
            (1..10).flatMap { d ->
                Stat.entries.mapIndexed { i, stat ->
                    StatSnapshotEntity(today - d, stat.name, 100.0 + (10 - d) * (i - 1) * 0.4 + (d % 3))
                }
            },
        )
    }

    private fun render(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            LevelUpTheme { Box(Modifier.fillMaxSize().woodPlanks()) { content() } }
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

    /** On a new phone, a backup replaces onboarding, and levels reached long ago aren't celebrated again. */
    @Test fun restoringABackupOnTheFirstScreen() {
        val file = File(app.cacheDir, "backup.json")
        runBlocking {
            app.container.repository.createProfile("Robin", 1990, Sex.MALE, AvatarConfig())
            val profiles = app.container.database.profileDao()
            profiles.upsert(profiles.get()!!.copy(totalXp = 5_000))
            file.writeText(app.container.backup.export(0))
            app.container.database.maintenanceDao().clearProfile()
        }
        app.container.settings.seenLevel = 1
        val picker = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
            }
        }
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = picker }
        render("27-restore") {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                val profile by app.container.repository.hasProfile.collectAsState(null)
                if (profile == null) OnboardingScreen() else { InkText("Welcome back"); LevelUpWatcher() }
            }
        }
        compose.onNodeWithText("Restore from backup").performScrollTo().performClick()
        waitForText("Welcome back")
        val level = XpCurve.levelFor(5_000)
        assertTrue(level > 1)
        assertEquals(level, app.container.settings.seenLevel)
        runBlocking { app.container.repository.player.first { it != null } }
        compose.waitForIdle()
        compose.onNodeWithText("Level up!").assertDoesNotExist()
    }

    @Test fun playersUnder13CantStart() {
        val birthday = LocalDate.now().minusYears(13)
        render("28-age") { OnboardingScreen() }
        val fields = compose.onAllNodes(hasSetTextAction())
        fun enter(date: LocalDate) {
            listOf(date.dayOfMonth, date.monthValue, date.year).forEachIndexed { i, n -> fields[i + 1].performScrollTo().performTextReplacement("$n") }
            compose.waitForIdle()
        }
        fields[0].performTextInput("Robin")
        compose.onNodeWithText("Begin adventure").assertIsNotEnabled()

        enter(birthday.plusDays(1)) // turns 13 tomorrow
        compose.onNodeWithText("aged 13 and over", substring = true).assertExists()
        compose.onNodeWithText("Begin adventure").assertIsNotEnabled()
        snapshot("28-age")

        fields[1].performTextReplacement("32")
        compose.onNodeWithText("Please enter a valid date.").assertExists()
        compose.onNodeWithText("Begin adventure").assertIsNotEnabled()

        enter(birthday)
        compose.onNodeWithText("aged 13 and over", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Begin adventure").performScrollTo().assertIsEnabled().performClick()
        val saved = runBlocking { app.container.repository.hasProfile.first { it != null }!! }
        assertEquals(birthday.year, saved.birthYear)
    }

    @Test fun characterSheet() {
        seed()
        render("02-character-sheet") { MainScreen(onOpenSettings = {}, onEditAvatar = {}) }
        waitForText("Robin")
        snapshot("02-character-sheet")
        compose.onAllNodesWithText("STR")[0].performClick()
        compose.waitForIdle()
        snapshot("03-character-sheet-substats")
    }

    @Test fun goalPicker() {
        runBlocking { app.container.repository.createProfile("Robin", 1990, Sex.MALE, AvatarConfig()) }
        render("14-goal-picker") { GoalPickerScreen(GoalPeriod.WEEK) }
        waitForText("Seal the goal")
        waitForText("Train your body")
        snapshot("14-goal-picker")
    }

    @Test fun characterSheetTrends() {
        seed()
        render("15-trends") { CharacterSheetScreen(onOpenSettings = {}, onEditAvatar = {}, onOpenAssessment = {}) }
        waitForText("Stat trends")
        compose.onNodeWithText("Stat trends · 30 days").performScrollTo()
        compose.waitForIdle()
        snapshot("15-trends")
    }

    @Test fun habits() {
        seed()
        render("04-habits") { MainScreen(onOpenSettings = {}, onEditAvatar = {}) }
        compose.onNodeWithText("Quests").performClick()
        waitForText("50 push-ups")
        waitForText("Today's quests")
        snapshot("04-habits")
    }

    @Test fun activityLog() {
        seed()
        render("05-log") { MainScreen(onOpenSettings = {}, onEditAvatar = {}) }
        compose.onNodeWithText("Log").performClick()
        waitForText("Strength workout · 45")
        snapshot("05-log")
        listOf("Mental", "Creative & social").forEachIndexed { i, tab ->
            compose.onNodeWithText(tab).performClick()
            compose.waitForIdle()
            snapshot("05-log-${i + 2}")
        }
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

    /** Rotating the phone recreates the screen: answers stay, and the result is still shown afterwards. */
    @Test fun rotatingDuringATestKeepsAnswersAndResult() {
        seed()
        val restore = StateRestorationTester(compose)
        restore.setContent { LevelUpTheme { TestScreen("social_self", onDone = {}, onNextTest = {}) } }
        compose.onNodeWithText("I'm ready, start").performClick()
        repeat(2) { compose.onNodeWithText("3").performClick(); compose.waitForIdle() }
        waitForText("3 / 5")
        restore.emulateSavedInstanceStateRestore()
        waitForText("3 / 5")
        repeat(3) { compose.onNodeWithText("3").performClick(); compose.waitForIdle() }
        waitForText("Result")
        restore.emulateSavedInstanceStateRestore()
        waitForText("Result")
        assertEquals(0, compose.onAllNodesWithText("wasn't saved", substring = true).fetchSemanticsNodes().size)
        assertEquals(1, runBlocking { app.container.database.assessmentDao().allResults().size })
    }

    /** The reaction test counts when the finger lands; the release must not count as a second tap. */
    @Test fun reactionTestCountsTouchDown() {
        seed()
        render("23-reaction") { TestScreen("reaction_time", onDone = {}, onNextTest = {}) }
        compose.onNodeWithText("I'm ready, start").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Wait for gold…").performTouchInput { down(center) }
        compose.waitForIdle()
        compose.onNodeWithText("Too early! Tap to retry").performTouchInput { up() }
        compose.waitForIdle()
        compose.onNodeWithText("Too early! Tap to retry").performTouchInput { down(center); up() }
        repeat(2) { round ->
            compose.waitForIdle() // let the tap start the new wait before moving the clock
            compose.mainClock.advanceTimeBy(4_100)
            compose.waitForIdle()
            compose.onNodeWithText("Round ${round + 1} of 5").assertExists()
            compose.onNodeWithText("TAP!").performTouchInput { down(center) }
            compose.waitForIdle()
            compose.onNodeWithText("Round ${round + 2} of 5").assertExists()
            compose.onNodeWithText("Wait for gold…").performTouchInput { up() }
            compose.waitForIdle()
            compose.onNodeWithText("Wait for gold…").assertExists()
        }
    }

    private fun furnish(vararg ids: String) = runBlocking {
        app.container.database.cosmeticDao().upsertItems(
            ids.map { id -> InventoryEntity(id, CosmeticCatalog.find(id)!!.slot.name, equipped = true, ownedAt = 0) },
        )
    }

    @Test fun furnishedRoom() {
        seed()
        furnish("hat_wizard", "face_glasses", "neck_scarf", "pet_cat", "shelf_trophies", "seat_cushion", "plant_cactus", "light_candles", "rug_royal", "wall_painting")
        render("16-room") { CharacterSheetScreen(onOpenSettings = {}, onEditAvatar = {}, onOpenAssessment = {}) }
        waitForText("Robin")
        snapshot("16-room")
    }

    @Test fun furnishedRoomTwo() {
        seed()
        furnish("hat_crown", "neck_scarf", "pet_owl", "shelf_globe", "seat_beanbag", "plant_monstera", "light_fairy", "rug_green", "wall_map")
        render("21-room") { CharacterSheetScreen(onOpenSettings = {}, onEditAvatar = {}, onOpenAssessment = {}) }
        waitForText("Robin")
        snapshot("21-room")
    }

    @Test fun mentalTestIntro() {
        seed()
        render("22-mental-intro") { TestScreen("quiz_science", onDone = {}, onNextTest = {}) }
    }

    @Test fun cosmeticsShop() {
        seed()
        furnish("hat_beanie", "rug_green")
        render("17-cosmetics") { RewardsScreen() }
        waitForText("Cosmetics")
        compose.onNodeWithText("Cosmetics").performScrollTo()
        compose.waitForIdle()
        snapshot("17-cosmetics")
    }

    private fun cacheLibrary() {
        File(app.filesDir, "lesson-manifest.json").writeText(File("../content/lessons/manifest.json").readText())
    }

    @Test fun coach() {
        seed()
        cacheLibrary()
        render("18-coach") { CoachScreen(onOpenLesson = {}, onOpenAssessment = {}, onOpenAiSettings = {}) }
        waitForText("Picked for you")
        snapshot("18-coach")
        compose.onNodeWithText("WIS").performScrollTo().performClick()
        waitForText("Cracking Clue Puzzles")
        compose.onNodeWithText("Cracking Clue Puzzles").performScrollTo()
        compose.waitForIdle()
        snapshot("18-coach-library")
    }

    @Test fun equipmentRoom() {
        render("24-equipment") { EquipmentScreen(onBack = {}) }
        listOf("Dumbbells", "Bench", "Pull-up bar", "Resistance bands").forEach {
            compose.onNodeWithText(it).performScrollTo().performClick()
        }
        compose.waitForIdle()
        assertEquals(
            setOf(Equipment.DUMBBELLS, Equipment.BENCH, Equipment.PULL_UP_BAR, Equipment.BANDS),
            app.container.settings.current().equipment,
        )
        compose.onNodeWithText("Clear all").performScrollTo()
        compose.waitForIdle()
        snapshot("24-equipment")
    }

    @Test fun trainingRoom() {
        seed()
        app.container.settings.update { it.copy(equipment = setOf(Equipment.DUMBBELLS, Equipment.BENCH, Equipment.PULL_UP_BAR)) }
        render("25-training") { TrainingScreen(onOpenEquipment = {}, onBack = {}) }
        waitForText("Create my workout")
        snapshot("25-training")
        compose.onNodeWithText("Create my workout").performScrollTo().performClick()
        waitForText("Finish with 0")
        val first = app.container.settings.workout!!.items.first().exercise
        compose.onNodeWithContentDescription(first.name).performClick()
        waitForText("Finish with 1")
        compose.waitForIdle()
        snapshot("26-workout")
        val second = app.container.settings.workout!!.items[1].exercise
        compose.onNodeWithText(second.name).performClick()
        waitForText(second.how)
        compose.onNodeWithText("Swap for another exercise").performClick()
        compose.waitUntil(5_000) { app.container.settings.workout!!.items[1].exercise != second }
        waitForText("Finish with 1")
        compose.onNodeWithText("Finish with 1", substring = true).performScrollTo().performClick()
        waitForText("Logged as Strength workout")
        assertEquals(null, app.container.settings.workout)
    }

    @Test fun lessonReader() {
        seed()
        runBlocking {
            app.container.database.lessonDao().upsert(
                LessonEntity("str-core-basics", "A Strong Core", "CORE", LessonEntity.SOURCE_LIBRARY, File("../content/lessons/str-core-basics.md").readText(), 0, 0),
            )
        }
        render("19-lesson") { LessonScreen("str-core-basics", onBack = {}) }
        waitForText("A Strong Core")
        snapshot("19-lesson")
        compose.onAllNodesWithText("Think first, then tap for the answer")[0].performScrollTo().performClick()
        waitForText("Keeping your spine steady")
        val tasks = LessonText.tasks(File("../content/lessons/str-core-basics.md").readText())
        tasks.forEach { compose.onNodeWithText(it).performScrollTo().performClick() }
        waitForText("Lesson finished")
        compose.onNodeWithText("Lesson finished", substring = true).performScrollTo()
        compose.waitForIdle()
        snapshot("19-lesson-2")
        compose.waitUntil(5_000) { runBlocking { app.container.lessons.finished.first() } == setOf("str-core-basics") }
    }

    /** Without its dialog: Robolectric never gets idle while a dialog shows a text field. */
    @Test fun reportingAnAiLesson() {
        val lesson = LessonEntity("ai-1", "Better Focus", "WORKING_MEMORY", LessonEntity.SOURCE_AI, "# Better Focus\n\nPut your phone away.", 0, 0)
        val requests = LinkedBlockingQueue<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { call ->
            requests.add(call.requestBody.bufferedReader().readText())
            call.sendResponseHeaders(if (requests.size == 1) 500 else 200, -1)
            call.close()
        }
        server.start()
        try {
            val reporter = LessonReporter.of("http://127.0.0.1:${server.address.port}/f/viewform?entry.1=REASON&entry.2=NOTE&entry.3=LESSON&entry.4=VERSION")!!
            var deleted = false
            render("29-report") { PixelPanel { ReportLesson(lesson, reporter, onClose = {}, onDelete = { deleted = true }) } }
            compose.onNodeWithText("Send report").assertIsNotEnabled()
            compose.onNodeWithText("Dangerous advice").performClick()
            compose.waitForIdle()
            snapshot("29-report")
            compose.onNodeWithText("Send report").performClick()
            waitForText("Couldn't send the report")
            compose.onNodeWithText("Send report").performClick()
            waitForText("Do you want to delete this lesson?")
            assertEquals(2, requests.size)
            assertTrue(requests.last().startsWith("entry.1=Dangerous+advice&entry.2=&entry.3=%23+Better+Focus"))
            compose.onNodeWithText("Delete").performClick()
            assertTrue(deleted)
        } finally {
            server.stop(0)
        }
    }

    @Test fun aiLessonsCanBeReportedAndDeletedInTheCorner() {
        seed()
        val reporter = LessonReporter.of("https://example.com/viewform?entry.1=REASON&entry.2=NOTE&entry.3=LESSON&entry.4=VERSION")
        val dao = app.container.database.lessonDao()
        val text = File("../content/lessons/wis-working-memory.md").readText()
        runBlocking {
            dao.upsert(LessonEntity("ai", "Focus", "WORKING_MEMORY", LessonEntity.SOURCE_AI, text, 0, 0))
            dao.upsert(LessonEntity("lib", "Memory", "WORKING_MEMORY", LessonEntity.SOURCE_LIBRARY, text, 0, 0))
        }
        var shown by mutableStateOf("lib" to reporter)
        var closed = false
        render("30-ai-lesson") { key(shown) { LessonScreen(shown.first, onBack = { closed = true }, reporter = shown.second) } }
        waitForText("Keep this lesson")
        compose.onNodeWithContentDescription("Report this lesson").assertDoesNotExist()
        compose.onNodeWithContentDescription("Delete this lesson").assertDoesNotExist()

        shown = "ai" to null // no report form set up
        waitForText("Written just for you")
        compose.onNodeWithContentDescription("Report this lesson").assertDoesNotExist()
        compose.onNodeWithContentDescription("Delete this lesson").assertExists()

        shown = "ai" to reporter
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Report this lesson").fetchSemanticsNodes().isNotEmpty() }
        snapshot("30-ai-lesson")
        compose.onNodeWithContentDescription("Delete this lesson").performClick()
        waitForText("Delete this lesson?".uppercase())
        compose.onNodeWithText("Delete").performClick()
        compose.waitUntil(5_000) { runBlocking { dao.all().map { it.id } } == listOf("lib") }
        assertTrue(closed)
    }

    @Test fun aiSettings() {
        seed()
        render("20-ai-settings") { AiSettingsScreen(onBack = {}) }
        compose.onNodeWithText("Claude (Anthropic)").performClick()
        compose.waitForIdle()
        snapshot("20-ai-settings")
    }
}
