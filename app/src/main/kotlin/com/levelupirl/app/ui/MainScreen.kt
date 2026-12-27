package com.levelupirl.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.levelupirl.app.container
import com.levelupirl.designsystem.PixelTab
import com.levelupirl.designsystem.PixelTabBar

private val tabs = listOf(
    PixelTab("Hero", "tab_hero"),
    PixelTab("Quests", "tab_quests"),
    PixelTab("Log", "tab_log"),
    PixelTab("Shop", "tab_shop"),
    PixelTab("Coach", "tab_coach"),
)

@Composable
fun MainScreen(
    onOpenSettings: () -> Unit,
    onEditAvatar: () -> Unit,
    onOpenAssessment: () -> Unit = {},
    onOpenLesson: (String) -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
    onOpenTraining: () -> Unit = {},
    onOpenThings: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    AskForNotificationsOnce()
    LevelUpWatcher()
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> CharacterSheetScreen(onOpenSettings = onOpenSettings, onEditAvatar = onEditAvatar, onOpenAssessment = onOpenAssessment)
                1 -> HabitsScreen()
                2 -> ActivityLogScreen(onOpenTraining, onOpenThings)
                3 -> RewardsScreen()
                4 -> CoachScreen(onOpenLesson, onOpenAssessment, onOpenAiSettings, onOpenTraining)
            }
        }
        PixelTabBar(tabs, tab, { tab = it })
    }
}

/** Asks for the notification permission (Android 13+) once, after onboarding. */
@Composable
private fun AskForNotificationsOnce() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val settings = LocalContext.current.container.settings
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (!settings.flag("asked_notifications")) {
            settings.setFlag("asked_notifications")
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
