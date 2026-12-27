package com.levelupirl.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.app.ui.training.rememberBook
import com.levelupirl.app.ui.training.rememberMainScope
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelCheckbox
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.home.HomeSection
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.EquipmentShelf
import com.levelupirl.domain.training.Place
import kotlinx.coroutines.launch

/** The equipment room: the player ticks what they can train with at home and at the gym, and workouts use only that. */
@Composable
fun EquipmentScreen(onBack: () -> Unit) {
    val workouts = LocalContext.current.container.workouts
    val scope = rememberMainScope()
    val book = rememberBook()
    LaunchedEffect(Unit) { workouts.prepare() }
    val places by remember { workouts.equipment }.collectAsStateWithLifecycle(null)
    var place by rememberSaveable { mutableStateOf(Place.HOME) }
    val home = rememberHomeThings() ?: return
    val owned = places?.getValue(place) ?: return
    val gym = place == Place.GYM
    // From what is saved, not from what is shown: two quick taps must both count.
    fun change(new: (Set<Equipment>) -> Set<Equipment>) { scope.launch { workouts.changeEquipment(place, new) } }

    ScreenColumn {
        TitleBanner("Equipment room", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            PixelChoiceRow(listOf(Place.HOME, Place.GYM), place, { if (it == Place.HOME) "At home" else "At my gym" }, { place = it }, Modifier.padding(bottom = 8.dp))
            InkText(if (gym) "Tap everything your gym has. Workouts at the gym only use what's here." else "Tap everything you can train with at home. Workouts at home only use what's here.")
            InkText(
                (if (gym) "" else "You always have a floor, a wall, a sturdy chair, stairs and a backpack. ") +
                    "${book.possibleWith(owned).size} of ${book.all.size} exercises are possible.",
                faded = true,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (gym) PixelButton("A normal gym", onClick = { change { it + Equipment.GYM } }, modifier = Modifier.weight(1f))
                PixelButton("Clear all", onClick = { change { emptySet() } }, enabled = owned.isNotEmpty(), modifier = Modifier.weight(1f))
            }
        }
        EquipmentShelf.entries.forEach { shelf ->
            PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
                Text(shelf.label, style = MaterialTheme.typography.titleMedium, color = LevelUpColors.GoldLight, modifier = Modifier.padding(bottom = 6.dp))
                TileGrid(Equipment.entries.filter { it.shelf == shelf }) { item, modifier ->
                    EquipmentTile(item, item in owned, modifier) { on -> change { if (on) it + item else it - item } }
                }
            }
        }
        if (!gym) OwnThingsPanel(HomeSection.WORKOUTS, home, "Workouts only know the things above. Lessons you ask the owl for use these, too.")
        PixelButton("Done", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

/** Available equipment stands in the light; the rest is a faint shape on the shelf. */
@Composable
private fun EquipmentTile(item: Equipment, owned: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    PixelPanel(
        modifier.toggleable(value = owned, role = Role.Checkbox, onValueChange = onChange),
        style = if (owned) PanelStyle.Parchment else PanelStyle.Wood,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                PixelIcon(item.icon, Modifier.size(52.dp).alpha(if (owned) 1f else 0.4f))
                Text(
                    item.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (owned) LevelUpColors.Ink else LevelUpColors.Parchment,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (owned) PixelCheckbox(true, Modifier.align(Alignment.TopEnd).size(18.dp))
        }
    }
}
