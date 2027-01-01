package com.levelupirl.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.levelupirl.app.ui.AvatarEditScreen
import com.levelupirl.app.ui.GoalPickerScreen
import com.levelupirl.app.ui.AiSettingsScreen
import com.levelupirl.app.ui.LessonScreen
import com.levelupirl.app.ui.training.PLAY
import com.levelupirl.app.ui.homeRoutes
import com.levelupirl.app.ui.training.openPlayer
import com.levelupirl.app.ui.training.openSummary
import com.levelupirl.app.ui.training.trainingRoutes
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.domain.stats.Sex
import com.levelupirl.app.ui.MainScreen
import com.levelupirl.app.ui.OnboardingScreen
import com.levelupirl.app.ui.SettingsScreen
import com.levelupirl.app.ui.assessment.AssessmentScreen
import com.levelupirl.app.ui.assessment.TestScreen
import com.levelupirl.designsystem.LevelUpTheme
import com.levelupirl.designsystem.LocalBodySex
import com.levelupirl.designsystem.woodPlanks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** The player tapped the notification of a running workout. */
    private val workoutAsked = MutableStateFlow(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasExtra(EXTRA_WORKOUT)) workoutAsked.value = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val repository = container.repository
        val player = container.player
        if (savedInstanceState == null && intent.hasExtra(EXTRA_WORKOUT)) workoutAsked.value = true
        lifecycleScope.launch { player.restore() }
        lifecycleScope.launch {
            // On every return to the app, and when the day changes while it is open.
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                repository.todayFlow.collect { container.launch { runDailyTick() } }
            }
        }
        setContent {
            LevelUpTheme {
                Box(Modifier.fillMaxSize().woodPlanks().safeDrawingPadding()) {
                    val character by remember { repository.hasProfile.map { Character(it?.let { p -> Sex.valueOf(p.sex) }) } }.collectAsStateWithLifecycle(null)
                    val goalGate by remember { repository.periodNeedingGoal().map { GoalGate(it) } }.collectAsStateWithLifecycle(null)
                    val sex = character?.sex
                    when {
                        character == null -> Unit
                        sex == null -> OnboardingScreen()
                        else -> CompositionLocalProvider(LocalBodySex provides sex) {
                            val nav = rememberNavController()
                            LaunchedEffect(nav) {
                                workoutAsked.filter { it }.collect {
                                    workoutAsked.value = false
                                    player.restore()
                                    if (player.running.value != null) nav.openPlayer()
                                }
                            }
                            LaunchedEffect(nav) {
                                player.finished.filterNotNull().collect { finished ->
                                    player.seenFinished()
                                    if (finished.id != null) nav.openSummary(finished.id) else nav.popBackStack(PLAY, inclusive = true)
                                }
                            }
                            NavHost(navController = nav, startDestination = "main") {
                                composable("main") {
                                    // The week's and month's goals must be chosen before playing on. Asked only here,
                                    // so a new week never interrupts a running test or a lesson.
                                    val gate = goalGate ?: return@composable
                                    if (gate.needed != null) GoalPickerScreen(gate.needed) else MainScreen(
                                        onOpenSettings = { nav.navigate("settings") },
                                        onEditAvatar = { nav.navigate("avatar") },
                                        onOpenAssessment = { nav.navigate("assessment") },
                                        onOpenLesson = { nav.navigate("lesson/$it") },
                                        onOpenAiSettings = { nav.navigate("ai") },
                                        onOpenThings = { nav.navigate("things") },
                                        onOpenTraining = {
                                            nav.navigate("training")
                                            if (player.running.value != null) nav.openPlayer()
                                        },
                                    )
                                }
                                composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
                                composable("lesson/{id}") { entry ->
                                    LessonScreen(entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
                                }
                                trainingRoutes(nav)
                                homeRoutes(nav)
                                composable("ai") { AiSettingsScreen(onBack = { nav.popBackStack() }) }
                                composable("avatar") { AvatarEditScreen(onDone = { nav.popBackStack() }) }
                                composable("assessment") {
                                    AssessmentScreen(
                                        onStartTest = { nav.navigate("test/$it") },
                                        onBack = { nav.popBackStack() },
                                    )
                                }
                                composable("test/{id}") { entry ->
                                    TestScreen(
                                        testId = entry.arguments?.getString("id").orEmpty(),
                                        onDone = { nav.popBackStack() },
                                        onNextTest = { next ->
                                            nav.navigate("test/$next") { popUpTo("assessment") }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** The character, once that is known. Without a sex there is none yet. */
    private data class Character(val sex: Sex?)

    /** Which goal still has to be picked, once that is known. */
    private class GoalGate(val needed: GoalPeriod?)

    companion object {
        const val EXTRA_WORKOUT = "workout"
    }
}
