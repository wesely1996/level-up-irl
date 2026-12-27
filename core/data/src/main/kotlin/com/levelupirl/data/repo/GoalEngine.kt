package com.levelupirl.data.repo

import com.levelupirl.data.db.AwardEntity
import com.levelupirl.data.db.ClaimEntity
import com.levelupirl.data.db.CoinTransactionEntity
import com.levelupirl.data.db.GoalEntity
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.domain.goals.AwardFact
import com.levelupirl.domain.goals.GoalMetric
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.domain.goals.GoalProgress
import com.levelupirl.domain.goals.GoalSpec
import com.levelupirl.domain.goals.PeriodRange
import com.levelupirl.domain.goals.Quest
import com.levelupirl.domain.goals.Quests
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatCategory
import com.levelupirl.domain.willpower.Willpower

/** A goal with its live progress and today's quest. */
data class GoalView(val goal: GoalEntity, val progress: Int, val quest: Quest?) {
    val period: GoalPeriod get() = GoalPeriod.valueOf(goal.period)
    val reached: Boolean get() = progress >= goal.target
    val goalCoins: Long get() = Quests.goalCoins(goal.spec(), period)
    val questCoins: Long get() = Quests.questCoins(goal.spec(), period)
}

internal fun GoalEntity.spec() = GoalSpec(
    title = title,
    metric = GoalMetric.valueOf(metric),
    target = target,
    activityIds = activityIds.split(',').filter { it.isNotBlank() },
    category = category?.let { c -> StatCategory.entries.firstOrNull { it.name == c } },
    stat = stat?.let { s -> Stat.entries.firstOrNull { it.name == s } },
)

internal fun GoalEntity.range() = PeriodRange(periodStart, periodEnd)

internal fun AwardEntity.fact() = AwardFact(
    day = day,
    isHabit = source == AwardEntity.SOURCE_HABIT,
    activityId = if (source == AwardEntity.SOURCE_ACTIVITY) label else null,
    amount = amount,
    xp = xp,
    categories = Gains.decode(rawGains).keys.map { it.parent.category }.toSet(),
    isWorkout = source == AwardEntity.SOURCE_ACTIVITY && refId != null,
)

internal fun goalView(goal: GoalEntity, awards: List<AwardEntity>, today: Long): GoalView {
    val facts = awards.map { it.fact() }
    val spec = goal.spec()
    val range = goal.range()
    val progress = GoalProgress.progress(spec, facts, range.start..minOf(range.end, today))
    val quest = if (goal.status == GoalEntity.STATUS_ACTIVE) Quests.questFor(spec, range, today, facts) else null
    return GoalView(goal, progress, quest)
}

/**
 * Keeps quest and goal rewards in line with what was actually logged. Run inside the
 * transaction of any change to awards: it pays rewards that are now earned and takes
 * back rewards that an undo made unearned, so rewards can't be farmed.
 */
internal class GoalEngine(private val db: LevelUpDatabase) {
    private val goalDao = db.goalDao()
    private val coinDao = db.coinDao()
    private val profileDao = db.profileDao()

    suspend fun reconcile(today: Long, nowMillis: Long) {
        val goals = goalDao.active()
        if (goals.isEmpty()) return
        val claims = goalDao.claimsFor(goals.map { it.id })
        var beaten: GoalEntity? = null
        for (goal in goals) {
            val awards = goalDao.awardsBetween(goal.periodStart, minOf(goal.periodEnd, today))
            val view = goalView(goal, awards, today)
            val period = GoalPeriod.valueOf(goal.period)

            if (beaten == null && view.quest?.let { Quests.overachieved(goal.spec(), period, it) } == true) beaten = goal

            val wanted = buildSet {
                if (view.quest?.done == true) add(ClaimEntity.KIND_QUEST to today)
                if (view.reached) add(ClaimEntity.KIND_GOAL to goal.periodStart)
            }
            val existing = claims.filter {
                it.goalId == goal.id && (it.kind == ClaimEntity.KIND_GOAL || it.kind == ClaimEntity.KIND_QUEST && it.day == today)
            }
            existing.filter { (it.kind to it.day) !in wanted }.forEach {
                coinDao.deleteForClaim(it.id)
                goalDao.deleteClaim(it.id)
            }
            (wanted - existing.map { it.kind to it.day }.toSet()).forEach { (kind, day) ->
                val coins = if (kind == ClaimEntity.KIND_QUEST) view.questCoins else view.goalCoins
                val claimId = goalDao.insertClaim(ClaimEntity(goalId = goal.id, kind = kind, day = day, coins = coins))
                val reason = if (kind == ClaimEntity.KIND_QUEST) "Daily quest: ${view.quest?.title}" else "${period.label} goal: ${goal.title}"
                coinDao.insert(CoinTransactionEntity(amount = coins, reason = reason, at = nowMillis, claimId = claimId))
            }
        }
        reconcileWillpower(beaten, claims.firstOrNull { it.kind == ClaimEntity.KIND_BEAT && it.day == today }, today)
    }

    /** Pushing clearly past a daily quest raises hidden willpower once a day; undoing it takes that back. */
    private suspend fun reconcileWillpower(beaten: GoalEntity?, claim: ClaimEntity?, today: Long) {
        if ((beaten == null) == (claim == null)) return
        val profile = profileDao.get() ?: return
        if (beaten != null) {
            goalDao.insertClaim(ClaimEntity(goalId = beaten.id, kind = ClaimEntity.KIND_BEAT, day = today, coins = 0))
            profileDao.upsert(profile.copy(willpower = Willpower.afterOverachieving(profile.willpower)))
        } else if (claim != null) {
            goalDao.deleteClaim(claim.id)
            profileDao.upsert(profile.copy(willpower = profile.willpower - Willpower.OVERACHIEVE_GAIN))
        }
    }

    /** Closes goals whose period ended before [today]. */
    suspend fun finalize(today: Long) {
        goalDao.active().filter { it.periodEnd < today }.forEach { goal ->
            val awards = goalDao.awardsBetween(goal.periodStart, goal.periodEnd)
            val reached = goalView(goal, awards, goal.periodEnd).reached
            goalDao.update(goal.copy(status = if (reached) GoalEntity.STATUS_COMPLETED else GoalEntity.STATUS_FAILED))
        }
    }
}
