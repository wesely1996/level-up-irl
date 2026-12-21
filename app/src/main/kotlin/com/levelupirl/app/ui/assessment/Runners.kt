package com.levelupirl.app.ui.assessment

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.levelupirl.app.container
import com.levelupirl.app.ui.InkText
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelBar
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelFont
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelSpriteImage
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.domain.assessment.AssessmentTest
import com.levelupirl.domain.assessment.QuestionSource
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
private fun BigNumber(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        fontFamily = PixelFont,
        fontWeight = FontWeight.Bold,
        fontSize = 64.sp,
        color = LevelUpColors.Ink,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth(),
    )
}

/** Timer beep, for when the player isn't looking at the screen. Silent when sound effects are off. */
private fun beep(context: Context) {
    if (!context.container.settings.current().soundEffects) return
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
        Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 600)
    }
}

private fun clock(seconds: Long) = "%d:%02d".format(seconds / 60, seconds % 60)

/** Enter a whole number, e.g. the number of reps done. */
@Composable
private fun NumberEntry(label: String, max: Double, onSubmit: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val value = text.toIntOrNull()?.takeIf { it in 0..max.toInt() }
    PixelPanel(Modifier.fillMaxWidth()) {
        PixelTextField(text, { text = it.filter(Char::isDigit).take(4) }, label, keyboardType = KeyboardType.Number)
        if (text.isNotEmpty() && value == null) InkText("That number looks too high.", faded = true)
    }
    PixelButton("Submit result", enabled = value != null, onClick = { onSubmit(value!!.toDouble()) }, modifier = Modifier.fillMaxWidth())
}

// ---- Physical -------------------------------------------------------------

@Composable
internal fun CountRunner(test: AssessmentTest, timed: Boolean, onFinish: (Double) -> Unit) {
    // stage: 0 = countdown, 1 = exercising, 2 = enter count
    var stage by rememberSaveable { mutableIntStateOf(if (timed) 0 else 1) }
    var secondsLeft by rememberSaveable { mutableIntStateOf(if (timed) 3 else test.durationSeconds) }

    val context = LocalContext.current
    LaunchedEffect(stage) {
        if (!timed) return@LaunchedEffect
        when (stage) {
            0 -> { while (secondsLeft > 0) { delay(1000); secondsLeft-- }; beep(context); secondsLeft = test.durationSeconds; stage = 1 }
            1 -> { while (secondsLeft > 0) { delay(1000); secondsLeft-- }; beep(context); stage = 2 }
        }
    }

    PixelPanel(Modifier.fillMaxWidth()) {
        when {
            stage == 0 -> { InkText("Get ready…"); BigNumber("$secondsLeft") }
            stage == 1 && timed -> {
                InkText("Go! Count your ${test.unit}.")
                BigNumber(clock(secondsLeft.toLong()))
                PixelBar(secondsLeft / test.durationSeconds.toFloat(), LevelUpColors.Str)
            }
            stage == 1 -> { InkText("Go! Do as many as you can with good form."); BigNumber("GO") }
            else -> InkText("Time! How many ${test.unit} did you do?")
        }
    }
    when {
        stage == 1 && !timed -> PixelButton("I'm done", onClick = { stage = 2 }, modifier = Modifier.fillMaxWidth())
        stage == 2 -> NumberEntry("Number of ${test.unit}", test.maxRaw, onFinish)
    }
}

@Composable
internal fun HoldRunner(onFinish: (Double) -> Unit) {
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) {
        while (startedAt != 0L) { now = System.currentTimeMillis(); delay(100) }
    }
    val elapsed = if (startedAt == 0L) 0L else (now - startedAt).coerceAtLeast(0)
    PixelPanel(Modifier.fillMaxWidth()) {
        InkText(if (startedAt == 0L) "Get into position, then start the stopwatch." else "Hold it! Stop when you break position.")
        BigNumber("%d.%d s".format(elapsed / 1000, elapsed % 1000 / 100))
    }
    if (startedAt == 0L) {
        PixelButton("Start stopwatch", onClick = { startedAt = System.currentTimeMillis(); now = startedAt }, modifier = Modifier.fillMaxWidth().height(72.dp))
    } else {
        PixelButton("Stop", onClick = {
            val seconds = (System.currentTimeMillis() - startedAt) / 1000.0
            startedAt = 0L
            onFinish(Math.round(seconds * 10) / 10.0)
        }, modifier = Modifier.fillMaxWidth().height(96.dp))
    }
}

@Composable
internal fun ReactionRunner(onFinish: (Double) -> Unit) {
    val rounds = 5
    var times by rememberSaveable { mutableStateOf(listOf<Long>()) }
    val currentOnFinish by rememberUpdatedState(onFinish)
    // 0 = waiting for gold, 1 = gold showing, 2 = too early
    var state by remember { mutableIntStateOf(0) }
    var shownAt by remember { mutableLongStateOf(0L) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        state = 0
        delay(Random.nextLong(1500, 4000))
        shownAt = SystemClock.uptimeMillis()
        state = 1
    }

    fun react(at: Long) {
        if (times.size == rounds) return
        when (state) {
            1 -> {
                times = times + (at - shownAt).coerceAtLeast(1)
                if (times.size == rounds) currentOnFinish(times.average()) else attempt++
            }
            0 -> state = 2
            else -> attempt++
        }
    }
    PixelPanel(Modifier.fillMaxWidth()) { InkText("Round ${(times.size + 1).coerceAtMost(rounds)} of $rounds") }
    Box(
        Modifier
            .fillMaxWidth()
            .height(260.dp)
            .background(if (state == 1) LevelUpColors.Gold else LevelUpColors.WoodDark)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick("React") { react(SystemClock.uptimeMillis()); true }
            }
            // Timed when the finger lands, not when it lifts, using the touch event's own timestamp.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    react(down.uptimeMillis)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            when (state) { 0 -> "Wait for gold…"; 1 -> "TAP!"; else -> "Too early! Tap to retry" },
            style = MaterialTheme.typography.headlineSmall,
            color = if (state == 1) LevelUpColors.Ink else LevelUpColors.Parchment,
        )
    }
    if (times.isNotEmpty()) PixelPanel(Modifier.fillMaxWidth()) { InkText("Last: ${times.last()} ms") }
}

// ---- Mental ---------------------------------------------------------------

@Composable
internal fun MultipleChoiceRunner(test: AssessmentTest, onFinish: (Double) -> Unit) {
    val seed = rememberSaveable { Random.nextInt() }
    val questions = remember(seed) { QuestionSource.multipleChoice(test.id, Random(seed)) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var points by rememberSaveable { mutableIntStateOf(0) }
    val q = questions[index]

    PixelPanel(Modifier.fillMaxWidth()) {
        Text("Question ${index + 1} / ${questions.size}", style = MaterialTheme.typography.labelLarge, color = LevelUpColors.InkFaded)
        Text(q.prompt, style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.Ink, modifier = Modifier.padding(top = 6.dp))
    }
    q.options.forEachIndexed { i, option ->
        PixelPanel(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) {
                    val total = points + q.points[i]
                    if (index + 1 == questions.size) onFinish(total.toDouble()) else { points = total; index++ }
                },
        ) {
            Text("${'A' + i}. $option", style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.Ink)
        }
    }
}

@Composable
internal fun DigitSpanRunner(onFinish: (Double) -> Unit) {
    var length by rememberSaveable { mutableIntStateOf(3) }
    var misses by rememberSaveable { mutableIntStateOf(0) }
    var best by rememberSaveable { mutableIntStateOf(0) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    var showing by remember { mutableStateOf<String?>(null) }
    var input by rememberSaveable { mutableStateOf("") }
    val digits = rememberSaveable(round) { List(length) { Random.nextInt(10) }.joinToString("") }
    var shown by rememberSaveable(round) { mutableStateOf(false) }

    LaunchedEffect(round) {
        if (shown) return@LaunchedEffect // Turning the phone doesn't show the digits twice.
        input = ""
        delay(600)
        for (d in digits) { showing = d.toString(); delay(800); showing = " "; delay(200) }
        showing = null
        shown = true
    }
    PixelPanel(Modifier.fillMaxWidth()) {
        InkText("Length $length · best so far $best")
        BigNumber(showing ?: "?")
    }
    if (shown) {
        PixelTextField(input, { input = it.filter(Char::isDigit).take(20) }, "Type the digits in order", keyboardType = KeyboardType.Number)
        PixelButton("Check", enabled = input.isNotEmpty(), onClick = {
            if (input == digits) {
                best = length; length++; misses = 0; round++
            } else if (++misses >= 2) {
                onFinish(best.toDouble())
            } else round++
        }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
internal fun LikertRunner(test: AssessmentTest, onFinish: (Double) -> Unit) {
    val statements = remember { QuestionSource.statements(test.id) }
    var answers by rememberSaveable { mutableStateOf(listOf<Int>()) }
    val s = statements[answers.size.coerceAtMost(statements.size - 1)]
    PixelPanel(Modifier.fillMaxWidth()) {
        Text("${answers.size + 1} / ${statements.size}", style = MaterialTheme.typography.labelLarge, color = LevelUpColors.InkFaded)
        Text("\"${s.text}\"", style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.Ink, modifier = Modifier.padding(vertical = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { v ->
                PixelButton("$v", onClick = {
                    if (answers.size < statements.size) {
                        answers = answers + v
                        if (answers.size == statements.size) onFinish(QuestionSource.likertScore(statements, answers))
                    }
                }, modifier = Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            InkText("not at all", faded = true, modifier = Modifier.weight(1f))
            InkText("very much", faded = true)
        }
    }
}

@Composable
internal fun IdeasRunner(test: AssessmentTest, onFinish: (Double) -> Unit) {
    val obj = rememberSaveable { QuestionSource.ideaObjects.random() }
    var secondsLeft by rememberSaveable { mutableIntStateOf(test.durationSeconds) }
    var ideas by rememberSaveable { mutableStateOf(listOf<String>()) }
    var input by rememberSaveable { mutableStateOf("") }
    fun score() = ideas.map { it.trim().lowercase() }.filter { it.length >= 2 }.toSet().size.toDouble()

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) { delay(1000); secondsLeft-- }
        beep(context)
        onFinish(score())
    }
    PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Parchment) {
        InkText("How many ways can you use $obj?")
        BigNumber(clock(secondsLeft.toLong()))
    }
    Row(verticalAlignment = Alignment.Bottom) {
        PixelTextField(input, { input = it.take(60) }, "An idea", Modifier.weight(1f))
        PixelButton("Add", enabled = input.isNotBlank(), onClick = { ideas = ideas + input; input = "" }, modifier = Modifier.padding(start = 6.dp))
    }
    PixelPanel(Modifier.fillMaxWidth()) {
        if (ideas.isEmpty()) InkText("Your ideas will appear here.", faded = true)
        Column { ideas.forEachIndexed { i, idea -> InkText("${i + 1}. $idea") } }
    }
    PixelButton("I'm out of ideas", onClick = { onFinish(score()) }, modifier = Modifier.fillMaxWidth())
}

