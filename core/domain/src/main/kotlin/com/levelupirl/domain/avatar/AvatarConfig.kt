package com.levelupirl.domain.avatar

enum class HairStyle(val label: String) { SHORT("Short"), LONG("Long"), SPIKY("Spiky"), BALD("Bald") }

/** Character-creator choices. Color fields are indices into the palettes defined by the design system. */
data class AvatarConfig(
    val hairStyle: HairStyle = HairStyle.SHORT,
    val hairColor: Int = 0,
    val skinTone: Int = 1,
    val outfitColor: Int = 0,
    val pantsColor: Int = 0,
)
