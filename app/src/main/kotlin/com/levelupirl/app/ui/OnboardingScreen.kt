package com.levelupirl.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.levelupirl.app.ui.training.BODY_PRIVACY
import com.levelupirl.app.ui.training.BodyFields
import com.levelupirl.app.ui.training.BodyInput
import com.levelupirl.app.ui.training.FLAG_ASKED_BODY
import com.levelupirl.app.ui.training.rememberSettings
import com.levelupirl.designsystem.AvatarPalette
import com.levelupirl.designsystem.BookNookScene
import com.levelupirl.designsystem.ColorSwatchRow
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PanelStyle
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.TitleBanner
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.avatar.HairStyle
import com.levelupirl.domain.stats.PlayerAge
import com.levelupirl.domain.stats.Sex
import java.time.LocalDate

internal const val SCORE_NOTE = "Scores are game estimates, not medical or IQ measurements."

@Composable
fun OnboardingScreen() {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var birthDay by rememberSaveable { mutableStateOf("") }
    var birthMonth by rememberSaveable { mutableStateOf("") }
    var birthYear by rememberSaveable { mutableStateOf("") }
    var sex by rememberSaveable { mutableStateOf(Sex.FEMALE) }
    var avatar by rememberSaveable(stateSaver = AvatarSaver) { mutableStateOf(AvatarConfig()) }
    var weight by rememberSaveable { mutableStateOf("") }
    var height by rememberSaveable { mutableStateOf("") }
    var inches by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }

    val year = birthYear.toIntOrNull()
    val dateEntered = birthDay.isNotEmpty() && birthMonth.isNotEmpty() && birthYear.length == 4
    val age = if (dateEntered) PlayerAge.check(birthDay.toInt(), birthMonth.toInt(), year!!, LocalDate.now()) else null
    val units = rememberSettings().units
    val body = BodyInput(weight, height, inches)
    val canStart = name.isNotBlank() && age == PlayerAge.Check.OK && body.isFine(units) && !submitted

    ScreenColumn {
        TitleBanner("A new adventure", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText(
                "Welcome, traveler. Your character's stats will mirror your real life: train and they grow, " +
                    "rest too long and they fade. 100 is the average adult, and there is no limit.",
            )
            InkText(SCORE_NOTE, faded = true, modifier = Modifier.padding(top = 6.dp))
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText("Played before? Bring your character back from a backup file.", modifier = Modifier.padding(bottom = 6.dp))
            RestoreBackupButton(hasProgress = false, modifier = Modifier.fillMaxWidth())
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelTextField(name, { name = it.take(24) }, "Character name")
                Text("Date of birth", style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateField(birthDay, { birthDay = it }, "Day", 2, Modifier.weight(1f))
                    DateField(birthMonth, { birthMonth = it }, "Month", 2, Modifier.weight(1f))
                    DateField(birthYear, { birthYear = it }, "Year", 4, Modifier.weight(1.5f))
                }
                when (age) {
                    PlayerAge.Check.TOO_YOUNG -> InkText("Level Up IRL is for players aged ${PlayerAge.MIN} and over.")
                    PlayerAge.Check.INVALID -> InkText("Please enter a valid date.")
                    else -> Unit
                }
                Text("Sex", style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded)
                PixelChoiceRow(Sex.entries, sex, { if (it == Sex.MALE) "Male" else "Female" }, { sex = it })
                InkText(
                    "Used to compare your fitness tests with people like you, to check your age, to estimate calories and to show the body map that fits you. Of the date, only the year is saved. None of this leaves your phone.",
                    faded = true,
                )
            }
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Weight and height (optional)")
                InkText("For the calorie counter in your workouts. Leave them empty if you don't want one. You can add or delete both later.")
                BodyFields(weight, height, inches) { w, h, i -> weight = w; height = h; inches = i }
                InkText(BODY_PRIVACY, faded = true)
            }
        }
        AvatarCreator(avatar, onChange = { avatar = it })
        PixelButton(
            "Begin adventure",
            enabled = canStart,
            onClick = {
                submitted = true
                context.container.settings.setFlag(FLAG_ASKED_BODY)
                context.container.launch { createProfile(name, year!!, sex, avatar, body.cm(units), body.kg(units)) }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DateField(value: String, onChange: (String) -> Unit, label: String, digits: Int, modifier: Modifier) =
    PixelTextField(value, { onChange(it.filter { c -> c in '0'..'9' }.take(digits)) }, label, modifier, KeyboardType.Number)

@Composable
fun AvatarCreator(avatar: AvatarConfig, onChange: (AvatarConfig) -> Unit) {
    PixelPanel(Modifier.fillMaxWidth(), style = PanelStyle.Wood) {
        BookNookScene(avatar, emptySet(), Modifier.fillMaxWidth().height(220.dp))
    }
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Appearance")
            InkText("Hair style", faded = true)
            PixelChoiceRow(HairStyle.entries, avatar.hairStyle, { it.label }, { onChange(avatar.copy(hairStyle = it)) })
            InkText("Hair color", faded = true)
            ColorSwatchRow(AvatarPalette.hairColors, avatar.hairColor, { onChange(avatar.copy(hairColor = it)) }, "Hair color")
            InkText("Skin tone", faded = true)
            ColorSwatchRow(AvatarPalette.skinTones, avatar.skinTone, { onChange(avatar.copy(skinTone = it)) }, "Skin tone")
            InkText("Outfit", faded = true)
            ColorSwatchRow(AvatarPalette.outfitColors, avatar.outfitColor, { onChange(avatar.copy(outfitColor = it)) }, "Outfit color")
            InkText("Trousers", faded = true)
            ColorSwatchRow(AvatarPalette.pantsColors, avatar.pantsColor, { onChange(avatar.copy(pantsColor = it)) }, "Trousers color")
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

