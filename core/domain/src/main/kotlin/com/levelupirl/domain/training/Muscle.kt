package com.levelupirl.domain.training

import com.levelupirl.domain.training.Muscle.*

/** Muscle groups in everyday words. Names are persisted, never rename them. */
enum class Muscle(val label: String) {
    CHEST("Chest"),
    SHOULDERS("Shoulders"),
    BICEPS("Biceps"),
    TRICEPS("Triceps"),
    FOREARMS("Forearms"),
    ABS("Abs"),
    SIDE_ABS("Side abs"),
    UPPER_BACK("Upper back"),
    LATS("Lats"),
    LOWER_BACK("Lower back"),
    GLUTES("Glutes"),
    FRONT_THIGHS("Front thighs"),
    BACK_THIGHS("Back thighs"),
    INNER_THIGHS("Inner thighs"),
    CALVES("Calves"),
    ;

    companion object {
        val UPPER: Set<Muscle> = setOf(CHEST, SHOULDERS, BICEPS, TRICEPS, FOREARMS, UPPER_BACK, LATS)
        val LOWER: Set<Muscle> = setOf(GLUTES, FRONT_THIGHS, BACK_THIGHS, INNER_THIGHS, CALVES)
        val MIDDLE: Set<Muscle> = setOf(ABS, SIDE_ABS, LOWER_BACK)

        /** Groups muscles as [UPPER], [LOWER] or [MIDDLE]. */
        fun regionOf(muscle: Muscle): Set<Muscle> = listOf(UPPER, LOWER, MIDDLE).first { muscle in it }

        fun parse(names: Collection<String>): Set<Muscle> = entries.filter { it.name in names }.toSet()
    }
}

/** What an exercise works: [main] muscles do the job, [helping] ones support them. */
data class Worked(val main: Set<Muscle>, val helping: Set<Muscle> = emptySet()) {
    val all: Set<Muscle> get() = main + helping
}
