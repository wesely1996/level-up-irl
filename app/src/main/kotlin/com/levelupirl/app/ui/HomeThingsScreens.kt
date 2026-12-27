package com.levelupirl.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.levelupirl.app.container
import com.levelupirl.app.sound.Sound
import com.levelupirl.app.ui.training.ChoiceTile
import com.levelupirl.app.ui.training.MultiChoice
import com.levelupirl.app.ui.training.PageWithButtons
import com.levelupirl.app.ui.training.rememberMainScope
import com.levelupirl.designsystem.Icons
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.home.HomeSection
import com.levelupirl.domain.home.HomeThing
import com.levelupirl.domain.home.HomeThings
import com.levelupirl.domain.home.Idea
import com.levelupirl.domain.home.OwnThing
import com.levelupirl.domain.training.Place
import kotlinx.coroutines.launch

/** All pages about the things at home. */
fun NavGraphBuilder.homeRoutes(nav: NavController) {
    val back: () -> Unit = { nav.popBackStack() }
    composable("things") {
        HomeThingsScreen(
            onOpen = { nav.navigate(if (it == HomeSection.WORKOUTS) "equipment" else "things/${it.name}") },
            onOpenIdeas = { nav.navigate("ideas") }, onBack = back,
        )
    }
    composable("things/{section}") { entry ->
        HomeSectionScreen(entry.section() ?: return@composable, onOpenIdeas = { nav.navigate("ideas/${it.name}") }, onBack = back)
    }
    composable("ideas") { IdeasScreen(null, onOpen = { nav.navigate("idea/$it") }, onBack = back) }
    composable("ideas/{section}") { entry -> IdeasScreen(entry.section(), onOpen = { nav.navigate("idea/$it") }, onBack = back) }
    composable("idea/{id}") { entry -> IdeaScreen(entry.arguments?.getString("id").orEmpty(), onBack = back) }
}

private fun androidx.navigation.NavBackStackEntry.section(): HomeSection? = HomeSection.entries.firstOrNull { it.name == arguments?.getString("section") }

/** Null while loading. */
@Composable
internal fun rememberHomeThings(): HomeThings? {
    val home = LocalContext.current.container.home
    val things by remember { home.things }.collectAsStateWithLifecycle(null)
    return things
}

private const val ALWAYS_THERE = "You always have a pen, a notebook and your phone."

/** What the player has at home, by what it's good for. */
@Composable
fun HomeThingsScreen(onOpen: (HomeSection) -> Unit, onOpenIdeas: () -> Unit, onBack: () -> Unit) {
    val workouts = LocalContext.current.container.workouts
    LaunchedEffect(Unit) { workouts.prepare() }
    val places by remember { workouts.equipment }.collectAsStateWithLifecycle(null)
    val home = rememberHomeThings() ?: return
    val equipment = places?.getValue(Place.HOME) ?: return

    ScreenColumn {
        TitleBanner("Home equipment", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText("What do you have at home? Your workouts, ideas and lessons use it.")
            InkText(ALWAYS_THERE, faded = true, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            TileGrid(HomeSection.entries) { section, modifier ->
                val count = home.count(section) + if (section == HomeSection.WORKOUTS) equipment.size else 0
                ChoiceTile(section.label + if (count > 0) "\n$count" else "\n–", section.icon, false, modifier, choice = false) { onOpen(section) }
            }
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            SectionTitle("What can I do with it?", icon = "target")
            InkText("${Idea.possible(home).size} ideas are possible with what you have.", modifier = Modifier.padding(vertical = 6.dp))
            PixelButton("Give me ideas", onClick = onOpenIdeas, modifier = Modifier.fillMaxWidth())
        }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

/** The things of one section, in groups. */
@Composable
fun HomeSectionScreen(section: HomeSection, onOpenIdeas: (HomeSection) -> Unit, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val scope = rememberMainScope()
    val home = rememberHomeThings() ?: return
    val ideas = remember(home) { Idea.possible(home).count { it.section == section } }

    PageWithButtons(buttons = { PixelButton(if (ideas == 1) "Show 1 idea" else "Show $ideas ideas", onClick = { onOpenIdeas(section) }, modifier = Modifier.fillMaxWidth()) }) {
        TitleBanner(section.label, Modifier.fillMaxWidth())
        section.groups.forEach { group ->
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle(group.label, Modifier.padding(bottom = 6.dp))
                MultiChoice(group.things, home.things, { it.label }, { scope.launch { container.home.set(it, it !in home.things) } })
            }
        }
        OwnThingsPanel(section, home)
        InkTextOnWood(ALWAYS_THERE)
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

/** Things that aren't in the lists, in the player's own words. */
@Composable
internal fun OwnThingsPanel(section: HomeSection, home: HomeThings, note: String? = null) {
    val container = LocalContext.current.container
    val scope = rememberMainScope()
    var name by rememberSaveable { mutableStateOf("") }
    PixelPanel(Modifier.fillMaxWidth()) {
        SectionTitle("Something else?")
        note?.let { InkText(it, faded = true, modifier = Modifier.padding(top = 4.dp)) }
        home.own(section).forEach { own ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                InkText(own.name, modifier = Modifier.weight(1f))
                Text(
                    "✕", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.StrText,
                    modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Remove ${own.name}") { scope.launch { container.home.removeOwn(own.id) } }.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            PixelTextField(name, { name = it.take(OwnThing.MAX_NAME) }, "Your own thing", Modifier.weight(1f))
            PixelButton("Add", enabled = name.isNotBlank(), onClick = { val new = name; name = ""; scope.launch { container.home.addOwn(section, new) } })
        }
    }
}

/** What to do with the things at home. Without a [start] section, a few mixed ideas for today. */
@Composable
fun IdeasScreen(start: HomeSection?, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val container = LocalContext.current.container
    var section by rememberSaveable { mutableStateOf(start) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    val home = rememberHomeThings() ?: return
    val today = container.time.today()
    val ideas = remember(home, section, round, today) {
        // Every round looks at a different seed, and none is the same as one of the next days.
        section?.let { s -> Idea.possible(home).filter { it.section == s } } ?: Idea.pick(home, PICKS, today * 1_000 + round)
    }
    val almost = remember(home, section) { Idea.almost(home).filter { it.section == section }.take(ALMOST) }

    ScreenColumn {
        TitleBanner("Ideas", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            PixelChoiceRow(listOf(null) + (HomeSection.entries - HomeSection.WORKOUTS), section, { it?.label ?: "For today" }, { section = it })
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            ideas.forEach { IdeaLine(it, "${it.minutes} min" + it.uses(home.things).joinToString(" · ").let { uses -> if (uses.isEmpty()) "" else " · $uses" }, onOpen) }
        }
        if (section == null) PixelButton("Other ideas", onClick = { round++ }, modifier = Modifier.fillMaxWidth())
        if (almost.isNotEmpty()) {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle("With one more thing")
                almost.forEach { IdeaLine(it, "needs " + it.copy(needs = it.missing(home.things)).uses(emptySet()).single(), onOpen) }
            }
        }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

/** Yarn and scissors would be wrong for repairs and photos. */
private val Idea.icon: String get() = if (activityId == "crafts" && (section != HomeSection.ARTS || needs.any { HomeThing.CARVING_KNIFE in it })) HomeSection.TOOLS.icon else Icons.forActivity(activityId)

private const val PICKS = 5
private const val ALMOST = 6

@Composable
private fun IdeaLine(idea: Idea, detail: String, onOpen: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Open ${idea.title}") { onOpen(idea.id) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(idea.icon, Modifier.size(42.dp).padding(end = 8.dp))
        Column(Modifier.weight(1f)) {
            Text(idea.title, style = MaterialTheme.typography.bodyLarge, color = LevelUpColors.Ink)
            InkText(detail, faded = true)
        }
    }
}

/** One idea with its steps, and the way to log it. */
@Composable
fun IdeaScreen(id: String, onBack: () -> Unit) {
    val container = LocalContext.current.container
    var logging by rememberSaveable { mutableStateOf(false) }
    val home = rememberHomeThings() ?: return
    val idea = remember(id, home) { Idea.find(id, home) } ?: return
    val activity = ActivityCatalog.find(idea.activityId) ?: return

    if (logging) {
        BackHandler { logging = false }
        ScreenColumn {
            TitleBanner(idea.title, Modifier.fillMaxWidth())
            PixelPanel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(activity.name, icon = Icons.forActivity(activity.id))
                    LogForm(activity.copy(defaultAmount = idea.minutes), onCancel = { logging = false }) { minutes, _, _ ->
                        container.sound(Sound.COIN)
                        container.launch { logActivity(activity.id, minutes) }
                        onBack()
                    }
                }
            }
        }
        return
    }

    PageWithButtons(buttons = { PixelButton("I did it", onClick = { logging = true }, modifier = Modifier.fillMaxWidth()) }) {
        TitleBanner(idea.title, Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(idea.icon, Modifier.size(56.dp).padding(end = 10.dp))
                Column {
                    InkText("About ${idea.minutes} minutes")
                    val uses = idea.uses(home.things)
                    if (uses.isNotEmpty()) InkText("You need: ${uses.joinToString(", ")}", faded = true, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            idea.steps.forEachIndexed { i, step -> InkText("${i + 1}. $step", modifier = Modifier.padding(top = if (i == 0) 0.dp else 6.dp)) }
        }
        idea.safety?.let {
            PixelPanel(Modifier.fillMaxWidth()) {
                SectionTitle("Stay safe", color = LevelUpColors.StrText)
                InkText(it, modifier = Modifier.padding(top = 4.dp))
            }
        }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}
