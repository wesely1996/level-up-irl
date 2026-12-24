package com.levelupirl.app.ui.assessment

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.ui.InkText
import com.levelupirl.app.ui.SCORE_NOTE
import com.levelupirl.app.ui.ScreenColumn
import com.levelupirl.app.ui.ScenePanel
import com.levelupirl.app.ui.SectionTitle
import com.levelupirl.app.ui.textColor
import com.levelupirl.designsystem.Icons
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelBar
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.assessment.TestBattery
import com.levelupirl.domain.stats.Stat
import kotlin.math.roundToInt

/** The test battery: shows every test, its last score and cooldown. Breaks between tests are free. */
@Composable
fun AssessmentScreen(onStartTest: (String) -> Unit, onBack: () -> Unit) {
    val repo = LocalContext.current.container.repository
    val latest by repo.latestTestResults.collectAsStateWithLifecycle(emptyMap())
    val today by repo.todayFlow.collectAsStateWithLifecycle(repo.today())
    val done = TestBattery.all.count { it.id in latest }
    val next = TestBattery.all.firstOrNull { it.id !in latest }

    ScreenColumn {
        TitleBanner("Quick Start Check", Modifier.fillMaxWidth())
        ScenePanel("gym", 206, 90, "A cozy gym")
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText("One short test for every sub-stat. Your results set your starting stats: 100 is the average adult of your age.")
            InkText(SCORE_NOTE, faded = true, modifier = Modifier.padding(top = 6.dp))
            InkText(
                "Take a break between tests whenever you like and come back later. But once a test starts, finish it: " +
                    "quitting mid-test is a sign of low patience, and patience is something to train too.",
                faded = true,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$done / ${TestBattery.all.size} done", style = MaterialTheme.typography.labelLarge, color = LevelUpColors.Ink)
                PixelBar(done / TestBattery.all.size.toFloat(), LevelUpColors.Gold, Modifier.weight(1f).padding(start = 10.dp))
            }
        }
        if (next != null) {
            PixelButton("Next test: ${next.name}", onClick = { onStartTest(next.id) }, modifier = Modifier.fillMaxWidth())
        }

        Stat.entries.forEach { stat ->
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle(stat.displayName, icon = Icons.forStat(stat), color = stat.textColor())
                TestBattery.all.filter { it.subStat.parent == stat }.forEach { test ->
                    val result = latest[test.id]
                    val cooldown = repo.cooldownDaysLeft(test.id, result, today)
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(test.name, style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.Ink)
                            InkText(
                                buildString {
                                    append(test.subStat.displayName)
                                    if (result != null) append(" · scored ${result.score.roundToInt()}")
                                    if (cooldown > 0) append(" · retest in $cooldown d")
                                },
                                faded = true,
                            )
                        }
                        PixelButton(
                            if (result == null) "Start" else "Retest",
                            enabled = cooldown == 0,
                            onClick = { onStartTest(test.id) },
                        )
                    }
                }
            }
        }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}
