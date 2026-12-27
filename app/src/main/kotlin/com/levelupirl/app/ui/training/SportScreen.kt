package com.levelupirl.app.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.levelupirl.app.container
import com.levelupirl.app.sound.Sound
import com.levelupirl.app.ui.LogForm
import com.levelupirl.app.ui.ScreenColumn
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.activity.ActivityCatalog

/** Logs a sport that was played without the app. */
@Composable
fun SportScreen(onBack: () -> Unit) {
    val container = LocalContext.current.container
    val activity = ActivityCatalog.find("sports") ?: return
    ScreenColumn {
        TitleBanner("I played a sport", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LogForm(activity, onCancel = onBack) { minutes, sport, intensity ->
                    container.sound(Sound.COIN)
                    container.launch { logActivity(activity.id, minutes, sport, intensity) }
                    onBack()
                }
            }
        }
    }
}
