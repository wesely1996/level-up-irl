package com.levelupirl.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.data.coach.AiException
import com.levelupirl.data.coach.AiProvider
import com.levelupirl.data.coach.LibraryLesson
import com.levelupirl.data.coach.LlmClients
import com.levelupirl.data.db.LessonEntity
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.Icons
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelAsset
import androidx.compose.foundation.layout.aspectRatio
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.PixelUnit
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.assessment.TestBattery
import com.levelupirl.domain.coach.CoachInput
import com.levelupirl.domain.coach.LessonInfo
import com.levelupirl.domain.coach.LessonPicks
import com.levelupirl.domain.coach.LessonPrompts
import com.levelupirl.domain.coach.RuleBasedCoach
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatCategory
import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.stats.subStatOrNull
import com.levelupirl.domain.willpower.Willpower
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun CoachScreen(
    onOpenLesson: (String) -> Unit,
    onOpenAssessment: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenTraining: () -> Unit = {},
) {
    val container = LocalContext.current.container
    val repo = container.repository
    val player by repo.player.collectAsStateWithLifecycle(null)
    val tested by repo.latestTestResults.collectAsStateWithLifecycle(emptyMap())
    val habits by repo.habits.collectAsStateWithLifecycle(emptyList())
    val goals by remember { repo.currentGoals() }.collectAsStateWithLifecycle(emptyList())
    val saved by container.lessons.saved.collectAsStateWithLifecycle(emptyList())
    val finished by container.lessons.finished.collectAsStateWithLifecycle(emptySet())
    var shelf by rememberSaveable { mutableStateOf<Stat?>(null) }
    val settings by container.settings.settings.collectAsStateWithLifecycle(container.settings.current())
    val scope = rememberCoroutineScope()
    var library by remember { mutableStateOf<List<LibraryLesson>?>(null) }
    var libraryError by remember { mutableStateOf<String?>(null) }
    var asking by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val p = player ?: return

    LaunchedEffect(Unit) {
        library = container.lessons.cachedManifest() // at once, then refreshed when it's old
        runCatching { container.lessons.manifest() }
            .onSuccess { library = it }
            .onFailure { libraryError = "The lesson library needs an internet connection the first time." }
    }
    val advice = RuleBasedCoach.advise(
        CoachInput(
            p.name, tested.size, TestBattery.all.size, p.subStats, p.decayWarnings,
            habits.maxOfOrNull { it.bestStreak } ?: 0, goals.isNotEmpty(),
        ),
    )

    val focus = advice.focus

    fun open(lesson: LibraryLesson) {
        working = "Fetching \"${lesson.title}\"…"
        scope.launch {
            runCatching { container.lessons.open(lesson) }
                .onSuccess { working = null; onOpenLesson(it.id) }
                .onFailure { working = null; error = "Couldn't download the lesson. Check your internet connection." }
        }
    }

    ScreenColumn {
        TitleBanner("Book Nook Coach", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
            PixelAsset("scenes/coach.png", Modifier.fillMaxWidth().aspectRatio(206f / 92f), contentDescription = "The owl coach reading at a desk", integerScale = false)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(LevelUpColors.Parchment)
                    .border(PixelUnit, LevelUpColors.WoodDark)
                    .padding(10.dp),
            ) {
                Text(advice.message, style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.Ink)
            }
        }

        if (tested.size < TestBattery.all.size) {
            PixelButton("Stat tests & retests", onClick = onOpenAssessment, modifier = Modifier.fillMaxWidth())
        }
        PixelButton("Make me a workout", onClick = onOpenTraining, modifier = Modifier.fillMaxWidth())
        PixelButton(
            "Ask the coach for a lesson",
            onClick = { if (settings.aiProvider == null) error = NO_AI else asking = true },
            modifier = Modifier.fillMaxWidth(),
        )

        val lessons = library.orEmpty()
        @Composable
        fun Lesson(lesson: LibraryLesson, showSkill: Boolean) {
            val sub = subStatOrNull(lesson.subStat)
            val facts = listOfNotNull(sub?.displayName.takeIf { showSkill }, lesson.level.label, "${lesson.minutes} min".takeIf { lesson.minutes > 0 })
            val state = when {
                lesson.id in finished -> "done ✓"
                saved.any { it.id == lesson.id } -> "saved"
                else -> null
            }
            LessonRow(lesson.title, facts.joinToString(" · "), lesson.summary, state, sub?.parent) { open(lesson) }
        }

        val infos = lessons.mapNotNull { l -> subStatOrNull(l.subStat)?.let { LessonInfo(l.id, it, l.level) } }
        val picks = LessonPicks.pick(infos, p.subStats, finished, focus, PICKS)
        if (picks.isNotEmpty()) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle("Picked for you", icon = "target")
                picks.forEach { pick -> Lesson(lessons.first { it.id == pick.id }, showSkill = true) }
            }
        }

        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("Lesson library", icon = "lessons")
            when {
                library == null && libraryError != null -> InkText(libraryError!!, faded = true)
                library == null -> InkText("Opening the library…", faded = true)
                else -> {
                    InkText("${lessons.count { it.id in finished }} of ${lessons.size} lessons finished. Tick all practice tasks to finish one.", faded = true)
                    val stat = shelf ?: focus?.parent ?: Stat.STR
                    PixelChoiceRow(Stat.entries, stat, { it.abbreviation }, { shelf = it }, Modifier.padding(vertical = 8.dp))
                    stat.subStats.forEach { sub ->
                        val onShelf = lessons.filter { it.subStat == sub.name }.sortedBy { it.level }
                        if (onShelf.isNotEmpty()) {
                            Text(sub.displayName, style = MaterialTheme.typography.labelLarge, color = LevelUpColors.GoldText, modifier = Modifier.padding(top = 8.dp))
                            onShelf.forEach { Lesson(it, showSkill = false) }
                        }
                    }
                }
            }
        }

        val mine = saved.filter { it.source == LessonEntity.SOURCE_AI || it.pinned }
        if (mine.isNotEmpty()) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle("My lessons", icon = "reading")
                mine.forEach { l ->
                    val sub = subStatOrNull(l.subStat)
                    val origin = if (l.source == LessonEntity.SOURCE_AI) "Written for you" else "Library"
                    LessonRow(l.title, origin + if (l.pinned) " · kept" else "", null, "done ✓".takeIf { l.id in finished }, sub?.parent) {
                        // Through the library, so an improved text replaces the kept one.
                        lessons.firstOrNull { it.id == l.id }?.let { open(it) } ?: onOpenLesson(l.id)
                    }
                }
            }
        }
        PixelButton("AI settings", onClick = onOpenAiSettings, modifier = Modifier.fillMaxWidth())
    }

    if (asking) {
        AskLessonDialog(initial = focus ?: SubStat.entries.first(), onDismiss = { asking = false }) { sub, wish ->
            asking = false
            val provider = settings.aiProvider?.let { name -> AiProvider.entries.firstOrNull { it.name == name } }
            val key = provider?.let { container.apiKeys.get(it) }
            if (provider == null || key.isNullOrBlank()) { error = NO_AI; return@AskLessonDialog }
            working = "The owl is writing your lesson…"
            container.appScope.launch {
                try {
                    container.workouts.prepare()
                    val equipment = container.workouts.equipment.first().values.flatten().toSet()
                    val prompt = LessonPrompts.lessonRequest(sub, p.subStats[sub] ?: 100.0, Willpower.intensity(repo.willpower()), wish, equipment, container.home.things.first().forLessons(sub.parent))
                    val markdown = LlmClients.create(provider, key, settings.aiModel).complete(LessonPrompts.system, prompt)
                    val lesson = container.lessons.saveGenerated(sub.name, markdown)
                    working = null
                    scope.launch { onOpenLesson(lesson.id) }
                } catch (e: AiException) {
                    working = null; error = e.message
                } catch (e: Exception) {
                    working = null; error = "Something went wrong: ${e.message?.take(120)}"
                }
            }
        }
    }
    working?.let { text ->
        PixelDialog(onDismiss = {}, title = "One moment") { InkText(text) }
    }
    error?.let { text ->
        PixelDialog(onDismiss = { error = null }, title = "Coach") {
            InkText(text)
            if (text == NO_AI) PixelButton("Open AI settings", onClick = { error = null; onOpenAiSettings() }, modifier = Modifier.fillMaxWidth())
            PixelButton("OK", onClick = { error = null }, modifier = Modifier.fillMaxWidth())
        }
    }
}

private const val PICKS = 4

private const val NO_AI = "Custom lessons need an AI provider. Add your own API key in AI settings. The lesson library works without one."

@Composable
private fun LessonRow(title: String, facts: String, summary: String?, state: String?, stat: Stat?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        stat?.let { PixelIcon(Icons.forStat(it), Modifier.size(38.dp).padding(end = 8.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = stat?.textColor() ?: LevelUpColors.Ink)
            InkText(facts, faded = true)
            summary?.let { InkText(it, faded = true) }
        }
        state?.let { InkText(it, faded = true, modifier = Modifier.padding(start = 8.dp)) }
    }
}

@Composable
private fun AskLessonDialog(initial: SubStat, onDismiss: () -> Unit, onAsk: (SubStat, String) -> Unit) {
    var stat by rememberSaveable { mutableStateOf(initial.parent) }
    var sub by rememberSaveable { mutableStateOf(initial) }
    var wish by rememberSaveable { mutableStateOf("") }
    PixelDialog(onDismiss = onDismiss, title = "Ask for a lesson") {
        InkText("What would you like to get better at?")
        PixelChoiceRow(Stat.entries, stat, { it.abbreviation }, { stat = it; sub = it.subStats.first() })
        PixelChoiceRow(stat.subStats, sub, { it.displayName }, { sub = it })
        PixelTextField(wish, { wish = it.take(200) }, "Anything specific? (optional)")
        val things = if (stat.category == StatCategory.PHYSICAL) "your equipment" else "what you have at home for it"
        InkText(
            "Your AI provider gets only the skill, your score for it, $things, this note and whether the practice should be easy or challenging.",
            faded = true,
        )
        PixelButton("Write my lesson", onClick = { onAsk(sub, wish) }, modifier = Modifier.fillMaxWidth())
        PixelButton("Cancel", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}
