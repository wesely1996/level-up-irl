package com.levelupirl.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.levelupirl.app.container
import com.levelupirl.designsystem.AvatarSprites
import com.levelupirl.designsystem.ColorSwatchRow
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelSpriteImage
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.avatar.HairStyle
import com.levelupirl.domain.stats.Sex
import java.time.LocalDate

@Composable
fun OnboardingScreen() {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var birthYear by rememberSaveable { mutableStateOf("") }
    var sex by rememberSaveable { mutableStateOf(Sex.FEMALE) }
    var avatar by rememberSaveable(stateSaver = AvatarSaver) { mutableStateOf(AvatarConfig()) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    val currentYear = LocalDate.now().year
    val year = birthYear.toIntOrNull()
    val yearValid = year != null && year in (currentYear - 110)..(currentYear - 8)
    val canStart = name.isNotBlank() && yearValid && !submitted

    ScreenColumn {
        TitleBanner("A new adventure", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText(
                "Welcome, traveler. Your character's stats will mirror your real life: train and they grow, " +
                    "rest too long and they fade. 100 is the average adult, and there is no limit.",
            )
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelTextField(name, { name = it.take(24) }, "Character name")
                PixelTextField(
                    birthYear,
                    { birthYear = it.filter(Char::isDigit).take(4) },
                    "Birth year",
                    keyboardType = KeyboardType.Number,
                )
                if (birthYear.length == 4 && !yearValid) InkText("Please enter a valid birth year.", faded = true)
                Text("Sex", style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded)
                PixelChoiceRow(Sex.entries, sex, { if (it == Sex.MALE) "Male" else "Female" }, { sex = it })
                InkText(
                    "Age and sex are only used to compare your fitness tests with people like you. They never leave this phone.",
                    faded = true,
                )
            }
        }
        AvatarCreator(avatar, onChange = { avatar = it })
        PixelButton(
            "Begin adventure",
            enabled = canStart,
            onClick = {
                submitted = true
                context.container.launch { createProfile(name, year!!, sex, avatar) }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun AvatarCreator(avatar: AvatarConfig, onChange: (AvatarConfig) -> Unit) {
    PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
        PixelSpriteImage(AvatarSprites.build(avatar), Modifier.fillMaxWidth().height(160.dp), contentDescription = "Preview of your character")
    }
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Appearance")
            InkText("Hair style", faded = true)
            PixelChoiceRow(HairStyle.entries, avatar.hairStyle, { it.label }, { onChange(avatar.copy(hairStyle = it)) })
            InkText("Hair color", faded = true)
            ColorSwatchRow(AvatarSprites.hairColors, avatar.hairColor, { onChange(avatar.copy(hairColor = it)) }, "Hair color")
            InkText("Skin tone", faded = true)
            ColorSwatchRow(AvatarSprites.skinTones, avatar.skinTone, { onChange(avatar.copy(skinTone = it)) }, "Skin tone")
            InkText("Outfit", faded = true)
            ColorSwatchRow(AvatarSprites.outfitColors, avatar.outfitColor, { onChange(avatar.copy(outfitColor = it)) }, "Outfit color")
            InkText("Trousers", faded = true)
            ColorSwatchRow(AvatarSprites.pantsColors, avatar.pantsColor, { onChange(avatar.copy(pantsColor = it)) }, "Trousers color")
        }
    }
}

@Composable
fun AvatarEditScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val player by context.container.repository.player.collectAsStateWithLifecycle(null)
    val current = player?.avatar ?: return
    var avatar by rememberSaveable(current, stateSaver = AvatarSaver) { mutableStateOf(current) }
    ScreenColumn {
        TitleBanner("Edit character", Modifier.fillMaxWidth())
        AvatarCreator(avatar, onChange = { avatar = it })
        PixelButton(
            "Save",
            onClick = {
                context.container.launch { updateAvatar(avatar) }
                onDone()
            },
            modifier = Modifier.fillMaxWidth(),
        )
        PixelButton("Cancel", onClick = onDone, modifier = Modifier.fillMaxWidth())
    }
}

private val AvatarSaver = androidx.compose.runtime.saveable.listSaver<AvatarConfig, Int>(
    save = { listOf(it.hairStyle.ordinal, it.hairColor, it.skinTone, it.outfitColor, it.pantsColor) },
    restore = { AvatarConfig(HairStyle.entries[it[0]], it[1], it[2], it[3], it[4]) },
)

