package com.levelupirl.app.ui.training

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.levelupirl.app.container
import com.levelupirl.app.ui.EquipmentScreen
import com.levelupirl.domain.training.TrainingType
import kotlinx.coroutines.launch

internal const val PLAY = "workout/play"
private const val PREVIEW = "workout/plan"

/** Opens the summary after a workout. Going back leads to where the workout was started, not to its timers. */
fun NavController.openSummary(id: Long) = navigate("workout/done/$id") {
    popUpTo("training")
    launchSingleTop = true
}

fun NavController.openPlayer() = navigate(PLAY) { launchSingleTop = true }

/** All pages of the training hall. */
fun NavGraphBuilder.trainingRoutes(nav: NavController) {
    val back: () -> Unit = { nav.popBackStack() }
    composable("training") {
        TrainingHall(
            TrainingLinks(
                play = { nav.openPlayer() },
                new = { nav.navigate("workout/new/${it?.name ?: "any"}") },
                preview = { nav.navigate(PREVIEW) },
                sport = { nav.navigate("sport") },
                programs = { nav.navigate("programs") },
                routines = { nav.navigate("routines") },
                exercises = { nav.navigate("exercises") },
                history = { nav.navigate("history") },
                statistics = { nav.navigate("statistics") },
                equipment = { nav.navigate("equipment") },
                body = { nav.navigate("body") },
            ),
            onBack = back,
        )
    }
    composable("workout/new/{type}") { entry ->
        val type = TrainingType.entries.firstOrNull { it.name == entry.arguments?.getString("type") }
        NewWorkoutScreen(type, onShow = { nav.navigate(PREVIEW) }, onOpenEquipment = { nav.navigate("equipment") }, onBack = back)
    }
    composable(PREVIEW) {
        // Drafts aren't saved: when Android closed the app in the background, there is nothing to show any more.
        if (LocalContext.current.container.draft.value == null) LaunchedEffect(Unit) { back() }
        PreviewScreen(
            onStarted = { nav.navigate(PLAY) { popUpTo("training") } },
            onAddExercise = { nav.navigate("exercises/pick") },
            onOpenExercise = { nav.navigate("exercise/$it") },
            onBack = back,
        )
    }
    composable(PLAY) { PlayerScreen(onLeave = { nav.popBackStack(PLAY, inclusive = true) }) }
    composable("workout/done/{id}") { entry -> entry.id()?.let { SummaryScreen(it, justDone = true, onRepeat = { nav.navigate(PREVIEW) }, onClose = back) } }
    composable("workout/{id}") { entry -> entry.id()?.let { SummaryScreen(it, justDone = false, onRepeat = { nav.navigate(PREVIEW) }, onClose = back) } }
    composable("sport") { SportScreen(onBack = back) }

    composable("exercises") { LibraryScreen(onOpen = { nav.navigate("exercise/$it") }, onNew = { nav.navigate("own") }, onBack = back) }
    composable("exercises/pick") {
        val container = LocalContext.current.container
        val scope = rememberCoroutineScope()
        LibraryScreen(
            onOpen = {}, onNew = { nav.navigate("own") }, onBack = back,
            onPick = { exercise ->
                scope.launch {
                    container.draft.value?.let { plan -> container.draft.value = plan.add(container.workouts.builder(plan.spec).itemFor(plan, exercise)) }
                    nav.popBackStack("exercises/pick", inclusive = true)
                }
            },
        )
    }
    composable("exercise/{id}") { entry ->
        ExerciseScreen(entry.arguments?.getString("id").orEmpty(), onOpen = { nav.navigate("exercise/$it") }, onEdit = { nav.navigate("own/$it") }, onBack = back)
    }
    composable("own") { OwnExerciseScreen(null, onDone = back) }
    composable("own/{id}") { entry -> OwnExerciseScreen(entry.arguments?.getString("id"), onDone = back) }

    composable("programs") { ProgramsScreen(onOpen = { nav.navigate("program/$it") }, onBack = back) }
    composable("program/{id}") { entry ->
        ProgramScreen(entry.arguments?.getString("id").orEmpty(), onStarted = { nav.popBackStack("training", inclusive = false) }, onBack = back)
    }
    composable("routines") { RoutinesScreen(onShow = { nav.navigate(PREVIEW) }, onBack = back) }
    composable("history") { HistoryScreen(onOpen = { nav.navigate("workout/$it") }, onBack = back) }
    composable("statistics") { StatisticsScreen(onBack = back) }
    composable("equipment") { EquipmentScreen(onBack = back) }
    composable("body") { BodyScreen(onBack = back) }
}

private fun androidx.navigation.NavBackStackEntry.id(): Long? = arguments?.getString("id")?.toLongOrNull()
