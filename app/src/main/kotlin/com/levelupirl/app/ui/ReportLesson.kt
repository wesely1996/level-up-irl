package com.levelupirl.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.levelupirl.app.BuildConfig
import com.levelupirl.app.container
import com.levelupirl.data.coach.LessonReporter
import com.levelupirl.data.coach.ReportReason
import com.levelupirl.data.db.LessonEntity
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelTextField
import kotlinx.coroutines.launch
import java.io.IOException

/** The report form for a bad AI lesson. Once the developer has the report, it offers to delete the lesson. */
@Composable
fun ReportLesson(lesson: LessonEntity, reporter: LessonReporter, onClose: () -> Unit, onDelete: () -> Unit) {
    val container = LocalContext.current.container
    var reason by rememberSaveable { mutableStateOf<ReportReason?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var sent by rememberSaveable { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun send() {
        sending = true
        failed = false
        container.appScope.launch {
            try {
                reporter.send(reason!!, note, lesson.markdown, BuildConfig.VERSION_NAME)
                sent = true
            } catch (_: IOException) {
                failed = true
            }
            sending = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (sent) {
            InkText("Report sent. Thank you! Do you want to delete this lesson?")
            PixelButton("Delete", onClick = onDelete, modifier = Modifier.fillMaxWidth())
            PixelButton("Keep it", onClick = onClose, modifier = Modifier.fillMaxWidth())
        } else {
            InkText("What is wrong with it?")
            PixelChoiceRow<ReportReason?>(ReportReason.entries, reason, { it!!.label }, { reason = it })
            PixelTextField(note, { note = it.take(300) }, "Tell us more (optional)")
            InkText(
                "This sends the lesson, your answers above and the app version to the developer, through Google Forms. Your name isn't sent.",
                faded = true,
            )
            if (failed) InkText("Couldn't send the report. Check your internet connection and try again.")
            PixelButton(if (sending) "Sending…" else "Send report", onClick = ::send, enabled = reason != null && !sending, modifier = Modifier.fillMaxWidth())
            PixelButton("Cancel", onClick = onClose, modifier = Modifier.fillMaxWidth())
        }
    }
}
