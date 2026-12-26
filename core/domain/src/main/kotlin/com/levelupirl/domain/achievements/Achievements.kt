package com.levelupirl.domain.achievements

/** Facts about the player's journey, gathered from storage. */
data class Journey(
    val level: Int = 1,
    val habitChecks: Int = 0,
    val bestStreak: Int = 0,
    val activitiesLogged: Int = 0,
    val testsTaken: Int = 0,
    val totalTests: Int = 0,
    val goalsReached: Int = 0,
    val rewardsClaimed: Int = 0,
    val coinsEarned: Long = 0,
    val cosmeticsOwned: Int = 0,
    val highestStat: Double = 100.0,
    /** Workouts of at least five minutes. */
    val workouts: Int = 0,
    /** Different kinds of workouts done, out of [totalWorkoutTypes]. */
    val workoutTypes: Int = 0,
    val totalWorkoutTypes: Int = 0,
    val programsFinished: Int = 0,
    /** Workouts in which a personal best was beaten. */
    val recordWorkouts: Int = 0,
)

data class Achievement(
    val id: String,
    val name: String,
    val description: String,
    val coins: Long,
    val earned: (Journey) -> Boolean,
)

/** Badges. Ids are persisted: never rename one. Each pays its coins once. */
object Achievements {
    val all = listOf(
        Achievement("first_step", "First step", "Log your first activity", 20) { it.activitiesLogged >= 1 },
        Achievement("habit_former", "Habit former", "Check off 25 habits", 50) { it.habitChecks >= 25 },
        Achievement("streak_7", "On a roll", "Reach a 7-day habit streak", 75) { it.bestStreak >= 7 },
        Achievement("streak_30", "Unbreakable", "Reach a 30-day habit streak", 300) { it.bestStreak >= 30 },
        Achievement("busy_bee", "Busy bee", "Log 100 activities", 150) { it.activitiesLogged >= 100 },
        Achievement("level_5", "Apprentice", "Reach level 5", 100) { it.level >= 5 },
        Achievement("level_10", "Journeyman", "Reach level 10", 250) { it.level >= 10 },
        Achievement("level_25", "Master", "Reach level 25", 750) { it.level >= 25 },
        Achievement("first_test", "Know thyself", "Finish your first assessment test", 30) { it.testsTaken >= 1 },
        Achievement("full_check", "Full check-up", "Finish every assessment test", 200) { it.totalTests > 0 && it.testsTaken >= it.totalTests },
        Achievement("goal_getter", "Goal getter", "Reach your first goal", 50) { it.goalsReached >= 1 },
        Achievement("goal_10", "Planner", "Reach 10 goals", 300) { it.goalsReached >= 10 },
        Achievement("treat_yourself", "Treat yourself", "Claim a real-life reward", 25) { it.rewardsClaimed >= 1 },
        Achievement("hoarder", "Dragon's hoard", "Earn 5,000 coins in total", 250) { it.coinsEarned >= 5000 },
        Achievement("decorator", "Decorator", "Own 5 cosmetics", 100) { it.cosmeticsOwned >= 5 },
        Achievement("above_average", "Above average", "Get any stat to 115", 100) { it.highestStat >= 115 },
        Achievement("workout_1", "Warmed up", "Finish your first workout", 25) { it.workouts >= 1 },
        Achievement("workout_10", "Regular", "Finish 10 workouts", 75) { it.workouts >= 10 },
        Achievement("workout_50", "Hard worker", "Finish 50 workouts", 200) { it.workouts >= 50 },
        Achievement("workout_100", "Iron will", "Finish 100 workouts", 400) { it.workouts >= 100 },
        Achievement("all_rounder", "All-rounder", "Try every kind of workout", 150) { it.totalWorkoutTypes > 0 && it.workoutTypes >= it.totalWorkoutTypes },
        Achievement("record", "Personal best", "Beat one of your own records", 50) { it.recordWorkouts >= 1 },
        Achievement("program", "Seen it through", "Finish a training program", 300) { it.programsFinished >= 1 },
        Achievement("exceptional", "Exceptional", "Get any stat to 130", 400) { it.highestStat >= 130 },
    )

    fun earnedBy(journey: Journey): Set<String> = all.filter { it.earned(journey) }.map { it.id }.toSet()

    fun find(id: String): Achievement? = all.firstOrNull { it.id == id }
}
