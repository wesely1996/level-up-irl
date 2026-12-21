package com.levelupirl.domain.cosmetics

/** Where a cosmetic goes. One item can be equipped per slot. */
enum class CosmeticSlot(val label: String, val onAvatar: Boolean) {
    HAT("Hat", true),
    FACE("Face", true),
    NECK("Neck", true),
    PET("Pet", false),
    PLANT("Plant", false),
    LIGHT("Light", false),
    SEAT("Seat", false),
    SHELF("Shelf", false),
    RUG("Rug", false),
    WALL("Wall", false),
}

data class CosmeticItem(
    val id: String,
    val name: String,
    val slot: CosmeticSlot,
    val price: Long,
    val levelRequired: Int = 1,
)

/**
 * Built-in cosmetics, all bundled in the APK as art in `designsystem/assets/cosmetics/<id>.png`.
 * The attic already has an armchair, bookshelf, plant, lantern and rug; room items decorate it.
 * Ids are persisted: never rename one.
 */
object CosmeticCatalog {
    val all = listOf(
        CosmeticItem("hat_beanie", "Cozy beanie", CosmeticSlot.HAT, 150),
        CosmeticItem("hat_wizard", "Wizard hat", CosmeticSlot.HAT, 600, levelRequired = 5),
        CosmeticItem("hat_crown", "Golden crown", CosmeticSlot.HAT, 2500, levelRequired = 15),
        CosmeticItem("face_glasses", "Round glasses", CosmeticSlot.FACE, 200),
        CosmeticItem("face_monocle", "Monocle", CosmeticSlot.FACE, 800, levelRequired = 8),
        CosmeticItem("neck_scarf", "Green scarf", CosmeticSlot.NECK, 180),
        CosmeticItem("neck_amulet", "Amber amulet", CosmeticSlot.NECK, 900, levelRequired = 10),
        CosmeticItem("pet_cat", "Sleepy cat", CosmeticSlot.PET, 700, levelRequired = 3),
        CosmeticItem("pet_owl", "Little owl", CosmeticSlot.PET, 1200, levelRequired = 6),
        CosmeticItem("pet_slime", "Friendly slime", CosmeticSlot.PET, 900, levelRequired = 4),
        CosmeticItem("plant_cactus", "Tiny cactus", CosmeticSlot.PLANT, 120),
        CosmeticItem("plant_monstera", "Big floor plant", CosmeticSlot.PLANT, 450, levelRequired = 4),
        CosmeticItem("light_candles", "Candle trio", CosmeticSlot.LIGHT, 250),
        CosmeticItem("light_fairy", "Fairy lights", CosmeticSlot.LIGHT, 500, levelRequired = 5),
        CosmeticItem("seat_cushion", "Floor cushion", CosmeticSlot.SEAT, 200),
        CosmeticItem("seat_beanbag", "Bean bag", CosmeticSlot.SEAT, 350, levelRequired = 2),
        CosmeticItem("shelf_globe", "Globe", CosmeticSlot.SHELF, 600, levelRequired = 4),
        CosmeticItem("shelf_trophies", "Golden trophy", CosmeticSlot.SHELF, 1500, levelRequired = 12),
        CosmeticItem("rug_green", "Forest rug", CosmeticSlot.RUG, 300),
        CosmeticItem("rug_royal", "Royal red rug", CosmeticSlot.RUG, 1000, levelRequired = 10),
        CosmeticItem("wall_painting", "Landscape painting", CosmeticSlot.WALL, 300, levelRequired = 2),
        CosmeticItem("wall_map", "Old map", CosmeticSlot.WALL, 450, levelRequired = 3),
    )

    private val byId = all.associateBy { it.id }
    fun find(id: String): CosmeticItem? = byId[id]
}
