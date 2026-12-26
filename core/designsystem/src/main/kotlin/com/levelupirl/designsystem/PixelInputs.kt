package com.levelupirl.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
fun PixelTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    /** Masks the text, for passwords and API keys. */
    secret: Boolean = false,
) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = LevelUpColors.InkFaded)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = LevelUpColors.Ink),
            cursorBrush = SolidColor(LevelUpColors.Ink),
            keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else keyboardType, autoCorrectEnabled = !secret),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
                .background(LevelUpColors.ParchmentShade)
                .border(PixelUnit, LevelUpColors.WoodDark)
                .semantics { contentDescription = label }
                .padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

/** A modal parchment scroll. */
@Composable
fun PixelDialog(onDismiss: () -> Unit, title: String, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        PixelPanel(Modifier.fillMaxWidth()) {
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = LevelUpColors.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

/** Selectable text options, e.g. difficulty or hair style. */
@Composable
fun <T> PixelChoiceRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                Modifier
                    .defaultMinSize(minHeight = MinTouchTarget)
                    .background(if (isSelected) LevelUpColors.Gold else LevelUpColors.ParchmentShade)
                    .border(PixelUnit, if (isSelected) LevelUpColors.WoodDark else LevelUpColors.InkFaded)
                    .semantics { this.selected = isSelected; role = Role.RadioButton }
                    .clickable { onSelect(option) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(option), style = MaterialTheme.typography.labelMedium, color = LevelUpColors.Ink)
            }
        }
    }
}

@Composable
fun ColorSwatchRow(colors: List<Color>, selected: Int, onSelect: (Int) -> Unit, description: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        colors.forEachIndexed { index, color ->
            Box(
                Modifier
                    .size(44.dp)
                    .border(PixelUnit, if (index == selected) LevelUpColors.Gold else LevelUpColors.WoodDark)
                    .padding(PixelUnit)
                    .background(color)
                    .semantics { contentDescription = "$description ${index + 1}"; this.selected = index == selected }
                    .clickable { onSelect(index) },
            )
        }
    }
}

@Composable
fun PixelCheckbox(checked: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(28.dp)) {
        val px = PixelUnit.toPx()
        drawRect(LevelUpColors.WoodDark)
        drawRect(if (checked) LevelUpColors.Leaf else LevelUpColors.Parchment, Offset(px, px), Size(size.width - 2 * px, size.height - 2 * px))
        if (checked) {
            // Pixel check mark.
            val u = size.width / 9
            listOf(2 to 4, 3 to 5, 4 to 6, 5 to 5, 6 to 4, 7 to 3, 7 to 2).forEach { (x, y) ->
                drawRect(Color.White, Offset(x * u - u / 2, y * u), Size(u, u))
            }
        }
    }
}

/** A gold coin sprite followed by an amount. */
@Composable
fun CoinAmount(amount: Long, modifier: Modifier = Modifier, prefix: String = "") {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        PixelSpriteImage(CoinSprite, Modifier.size(18.dp))
        Text(
            "$prefix$amount",
            style = MaterialTheme.typography.labelLarge,
            color = LevelUpColors.Ink,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

val CoinSprite = PixelSprite(
    rows = listOf(
        "..oooo..",
        ".oggggo.",
        "ogglgggo",
        "oglggddo",
        "oglggddo",
        "oggggddo",
        ".oddddo.",
        "..oooo..",
    ),
    palette = mapOf(
        'o' to Color(0xFF5C3A0E),
        'g' to LevelUpColors.Gold,
        'l' to Color(0xFFFFE08A),
        'd' to LevelUpColors.GoldDark,
    ),
)

data class PixelTab(val label: String, val icon: String? = null)

@Composable
fun PixelTabBar(tabs: List<PixelTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(LevelUpColors.WoodDark)
            .padding(PixelUnit * 2),
        horizontalArrangement = Arrangement.spacedBy(PixelUnit * 2),
    ) {
        tabs.forEachIndexed { index, tab ->
            val isSelected = index == selected
            Box(
                Modifier
                    .weight(1f)
                    .background(if (isSelected) LevelUpColors.Gold else LevelUpColors.Wood)
                    .border(PixelUnit, if (isSelected) LevelUpColors.Parchment else LevelUpColors.WoodLight)
                    .semantics { this.selected = isSelected; role = Role.Tab }
                    .clickable { onSelect(index) }
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    tab.icon?.let { PixelIcon(it, Modifier.size(26.dp)) }
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) LevelUpColors.Ink else LevelUpColors.Parchment,
                    )
                }
            }
        }
    }
}
