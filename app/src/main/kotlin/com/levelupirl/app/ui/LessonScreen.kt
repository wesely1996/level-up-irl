package com.levelupirl.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.levelupirl.designsystem.PixelFontBold
import com.levelupirl.designsystem.PixelUnit
import com.levelupirl.domain.coach.LessonBlock
import com.levelupirl.domain.coach.LessonText
import com.levelupirl.domain.stats.subStatOrNull
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.levelupirl.app.container
import com.levelupirl.data.coach.LessonReporter
import com.levelupirl.data.db.LessonEntity
import com.levelupirl.designsystem.BookPage
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelCheckbox
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelIconButton
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.designsystem.TrashSprite
import com.levelupirl.designsystem.WarningSprite
import kotlinx.coroutines.launch

/** Reads a saved lesson as an open book. Pin it to keep it past the automatic cleanup. */
@Composable
fun LessonScreen(id: String, onBack: () -> Unit, reporter: LessonReporter? = LocalContext.current.container.lessonReporter) {
    val container = LocalContext.current.container
    val lesson by produceState<LessonEntity?>(null, id) { value = container.lessons.openSaved(id) }
    val l = lesson ?: return
    var pinned by remember(l) { mutableStateOf(l.pinned) }
    val blocks = remember(l) { LessonText.parse(l.markdown) }
    val tasks = remember(l) { LessonText.tasks(l.markdown) }
    var done by remember(l) { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(l) { done = container.lessons.doneTasks(l.id) }
    val finished = tasks.isNotEmpty() && done.containsAll(tasks)
    val written = l.source == LessonEntity.SOURCE_AI
    var confirmDelete by remember { mutableStateOf(false) }
    var reporting by rememberSaveable { mutableStateOf(false) }
    fun delete() {
        container.appScope.launch { container.lessons.delete(l.id) }
        onBack()
    }
    val days = container.settings.current().lessonCleanupDays

    ScreenColumn {
        TitleBanner(if (written) "Written for you" else "Lesson", Modifier.fillMaxWidth())
        BookPage(
            Modifier.fillMaxWidth(),
            corner = {
                if (written && reporter != null) PixelIconButton(WarningSprite, "Report this lesson", onClick = { reporting = true })
                if (written) PixelIconButton(TrashSprite, "Delete this lesson", onClick = { confirmDelete = true })
            },
        ) {
            // The title leaves room for the ribbon and the buttons beside it.
            val corner = if (!written) 40.dp else if (reporter == null) 76.dp else 112.dp
            blocks.forEachIndexed { i, block ->
                val task = (block as? LessonBlock.Task)?.text
                Box(Modifier.padding(end = if (i == 0) corner else 0.dp)) {
                    LessonPart(block, task != null && task in done) {
                        done = if (task!! in done) done - task else done + task
                        val ticked = done
                        container.appScope.launch { container.lessons.saveDoneTasks(l.id, tasks, ticked) }
                    }
                }
                if (i == 0) subStatOrNull(l.subStat)?.let { sub ->
                    InkText("${sub.displayName} · ${LessonText.minutes(l.markdown)} min read", faded = true, modifier = Modifier.padding(top = 2.dp))
                }
            }
            if (finished) Text("Lesson finished. Well done!", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.DexText, modifier = Modifier.padding(top = 10.dp))
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText(
                when {
                    written -> "Written just for you. It stays until you delete it."
                    pinned -> "Kept on this device."
                    days == 0 -> "Saved on this device."
                    else -> "Removed after $days days without reading, unless you keep it."
                },
                faded = true,
            )
            if (!written) PixelButton(if (pinned) "Stop keeping" else "Keep this lesson", onClick = {
                pinned = !pinned
                container.appScope.launch { container.lessons.setPinned(l.id, pinned) }
            }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
    if (reporting && reporter != null) {
        PixelDialog(onDismiss = { reporting = false }, title = "Report this lesson") {
            ReportLesson(l, reporter, onClose = { reporting = false }, onDelete = { reporting = false; delete() })
        }
    }
    if (confirmDelete) {
        PixelDialog(onDismiss = { confirmDelete = false }, title = "Delete this lesson?") {
            InkText("The coach wrote it for you, so it can't be downloaded again.")
            PixelButton("Delete", onClick = { confirmDelete = false; delete() }, modifier = Modifier.fillMaxWidth())
            PixelButton("Keep it", onClick = { confirmDelete = false }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** One part of a lesson on the page. */
@Composable
private fun LessonPart(block: LessonBlock, done: Boolean, onToggle: () -> Unit) {
    val body = MaterialTheme.typography.bodyMedium
    when (block) {
        is LessonBlock.Title -> Text(block.text, style = MaterialTheme.typography.headlineSmall, color = LevelUpColors.Ink, modifier = Modifier.semantics { heading() })
        is LessonBlock.Heading -> Text(block.text, style = MaterialTheme.typography.titleMedium, color = LevelUpColors.GoldText, modifier = Modifier.padding(top = 18.dp, bottom = 2.dp).semantics { heading() })
        is LessonBlock.Paragraph -> Text(inline(block.text), style = body, color = LevelUpColors.Ink, modifier = Modifier.padding(top = 6.dp))
        is LessonBlock.Item -> Row(Modifier.padding(top = 5.dp)) {
            Text(block.marker, style = body, color = LevelUpColors.GoldText, modifier = Modifier.width(24.dp))
            Text(inline(block.text), style = body, color = LevelUpColors.Ink, modifier = Modifier.weight(1f))
        }
        is LessonBlock.Note -> Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .background(LevelUpColors.ParchmentShade)
                .border(PixelUnit, if (block.label == "Safety") LevelUpColors.Str else LevelUpColors.Gold)
                .padding(10.dp),
        ) {
            Text(block.label, style = MaterialTheme.typography.labelLarge, color = if (block.label == "Safety") LevelUpColors.StrText else LevelUpColors.GoldText)
            Text(inline(block.text), style = body, color = LevelUpColors.Ink)
        }
        is LessonBlock.Question -> QuestionCard(block)
        is LessonBlock.Task -> Row(
            Modifier.fillMaxWidth().toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle() }).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelCheckbox(done)
            Text(inline(block.text), style = body, color = LevelUpColors.Ink, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/** Recalling an answer before seeing it is what makes it stick, so it stays covered until tapped. */
@Composable
private fun QuestionCard(q: LessonBlock.Question) {
    var open by rememberSaveable(q.question) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .border(PixelUnit, LevelUpColors.InkFaded)
            .clickable(role = Role.Button, onClickLabel = if (open) "Hide the answer" else "Show the answer") { open = !open }
            .padding(10.dp),
    ) {
        Text(inline(q.question), style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink)
        if (open) Text(inline(q.answer), style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.DexText, modifier = Modifier.padding(top = 6.dp))
        else InkText("Think first, then tap for the answer", faded = true, modifier = Modifier.padding(top = 4.dp))
    }
}

private fun inline(text: String): AnnotatedString = buildAnnotatedString {
    text.split("**").forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(fontFamily = PixelFontBold, fontWeight = FontWeight.Bold)) { append(part) } else append(part)
    }
}
