package com.levelupirl.domain.home

import com.levelupirl.domain.home.ThingGroup.*
import com.levelupirl.domain.stats.Stat

/**
 * What things at home are good for. Names are persisted with the player's own things, never rename them.
 *
 * @param stats lessons about these skills can use the things
 */
enum class HomeSection(val label: String, val icon: String, val stats: Set<Stat>) {
    /** Its things are the workout [com.levelupirl.domain.training.Equipment] at home. */
    WORKOUTS("Workouts", "strength", setOf(Stat.STR, Stat.DEX)),
    ARTS("Arts & crafts", "drawing", setOf(Stat.CHA)),
    MUSIC("Music", "music", setOf(Stat.CHA)),
    GAMES("Games & puzzles", "puzzles", setOf(Stat.WIS)),
    KITCHEN("Kitchen", "cooking", setOf(Stat.CHA)),
    NATURE("Garden & nature", "gardening", setOf(Stat.INT)),
    TOOLS("Tools & tech", "tools", setOf(Stat.WIS)),
    BOOKS("Books & learning", "reading", setOf(Stat.INT)),
    ;

    val groups: List<ThingGroup> get() = ThingGroup.entries.filter { it.section == this }
}

enum class ThingGroup(val section: HomeSection, val label: String) {
    DRAWING(HomeSection.ARTS, "Drawing"),
    PAINTING(HomeSection.ARTS, "Painting"),
    PAPER(HomeSection.ARTS, "Paper"),
    TEXTILES(HomeSection.ARTS, "Yarn and fabric"),
    MODELING(HomeSection.ARTS, "Clay, beads and carving"),
    STRINGS(HomeSection.MUSIC, "Strings"),
    KEYS_AND_WIND(HomeSection.MUSIC, "Keys, wind and drums"),
    SOUND(HomeSection.MUSIC, "Singing and listening"),
    TABLE_GAMES(HomeSection.GAMES, "Board and card games"),
    PUZZLES(HomeSection.GAMES, "Puzzles and bricks"),
    COOKING(HomeSection.KITCHEN, "Cooking"),
    BAKING(HomeSection.KITCHEN, "Baking"),
    PLANTS(HomeSection.NATURE, "Plants"),
    WATCHING(HomeSection.NATURE, "Watching nature"),
    WORKSHOP(HomeSection.TOOLS, "Workshop"),
    TECH(HomeSection.TOOLS, "Tech"),
    SHELF(HomeSection.BOOKS, "Books"),
    SCIENCE(HomeSection.BOOKS, "Science and the world"),
    ;

    val things: List<HomeThing> get() = HomeThing.entries.filter { it.group == this }
}

/**
 * Something the player can have at home. A pen, a notebook and the phone are taken for granted, so there is
 * always an idea. Names are persisted, never rename them.
 */
enum class HomeThing(val label: String, val group: ThingGroup) {
    DRAWING_PENCILS("Drawing pencils", DRAWING),
    COLORED_PENCILS("Colored pencils", DRAWING),
    MARKERS("Felt-tip pens", DRAWING),
    PASTELS("Pastels or crayons", DRAWING),
    CHARCOAL("Charcoal", DRAWING),
    CALLIGRAPHY_PEN("Calligraphy pen", DRAWING),

    WATERCOLORS("Watercolors", PAINTING),
    ACRYLICS("Acrylic paint", PAINTING),
    CANVAS("Canvas or thick paper", PAINTING),

    SCISSORS_GLUE("Scissors and glue", PAPER),
    COLORED_PAPER("Colored paper", PAPER),
    CARDBOARD("Cardboard", PAPER),
    MAGAZINES("Old magazines", PAPER),

    KNITTING_NEEDLES("Knitting needles and yarn", TEXTILES),
    CROCHET_HOOK("Crochet hook and yarn", TEXTILES),
    SEWING_KIT("Needle and thread", TEXTILES),
    SEWING_MACHINE("Sewing machine", TEXTILES),
    FABRIC("Fabric or old clothes", TEXTILES),

    CLAY("Modeling clay", MODELING),
    BEADS("Beads and string", MODELING),
    CARVING_KNIFE("Carving knife and wood", MODELING),

    GUITAR("Guitar", STRINGS),
    UKULELE("Ukulele", STRINGS),
    BASS_GUITAR("Bass guitar", STRINGS),
    VIOLIN("Violin or cello", STRINGS),

    PIANO("Piano or keyboard", KEYS_AND_WIND),
    FLUTE("Recorder or flute", KEYS_AND_WIND),
    HARMONICA("Harmonica", KEYS_AND_WIND),
    DRUMS("Drums or percussion", KEYS_AND_WIND),

    MICROPHONE("Microphone", SOUND),
    HEADPHONES("Headphones or speakers", SOUND),

    CHESS("Chess set", TABLE_GAMES),
    CARDS("Playing cards", TABLE_GAMES),
    BOARD_GAMES("Board games", TABLE_GAMES),
    DICE("Dice", TABLE_GAMES),

    JIGSAW("Jigsaw puzzle", PUZZLES),
    PUZZLE_CUBE("Puzzle cube", PUZZLES),
    PUZZLE_BOOK("Puzzle book", PUZZLES),
    BRICKS("Building bricks", PUZZLES),

    STOVE("Stove and pans", COOKING),
    SPICES("Spices or herbs", COOKING),
    BLENDER("Blender", COOKING),

    OVEN("Oven", BAKING),
    BAKING_TIN("Baking tin", BAKING),
    KITCHEN_SCALE("Kitchen scale", BAKING),

    POTS("Pots and soil", PLANTS),
    SEEDS("Seeds", PLANTS),
    HOUSEPLANTS("Houseplants", PLANTS),
    GARDEN("Garden or balcony", PLANTS),

    BINOCULARS("Binoculars", WATCHING),
    MAGNIFYING_GLASS("Magnifying glass", WATCHING),
    BIRD_FEEDER("Bird feeder", WATCHING),

    HAND_TOOLS("Hammer and screwdrivers", WORKSHOP),
    SAW("Saw", WORKSHOP),
    DRILL("Drill", WORKSHOP),
    SANDPAPER("Sandpaper", WORKSHOP),
    BOARDS("Wood or boards", WORKSHOP),

    COMPUTER("Computer", TECH),
    CAMERA("Camera", TECH),
    TRIPOD("Tripod", TECH),
    ELECTRONICS_KIT("Electronics kit", TECH),
    SOLDERING_IRON("Soldering iron", TECH),
    PRINTER_3D("3D printer", TECH),

    NOVELS("Novels", SHELF),
    NONFICTION("Non-fiction", SHELF),
    LANGUAGE_BOOK("Language book", SHELF),

    GLOBE("Globe or atlas", SCIENCE),
    INDEX_CARDS("Index cards", SCIENCE),
    TELESCOPE("Telescope", SCIENCE),
    MICROSCOPE("Microscope", SCIENCE),
    EXPERIMENT_KIT("Experiment kit", SCIENCE),
    ;

    val section: HomeSection get() = group.section
}

/** Something the player added in their own words. */
data class OwnThing(val id: String, val section: HomeSection, val name: String) {
    companion object {
        const val PREFIX = "own_"
        const val MAX_NAME = 40
    }
}

/** Everything the player has at home, except workout equipment. */
data class HomeThings(val things: Set<HomeThing> = emptySet(), val own: List<OwnThing> = emptyList()) {
    fun own(section: HomeSection): List<OwnThing> = own.filter { it.section == section }

    fun count(section: HomeSection): Int = things.count { it.section == section } + own(section).size

    /** What a lesson about a skill of [stat] can use. */
    fun forLessons(stat: Stat): List<String> {
        val sections = HomeSection.entries.filter { stat in it.stats }
        return things.filter { it.section in sections }.sortedBy { it.ordinal }.map { it.label.lowercase() } +
            own.filter { it.section in sections }.take(MAX_OWN_IN_LESSON).map { it.name }
    }

    companion object {
        /** Taken for granted, so there is always something to do. */
        val ALWAYS = listOf("a pen", "a notebook", "a phone")
        private const val MAX_OWN_IN_LESSON = 20
    }
}
