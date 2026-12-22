package com.levelupirl.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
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
import com.levelupirl.app.ui.EquipmentScreen
import com.levelupirl.app.ui.LessonScreen
import com.levelupirl.app.ui.TrainingScreen
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.app.ui.MainScreen
import com.levelupirl.app.ui.OnboardingScreen
import com.levelupirl.app.ui.SettingsScreen
import com.levelupirl.app.ui.assessment.AssessmentScreen
import com.levelupirl.app.ui.assessment.TestScreen
import com.levelupirl.designsystem.LevelUpTheme
import com.levelupirl.designsystem.woodPlanks
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val repository = container.repository
        lifecycleScope.launch {
            // On every return to the app, and when the day changes while it is open.
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                repository.todayFlow.collect { container.launch { runDailyTick() } }
            }
        }
        setContent {
            LevelUpTheme {
                Box(Modifier.fillMaxSize().woodPlanks().safeDrawingPadding()) {
                    // null = still loading, false = no character yet, true = ready.
                    val hasProfile by remember { repository.hasProfile.map<_, Boolean?> { it != null } }.collectAsStateWithLifecycle(null)
                    val goalGate by remember { repository.periodNeedingGoal().map { GoalGate(it) } }.collectAsStateWithLifecycle(null)
                    when (hasProfile) {
                        null -> Unit
                        false -> OnboardingScreen()
                        true -> {
                            val nav = rememberNavController()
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
                                        onOpenTraining = { nav.navigate("training") },
                                    )
                                }
                                composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
                                composable("lesson/{id}") { entry ->
                                    LessonScreen(entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
                                }
                                composable("training") {
                                    TrainingScreen(onOpenEquipment = { nav.navigate("equipment") }, onBack = { nav.popBackStack() })
                                }
                                composable("equipment") { EquipmentScreen(onBack = { nav.popBackStack() }) }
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

    /** Which goal still has to be picked, once that is known. */
    private class GoalGate(val needed: GoalPeriod?)
}
