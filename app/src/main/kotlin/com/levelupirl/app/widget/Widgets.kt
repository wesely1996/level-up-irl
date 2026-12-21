package com.levelupirl.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.levelupirl.app.MainActivity
import com.levelupirl.app.container
import com.levelupirl.app.ui.color
import com.levelupirl.designsystem.AvatarArt
import com.levelupirl.designsystem.CoinSprite
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.toBitmap
import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.stats.Stat
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/** Refreshes every home-screen widget. Cheap when none are placed. */
object Widgets {
    suspend fun updateAll(context: Context) {
        runCatching {
            CharacterWidget().updateAll(context)
            QuestsWidget().updateAll(context)
            QuickLogWidget().updateAll(context)
            StatWatchWidget().updateAll(context)
        }
    }
}

private val ink = ColorProvider(LevelUpColors.Ink)
private val faded = ColorProvider(LevelUpColors.InkFaded)
private fun text(size: Int = 13, bold: Boolean = false, color: ColorProvider = ink) =
    TextStyle(color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)

/** Parchment card inside a wooden frame, like the in-app panels. */
@Composable
private fun Frame(content: @Composable () -> Unit) {
    Box(
        GlanceModifier.fillMaxSize().background(LevelUpColors.WoodDark).cornerRadius(10.dp).padding(4.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Box(GlanceModifier.fillMaxSize().background(LevelUpColors.Parchment).cornerRadius(7.dp).padding(8.dp)) { content() }
    }
}

// ---- Character card (2×2) -------------------------------------------------

class CharacterWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.container.repository
        val p = repo.player.first()
        val equipped = repo.inventory.first().filter { it.equipped }.map { it.itemId }.toSet()
        val avatar = p?.let { AvatarArt.scaled(AvatarArt.avatar(context, it.avatar, equipped), 3) }
        val coin = CoinSprite.toBitmap(4)
        provideContent {
            Frame {
                if (p == null || avatar == null) {
                    Text("Create your character in Level Up IRL", style = text())
                } else {
                    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Image(ImageProvider(avatar), contentDescription = "Your character", modifier = GlanceModifier.width(52.dp).height(108.dp))
                        Column(GlanceModifier.padding(start = 6.dp)) {
                            Text(p.name, style = text(15, bold = true), maxLines = 1)
                            Text("Level ${p.level}", style = text(13))
                            LinearProgressIndicator(
                                progress = p.levelProgress,
                                modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                                color = ColorProvider(LevelUpColors.Gold),
                                backgroundColor = ColorProvider(LevelUpColors.ParchmentShade),
                            )
                            Spacer(GlanceModifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(ImageProvider(coin), contentDescription = "Coins", modifier = GlanceModifier.size(14.dp))
                                Text(" ${p.coins}", style = text(13, bold = true))
                            }
                        }
                    }
                }
            }
        }
    }
}

class CharacterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CharacterWidget()
}

// ---- Stat watch (4×1) -----------------------------------------------------

class StatWatchWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p = context.container.repository.player.first()
        provideContent {
            Frame {
                if (p == null) {
                    Text("Level Up IRL", style = text())
                } else {
                    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Stat.entries.forEach { stat ->
                            val fading = stat.category in p.decayWarnings
                            Column(GlanceModifier.defaultWeight().padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    stat.abbreviation + if (fading) "!" else "",
                                    style = text(12, bold = true, color = if (fading) ColorProvider(LevelUpColors.Str) else ink),
                                )
                                LinearProgressIndicator(
                                    progress = (p.stat(stat) / 200.0).toFloat().coerceIn(0f, 1f),
                                    modifier = GlanceModifier.fillMaxWidth().height(5.dp),
                                    color = ColorProvider(stat.color()),
                                    backgroundColor = ColorProvider(LevelUpColors.ParchmentShade),
                                )
                                Text("${p.stat(stat).roundToInt()}", style = text(12))
                            }
                        }
                    }
                }
            }
        }
    }
}

class StatWatchWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatWatchWidget()
}

// ---- Quick log (2×1 / 3×1) ------------------------------------------------

internal val ActivityKey = ActionParameters.Key<String>("activity")
internal val HabitKey = ActionParameters.Key<Long>("habit")

class LogActivityAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ActivityKey] ?: return
        val activity = ActivityCatalog.find(id) ?: return
        val c = context.container
        c.repository.runDailyTick()
        c.repository.logActivity(id, activity.defaultAmount)
        Widgets.updateAll(context)
    }
}

class QuickLogWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val favorites = context.container.repository.favoriteActivities(3).mapNotNull { ActivityCatalog.find(it) }
        provideContent {
            Frame {
                Column(GlanceModifier.fillMaxSize()) {
                    Text("Quick log", style = text(12, bold = true, color = faded))
                    Row(GlanceModifier.fillMaxWidth().padding(top = 4.dp)) {
                        favorites.forEach { a ->
                            Box(
                                GlanceModifier.defaultWeight().padding(2.dp)
                                    .clickable(actionRunCallback<LogActivityAction>(actionParametersOf(ActivityKey to a.id))),
                            ) {
                                Column(
                                    GlanceModifier.fillMaxWidth().background(LevelUpColors.Gold).cornerRadius(6.dp).padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text("+ ${a.name}", style = text(11, bold = true), maxLines = 1)
                                    Text("${a.defaultAmount} ${a.unit.label}", style = text(10))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

class QuickLogWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickLogWidget()
}

// ---- Today's quests & habits (4×2) ----------------------------------------

class ToggleHabitAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[HabitKey] ?: return
        val repo = context.container.repository
        repo.runDailyTick()
        val habit = repo.habits.first().firstOrNull { it.id == id } ?: return
        if (repo.isDoneToday(habit)) repo.uncompleteHabit(id) else repo.completeHabit(id)
        Widgets.updateAll(context)
    }
}

class QuestsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.container.repository
        val quests = repo.currentGoals().first().mapNotNull { it.quest }
        val habits = repo.habits.first().map { it to repo.isDoneToday(it) }
        provideContent {
            Frame {
                Column(GlanceModifier.fillMaxSize()) {
                    Text("Today", style = text(13, bold = true))
                    quests.take(2).forEach { q ->
                        Text(
                            (if (q.done) "✓ " else "◇ ") + "${q.title} (${q.progress.coerceAtMost(q.target)}/${q.target})",
                            style = text(12, color = if (q.done) faded else ink), maxLines = 1,
                        )
                    }
                    habits.take(5).forEach { (habit, done) ->
                        Row(
                            GlanceModifier.fillMaxWidth().padding(vertical = 2.dp)
                                .clickable(actionRunCallback<ToggleHabitAction>(actionParametersOf(HabitKey to habit.id))),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                GlanceModifier.size(14.dp).background(if (done) LevelUpColors.Leaf else LevelUpColors.ParchmentShade).cornerRadius(3.dp),
                            ) {}
                            Text("  ${habit.name}", style = text(12, color = if (done) faded else ink), maxLines = 1)
                        }
                    }
                    if (quests.isEmpty() && habits.isEmpty()) Text("Add habits or a goal in the app.", style = text(12, color = faded))
                }
            }
        }
    }
}

class QuestsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuestsWidget()
}

