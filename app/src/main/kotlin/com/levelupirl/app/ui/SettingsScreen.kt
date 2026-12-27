package com.levelupirl.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import com.levelupirl.app.BuildConfig
import com.levelupirl.app.container
import com.levelupirl.app.ui.training.rememberBody
import com.levelupirl.app.ui.training.rememberSettings
import com.levelupirl.domain.training.Units
import com.levelupirl.app.update.UpdatePanel
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.designsystem.pinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    ScreenColumn {
        TitleBanner("Settings", Modifier.fillMaxWidth())

        NoticePanel {
            SectionTitle("App version", icon = "gear")
            Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.InkFaded)
            UpdatePanel()
        }

        NotificationsSection()

        WorkoutsSection()

        LessonsSection()

        BackupSection()

        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

/** A parchment note pinned to the settings notice board. */
@Composable
private fun NoticePanel(content: @Composable ColumnScope.() -> Unit) =
    PixelPanel(Modifier.fillMaxWidth().pinned(), content = content)

@Composable
private fun BackupSection() {
    val context = LocalContext.current
    val container = context.container
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            message = try {
                val json = container.backup.export(System.currentTimeMillis(), withRoutes = container.settings.current().routesInBackup)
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

    NoticePanel {
        SectionTitle("Backup", icon = "chest")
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
        RestoreBackupButton(hasProgress = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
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
    val today by container.repository.todayFlow.collectAsStateWithLifecycle(container.repository.today())
    val store = container.settings
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    NoticePanel {
        SectionTitle("Notifications", icon = "bell")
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
private fun WorkoutsSection() {
    val container = LocalContext.current.container
    val store = container.settings
    val settings = rememberSettings()
    val units = settings.units
    val body by rememberBody()
    val routes by remember { container.workouts.routeCount }.collectAsStateWithLifecycle(0)
    var deleting by remember { mutableStateOf(false) }
    @Composable
    fun label(text: String) = Text(text, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
    fun kg(values: List<Double>) = values.map(units::toKg)
    // Saved as a rounded number, so compare with a little room.
    fun near(options: List<Double>, value: Double?) = options.firstOrNull { value != null && kotlin.math.abs(it - value) < 0.01 }

    NoticePanel {
        SectionTitle("Workouts", icon = "strength")
        label("Units")
        PixelChoiceRow(Units.entries, units, { it.label }, { u -> store.update { it.withUnits(u) } })
        ToggleRow("Spoken cues", settings.spokenCues) { on -> store.update { it.copy(spokenCues = on) } }
        ToggleRow("Timers and sounds", !settings.simpleWorkouts) { on -> store.update { it.copy(simpleWorkouts = !on) } }
        body?.takeIf { it.kg != null }?.let { b ->
            ToggleRow("Calories", settings.showCalories ?: b.adult) { on -> store.update { it.copy(showCalories = on) } }
        }
        label("Smallest weight step")
        val steps = kg(if (units == Units.METRIC) listOf(1.0, 2.5, 5.0) else listOf(2.5, 5.0, 10.0))
        PixelChoiceRow(steps, near(steps, settings.weightStepKg ?: settings.stepKg ?: 2.5), { units.weight(it!!) }, { kg -> store.update { it.copy(weightStepKg = kg) } })
        label("Weight of the barbell without plates")
        val bars = kg(if (units == Units.METRIC) listOf(10.0, 15.0, 20.0) else listOf(25.0, 35.0, 45.0))
        PixelChoiceRow(bars, near(bars, settings.barKg), { units.weight(it!!) }, { kg -> store.update { it.copy(barKg = kg!!) } })
        ToggleRow("GPS routes in backup files", settings.routesInBackup) { on -> store.update { it.copy(routesInBackup = on) } }
        Text(
            "Routes show where you live and train. They stay on this phone and in Android's own backup of it, and are only in your backup files when this is on.",
            style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded,
        )
        if (routes > 0) {
            PixelButton(
                when {
                    deleting -> "Yes, delete all routes"
                    routes == 1 -> "Delete the saved route"
                    else -> "Delete all $routes routes"
                },
                onClick = { if (deleting) container.appScope.launch { container.workouts.deleteAllRoutes() }; deleting = !deleting },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
        Text(
            "Calories are estimates from the 2024 Adult Compendium of Physical Activities (pacompendium.com). Level Up IRL is a game, not a medical device.",
            style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded, modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun LessonsSection() {
    val container = LocalContext.current.container
    val settings by container.settings.settings.collectAsStateWithLifecycle(container.settings.current())
    val bytes by container.lessons.bytesUsed.collectAsStateWithLifecycle(0L)
    var status by remember { mutableStateOf<String?>(null) }
    NoticePanel {
        SectionTitle("Lessons storage", icon = "lessons")
        Text(
            "Lessons download when you open them. Unread ones are removed to keep the app light; lessons the coach wrote for you always stay. ${bytes / 1024} KB used.",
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
            container.appScope.launch { status = "Deleted ${container.lessons.deleteAllUnpinned()} lessons. Kept lessons and those written for you stay." }
        }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        status?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink, modifier = Modifier.padding(top = 6.dp)) }
    }
}
