package com.levelupirl.designsystem

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.avatar.HairStyle
import com.levelupirl.domain.cosmetics.CosmeticCatalog
import com.levelupirl.domain.cosmetics.CosmeticSlot

/** Material ids stored in the red channel of `avatar/<style>_mat.png` (see tools/art/label.py). */
object Material {
    const val NONE = 0
    const val OUTLINE = 1
    const val SKIN = 2
    const val HAIR = 3
    const val JACKET = 4
    const val SHIRT = 5
    const val PANTS = 6
    const val BOOTS = 7
    const val OTHER = 8
}

/**
 * Character-creator palettes. The art's own colors come first (skin second), so the
 * default character looks exactly like the reference sprite sheet.
 */
object AvatarPalette {
    /** Mean color of each material in the art, the anchor for recoloring. */
    val reference: Map<Int, Int> = mapOf(
        Material.SKIN to 0xFFE7AF90.toInt(),
        Material.HAIR to 0xFF7B483C.toInt(),
        Material.JACKET to 0xFF79493D.toInt(),
        Material.PANTS to 0xFF455877.toInt(),
    )
    val hairColors = listOf(Color(0xFF7B483C), Color(0xFF2A201E), Color(0xFFE1B45A), Color(0xFFBE4628), Color(0xFFC8C8CD), Color(0xFF466EBE))
    val skinTones = listOf(Color(0xFFFAD6BA), Color(0xFFE7AF90), Color(0xFFCD966E), Color(0xFFA56E4B), Color(0xFF7D5034), Color(0xFF5A3A28))
    val outfitColors = listOf(Color(0xFF79493D), Color(0xFF5A783C), Color(0xFF4669A0), Color(0xFF82323C), Color(0xFF6E5096), Color(0xFF3C786E))
    val pantsColors = listOf(Color(0xFF455877), Color(0xFF644632), Color(0xFF323237), Color(0xFF6E6E73))

    /** Target color per material for a config. Materials left at their art color are omitted. */
    fun targets(config: AvatarConfig): Map<Int, Int> = buildMap {
        fun put(material: Int, color: Color) {
            val argb = color.toArgb()
            if (argb != reference[material]) put(material, argb)
        }
        put(Material.HAIR, hairColors[config.hairColor.mod(hairColors.size)])
        put(Material.SKIN, skinTones[config.skinTone.mod(skinTones.size)])
        put(Material.JACKET, outfitColors[config.outfitColor.mod(outfitColors.size)])
        put(Material.PANTS, pantsColors[config.pantsColor.mod(pantsColors.size)])
    }
}

/** Shading-preserving recolor on raw ARGB pixels (pure, so it's unit-testable). */
object Recolor {
    private fun lum(argb: Int): Double =
        0.299 * (argb shr 16 and 0xFF) + 0.587 * (argb shr 8 and 0xFF) + 0.114 * (argb and 0xFF)

    fun apply(pixels: IntArray, materials: IntArray, targets: Map<Int, Int>, reference: Map<Int, Int>): IntArray {
        require(pixels.size == materials.size)
        if (targets.isEmpty()) return pixels.copyOf()
        return IntArray(pixels.size) { i ->
            val px = pixels[i]
            val target = targets[materials[i]] ?: return@IntArray px
            val ref = reference[materials[i]] ?: return@IntArray px
            val ratio = lum(px) / lum(ref).coerceAtLeast(1.0)
            // Shadows darken the target color; highlights lighten it towards white, which also works on black hair.
            val light = ((ratio - 1) * 0.6).coerceIn(0.0, 0.55)
            fun ch(shift: Int): Int {
                val c = target shr shift and 0xFF
                return (if (ratio <= 1) c * ratio else c + (255 - c) * light).toInt()
            }
            (px and 0xFF000000.toInt()) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
    }
}

/**
 * Loads and composes the bundled art (from the reference images, see docs/ART_PROMPTS.md):
 * the character in 4 hairstyles, cosmetics, pets and the attic room.
 */
object AvatarArt {
    const val WIDTH = 43
    const val SPRITE_HEIGHT = 79
    /** Empty rows above the sprite so tall hats fit. */
    const val HEADROOM = 10
    const val HEIGHT = SPRITE_HEIGHT + HEADROOM
    const val ROOM_WIDTH = 192
    const val ROOM_HEIGHT = 144
    /** Where the character stands in the room: on the rug. */
    const val FLOOR_Y = 133
    const val STAND_X = 86

    private val images = LruCache<String, Bitmap>(64)
    private val composed = LruCache<String, Bitmap>(16)

    fun asset(context: Context, path: String): Bitmap? {
        images.get(path)?.let { return it }
        val bmp = runCatching {
            context.assets.open(path).use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false; inPreferredConfig = Bitmap.Config.ARGB_8888 })
            }
        }.getOrNull() ?: return null
        images.put(path, bmp)
        return bmp
    }

    private fun styleFile(style: HairStyle) = when (style) {
        HairStyle.SHORT -> "short"
        HairStyle.LONG -> "long"
        HairStyle.SPIKY -> "spiky"
        HairStyle.BALD -> "bald"
    }

    /** The character (43 × 89, with headroom) wearing the equipped avatar cosmetics. */
    fun avatar(context: Context, config: AvatarConfig, equipped: Set<String> = emptySet()): Bitmap {
        val worn = equipped.filter { CosmeticCatalog.find(it)?.slot?.onAvatar == true }.sorted()
        val key = "$config|$worn"
        composed.get(key)?.let { return it }
        val name = styleFile(config.hairStyle)
        val base = checkNotNull(asset(context, "avatar/$name.png")) { "missing avatar art" }
        val mat = checkNotNull(asset(context, "avatar/${name}_mat.png"))
        val w = base.width; val h = base.height
        val pixels = IntArray(w * h).also { base.getPixels(it, 0, w, 0, 0, w, h) }
        val matPx = IntArray(w * h).also { mat.getPixels(it, 0, w, 0, 0, w, h) }
        val recolored = Recolor.apply(pixels, IntArray(w * h) { matPx[it] shr 16 and 0xFF }, AvatarPalette.targets(config), AvatarPalette.reference)
        val out = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        out.setPixels(recolored, 0, w, 0, HEADROOM, w, h)
        val canvas = Canvas(out)
        // Draw order: neck, face, then hat on top.
        worn.sortedBy { listOf(CosmeticSlot.NECK, CosmeticSlot.FACE, CosmeticSlot.HAT).indexOf(CosmeticCatalog.find(it)!!.slot) }
            .forEach { id -> asset(context, "cosmetics/$id.png")?.let { canvas.drawBitmap(it, 0f, 0f, null) } }
        composed.put(key, out)
        return out
    }

    /** The attic with the equipped room decorations (192 × 144). */
    fun room(context: Context, equipped: Set<String>): Bitmap {
        val decor = equipped.filter { id -> CosmeticCatalog.find(id)?.slot?.let { !it.onAvatar && it != CosmeticSlot.PET } == true }.sorted()
        val key = "room|$decor"
        composed.get(key)?.let { return it }
        val base = checkNotNull(asset(context, "room/attic.png")) { "missing room art" }
        val out = base.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        // Rugs first so furniture sits on top of them.
        decor.sortedBy { if (it.startsWith("rug_")) 0 else 1 }
            .forEach { id -> asset(context, "cosmetics/$id.png")?.let { canvas.drawBitmap(it, 0f, 0f, null) } }
        composed.put(key, out)
        return out
    }

    fun pet(context: Context, equipped: Set<String>): Bitmap? =
        equipped.firstOrNull { CosmeticCatalog.find(it)?.slot == CosmeticSlot.PET }?.let { asset(context, "cosmetics/$it.png") }

    /** Nearest-neighbor upscale for places that can't scale crisply themselves (widgets). */
    fun scaled(bitmap: Bitmap, factor: Int): Bitmap =
        Bitmap.createScaledBitmap(bitmap, bitmap.width * factor, bitmap.height * factor, false)

}
