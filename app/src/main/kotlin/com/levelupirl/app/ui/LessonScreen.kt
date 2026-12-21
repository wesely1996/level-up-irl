package com.levelupirl.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.levelupirl.data.db.LessonEntity
import com.levelupirl.designsystem.BookPage
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelCheckbox
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import kotlinx.coroutines.launch

/** Reads a saved lesson as an open book. Pin it to keep it past the automatic cleanup. */
@Composable
fun LessonScreen(id: String, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val lesson by produceState<LessonEntity?>(null, id) { value = container.lessons.openSaved(id) }
    val l = lesson ?: return
    var pinned by remember(l) { mutableStateOf(l.pinned) }
    val checked = remember(l) { mutableStateListOf<Int>() }
    val written = l.source == LessonEntity.SOURCE_AI
    var confirmDelete by remember { mutableStateOf(false) }
    val days = container.settings.current().lessonCleanupDays

    ScreenColumn {
        TitleBanner(if (written) "Written for you" else "Lesson", Modifier.fillMaxWidth())
        BookPage(Modifier.fillMaxWidth()) {
            l.markdown.lines().forEachIndexed { i, line -> MarkdownLine(line, i in checked) { if (i in checked) checked.remove(i) else checked += i } }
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
            if (written) {
                PixelButton("Delete this lesson", onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            } else PixelButton(if (pinned) "Stop keeping" else "Keep this lesson", onClick = {
                pinned = !pinned
                container.appScope.launch { container.lessons.setPinned(l.id, pinned) }
            }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
    if (confirmDelete) {
        PixelDialog(onDismiss = { confirmDelete = false }, title = "Delete this lesson?") {
            InkText("The coach wrote it for you, so it can't be downloaded again.")
            PixelButton("Delete", onClick = {
                confirmDelete = false
                container.appScope.launch { container.lessons.delete(l.id) }
                onBack()
            }, modifier = Modifier.fillMaxWidth())
            PixelButton("Keep it", onClick = { confirmDelete = false }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** A tiny Markdown subset: headings, bullets, numbered items, checklists and **bold**. */
@Composable
private fun MarkdownLine(line: String, checked: Boolean, onToggle: () -> Unit) {
    val t = line.trimEnd()
    when {
        t.isBlank() -> Text(" ", style = MaterialTheme.typography.labelMedium)
        t.startsWith("# ") -> Text(t.removePrefix("# "), style = MaterialTheme.typography.headlineSmall, color = LevelUpColors.Ink, modifier = Modifier.padding(bottom = 4.dp))
        t.startsWith("## ") -> Text(t.removePrefix("## "), style = MaterialTheme.typography.titleMedium, color = LevelUpColors.GoldText, modifier = Modifier.padding(top = 6.dp))
        t.startsWith("- [ ] ") || t.startsWith("- [x] ") -> Row(
            Modifier.fillMaxWidth().clickable(role = Role.Checkbox, onClick = onToggle).padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelCheckbox(checked || t.startsWith("- [x] "))
            Text(inline(t.drop(6)), style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink, modifier = Modifier.padding(start = 8.dp))
        }
        t.startsWith("- ") -> Text(inline("•  " + t.drop(2)), style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink, modifier = Modifier.padding(start = 8.dp))
        Regex("""^\d+\. """).containsMatchIn(t) -> Text(inline(t), style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink, modifier = Modifier.padding(start = 8.dp))
        else -> Text(inline(t), style = MaterialTheme.typography.bodyMedium, color = LevelUpColors.Ink)
    }
}

private fun inline(text: String): AnnotatedString = buildAnnotatedString {
    val parts = text.split("**")
    parts.forEachIndexed { i, part -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part) }
}
