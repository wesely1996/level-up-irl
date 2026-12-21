package com.levelupirl.app.update

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton

/** Play build: uses Google Play's in-app update flow. */
@Composable
fun UpdatePanel() {
    val context = LocalContext.current
    val manager = remember { AppUpdateManagerFactory.create(context) }
    var message by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }

    Text(
        "Updates come from Google Play.",
        style = MaterialTheme.typography.labelMedium,
        color = LevelUpColors.InkFaded,
        modifier = Modifier.padding(vertical = 6.dp),
    )
    message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink) }
    PixelButton("Check for updates", onClick = {
        message = "Checking…"
        manager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                    message = null
                    manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build())
                } else {
                    message = "You have the latest version."
                }
            }
            .addOnFailureListener { message = "Couldn't reach Google Play." }
    }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
}
