package com.levelupirl.app.ui.assessment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.levelupirl.app.container
import com.levelupirl.app.ui.InkText
import com.levelupirl.app.ui.ScreenColumn
import com.levelupirl.app.ui.ScenePanel
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.app.ui.color
import com.levelupirl.app.ui.textColor
import com.levelupirl.data.repo.GameRepository.TestOutcome
import com.levelupirl.designsystem.Icons
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelDialog
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.StatRow
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.assessment.AssessmentTest
import com.levelupirl.domain.assessment.TestBattery
import com.levelupirl.domain.assessment.TestKind
import com.levelupirl.domain.stats.StatCategory
import kotlin.math.roundToInt

private enum class Phase { INTRO, RUNNING, SAVING, RESULT }

/**
 * Runs one test: instructions → test → result. Leaving during the RUNNING phase
 * (back press, then confirming) is recorded as quitting mid-test.
 */
@Composable
fun TestScreen(testId: String, onDone: () -> Unit, onNextTest: (String) -> Unit) {
    val test = TestBattery.find(testId) ?: return onDone()
    val container = LocalContext.current.container
    var phase by rememberSaveable { mutableStateOf(Phase.INTRO) }
    var raw by rememberSaveable { mutableStateOf<Double?>(null) }
    var outcome by remember { mutableStateOf<TestOutcome?>(null) }
    var confirmQuit by remember { mutableStateOf(false) }

    // Keep the screen awake while a test runs (timers, holds).
    val view = LocalView.current
    DisposableEffect(phase) {
        view.keepScreenOn = phase == Phase.RUNNING
        onDispose { view.keepScreenOn = false }
    }

    BackHandler(enabled = phase == Phase.RUNNING) { confirmQuit = true }

    // Runs again if the screen is recreated (rotation); the repository saves the result only once.
    LaunchedEffect(raw) {
        raw?.let {
            outcome = container.repository.recordTestResult(test.id, it)
            phase = Phase.RESULT
        }
    }

    fun finish(result: Double) {
        phase = Phase.SAVING
        raw = result
    }

    ScreenColumn {
        TitleBanner(test.name, Modifier.fillMaxWidth())
        when (phase) {
            Phase.INTRO -> Intro(test, onStart = { phase = Phase.RUNNING }, onBack = onDone)
            Phase.RUNNING -> {
                TestRunner(test, onFinish = ::finish)
                PixelButton("Quit test", onClick = { confirmQuit = true }, modifier = Modifier.fillMaxWidth())
            }
            Phase.SAVING -> InkText("Recording your result…")
            Phase.RESULT -> if (outcome != null) Result(test, outcome, onDone, onNextTest)
        }
    }

    if (confirmQuit) {
        PixelDialog(onDismiss = { confirmQuit = false }, title = "Quit this test?") {
            InkText("Quitting in the middle of a test counts against your patience. Breaks are free between tests, not during them.")
            PixelButton("Keep going", onClick = { confirmQuit = false }, modifier = Modifier.fillMaxWidth())
            PixelButton("Quit anyway", onClick = {
                confirmQuit = false
                container.launch { recordTestAbandoned(test.id) }
                onDone()
            }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Intro(test: AssessmentTest, onStart: () -> Unit, onBack: () -> Unit) {
    if (test.category == StatCategory.PHYSICAL) ScenePanel("gym", 206, 90, "A cozy gym")
    else ScenePanel("library", 206, 82, "A library with a fireplace")
    PixelPanel(Modifier.fillMaxWidth()) {
        Text(
            "${test.subStat.parent.abbreviation} · ${test.subStat.displayName}",
            style = MaterialTheme.typography.labelLarge,
            color = test.subStat.parent.textColor(),
        )
        InkText(test.instructions, modifier = Modifier.padding(top = 6.dp))
        if (test.category == StatCategory.PHYSICAL) {
            InkText(
                "Warm up first and stop if anything hurts. Your score is compared with people of your age and sex.",
                faded = true,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("Patience check", icon = "plank", color = LevelUpColors.GoldText)
        InkText("Don't quit mid-test. Take a break before starting if you need one.", faded = true)
    }
    PixelButton("I'm ready, start", onClick = onStart, modifier = Modifier.fillMaxWidth())
    PixelButton("Not now", onClick = onBack, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun TestRunner(test: AssessmentTest, onFinish: (Double) -> Unit) {
    when (test.kind) {
        TestKind.COUNT_UNTIMED -> CountRunner(test, timed = false, onFinish = onFinish)
        TestKind.COUNT_TIMED -> CountRunner(test, timed = true, onFinish = onFinish)
        TestKind.HOLD -> HoldRunner(onFinish)
        TestKind.REACTION -> ReactionRunner(onFinish)
        TestKind.MULTIPLE_CHOICE -> MultipleChoiceRunner(test, onFinish)
        TestKind.DIGIT_SPAN -> DigitSpanRunner(onFinish)
        TestKind.LIKERT -> LikertRunner(test, onFinish)
        TestKind.IDEAS -> IdeasRunner(test, onFinish)
    }
}

@Composable
private fun Result(test: AssessmentTest, outcome: TestOutcome?, onDone: () -> Unit, onNextTest: (String) -> Unit) {
    val repo = LocalContext.current.container.repository
    when (outcome) {
        is TestOutcome.Scored -> {
            val r = outcome.result
            val change = r.score - r.previousValue
            PixelPanel(Modifier.fillMaxWidth()) {
                Text("Result", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Ink)
                InkText("${formatRaw(r.raw)} ${test.unit}".trim())
                StatRow(
                    test.subStat.parent.abbreviation,
                    r.score.roundToInt(),
                    test.subStat.parent.color(),
                    Modifier.padding(vertical = 8.dp),
                    icon = Icons.forStat(test.subStat.parent),
                )
                InkText(
                    "${test.subStat.displayName}: ${r.score.roundToInt()} " +
                        "(${if (change >= 0) "+" else ""}${change.roundToInt()} from ${r.previousValue.roundToInt()})",
                )
                InkText(verdict(r.score), faded = true, modifier = Modifier.padding(top = 4.dp))
            }
        }
        is TestOutcome.OnCooldown -> PixelPanel(Modifier.fillMaxWidth()) {
            InkText("This test can be retaken in ${outcome.daysLeft} days. Your result wasn't saved.")
        }
        else -> PixelPanel(Modifier.fillMaxWidth()) {
            InkText("That result doesn't look right, so it wasn't saved. Please try again.")
        }
    }
    var nextId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val taken = repo.latestTestResults
        taken.collect { latest -> nextId = TestBattery.all.firstOrNull { it.id !in latest }?.id }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        PixelButton("Take a break", onClick = onDone, modifier = Modifier.weight(1f).padding(end = 6.dp))
        nextId?.let { id ->
            PixelButton("Next test", onClick = { onNextTest(id) }, modifier = Modifier.weight(1f).padding(start = 6.dp))
        }
    }
}

private fun verdict(score: Double): String = when {
    score >= 130 -> "Exceptional, top few percent of people like you."
    score >= 115 -> "Well above average. Impressive!"
    score >= 100 -> "Above average. A solid starting point."
    score >= 85 -> "A little below average. Lots of room to level up!"
    else -> "Your starting line. Every session from here counts."
}

internal fun formatRaw(raw: Double): String =
    if (raw == raw.toLong().toDouble()) raw.toLong().toString() else String.format(java.util.Locale.US, "%.1f", raw)
