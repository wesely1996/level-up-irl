package com.levelupirl.domain.training

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * A plan over several weeks. Ids are persisted: never rename one.
 *
 * @param days possible numbers of workouts per week
 * @param workout builds the choices for week and slot, both counted from 0, with the chosen days per week
 */
data class Program(
    val id: String,
    val name: String,
    val about: String,
    val icon: String,
    val weeks: Int,
    val days: List<Int>,
    val place: Place,
    val needs: Set<Equipment> = emptySet(),
    private val workout: (week: Int, slot: Int) -> WorkoutSpec,
) {
    fun steps(perWeek: Int): Int = weeks * perWeek

    fun spec(step: Int, perWeek: Int): WorkoutSpec = workout(step / perWeek, step % perWeek)

    companion object {
        /** Every fourth week is lighter, so the body can catch up. */
        private fun lighter(week: Int) = week % 4 == 3

        private fun WorkoutSpec.inWeek(week: Int) = if (lighter(week)) copy(intensity = Intensity.LIGHT, minutes = minutes * 3 / 4) else this

        val ALL: List<Program> = listOf(
            Program("first_steps", "First steps", "Short, easy workouts that make training a habit.", "eq_step_box", 4, listOf(2), Place.HOME) { week, _ ->
                WorkoutSpec(TrainingType.STRENGTH, Place.HOME, Intensity.LIGHT, 15 + 5 * week, Target.FULL_BODY, bodyOnly = true)
            },
            Program("dumbbells_home", "Dumbbells at home", "The whole body, three times a week, with one pair of dumbbells.", "eq_dumbbells", 8, listOf(3), Place.HOME, setOf(Equipment.DUMBBELLS)) { week, slot ->
                val target = listOf(Target.FULL_BODY, Target.LOWER_BODY, Target.UPPER_BODY)[slot]
                WorkoutSpec(TrainingType.STRENGTH, Place.HOME, Intensity.MODERATE, if (week < 2) 30 else 40, target).inWeek(week)
            },
            Program("gym_start", "Gym start", "Learn the big exercises, whole body every time.", "eq_barbell", 8, listOf(3), Place.GYM) { week, _ ->
                WorkoutSpec(TrainingType.STRENGTH, Place.GYM, if (week == 0) Intensity.LIGHT else Intensity.MODERATE, 45, Target.FULL_BODY).inWeek(week)
            },
            Program("upper_lower", "Upper and lower body", "Four gym days, so each half gets more work and more rest.", "eq_bench", 8, listOf(4), Place.GYM) { week, slot ->
                WorkoutSpec(TrainingType.STRENGTH, Place.GYM, if (week % 4 == 2 && slot < 2) Intensity.HARD else Intensity.MODERATE, 60, if (slot % 2 == 0) Target.UPPER_BODY else Target.LOWER_BODY).inWeek(week)
            },
            Program("push_pull_legs", "Push, pull, legs", "The classic split, three or six days a week.", "eq_cables", 8, listOf(3, 6), Place.GYM) { week, slot ->
                val target = listOf(Target.PUSH, Target.PULL, Target.LOWER_BODY)[slot % 3]
                WorkoutSpec(TrainingType.STRENGTH, Place.GYM, if (week % 4 == 2 && slot < 3) Intensity.HARD else Intensity.MODERATE, 60, target).inWeek(week)
            },
            Program("walk_to_5k", "Walk to 5 km", "From walking to a 5 km run. The running parts get longer every week.", "running", 9, listOf(3), Place.OUTDOORS) { week, _ ->
                val run = WorkoutSpec(TrainingType.CARDIO, Place.OUTDOORS, Intensity.MODERATE, cardio = CardioKind.RUN, format = CardioFormat.INTERVALS)
                when (week) {
                    0 -> run.copy(minutes = 26, interval = Interval(60, 120))
                    1 -> run.copy(minutes = 28, interval = Interval(90, 120))
                    2 -> run.copy(minutes = 29, interval = Interval(120, 90))
                    3 -> run.copy(minutes = 30, interval = Interval(180, 90))
                    4 -> run.copy(minutes = 31, interval = Interval(300, 120))
                    5 -> run.copy(minutes = 33, interval = Interval(480, 90))
                    6 -> run.copy(minutes = 35, interval = Interval(720, 120))
                    7 -> run.copy(minutes = 28, format = CardioFormat.STEADY)
                    else -> run.copy(minutes = 35, format = CardioFormat.STEADY, meters = 5_000)
                }
            },
            Program("first_pull_up", "First pull-up", "Hang, lower yourself slowly, and one day pull yourself up.", "eq_pull_up_bar", 8, listOf(3), Place.HOME, setOf(Equipment.PULL_UP_BAR)) { week, _ ->
                WorkoutSpec(TrainingType.CALISTHENICS, Place.HOME, Intensity.MODERATE, if (week < 4) 20 else 25, Target.SKILL, skill = Skill.PULL_UP).inWeek(week)
            },
            Program("more_flexible", "More flexible", "Ten to fifteen minutes of stretching on five days a week.", "yoga", 4, listOf(5), Place.HOME) { week, slot ->
                val area = listOf(FlexArea.HIPS_LEGS, FlexArea.BACK, FlexArea.FULL_BODY, FlexArea.SHOULDERS, FlexArea.HIPS_LEGS)[slot]
                WorkoutSpec(TrainingType.FLEXIBILITY, Place.HOME, if (week == 0) Intensity.LIGHT else Intensity.MODERATE, if (week < 2) 10 else 15, flex = FlexStyle.STRETCHING, area = area)
            },
        )

        private val byId = ALL.associateBy { it.id }

        fun find(id: String): Program? = byId[id]
    }
}

/** The one program that is running. */
@Serializable
data class ProgramProgress(
    val programId: String,
    val startedDay: Long,
    /** ISO weekdays, 1 is Monday. */
    val weekdays: Set<Int>,
    /** Finished workouts. */
    val done: Int = 0,
    val lastDay: Long? = null,
    /** Exercises per slot of the week. They stay the same for four weeks, so progress shows. */
    val picks: Map<Int, List<String>> = emptyMap(),
) {
    val program: Program? get() = Program.find(programId)
    val perWeek: Int get() = weekdays.size
    val total: Int get() = program?.steps(perWeek) ?: 0
    val isFinished: Boolean get() = done >= total
    val week: Int get() = done / perWeek
    val slot: Int get() = done % perWeek
    val spec: WorkoutSpec? get() = if (isFinished) null else program?.spec(done, perWeek)

    /** Exercises to repeat in the next workout, or null when it's time for new ones. */
    val repeat: List<String>? get() = picks[slot]?.takeIf { week % BLOCK_WEEKS != 0 }

    /** The day of the next workout. A missed day just moves everything: nothing is lost. */
    fun nextDay(today: LocalDate): LocalDate {
        val from = if (lastDay != null && lastDay >= today.toEpochDay()) LocalDate.ofEpochDay(lastDay).plusDays(1) else today
        return (0L..6L).map { from.plusDays(it) }.firstOrNull { it.dayOfWeek.value in weekdays } ?: from
    }

    fun finished(day: Long, exerciseIds: List<String>): ProgramProgress = copy(done = done + 1, lastDay = day, picks = picks + (slot to exerciseIds))

    companion object {
        const val BLOCK_WEEKS = 4

        /** Weekdays with rest days in between, to start with. */
        fun suggestedDays(perWeek: Int): Set<Int> = when (perWeek) {
            1 -> setOf(DayOfWeek.MONDAY)
            2 -> setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)
            3 -> setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
            4 -> setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
            5 -> setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)
            6 -> DayOfWeek.entries.toSet() - DayOfWeek.SUNDAY
            else -> DayOfWeek.entries.toSet()
        }.map { it.value }.toSet()
    }
}
