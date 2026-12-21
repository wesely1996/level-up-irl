package com.levelupirl.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Cozy book-nook palette: warm wood, parchment, candle gold. */
object LevelUpColors {
    val WoodDark = Color(0xFF2E1B10)
    val Wood = Color(0xFF5C3920)
    val WoodLight = Color(0xFF8A5A33)
    val Parchment = Color(0xFFF3E3C3)
    val ParchmentShade = Color(0xFFDDC49A)
    val Ink = Color(0xFF3A2614)
    val InkFaded = Color(0xFF7A5C3E)
    val Gold = Color(0xFFE8A83A)
    val GoldDark = Color(0xFFB07A1E)
    val GoldLight = Color(0xFFF5D78A)
    val Brass = Color(0xFFC9973F)
    val BrassLight = Color(0xFFF0CF7A)
    val Leaf = Color(0xFF5E8C3A)

    val Str = Color(0xFFD9483B)
    val Dex = Color(0xFF4FA845)
    val Int = Color(0xFF3D7DD8)
    val Wis = Color(0xFF5AB0E6)
    val Cha = Color(0xFFE8B53A)

    // Darker versions for text: at least 4.5:1 on parchment.
    val GoldText = Color(0xFF85550C)
    val StrText = Color(0xFFAE2F22)
    val DexText = Color(0xFF2F6E29)
    val IntText = Color(0xFF2A5CA8)
    val WisText = Color(0xFF1F6288)
    val ChaText = Color(0xFF85550C)
}

val PixelFont = FontFamily(
    Font(R.font.pixelify_sans, FontWeight.Normal),
    Font(R.font.pixelify_sans, FontWeight.Bold),
)

/** Really bold letters, for single words in a text. [PixelFont] keeps headings light, as they are larger anyway. */
@OptIn(ExperimentalTextApi::class)
val PixelFontBold = FontFamily(
    Font(R.font.pixelify_sans, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private val LevelUpTypography = Typography(
    headlineSmall = TextStyle(fontFamily = PixelFont, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    titleMedium = TextStyle(fontFamily = PixelFont, fontWeight = FontWeight.Bold, fontSize = 18.sp),
    bodyLarge = TextStyle(fontFamily = PixelFont, fontSize = 17.sp),
    bodyMedium = TextStyle(fontFamily = PixelFont, fontSize = 15.sp),
    labelLarge = TextStyle(fontFamily = PixelFont, fontWeight = FontWeight.Bold, fontSize = 16.sp),
    labelMedium = TextStyle(fontFamily = PixelFont, fontSize = 13.sp),
)

@Composable
fun LevelUpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = LevelUpColors.Gold,
            onPrimary = LevelUpColors.Ink,
            background = LevelUpColors.Wood,
            surface = LevelUpColors.Parchment,
            onSurface = LevelUpColors.Ink,
            onBackground = LevelUpColors.Parchment,
        ),
        typography = LevelUpTypography,
        content = content,
    )
}
