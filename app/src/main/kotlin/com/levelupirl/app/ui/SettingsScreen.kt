package com.levelupirl.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.levelupirl.app.container
import com.levelupirl.app.update.GitHubUpdateChecker
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.update.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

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

    ScreenColumn {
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

        NotificationsSection()

        LessonsSection()

        BackupSection()

        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun BackupSection() {
    val context = LocalContext.current
    val container = context.container
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            message = try {
                val json = container.backup.export(System.currentTimeMillis())
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                        ?: error("could not open file")
                }
                "Backup saved."
            } catch (e: Exception) {
                "Backup failed: ${e.message}"
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingImport = uri
    }

    PixelPanel(Modifier.fillMaxWidth()) {
        Text("Backup", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Ink)
        Text(
            "Your progress lives only on this phone. Save a backup file now and then, for example to your cloud drive.",
            style = MaterialTheme.typography.labelMedium,
            color = LevelUpColors.InkFaded,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        PixelButton(
            "Export backup",
            onClick = { exportLauncher.launch("level-up-irl-${LocalDate.now()}.json") },
            modifier = Modifier.fillMaxWidth(),
        )
        PixelButton(
            "Restore from backup",
            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
    }

    pendingImport?.let { uri ->
        PixelDialog(onDismiss = { pendingImport = null }, title = "Restore backup?") {
            Text(
                "This replaces ALL current progress with the backup. This can't be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = LevelUpColors.Ink,
            )
            PixelButton("Restore", onClick = {
                pendingImport = null
                scope.launch {
                    message = try {
                        val text = withContext(Dispatchers.IO) {
                            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                                ?: error("could not open file")
                        }
                        container.backup.import(text)
                        "Backup restored."
                    } catch (e: Exception) {
                        "Restore failed: ${e.message}"
                    }
                }
            }, modifier = Modifier.fillMaxWidth())
            PixelButton("Cancel", onClick = { pendingImport = null }, modifier = Modifier.fillMaxWidth())
        }
    }
    message?.let { text ->
        PixelDialog(onDismiss = { message = null }, title = "Backup") {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink)
            PixelButton("OK", onClick = { message = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun NotificationsSection() {
    val context = LocalContext.current
    val container = context.container
    val settings by container.settings.settings.collectAsStateWithLifecycle(container.settings.current())
    val today = container.repository.today()
    val store = container.settings
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    PixelPanel(Modifier.fillMaxWidth()) {
        Text("Notifications", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Ink)
        Text(
            when {
                !settings.notificationsOn -> "Off. Your stats still fade if you don't train, there just won't be reminders."
                settings.pausedUntilDay != null && today <= settings.pausedUntilDay!! ->
                    "Paused until ${LocalDate.ofEpochDay(settings.pausedUntilDay!!)}."
                else -> "On"
            },
            style = MaterialTheme.typography.labelMedium,
            color = LevelUpColors.InkFaded,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        PixelChoiceRow(listOf(true, false), settings.notificationsOn, { if (it) "On" else "Off" }, { on ->
            store.update { it.copy(notificationsOn = on, pausedUntilDay = null) }
            if (on && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        })
        if (settings.notificationsOn) {
            Text("Pause", style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded, modifier = Modifier.padding(top = 8.dp))
            PixelChoiceRow(
                listOf(0, 1, 7),
                when (val p = settings.pausedUntilDay) { null -> 0; else -> if (p - today >= 6) 7 else if (p >= today) 1 else 0 },
                { when (it) { 0 -> "Not paused"; 1 -> "Today"; else -> "1 week" } },
                { days -> store.update { it.copy(pausedUntilDay = if (days == 0) null else today + days - 1) } },
            )
            Text("Reminders", style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded, modifier = Modifier.padding(top = 8.dp))
            ToggleRow("Habit reminders at ${settings.habitReminderHour}:00", settings.habitReminders) { on -> store.update { it.copy(habitReminders = on) } }
            if (settings.habitReminders) {
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                    PixelButton("Earlier", onClick = { store.update { it.copy(habitReminderHour = (it.habitReminderHour - 1).coerceAtLeast(6)) } })
                    PixelButton("Later", onClick = { store.update { it.copy(habitReminderHour = (it.habitReminderHour + 1).coerceAtMost(23)) } })
                }
            }
            ToggleRow("Stat decay warnings", settings.decayWarnings) { on -> store.update { it.copy(decayWarnings = on) } }
            ToggleRow("Goal planning prompts", settings.goalPrompts) { on -> store.update { it.copy(goalPrompts = on) } }
        }
        ToggleRow("Sound effects", settings.soundEffects) { on -> store.update { it.copy(soundEffects = on) } }
    }
}

@Composable
private fun ToggleRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink, modifier = Modifier.weight(1f))
        PixelChoiceRow(listOf(true, false), on, { if (it) "On" else "Off" }, onChange)
    }
}

@Composable
private fun LessonsSection() {
    val container = LocalContext.current.container
    val settings by container.settings.settings.collectAsStateWithLifecycle(container.settings.current())
    val bytes by container.lessons.bytesUsed.collectAsStateWithLifecycle(0L)
    var status by remember { mutableStateOf<String?>(null) }
    PixelPanel(Modifier.fillMaxWidth()) {
        Text("Lessons storage", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Ink)
        Text(
            "Lessons download when you open them. Unread ones are removed to keep the app light. ${bytes / 1024} KB used.",
            style = MaterialTheme.typography.labelMedium,
            color = LevelUpColors.InkFaded,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        Text("Remove after not reading for", style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded)
        PixelChoiceRow(listOf(3, 7, 14, 30, 0), settings.lessonCleanupDays, { if (it == 0) "Never" else "$it days" }, { d ->
            container.settings.update { it.copy(lessonCleanupDays = d) }
        })
        PixelButton("Download all lessons (keep forever)", onClick = {
            status = "Downloading…"
            container.appScope.launch {
                status = runCatching { container.lessons.downloadAll() }
                    .fold({ n -> container.settings.update { it.copy(lessonCleanupDays = 0) }; "Downloaded $n lessons. They stay on this phone." }, { "Download failed. Check your internet connection." })
            }
        }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        PixelButton("Delete downloaded lessons", onClick = {
            container.appScope.launch { status = "Deleted ${container.lessons.deleteAllUnpinned()} lessons. Kept lessons stay." }
        }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        status?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink, modifier = Modifier.padding(top = 6.dp)) }
    }
}
