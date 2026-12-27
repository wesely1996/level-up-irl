package com.levelupirl.domain.home

import com.levelupirl.domain.home.HomeThing.*

/** All ideas. Every thing in the catalog is used by at least one of them, and every section has some that need nothing. */
object IdeaCatalog {
    private const val WITH_ADULT = " If you're under 16, do this with an adult."

    private class Builder(private val section: HomeSection) {
        val ideas = mutableListOf<Idea>()

        fun idea(id: String, title: String, activityId: String, minutes: Int, vararg needs: Any, safety: String? = null, steps: List<String>) {
            @Suppress("UNCHECKED_CAST")
            ideas += Idea(id, section, title, activityId, minutes, needs.map { if (it is HomeThing) setOf(it) else it as Set<HomeThing> }, steps, safety)
        }

        fun any(vararg things: HomeThing): Set<HomeThing> = things.toSet()
    }

    private fun section(section: HomeSection, build: Builder.() -> Unit): List<Idea> = Builder(section).apply(build).ideas

    private val arts = section(HomeSection.ARTS) {
        idea("blind_contour", "Draw without looking", "drawing", 15, steps = listOf(
            "Put an everyday object in front of you.",
            "Look only at the object and let your pen follow its edge slowly, without looking at the paper.",
            "Make five of them. They look funny, but they teach your eyes to really see.",
        ))
        idea("one_line", "One line, one picture", "drawing", 15, steps = listOf(
            "Pick a cup, a plant or your own hand.",
            "Draw it without lifting the pen once.",
            "Do it three times and circle the one you like best.",
        ))
        idea("patterns", "Eight tiny patterns", "drawing", 20, steps = listOf(
            "Divide a page into eight boxes.",
            "Fill each box with a different pattern: dots, waves, leaves, scales.",
            "Make some boxes very dark and some very light, so the page gets contrast.",
        ))
        idea("light_and_shadow", "Light and shadow", "drawing", 30, any(DRAWING_PENCILS, CHARCOAL), steps = listOf(
            "Put an egg or a ball next to a lamp.",
            "Draw the outline and mark where the light comes from.",
            "Shade in five steps, from white paper to the darkest gray.",
            "Add the shadow on the table. Squint to see how dark it really is.",
        ))
        idea("lift_the_light", "Draw with an eraser", "drawing", 30, CHARCOAL, steps = listOf(
            "Cover a page with an even gray layer of charcoal.",
            "Take the light parts of a face or a cloud away with an eraser or a bit of soft bread.",
            "Add the darkest parts last, only a few.",
        ))
        idea("two_moods", "One view, two moods", "drawing", 40, any(COLORED_PENCILS, PASTELS, MARKERS), steps = listOf(
            "Fold a page in half and sketch the view from your window on both sides.",
            "Color one side with warm colors only, the other with cool ones only.",
            "Write one word for the feeling under each.",
        ))
        idea("lettering", "Letter a sentence you love", "drawing", 30, any(CALLIGRAPHY_PEN, MARKERS), steps = listOf(
            "Choose a line from a song, a book or a friend.",
            "Draw thin lines as a guide.",
            "Write slowly: light strokes going up, strong strokes going down.",
            "Decorate the corners and hang it up.",
        ))
        idea("sunset", "Paint a sunset sky", "drawing", 40, WATERCOLORS, steps = listOf(
            "Wet the paper with clean water.",
            "Paint yellow at the bottom, then orange and red, and blue at the top. Let the colors flow.",
            "Wait until it's completely dry.",
            "Paint the dark shapes of trees or roofs along the bottom.",
        ))
        idea("still_life", "Paint three things", "drawing", 60, ACRYLICS, CANVAS, steps = listOf(
            "Put three things from your kitchen next to a window.",
            "Paint only the big shapes first, in middle tones.",
            "Add the shadows, and the brightest spots last.",
            "Step back every ten minutes. You see mistakes better from far away.",
        ))
        idea("greeting_card", "Make a card for someone", "crafts", 30, SCISSORS_GLUE, COLORED_PAPER, steps = listOf(
            "Think of someone who would be happy about mail.",
            "Fold a card, and cut simple shapes in three sizes.",
            "Glue them on in layers, the largest at the bottom.",
            "Write two honest sentences inside, and give it to them.",
        ))
        idea("origami", "Fold an origami animal", "crafts", 25, COLORED_PAPER, steps = listOf(
            "Make a square sheet and look up a simple animal, like a fox or a jumping frog.",
            "Fold slowly and press every crease with your fingernail.",
            "Fold a second one without looking at the instructions.",
        ))
        idea("collage", "Cut a collage", "crafts", 45, MAGAZINES, SCISSORS_GLUE, steps = listOf(
            "Choose a theme, such as \"my next year\".",
            "Cut out 15 pictures and words without thinking for long.",
            "Move them around until it feels right, and only then use the glue.",
            "Give it a title.",
        ))
        idea("cardboard", "Build with cardboard", "crafts", 60, CARDBOARD, SCISSORS_GLUE, steps = listOf(
            "Choose something useful: a phone stand, a drawer divider or a cable box.",
            "Measure, and draw all parts in your notebook.",
            "Cut them out and test whether they fit before you glue.",
            "Find the weakest spot and make it stronger.",
        ))
        idea("knit_square", "Knit a square", "crafts", 45, KNITTING_NEEDLES, steps = listOf(
            "Cast on 20 stitches.",
            "Knit every row until the piece is as high as it's wide.",
            "Count your stitches every few rows, so none gets lost.",
            "Bind off. Over time, squares become a blanket.",
        ))
        idea("crochet_coaster", "Crochet a coaster", "crafts", 45, CROCHET_HOOK, steps = listOf(
            "Start with 6 single crochet stitches in a ring.",
            "Add 6 stitches in every round, so it stays flat: 12, 18, 24.",
            "Stop when your cup fits on it.",
            "Fasten off and hide the end of the yarn.",
        ))
        idea("mend", "Mend something", "crafts", 30, SEWING_KIT, steps = listOf(
            "Find something with a loose button or a small hole.",
            "Choose thread in the same color, or a bright one if everybody may see it.",
            "Sew with small, even stitches, and finish with a knot on the inside.",
        ))
        idea("shirt_bag", "Turn an old shirt into a bag", "crafts", 60, FABRIC, any(SEWING_KIT, SEWING_MACHINE), steps = listOf(
            "Take a T-shirt you don't need any more.",
            "Cut off the sleeves and the collar. The shoulders become the handles.",
            "Turn it inside out and sew the bottom closed, twice.",
            "Turn it back and take it shopping.",
        ))
        idea("cushion", "Sew a cushion cover", "crafts", 90, SEWING_MACHINE, FABRIC, steps = listOf(
            "Measure the cushion and add 1.5 cm (half an inch) on every side.",
            "Cut one front, and two back pieces that overlap by a hand's width.",
            "Hem the edges of the back pieces that will overlap.",
            "Lay everything with the nice sides together, sew all around and turn it.",
        ))
        idea("pinch_pot", "Pinch a small bowl", "crafts", 45, CLAY, steps = listOf(
            "Roll a ball the size of a tangerine.",
            "Push your thumb into the middle, and pinch the wall thinner while you turn it.",
            "Smooth it with a damp finger and scratch in a pattern.",
            "Let it dry as the package says.",
        ))
        idea("bracelet", "String a bracelet", "crafts", 30, BEADS, steps = listOf(
            "Lay out a pattern that repeats three times.",
            "Cut the string a hand longer than you need.",
            "String it, tie a double knot and give the bracelet to someone.",
        ))
        idea("carve", "Carve a butter knife", "crafts", 60, CARVING_KNIFE, safety = "Always cut away from your body, and keep the other hand behind the blade.$WITH_ADULT", steps = listOf(
            "Choose a straight, soft piece of wood without knots.",
            "Draw a simple shape on both sides.",
            "Take off thin shavings with short strokes, always along the grain.",
            "Round the edges last.",
        ))
    }

    private val music = section(HomeSection.MUSIC) {
        idea("clap", "Clap a rhythm", "music", 10, steps = listOf(
            "Set a metronome app to 80 beats a minute.",
            "Clap on every beat, then only on beats 2 and 4, then twice on every beat.",
            "Record yourself, and listen where you're too early or too late.",
        ))
        idea("new_verse", "Write a new verse", "music", 20, steps = listOf(
            "Take a tune you know by heart.",
            "Write four new lines about your day that fit the melody.",
            "Sing it out loud, and change what stumbles.",
        ))
        idea("three_chords", "Three chords, one song", "music", 30, any(GUITAR, UKULELE), steps = listOf(
            "Practice changing between G, C and D on the guitar, or C, F and G on the ukulele.",
            "Count how many clean changes you manage in one minute, and note the number.",
            "Play a song that needs only these three.",
            "Beat your number tomorrow.",
        ))
        idea("bass_line", "Hold the song together", "music", 30, BASS_GUITAR, steps = listOf(
            "Choose a slow song and look up its chords.",
            "Play only the lowest note of each chord, exactly on beat 1.",
            "Play it on every beat, then add one note of your own.",
        ))
        idea("long_bows", "Long, calm notes", "music", 20, VIOLIN, steps = listOf(
            "Tune your instrument.",
            "Play the open strings, eight slow counts for every bow stroke.",
            "Play one scale slowly and correct every note by ear.",
            "Finish with a piece you like.",
        ))
        idea("hands_together", "Hands together", "music", 30, PIANO, steps = listOf(
            "Choose just four bars.",
            "Play the right hand alone until it works three times in a row. Then the left.",
            "Play both together at half the speed.",
            "Get faster only when it stays clean.",
        ))
        idea("by_ear", "Learn a tune by ear", "music", 25, any(FLUTE, HARMONICA, PIANO, VIOLIN), steps = listOf(
            "Choose a children's song and sing it.",
            "Find the first note on your instrument.",
            "Continue line by line, without sheet music.",
            "Play it from beginning to end with your eyes closed.",
        ))
        idea("steady_beat", "A steady beat", "music", 20, DRUMS, steps = listOf(
            "Set a metronome app to 70 beats a minute.",
            "Play one simple beat for three minutes without changing it.",
            "Play it as softly as you can. That's harder than loud.",
            "Raise the speed by 5 when it stays steady.",
        ))
        idea("record_song", "Record yourself singing", "music", 30, MICROPHONE, steps = listOf(
            "Warm up: hum, then slide from low to high and back.",
            "Record one song from start to end.",
            "Note one thing you like and one you want to change.",
            "Record it once more.",
        ))
        idea("listen", "Really listen to an album", "music", 45, HEADPHONES, steps = listOf(
            "Choose an album you have never heard from start to end.",
            "Put the screen away.",
            "Note for every song: the mood, one instrument and your favorite moment.",
        ))
    }

    private val games = section(HomeSection.GAMES) {
        idea("maze", "Draw a maze", "puzzles", 20, steps = listOf(
            "Draw the right way through first, with many turns.",
            "Add walls, dead ends and one wrong way that looks right.",
            "Let someone else solve it, and watch where they get stuck.",
        ))
        idea("magic_square", "Make a magic square", "puzzles", 15, steps = listOf(
            "Draw a grid of three by three boxes.",
            "Put in the numbers 1 to 9, so that every row, column and diagonal adds up to 15.",
            "Hint: 5 belongs in the middle.",
            "There is only one solution, but you can turn and mirror it. How many squares do you get?",
        ))
        idea("chess_mate", "Practice one checkmate", "puzzles", 30, CHESS, steps = listOf(
            "Put a king and a queen against a lonely king.",
            "Play both sides, and push the king to the edge step by step.",
            "Repeat until you need fewer than 15 moves, without a stalemate.",
            "Try it with a rook instead of the queen.",
        ))
        idea("card_story", "Remember the cards", "memory_training", 15, CARDS, steps = listOf(
            "Shuffle, and look at ten cards for one minute.",
            "Turn them into a story: the queen of hearts meets seven dwarfs…",
            "Say them in order with the cards face down.",
            "Add two cards in every round you get right.",
        ))
        idea("game_night", "Invite to a game night", "socializing", 120, any(BOARD_GAMES, CARDS), steps = listOf(
            "Invite one to four people.",
            "Choose a game everybody can learn in ten minutes.",
            "Explain it with one open practice round.",
            "Whoever comes last picks the next game.",
        ))
        idea("dice_target", "Beat the dice", "study_math", 10, DICE, steps = listOf(
            "Roll two dice and multiply them. That's your target.",
            "Roll four more numbers.",
            "Get as near to the target as you can with + − × ÷, using every number once.",
            "Play five rounds.",
        ))
        idea("jigsaw", "Jigsaw without the picture", "puzzles", 45, JIGSAW, steps = listOf(
            "Sort the pieces: edges first, then by color.",
            "Put the box out of sight.",
            "Look at the shapes, not only at the colors.",
            "Stop after 45 minutes, even if it's hard.",
        ))
        idea("cube_layer", "Solve one layer", "puzzles", 30, PUZZLE_CUBE, steps = listOf(
            "Make a cross on one side. Its edges must fit the middle colors of the other sides.",
            "Bring in the four corners.",
            "Write down the moves that worked.",
            "Mix it up and repeat until you don't need your notes.",
        ))
        idea("harder_puzzle", "One level harder", "puzzles", 25, PUZZLE_BOOK, steps = listOf(
            "Choose a puzzle one level above your usual one.",
            "Don't guess: say the reason for every step.",
            "When you're stuck, take a break of five minutes. Your head goes on without you.",
        ))
        idea("build_from_memory", "Build it from memory", "memory_training", 40, BRICKS, steps = listOf(
            "Look at a building or a picture of one for two minutes.",
            "Build it without looking again.",
            "Compare, and note three things your memory left out.",
        ))
    }

    private val kitchen = section(HomeSection.KITCHEN) {
        idea("meal_plan", "Plan a week of meals", "cooking", 20, steps = listOf(
            "Write down what has to be used up.",
            "Plan four dinners that share ingredients.",
            "Write the shopping list in the order of the store.",
        ))
        idea("family_recipe", "Save a family recipe", "cooking", 20, steps = listOf(
            "Ask someone for a dish you loved as a child.",
            "Write it down with exact amounts, not just \"some flour\".",
            "Add the story that belongs to it.",
        ))
        idea("one_pan", "One pan, five ingredients", "cooking", 40, STOVE, safety = "Turn pan handles inward, and never leave hot oil alone.", steps = listOf(
            "Choose a vegetable, beans, eggs or meat, something filling like rice, an onion and a sauce.",
            "Cut everything before you turn on the heat.",
            "Start with what takes longest.",
            "Taste, then add salt, a little lemon or a little sweetness.",
        ))
        idea("spice_test", "Get to know your spices", "cooking", 30, SPICES, STOVE, steps = listOf(
            "Cook plain rice or potatoes.",
            "Try small spoonfuls, each with a different spice.",
            "Then mix two at a time.",
            "Note the three best pairs, and use one tomorrow.",
        ))
        idea("soup", "Blend a soup", "cooking", 45, BLENDER, STOVE, safety = "Hot soup expands in a blender. Let it cool a little, fill it a third at most and hold the lid with a towel.", steps = listOf(
            "Fry a chopped onion until it's soft.",
            "Add chopped vegetables, cover them with broth and simmer for 20 minutes.",
            "Blend it in small portions.",
            "Add something crunchy on top.",
        ))
        idea("bread", "Bake a simple bread", "cooking", 60, OVEN, KITCHEN_SCALE, safety = "Use dry oven gloves.", steps = listOf(
            "Stir 500 g flour, 350 g water, 10 g salt and 5 g dry yeast together.",
            "Cover it and let it rise for about 2 hours, until it's twice as big.",
            "Shape it and let it rest for 30 minutes, while the oven heats to 230 °C (450 °F).",
            "Bake for about 35 minutes. It's done when it sounds hollow from below.",
        ))
        idea("roast", "Roast what's left", "cooking", 45, OVEN, safety = "Use dry oven gloves.", steps = listOf(
            "Heat the oven to 200 °C (400 °F).",
            "Cut the vegetables that have to go into pieces of the same size.",
            "Mix them with a little oil and salt, and spread them in one layer.",
            "Roast for 25 to 35 minutes and turn them once.",
        ))
        idea("cake_for_someone", "Bake for someone", "cooking", 75, OVEN, BAKING_TIN, safety = "Use dry oven gloves.", steps = listOf(
            "Choose a cake you have never made.",
            "Put all ingredients ready in the right amounts first.",
            "Clean up while it bakes.",
            "Bring half of it to a neighbor or a friend.",
        ))
    }

    private val nature = section(HomeSection.NATURE) {
        idea("leaf_study", "Draw a leaf like a scientist", "study_science", 25, steps = listOf(
            "Pick up a leaf outside.",
            "Draw it in its real size, with every vein you can see.",
            "Label the edge, the stem and the colors.",
            "Find out which plant it's from.",
        ))
        idea("sit_spot", "Ten quiet minutes outside", "study_science", 15, steps = listOf(
            "Sit down somewhere green and put the phone on silent.",
            "Write down everything you hear, near and far.",
            "Then everything that moves.",
            "Come back to the same spot next week, and compare.",
        ))
        idea("herbs", "Plant kitchen herbs", "gardening", 30, POTS, SEEDS, steps = listOf(
            "Take a pot with a hole in the bottom and fill it with soil.",
            "Sow basil or parsley as deep as the packet says.",
            "Water gently and put it in a bright place.",
            "Write the name and the date on it, and draw it once a week.",
        ))
        idea("repot", "Give a plant a bigger home", "gardening", 30, HOUSEPLANTS, POTS, steps = listOf(
            "Find the plant whose roots grow out of its pot.",
            "Choose a pot that is two to four centimeters (about an inch) wider.",
            "Loosen the roots carefully and fill in fresh soil.",
            "Water it and leave it out of the bright sun for a week.",
        ))
        idea("cutting", "Grow a new plant from an old one", "gardening", 15, HOUSEPLANTS, steps = listOf(
            "Choose a plant that roots easily in water, such as pothos, tradescantia or mint.",
            "Cut off a shoot just below a spot where a leaf grows.",
            "Put it in a glass of water, bright but not in the sun.",
            "Change the water every week. After two to four weeks there are roots.",
        ))
        idea("garden_hour", "An hour with your plants", "gardening", 60, GARDEN, steps = listOf(
            "Choose one small corner instead of everything.",
            "Pull out the weeds, and loosen the soil.",
            "Plant or sow something that fits the season.",
            "Take a photo from the same spot every month.",
        ))
        idea("bird_count", "Count birds", "study_science", 30, any(BINOCULARS, BIRD_FEEDER), steps = listOf(
            "Sit still at a window or in a park for 30 minutes.",
            "Make a tally for every kind you see. Describe the ones you don't know.",
            "Look up one of them: what does it eat, and where is it in winter?",
        ))
        idea("tiny_world", "A world in one square meter", "study_science", 30, MAGNIFYING_GLASS, safety = "Never look at the sun through a magnifying glass, and don't leave it lying in the sun.", steps = listOf(
            "Mark one square meter of grass or forest floor.",
            "Search it with the magnifying glass, corner by corner.",
            "Draw the three smallest things you find.",
        ))
    }

    private val tools = section(HomeSection.TOOLS) {
        idea("fix_it_list", "Make a fix-it list", "crafts", 20, steps = listOf(
            "Walk through your home and write down what squeaks, wobbles or is loose.",
            "Sort it: five minutes, one hour, needs help.",
            "Do one of the five-minute jobs right away.",
        ))
        idea("twenty_photos", "Twenty photos of one thing", "crafts", 25, steps = listOf(
            "Choose something boring, like a chair or a tap.",
            "Take twenty photos that all look different: closer, lower, from behind, with other light.",
            "Delete all but two. What makes these two better?",
        ))
        idea("wobbly", "Fix what wobbles", "crafts", 30, HAND_TOOLS, safety = "Leave gas, water pipes and mains power to professionals.", steps = listOf(
            "Find a loose handle, chair or hinge.",
            "Look for the reason before you tighten anything.",
            "Use a screwdriver that fits exactly, so the screw doesn't wear out.",
            "Test it, and check it again in a week.",
        ))
        idea("wooden_box", "Build a simple box", "crafts", 90, BOARDS, SAW, HAND_TOOLS, safety = "Clamp the wood before you saw, and keep your fingers away from the blade.$WITH_ADULT", steps = listOf(
            "Draw the box with all measurements. Don't forget how thick the wood is.",
            "Measure twice and saw once, just next to the line.",
            "Put it together without nails first.",
            "Nail or screw it, and round off the edges.",
        ))
        idea("shelf", "Put up a shelf", "crafts", 60, DRILL, HAND_TOOLS, safety = "Before drilling, make sure there are no cables or pipes in the wall: never drill straight above, below or beside sockets and switches. Wear safety glasses.$WITH_ADULT", steps = listOf(
            "Choose plugs and screws that fit your wall and the weight.",
            "Mark the holes with a level. A phone has one, too.",
            "Drill, put in the plugs and screw on the brackets.",
            "Hang on it lightly before you put anything on it.",
        ))
        idea("old_wood", "Make old wood new", "crafts", 60, SANDPAPER, safety = "Work outside or wear a dust mask. Don't sand very old paint: it can contain lead.", steps = listOf(
            "Choose something small, like a cutting board or a stool.",
            "Sand along the grain, first with coarse and then with fine paper.",
            "Wipe off the dust with a damp cloth.",
            "Protect it with oil or wax that suits its use.",
        ))
        idea("tiny_program", "Write a tiny program", "coding", 45, COMPUTER, steps = listOf(
            "Choose a small goal: a number guessing game, or something that renames your photos.",
            "Write down the steps in plain words first.",
            "Get the smallest version to run, then add one thing at a time.",
        ))
        idea("aperture", "Leave automatic mode", "crafts", 40, CAMERA, steps = listOf(
            "Switch your camera to aperture mode (A or Av).",
            "Take the same photo with the smallest number and with 11. Look at the background.",
            "Photograph running water with a fast and a slow shutter.",
            "Note which setting you liked for what.",
        ))
        idea("time_lapse", "Film a time-lapse", "crafts", 45, TRIPOD, steps = listOf(
            "Choose something slow: clouds, melting ice or yourself while drawing.",
            "Fix the phone or camera so that nothing can move.",
            "Film for 30 minutes in time-lapse mode.",
            "Cut it to the best 15 seconds.",
        ))
        idea("blink", "Make a light blink", "coding", 45, ELECTRONICS_KIT, steps = listOf(
            "Build the simplest circuit from the kit, one light and one resistor.",
            "Change one thing at a time, and guess first what will happen.",
            "Add a button, or change the speed.",
            "Draw the circuit in your notebook.",
        ))
        idea("solder", "Practice ten solder joints", "crafts", 45, SOLDERING_IRON, safety = "The tip is hotter than 300 °C. Use a stand, open a window, wash your hands afterwards and never solder anything that is plugged in.$WITH_ADULT", steps = listOf(
            "Take old wires or a broken circuit board.",
            "Heat both parts with the tip, then touch the solder to the parts and not to the iron.",
            "A good joint is smooth and shaped like a small volcano.",
            "Make ten, and compare the first with the last.",
        ))
        idea("print_part", "Design something you need", "crafts", 60, PRINTER_3D, safety = "Let the nozzle and the bed cool down before you touch them.", steps = listOf(
            "Find something small that's missing: a hook, a clip or a stand.",
            "Measure, and draw it from three sides in your notebook.",
            "Build it in a free 3D program.",
            "Print a small test piece first to check the fit.",
        ))
    }

    private val books = section(HomeSection.BOOKS) {
        idea("six_words", "A story in six words", "writing", 15, steps = listOf(
            "Write ten stories, each exactly six words long.",
            "Cross out all the ones that only describe something. A story needs a change.",
            "Read the best one to somebody.",
        ))
        idea("good_things", "Three good things", "journaling", 10, steps = listOf(
            "Write down three things that went well today, even small ones.",
            "Add why each of them happened.",
            "Read what you wrote last time.",
        ))
        idea("future_letter", "A letter to yourself", "writing", 25, steps = listOf(
            "Write to yourself in one year.",
            "Tell what your days are like, what worries you and what you hope for.",
            "Put it in an envelope with the date, and a reminder in your phone.",
        ))
        idea("explain_simply", "Explain it simply", "writing", 25, steps = listOf(
            "Choose something you think you understand, like rainbows or taxes.",
            "Explain it on one page for a ten-year-old.",
            "Mark the places where you got vague, and look those up.",
        ))
        idea("borrow_a_sentence", "Read like a writer", "reading", 30, NOVELS, steps = listOf(
            "Read one chapter slowly.",
            "Copy the sentence you like best into your notebook.",
            "Write a sentence of your own that is built the same way.",
        ))
        idea("close_the_book", "Read, close, remember", "reading", 30, NONFICTION, steps = listOf(
            "Read ten pages.",
            "Close the book and write down the main ideas from memory.",
            "Check what you missed. Trying to remember is what makes it stick.",
        ))
        idea("sticky_words", "Ten words that stay", "language_learning", 25, LANGUAGE_BOOK, steps = listOf(
            "Choose ten words you'd need this week.",
            "Write a sentence about your own life with each.",
            "Cover them, and say them out loud from memory.",
            "Test yourself again before you go to bed.",
        ))
        idea("around_the_world", "Once around the world", "study_geography", 20, GLOBE, steps = listOf(
            "Close your eyes and point somewhere.",
            "Follow the same line of latitude all the way around.",
            "List every country it crosses, and learn three capitals.",
            "Which of these places have your weather, and why not all of them?",
        ))
        idea("flash_cards", "Make a stack of flash cards", "memory_training", 25, INDEX_CARDS, steps = listOf(
            "Choose something you always forget: names, dates or words.",
            "Write a question on one side and the answer on the other.",
            "Go through the stack. Known cards come back in three days, the others tomorrow.",
        ))
        idea("moon", "Explore the moon", "study_science", 40, TELESCOPE, safety = "Never point a telescope at or near the sun. One look can blind you.", steps = listOf(
            "Go out around half moon. The shadows then show the craters best.",
            "Begin with the lowest magnification.",
            "Draw the edge between light and dark.",
            "Look up the names of two craters you saw.",
        ))
        idea("onion_cells", "Look inside an onion", "study_science", 40, MICROSCOPE, steps = listOf(
            "Peel the thin skin off an inner layer of an onion.",
            "Lay it in a drop of water and put a cover glass on it.",
            "Begin with the lowest magnification.",
            "Draw five cells, and compare them with something else from your kitchen.",
        ))
        idea("one_change", "One experiment, one change", "study_science", 45, EXPERIMENT_KIT, safety = "Follow the instructions of the kit, and wear its safety glasses.", steps = listOf(
            "Do one experiment exactly as described.",
            "Write down what you expect when you change one harmless thing, like the temperature of the water or the time.",
            "Try it, and compare.",
        ))
    }

    val all: List<Idea> = arts + music + games + kitchen + nature + tools + books
}
