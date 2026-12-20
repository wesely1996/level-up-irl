package com.levelupirl.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.levelupirl.designsystem.PixelTab
import com.levelupirl.designsystem.PixelTabBar

private val tabs = listOf(PixelTab("Hero"), PixelTab("Habits"), PixelTab("Log"), PixelTab("Shop"))

@Composable
fun MainScreen(onOpenSettings: () -> Unit, onEditAvatar: () -> Unit, onOpenAssessment: () -> Unit = {}) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> CharacterSheetScreen(onOpenSettings = onOpenSettings, onEditAvatar = onEditAvatar, onOpenAssessment = onOpenAssessment)
                1 -> HabitsScreen()
                2 -> ActivityLogScreen()
                3 -> RewardsScreen()
            }
        }
        PixelTabBar(tabs, tab, { tab = it })
    }
}
