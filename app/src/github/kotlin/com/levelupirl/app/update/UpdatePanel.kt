package com.levelupirl.app.update

import android.content.Intent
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
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.domain.update.UpdateCheckResult
import kotlinx.coroutines.launch

/** GitHub build: checks the latest public GitHub release and offers the APK. */
@Composable
fun UpdatePanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val checker = remember { GitHubUpdateChecker(BuildConfig.UPDATE_REPO) }
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateCheckResult?>(null) }

    Text(
        "The app goes online only when you tap below, for the lessons in the Coach tab, and to write or report AI lessons if you set them up. Checking for updates sends nothing about you.",
        style = MaterialTheme.typography.labelMedium,
        color = LevelUpColors.InkFaded,
        modifier = Modifier.padding(vertical = 6.dp),
    )
    val message = when (val r = result) {
        null -> if (checking) "Consulting the scrolls…" else null
        UpdateCheckResult.UpToDate -> "You have the latest version."
        is UpdateCheckResult.Available -> "Version ${r.version} is available!"
        is UpdateCheckResult.Failed -> "Couldn't check: ${r.reason}"
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink) }

    val available = result as? UpdateCheckResult.Available
    if (available != null) {
        PixelButton(
            "Download ${available.version}",
            onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, available.downloadUrl.toUri())) },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
    } else {
        PixelButton(
            "Check for updates",
            enabled = !checking,
            onClick = {
                checking = true
                result = null
                scope.launch { result = checker.check(BuildConfig.VERSION_NAME); checking = false }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
    }
}
