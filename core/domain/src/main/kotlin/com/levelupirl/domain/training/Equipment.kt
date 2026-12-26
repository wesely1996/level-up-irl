package com.levelupirl.domain.training

/** The shelves of the equipment room. */
enum class EquipmentShelf(val label: String) {
    WEIGHTS("Weights"),
    BARS_AND_BANDS("Bars, bands and balls"),
    CARDIO("Cardio"),
}

/**
 * Training equipment a player can own or have access to. A floor, a wall, a sturdy chair, stairs and a
 * backpack are taken for granted, so there is always a workout. Names are persisted, never rename them.
 */
enum class Equipment(val displayName: String, val shelf: EquipmentShelf, val icon: String) {
    DUMBBELLS("Dumbbells", EquipmentShelf.WEIGHTS, "strength"),
    KETTLEBELL("Kettlebell", EquipmentShelf.WEIGHTS, "squats"),
    BARBELL("Barbell and rack", EquipmentShelf.WEIGHTS, "eq_barbell"),
    BENCH("Bench", EquipmentShelf.WEIGHTS, "eq_bench"),
    MACHINES("Weight machines", EquipmentShelf.WEIGHTS, "eq_machines"),
    CABLES("Cable machine", EquipmentShelf.WEIGHTS, "eq_cables"),
    MEDICINE_BALL("Medicine ball", EquipmentShelf.WEIGHTS, "eq_medicine_ball"),

    PULL_UP_BAR("Pull-up bar", EquipmentShelf.BARS_AND_BANDS, "eq_pull_up_bar"),
    DIP_BARS("Dip bars", EquipmentShelf.BARS_AND_BANDS, "eq_dip_bars"),
    RINGS("Rings or straps", EquipmentShelf.BARS_AND_BANDS, "eq_rings"),
    BANDS("Resistance bands", EquipmentShelf.BARS_AND_BANDS, "eq_bands"),
    AB_WHEEL("Ab wheel", EquipmentShelf.BARS_AND_BANDS, "eq_ab_wheel"),
    STABILITY_BALL("Exercise ball", EquipmentShelf.BARS_AND_BANDS, "eq_stability_ball"),
    FOAM_ROLLER("Foam roller", EquipmentShelf.BARS_AND_BANDS, "eq_foam_roller"),

    JUMP_ROPE("Jump rope", EquipmentShelf.CARDIO, "jumping_jacks"),
    STEP_BOX("Step or box", EquipmentShelf.CARDIO, "eq_step_box"),
    BIKE("Bike", EquipmentShelf.CARDIO, "cycling"),
    TREADMILL("Treadmill", EquipmentShelf.CARDIO, "eq_treadmill"),
    ROWER("Rowing machine", EquipmentShelf.CARDIO, "eq_rower"),
    ELLIPTICAL("Elliptical", EquipmentShelf.CARDIO, "eq_elliptical"),
    STAIR_CLIMBER("Stair climber", EquipmentShelf.CARDIO, "eq_stair_climber"),
    PUNCHING_BAG("Punching bag", EquipmentShelf.CARDIO, "eq_punching_bag"),
    POOL("Swimming pool", EquipmentShelf.CARDIO, "swimming"),
    ;

    companion object {
        /** Everything a normal gym has. */
        val GYM: Set<Equipment> = entries.toSet() - setOf(POOL, RINGS)

        /** What a park with a workout area has. */
        val PARK: Set<Equipment> = setOf(PULL_UP_BAR, DIP_BARS)

        /** Reads persisted names, skipping ones this version doesn't know. */
        fun parse(names: Collection<String>): Set<Equipment> = entries.filter { it.name in names }.toSet()
    }
}
