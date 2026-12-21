package com.levelupirl.domain.goals

import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatCategory
import com.levelupirl.domain.willpower.Willpower
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class GoalPeriod(val label: String) { WEEK("Weekly"), MONTH("Monthly") }

/** How progress towards a goal is measured, always from logged awards. */
enum class GoalMetric {
    /** Sum of logged amounts (minutes / reps) of the goal's activities. */
    ACTIVITY_AMOUNT,

    /** Number of days with any logged activity training the goal's category. */
    ACTIVE_DAYS,

    /** Number of habit check-ins. */
    HABIT_CHECKS,

    /** XP earned. */
    XP,
}

/** Epoch-day range of a goal period. Weeks start on Monday. */
data class PeriodRange(val start: Long, val end: Long) {
    val days: Int get() = (end - start + 1).toInt()
    operator fun contains(day: Long) = day in start..end
}

object Periods {
    fun range(period: GoalPeriod, day: Long): PeriodRange {
        val date = LocalDate.ofEpochDay(day)
        return when (period) {
            GoalPeriod.WEEK -> {
                val start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                PeriodRange(start.toEpochDay(), start.plusDays(6).toEpochDay())
            }
            GoalPeriod.MONTH -> PeriodRange(
                date.withDayOfMonth(1).toEpochDay(),
                date.with(TemporalAdjusters.lastDayOfMonth()).toEpochDay(),
            )
        }
    }
}

/** The goal definition, independent of storage. */
data class GoalSpec(
    val title: String,
    val metric: GoalMetric,
    val target: Int,
    /** Activities counted for ACTIVITY_AMOUNT. */
    val activityIds: List<String> = emptyList(),
    /** Category counted for ACTIVE_DAYS. */
    val category: StatCategory? = null,
    /** Stat this goal mainly trains, for display and suggestions. */
    val stat: Stat? = null,
) {
    init {
        require(target > 0)
        require(metric != GoalMetric.ACTIVITY_AMOUNT || activityIds.isNotEmpty())
        require(metric != GoalMetric.ACTIVE_DAYS || category != null)
    }
}

/** A logged award as the goal engine sees it. */
data class AwardFact(
    val day: Long,
    val isHabit: Boolean,
    /** Activity id for activity awards. */
    val activityId: String?,
    val amount: Int,
    val xp: Long,
    /** Categories trained by this award. */
    val categories: Set<StatCategory>,
)

object GoalProgress {
    /** Progress of [spec] counting only [awards] whose day is in [days]. */
    fun progress(spec: GoalSpec, awards: List<AwardFact>, days: LongRange): Int {
        val inRange = awards.filter { it.day in days }
        return when (spec.metric) {
            GoalMetric.ACTIVITY_AMOUNT -> inRange.filter { it.activityId in spec.activityIds }.sumOf { it.amount }
            GoalMetric.ACTIVE_DAYS -> inRange.filter { !it.isHabit && spec.category in it.categories }.map { it.day }.toSet().size
            GoalMetric.HABIT_CHECKS -> inRange.count { it.isHabit }
            GoalMetric.XP -> inRange.sumOf { it.xp }.toInt()
        }
    }
}

/** A daily quest derived from a goal: today's fair share of what's left. */
data class Quest(val title: String, val target: Int, val progress: Int) {
    val done: Boolean get() = progress >= target
}

object Quests {
    const val QUEST_COINS = 15L
    const val WEEK_GOAL_COINS = 120L
    const val MONTH_GOAL_COINS = 500L

    fun goalCoins(period: GoalPeriod) = if (period == GoalPeriod.WEEK) WEEK_GOAL_COINS else MONTH_GOAL_COINS

    /**
     * Today's quest for a goal, or null when the goal is already reached. The share is
     * what remains (as of the start of today) divided by the days left including today.
     */
    fun questFor(spec: GoalSpec, range: PeriodRange, today: Long, awards: List<AwardFact>): Quest? {
        if (today !in range) return null
        val beforeToday = GoalProgress.progress(spec, awards, range.start until today)
        val remaining = spec.target - beforeToday
        if (remaining <= 0) return null
        val daysLeft = (range.end - today + 1).toInt()
        val share = when (spec.metric) {
            GoalMetric.ACTIVE_DAYS -> 1
            else -> ceil(remaining / daysLeft.toDouble()).toInt().coerceAtLeast(1)
        }
        val todayProgress = GoalProgress.progress(spec, awards, today..today)
        return Quest(questTitle(spec, share), share, todayProgress)
    }

    private fun questTitle(spec: GoalSpec, share: Int): String = when (spec.metric) {
        GoalMetric.ACTIVITY_AMOUNT -> {
            val a = ActivityCatalog.find(spec.activityIds.first())
            "${a?.name ?: "Activity"}: $share ${a?.unit?.label ?: ""}".trim()
        }
        GoalMetric.ACTIVE_DAYS -> "Do one ${spec.category!!.name.lowercase().replace('_', ' ')} activity"
        GoalMetric.HABIT_CHECKS -> "Check off $share habit${if (share > 1) "s" else ""}"
        GoalMetric.XP -> "Earn $share XP"
    }
}

/**
 * Rule-based goal suggestions: aims at the weakest stats and the ones about to decay,
 * with targets scaled by hidden willpower, so every goal is challenging but realistic.
 */
object GoalSuggestions {
    private data class Template(val stat: Stat, val activityId: String, val weeklyBase: Int, val verb: String)

    private val templates = listOf(
        Template(Stat.STR, "strength_workout", 120, "Strength training"),
        Template(Stat.STR, "push_ups", 300, "Push-ups"),
        Template(Stat.DEX, "running", 90, "Running"),
        Template(Stat.DEX, "yoga", 90, "Yoga / stretching"),
        Template(Stat.INT, "reading", 180, "Reading"),
        Template(Stat.INT, "language_learning", 90, "Language learning"),
        Template(Stat.WIS, "puzzles", 90, "Puzzles / chess"),
        Template(Stat.WIS, "coding", 150, "Coding"),
        Template(Stat.CHA, "drawing", 90, "Drawing / painting"),
        Template(Stat.CHA, "socializing", 180, "Quality time with people"),
    )

    /**
     * @param stats current core stat values
     * @param decaying categories that are decaying or about to
     */
    fun suggest(
        period: GoalPeriod,
        stats: Map<Stat, Double>,
        decaying: Set<StatCategory>,
        willpower: Double,
    ): List<GoalSpec> {
        val scale = Willpower.intensity(willpower) / Willpower.intensity(100.0)
        val periodFactor = if (period == GoalPeriod.WEEK) 1.0 else 4.0
        val ranked = Stat.entries.sortedWith(
            compareByDescending<Stat> { it.category in decaying }.thenBy { stats[it] ?: 100.0 },
        )
        val picks = ranked.take(3).mapNotNull { stat -> templates.firstOrNull { it.stat == stat } }
        val activityGoals = picks.map { t ->
            val unit = ActivityCatalog.find(t.activityId)!!.unit.label
            val target = roundNice(t.weeklyBase * periodFactor * scale)
            GoalSpec("${t.verb}: $target $unit", GoalMetric.ACTIVITY_AMOUNT, target, listOf(t.activityId), stat = t.stat)
        }
        val days = if (period == GoalPeriod.WEEK) (4 * scale).roundToInt().coerceIn(2, 7) else (16 * scale).roundToInt().coerceIn(8, 28)
        val consistency = GoalSpec(
            "Train your body on $days days",
            GoalMetric.ACTIVE_DAYS, days, category = StatCategory.PHYSICAL, stat = Stat.STR,
        )
        return activityGoals + consistency
    }

    private fun roundNice(x: Double): Int = when {
        x >= 100 -> (x / 10).roundToInt() * 10
        x >= 20 -> (x / 5).roundToInt() * 5
        else -> x.roundToInt().coerceAtLeast(1)
    }

    /** Stat trained by a sub-stat list (for custom goals). */
    fun statOf(activityId: String): Stat? =
        ActivityCatalog.find(activityId)?.gainPerUnit?.maxByOrNull { it.value }?.key?.parent

}
