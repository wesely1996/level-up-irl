package com.levelupirl.domain.home

import kotlin.random.Random

/**
 * Something to do with what is at home.
 *
 * @param needs of every set, one thing is enough
 * @param activityId what it counts as in the activity log
 */
data class Idea(
    val id: String,
    val section: HomeSection,
    val title: String,
    val activityId: String,
    val minutes: Int,
    val needs: List<Set<HomeThing>>,
    val steps: List<String>,
    val safety: String? = null,
) {
    fun missing(owned: Set<HomeThing>): List<Set<HomeThing>> = needs.filter { need -> need.none { it in owned } }

    /** What the player uses for it: of several possible things, the ones they have. */
    fun uses(owned: Set<HomeThing>): List<String> = needs.map { need -> (need.filter { it in owned }.ifEmpty { need }).orList() }

    companion object {
        fun find(id: String, home: HomeThings): Idea? =
            IdeaCatalog.all.firstOrNull { it.id == id } ?: home.own.firstOrNull { it.id == id }?.let(::of)

        /** Everything that is possible right now, in the order of the sections. */
        fun possible(home: HomeThings): List<Idea> =
            (IdeaCatalog.all.filter { it.missing(home.things).isEmpty() } + home.own.mapNotNull(::of)).sortedBy { it.section }

        /** Ideas for which only one thing is missing, first those the player already has something for. */
        fun almost(home: HomeThings): List<Idea> = IdeaCatalog.all.filter { it.missing(home.things).size == 1 }.sortedByDescending { it.needs.size }

        /**
         * A few different ideas. The same [seed] always gives the same ones, so they stay for a day.
         * Sections take turns, and what uses the player's things comes before what only needs a pen.
         */
        fun pick(home: HomeThings, count: Int, seed: Long): List<Idea> {
            val random = Random(seed)
            val bySection = possible(home).shuffled(random).groupBy { it.section }.values
                .map { ideas -> ideas.sortedBy { it.needs.isEmpty() && !it.id.startsWith(OwnThing.PREFIX) } }.shuffled(random)
            val turns = bySection.maxOfOrNull { it.size } ?: 0
            return (0 until turns).flatMap { turn -> bySection.mapNotNull { it.getOrNull(turn) } }.take(count)
        }

        /** The app knows nothing about the player's own things but their section. Null for workout things. */
        fun of(own: OwnThing): Idea? {
            fun idea(title: String, activityId: String, vararg steps: String) =
                Idea(own.id, own.section, "$title with: ${own.name}", activityId, 30, emptyList(), steps.toList())
            return when (own.section) {
                HomeSection.WORKOUTS -> null
                HomeSection.ARTS -> idea(
                    "Make something", "crafts",
                    "Think of someone or some place it could be for.", "Sketch it in your notebook first, with the size.",
                    "Make a small first version. It's allowed to look like one.",
                )
                HomeSection.MUSIC -> idea(
                    "Practice", "music",
                    "Warm up for five minutes with something easy.", "Choose the hardest spot of a piece and play it slowly, three times without a mistake.",
                    "Play something just for fun, and record it.",
                )
                HomeSection.GAMES -> idea(
                    "Play", "puzzles",
                    "Set yourself a goal: a better score, a harder level or a new strategy.", "Play one round without any distraction.",
                    "Note the one decision you would make differently.",
                )
                HomeSection.KITCHEN -> idea(
                    "Cook or bake", "cooking",
                    "Look up a recipe you have never made.", "Put everything ready before you start.", "Note what you'd change next time.",
                )
                HomeSection.NATURE -> idea(
                    "Time outside", "study_science",
                    "Choose one plant, animal or place to look at.", "Write down five things you hadn't noticed before.", "Look up the answer to one question you have now.",
                )
                HomeSection.TOOLS -> idea(
                    "Make or repair", "crafts",
                    "Write down one thing at home that could work better.", "Plan the steps and get everything ready.",
                    "Do it carefully, and take a photo before and after.",
                )
                HomeSection.BOOKS -> idea(
                    "Learn", "reading",
                    "Write down one question before you start.", "Look for the answer for 20 minutes.", "Close everything and explain the answer in your own words.",
                )
            }
        }
    }
}

private fun Collection<HomeThing>.orList(): String = joinToString(if (size > 2) ", " else " or ") { it.label.lowercase() }
