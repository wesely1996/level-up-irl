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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelCheckbox
import com.levelupirl.designsystem.PixelIcon
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.EquipmentShelf
import com.levelupirl.domain.training.Exercises

/** The equipment room: the player ticks what they can train with, and workouts use only that. */
@Composable
fun EquipmentScreen(onBack: () -> Unit) {
    val store = LocalContext.current.container.settings
    val settings by store.settings.collectAsStateWithLifecycle(store.current())
    val owned = settings.equipment
    fun set(equipment: Set<Equipment>) = store.update { it.copy(equipment = equipment) }

    ScreenColumn {
        TitleBanner("Equipment room", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText("Tap everything you can train with, at home or at a gym. Your workouts only use what's here.")
            InkText(
                "You always have a floor, a wall, a sturdy chair, stairs and a backpack. ${Exercises.possibleWith(owned).size} of ${Exercises.all.size} exercises are possible now.",
                faded = true,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("I go to a gym", onClick = { set(owned + Equipment.GYM) }, modifier = Modifier.weight(1f))
                PixelButton("Clear all", onClick = { set(emptySet()) }, enabled = owned.isNotEmpty(), modifier = Modifier.weight(1f))
            }
        }
        EquipmentShelf.entries.forEach { shelf ->
            PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
                Text(shelf.label, style = MaterialTheme.typography.titleMedium, color = LevelUpColors.GoldLight, modifier = Modifier.padding(bottom = 6.dp))
                TileGrid(Equipment.entries.filter { it.shelf == shelf }) { item, modifier ->
                    EquipmentTile(item, item in owned, modifier) { on -> set(if (on) owned + item else owned - item) }
                }
            }
        }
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
