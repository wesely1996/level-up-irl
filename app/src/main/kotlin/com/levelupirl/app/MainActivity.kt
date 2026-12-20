package com.levelupirl.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.levelupirl.app.ui.CharacterSheetScreen
import com.levelupirl.app.ui.SettingsScreen
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.LevelUpTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LevelUpTheme {
                Box(Modifier.fillMaxSize().background(LevelUpColors.Wood).safeDrawingPadding()) {
                    val nav = rememberNavController()
                    NavHost(navController = nav, startDestination = "sheet") {
                        composable("sheet") { CharacterSheetScreen(onOpenSettings = { nav.navigate("settings") }) }
                        composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
                    }
                }
            }
        }
    }
}
