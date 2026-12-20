package com.levelupirl.app.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.levelupirl.app.BuildConfig
import com.levelupirl.app.update.GitHubUpdateChecker
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.update.UpdateCheckResult
import kotlinx.coroutines.launch

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Done(val result: UpdateCheckResult) : UpdateUiState
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val checker = remember { GitHubUpdateChecker(BuildConfig.UPDATE_REPO) }
    var state by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TitleBanner("Settings", Modifier.fillMaxWidth())

        PixelPanel(Modifier.fillMaxWidth()) {
            Text("App version", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Ink)
            Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.InkFaded)
            Text(
                "Checking for updates is the only time the app goes online. Nothing about you is sent.",
                style = MaterialTheme.typography.labelMedium,
                color = LevelUpColors.InkFaded,
                modifier = Modifier.padding(vertical = 6.dp),
            )

            val message = when (val s = state) {
                UpdateUiState.Idle -> null
                UpdateUiState.Checking -> "Consulting the scrolls…"
                is UpdateUiState.Done -> when (val r = s.result) {
                    UpdateCheckResult.UpToDate -> "You have the latest version."
                    is UpdateCheckResult.Available -> "Version ${r.version} is available!"
                    is UpdateCheckResult.Failed -> "Couldn't check: ${r.reason}"
                }
            }
            message?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink)
            }

            val available = (state as? UpdateUiState.Done)?.result as? UpdateCheckResult.Available
            if (available != null) {
                PixelButton(
                    "Download ${available.version}",
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, available.downloadUrl.toUri())) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            } else {
                PixelButton(
                    "Check for updates",
                    enabled = state != UpdateUiState.Checking,
                    onClick = {
                        state = UpdateUiState.Checking
                        scope.launch { state = UpdateUiState.Done(checker.check(BuildConfig.VERSION_NAME)) }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
        }

        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}
