package com.levelupirl.app.update

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton

/** Play build: uses Google Play's in-app update flow. */
@Composable
fun UpdatePanel() {
    val context = LocalContext.current
    UpdatePanel(remember { AppUpdateManagerFactory.create(context) })
}

/** Google Play downloads the update in the background; installing it is up to the app. */
@Composable
internal fun UpdatePanel(manager: AppUpdateManager) {
    var message by remember { mutableStateOf<String?>(null) }
    var downloaded by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }

    fun show(@InstallStatus status: Int) {
        downloaded = status == InstallStatus.DOWNLOADED
        message = when (status) {
            InstallStatus.PENDING, InstallStatus.DOWNLOADING -> "Downloading the update…"
            InstallStatus.DOWNLOADED -> "The update is ready."
            InstallStatus.INSTALLING -> "Installing…"
            InstallStatus.FAILED -> "The update failed. Please try again."
            else -> null
        }
    }

    DisposableEffect(manager) {
        val listener = InstallStateUpdatedListener { show(it.installStatus()) }
        manager.registerListener(listener)
        // An update may have finished downloading while this screen was closed.
        manager.appUpdateInfo.addOnSuccessListener { show(it.installStatus()) }
        onDispose { manager.unregisterListener(listener) }
    }

    Text(
        "Updates come from Google Play.",
        style = MaterialTheme.typography.labelMedium,
        color = LevelUpColors.InkFaded,
        modifier = Modifier.padding(vertical = 6.dp),
    )
    message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink) }
    val buttonModifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    if (downloaded) {
        PixelButton("Install and restart", onClick = {
            manager.completeUpdate().addOnFailureListener { message = "Couldn't install the update. Please try again." }
        }, modifier = buttonModifier)
    } else {
        PixelButton("Check for updates", onClick = {
            message = "Checking…"
            manager.appUpdateInfo
                .addOnSuccessListener { info ->
                    if (info.installStatus() in IN_PROGRESS) {
                        show(info.installStatus())
                    } else if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                        message = null
                        manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build())
                    } else {
                        message = "You have the latest version."
                    }
                }
                .addOnFailureListener { message = "Couldn't reach Google Play." }
        }, modifier = buttonModifier)
    }
}

private val IN_PROGRESS = setOf(InstallStatus.PENDING, InstallStatus.DOWNLOADING, InstallStatus.DOWNLOADED, InstallStatus.INSTALLING)
