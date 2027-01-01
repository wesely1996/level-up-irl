package com.levelupirl.app

import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.levelupirl.app.training.WorkoutService
import com.levelupirl.data.db.AwardEntity
import com.levelupirl.designsystem.BodyMapArt
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.goals.GoalMetric
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.domain.goals.GoalSpec
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.training.DoneSet
import com.levelupirl.domain.training.PlanItem
import com.levelupirl.domain.training.Session
import com.levelupirl.domain.training.StepKind
import com.levelupirl.domain.training.WorkoutPlan
import com.levelupirl.domain.training.WorkoutSpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The whole way through the real app: from the Log tab to the summary, and by the notification. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h860dp-xxhdpi", application = TestLevelUpApp::class)
class WorkoutFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<TestLevelUpApp>()
    private val player = app.container.player
    private val plan = WorkoutPlan("Short one", WorkoutSpec(), listOf(PlanItem("squat", 1, 12, rest = 30), PlanItem("push_up", 1, 10, rest = 30)))

    @Before fun seed() = runBlocking {
        val repo = app.container.repository
        app.clock.set(System.currentTimeMillis())
        repo.createProfile("Robin", 1990, Sex.MALE, AvatarConfig(), 180.0, 80.0)
        repo.setGoal(GoalPeriod.WEEK, GoalSpec("Reading: 180 min", GoalMetric.ACTIVITY_AMOUNT, 180, listOf("reading")))
        repo.setGoal(GoalPeriod.MONTH, GoalSpec("Reading: 600 min", GoalMetric.ACTIVITY_AMOUNT, 600, listOf("reading")))
        listOf("asked_notifications", "safety_seen", "asked_body").forEach(app.container.settings::setFlag)
    }

    private fun waitFor(text: String) = try {
        compose.waitUntil(10_000) { compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    } catch (e: ComposeTimeoutException) {
        val shown = compose.onAllNodes(hasText("", substring = true)).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
        throw AssertionError("\"$text\" isn't on the screen, only: ${shown.joinToString(" | ")}", e)
    }

    private fun tap(text: String, scroll: Boolean = true) {
        waitFor(text)
        compose.onNodeWithText(text).let { if (scroll) it.performScrollTo() else it }.performClick()
        compose.waitForIdle()
    }

    @Test fun fromTheLogToTheSummaryAndBack() {
        ActivityScenario.launch(MainActivity::class.java).use {
            tap("Log", scroll = false)
            tap("Training hall: workouts & programs")
            tap("Strength")
            waitFor("exercises")
            tap("Show my workout", scroll = false)
            tap("Start", scroll = false)
            waitFor("WARM-UP")
            assertEquals(WorkoutService::class.java.name, shadowOf(app).nextStartedService.component!!.className)
            tap("Menu", scroll = false)
            tap("Skip the warm-up", scroll = false)
            app.clock.add(60)
            compose.runOnIdle { while (player.running.value!!.step!!.kind != StepKind.SET) player.skip(player.running.value!!.session.index) }
            waitFor("Set 1 of")
            app.clock.add(600)
            compose.runOnIdle {
                val r = player.running.value!!
                player.next(r.session.index, DoneSet(r.step!!.exerciseId!!, r.step!!.item, reps = 12))
                player.finish()
            }
            waitFor("WORKOUT DONE!")
            tap("Great")
            waitFor("TRAINING HALL")
            waitFor("This week")
            tap("Back")
            waitFor("ACTIVITY LOG")
            assertEquals(1, runBlocking { app.container.repository.todaysAwards().first() }.count { it.source == AwardEntity.SOURCE_ACTIVITY })
        }
    }

    @Test fun theBodyMapFitsTheCharacter() {
        runBlocking { app.container.repository.createProfile("Robin", 1990, Sex.FEMALE, AvatarConfig(), 170.0, 65.0) }
        ActivityScenario.launch(MainActivity::class.java).use {
            tap("Log", scroll = false)
            tap("Training hall: workouts & programs")
            tap("Strength")
            waitFor("exercises")
            tap("Single muscles")
            tap("Glutes")
            fun chosen(name: String) = compose.onNodeWithText(name).fetchSemanticsNode().config[SemanticsProperties.Selected]
            assertTrue(chosen("Chest"))
            // Here the sports top covers the chest. On the male figure it would be the abs.
            compose.onNodeWithContentDescription("Body map, front", substring = true).performScrollTo().performTouchInput {
                click(percentOffset(49.5f / BodyMapArt.WIDTH, 68.5f / BodyMapArt.HEIGHT))
            }
            compose.waitForIdle()
            assertEquals(listOf(false, false, true), listOf("Chest", "Abs", "Glutes").map(::chosen))
        }
    }

    @Test fun fromTheLogToAnIdeaAndBack() {
        ActivityScenario.launch(MainActivity::class.java).use {
            tap("Log", scroll = false)
            tap("Home equipment & ideas")
            waitFor("HOME EQUIPMENT")
            tap("Workouts\n–")
            waitFor("EQUIPMENT ROOM")
            tap("Done")
            tap("Music\n–")
            tap("Harmonica")
            tap("Show 3 ideas", scroll = false)
            tap("Learn a tune by ear")
            tap("I did it", scroll = false)
            tap("Log it")
            waitFor("With one more thing")
            tap("Back")
            tap("Back")
            waitFor("Music\n1")
            tap("Back")
            waitFor("Music practice · 25 min")
        }
    }

    @Test fun theNotificationOpensTheRunningWorkout() {
        runBlocking { player.start(plan) }
        val intent = Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_WORKOUT, true)
        ActivityScenario.launch<MainActivity>(intent).use {
            waitFor("Squats")
            waitFor("Set done")
            tap("Menu", scroll = false)
            tap("Delete this workout", scroll = false)
            tap("Delete this workout", scroll = false)
            waitFor("Hero")
            assertNull(player.running.value)
        }
    }

    @Test fun theNotificationControlsTheWorkout() {
        runBlocking { player.start(plan) }
        val controller = Robolectric.buildService(WorkoutService::class.java).create().startCommand(0, 1)
        val manager = app.getSystemService(NotificationManager::class.java)
        fun notification() = manager.activeNotifications.single().notification
        fun title() = notification().extras.getString("android.title")
        fun press(name: String) {
            val action = notification().actions.single { it.title == name }
            controller.withIntent(shadowOf(action.actionIntent).savedIntent).startCommand(0, 2)
        }
        assertEquals("Squats", title())
        press("Done")
        assertEquals("What was planned counts", 12, player.running.value!!.session.done.single().reps)
        assertEquals("Rest", title())
        press("Pause")
        assertTrue(player.running.value!!.session.isPaused)
        assertEquals("Paused: Rest", title())
        press("Go on")
        press("Skip")
        assertEquals("Push-ups", title())
        controller.destroy()
    }

    @Test fun startingAnotherWorkoutAsksFirst() {
        runBlocking { player.start(plan) }
        ActivityScenario.launch(MainActivity::class.java).use {
            tap("Log", scroll = false)
            tap("Continue your workout")
            tap("Menu", scroll = false)
            tap("Leave it running", scroll = false)
            waitFor("In progress")
            repeat(2) { round ->
                tap("Strength")
                waitFor("exercises · ")
                tap("Show my workout", scroll = false)
                tap("Start", scroll = false)
                waitFor("is still running")
                if (round == 0) {
                    tap("Go back to the other", scroll = false)
                    waitFor("Squats")
                    assertEquals(plan.title, player.running.value!!.plan.title)
                    tap("Menu", scroll = false)
                    tap("Leave it running", scroll = false)
                } else {
                    tap("Start this one", scroll = false)
                    waitFor("WARM-UP")
                }
            }
            assertTrue(player.running.value!!.plan.title != plan.title)
        }
    }

    /** Android closed the app while the notification stayed. */
    @Test fun theNotificationWakesAClosedApp() {
        val session = Session(plan, app.clock.nowMillis())
        runBlocking { app.container.workouts.saveSession(session) }
        val intent = Intent(app, WorkoutService::class.java).setAction(WorkoutService.ACTION_PAUSE)
        val controller = Robolectric.buildService(WorkoutService::class.java, intent).create().startCommand(0, 1)
        compose.waitUntil(5_000) { shadowOf(Looper.getMainLooper()).idle(); player.running.value?.session?.isPaused == true }
        controller.destroy()
    }
}
