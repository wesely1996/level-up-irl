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
}

data class CosmeticItem(
    val id: String,
    val name: String,
    val slot: CosmeticSlot,
    val price: Long,
    val levelRequired: Int = 1,
)

/** Built-in cosmetics, all bundled in the APK. Ids are persisted: never rename one. */
object CosmeticCatalog {
    val all = listOf(
        CosmeticItem("hat_beanie", "Cozy beanie", CosmeticSlot.HAT, 150),
        CosmeticItem("hat_wizard", "Wizard hat", CosmeticSlot.HAT, 600, levelRequired = 5),
        CosmeticItem("hat_crown", "Golden crown", CosmeticSlot.HAT, 2500, levelRequired = 15),
        CosmeticItem("face_glasses", "Round glasses", CosmeticSlot.FACE, 200),
        CosmeticItem("face_monocle", "Monocle", CosmeticSlot.FACE, 800, levelRequired = 8),
        CosmeticItem("neck_scarf", "Green scarf", CosmeticSlot.NECK, 180),
        CosmeticItem("neck_amulet", "Amber amulet", CosmeticSlot.NECK, 900, levelRequired = 10),
        CosmeticItem("pet_cat", "Tabby cat", CosmeticSlot.PET, 700, levelRequired = 3),
        CosmeticItem("pet_owl", "Little owl", CosmeticSlot.PET, 1200, levelRequired = 6),
        CosmeticItem("pet_slime", "Friendly slime", CosmeticSlot.PET, 900, levelRequired = 4),
        CosmeticItem("plant_fern", "Potted fern", CosmeticSlot.PLANT, 120),
        CosmeticItem("plant_cactus", "Tiny cactus", CosmeticSlot.PLANT, 160),
        CosmeticItem("light_lantern", "Hanging lantern", CosmeticSlot.LIGHT, 250),
        CosmeticItem("light_candles", "Candle trio", CosmeticSlot.LIGHT, 400, levelRequired = 5),
        CosmeticItem("seat_armchair", "Leather armchair", CosmeticSlot.SEAT, 500, levelRequired = 2),
        CosmeticItem("seat_beanbag", "Bean bag", CosmeticSlot.SEAT, 350),
        CosmeticItem("shelf_books", "Bookshelf", CosmeticSlot.SHELF, 800, levelRequired = 4),
        CosmeticItem("shelf_trophies", "Trophy shelf", CosmeticSlot.SHELF, 1500, levelRequired = 12),
        CosmeticItem("rug_round", "Round woven rug", CosmeticSlot.RUG, 200),
        CosmeticItem("rug_royal", "Royal red rug", CosmeticSlot.RUG, 1000, levelRequired = 10),
    )

    private val byId = all.associateBy { it.id }
    fun find(id: String): CosmeticItem? = byId[id]
}

/** The book-nook room grows with the character's level. */
enum class RoomTier(val label: String, val fromLevel: Int) {
    ATTIC("Tiny attic", 1),
    STUDY("Cozy study", 5),
    LIBRARY("Little library", 10),
    TOWER("Library tower", 20),
    ;

    companion object {
        fun forLevel(level: Int): RoomTier = entries.last { level >= it.fromLevel }
    }
}
