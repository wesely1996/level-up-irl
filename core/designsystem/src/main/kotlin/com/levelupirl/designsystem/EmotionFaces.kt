package com.levelupirl.designsystem

import androidx.compose.ui.graphics.Color
import com.levelupirl.domain.assessment.Emotion

/** 16×16 expression faces for the emotion-recognition test (original art). */
object EmotionFaces {
    private const val SIZE = 16

    fun build(emotion: Emotion, skin: Color = AvatarSprites.skinTones[1]): PixelSprite {
        val g = Array(SIZE) { CharArray(SIZE) { '.' } }
        // Face disc with outline.
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            val dx = x - 7.5; val dy = y - 7.5
            val d = dx * dx + dy * dy
            if (d <= 7.2 * 7.2) g[y][x] = if (d >= 6.2 * 6.2) 'o' else 's'
        }
        fun px(c: Char, vararg points: Pair<Int, Int>) = points.forEach { (x, y) -> g[y][x] = c }
        when (emotion) {
            Emotion.HAPPY -> {
                px('e', 4 to 7, 5 to 6, 6 to 7, 9 to 7, 10 to 6, 11 to 7)
                px('m', 4 to 10, 5 to 11, 6 to 11, 7 to 11, 8 to 11, 9 to 11, 10 to 11, 11 to 10)
                px('r', 3 to 9, 12 to 9)
            }
            Emotion.SAD -> {
                px('e', 5 to 7, 10 to 7, 4 to 5, 5 to 4, 11 to 5, 10 to 4)
                px('m', 5 to 12, 6 to 11, 7 to 11, 8 to 11, 9 to 11, 10 to 12)
                px('b', 5 to 9, 5 to 10)
            }
            Emotion.ANGRY -> {
                px('e', 3 to 4, 4 to 5, 5 to 6, 12 to 4, 11 to 5, 10 to 6, 5 to 7, 10 to 7)
                px('m', 5 to 11, 6 to 11, 7 to 11, 8 to 11, 9 to 11, 10 to 11, 5 to 12, 10 to 12)
                px('r', 3 to 9, 12 to 9, 4 to 9, 11 to 9)
            }
            Emotion.SURPRISED -> {
                px('e', 4 to 4, 5 to 3, 6 to 4, 9 to 4, 10 to 3, 11 to 4)
                px('w', 5 to 6, 10 to 6)
                px('e', 5 to 7, 10 to 7, 4 to 6, 4 to 7, 6 to 6, 6 to 7, 9 to 6, 9 to 7, 11 to 6, 11 to 7)
                px('m', 7 to 10, 8 to 10, 6 to 11, 9 to 11, 6 to 12, 9 to 12, 7 to 13, 8 to 13)
            }
            Emotion.AFRAID -> {
                px('e', 4 to 5, 5 to 4, 6 to 4, 9 to 4, 10 to 4, 11 to 5)
                px('w', 5 to 6, 10 to 6, 4 to 7, 11 to 7)
                px('e', 5 to 7, 10 to 7)
                px('m', 5 to 11, 6 to 10, 7 to 11, 8 to 10, 9 to 11, 10 to 10)
                px('b', 13 to 5, 13 to 6, 2 to 6)
            }
            Emotion.DISGUSTED -> {
                px('e', 3 to 6, 4 to 6, 5 to 5, 10 to 6, 11 to 6, 12 to 6)
                px('e', 4 to 7, 5 to 7, 6 to 7, 9 to 8, 10 to 8, 11 to 8)
                px('m', 5 to 11, 6 to 11, 7 to 10, 8 to 10, 9 to 11, 10 to 12, 11 to 12)
                px('g', 4 to 9, 5 to 9, 10 to 10, 11 to 10)
            }
        }
        return PixelSprite(
            rows = g.map { String(it) },
            palette = mapOf(
                'o' to Color(0xFF241509), 's' to skin, 'e' to Color(0xFF241509), 'w' to Color.White,
                'm' to Color(0xFF8A3A2A), 'r' to Color(0xFFE88A7A), 'b' to Color(0xFF6FB6E8), 'g' to Color(0xFF9DBA5A),
            ),
        )
    }
}
