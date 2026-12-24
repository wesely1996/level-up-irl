package com.levelupirl.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.levelupirl.app.container
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Picks a backup file and restores it. With [hasProgress], asks before replacing the current character. */
@Composable
fun RestoreBackupButton(hasProgress: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = context.container
    var pending by remember { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    fun restore(uri: Uri) {
        // In the app's scope: the restore itself closes the first screen.
        container.appScope.launch {
            message = try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("could not open file")
                }
                container.backup.import(text)
                container.launch { runDailyTick() } // the backup can be days old
                "Backup restored."
            } catch (e: Exception) {
                "Restore failed: ${e.message}"
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !hasProgress) restore(uri) else pending = uri
    }
    PixelButton(
        "Restore from backup",
        onClick = { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
        modifier = modifier,
    )

    pending?.let { uri ->
        PixelDialog(onDismiss = { pending = null }, title = "Restore backup?") {
            InkText("This replaces ALL current progress with the backup. This can't be undone.")
            PixelButton("Restore", onClick = { pending = null; restore(uri) }, modifier = Modifier.fillMaxWidth())
            PixelButton("Cancel", onClick = { pending = null }, modifier = Modifier.fillMaxWidth())
        }
    }
    message?.let { text ->
        PixelDialog(onDismiss = { message = null }, title = "Backup") {
            InkText(text)
            PixelButton("OK", onClick = { message = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}
