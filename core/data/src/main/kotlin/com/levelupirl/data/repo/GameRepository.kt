package com.levelupirl.data.repo

import androidx.room.withTransaction
import com.levelupirl.data.db.AchievementEntity
import com.levelupirl.data.db.AwardEntity
import com.levelupirl.data.db.BodyWeightEntity
import com.levelupirl.data.db.CategoryActivityEntity
import com.levelupirl.data.db.CoinTransactionEntity
import com.levelupirl.data.db.GoalEntity
import com.levelupirl.data.db.HabitEntity
import com.levelupirl.data.db.InventoryEntity
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.db.PatienceEventEntity
import com.levelupirl.data.db.ProfileEntity
import com.levelupirl.data.db.ProgramEntity
import com.levelupirl.data.db.RedemptionEntity
import com.levelupirl.data.db.RewardEntity
import com.levelupirl.data.db.StatSnapshotEntity
import com.levelupirl.data.db.SubStatEntity
import com.levelupirl.data.db.TestResultEntity
import com.levelupirl.data.db.WorkoutEntity
import com.levelupirl.domain.achievements.Achievements
import com.levelupirl.domain.achievements.Journey
import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.activity.ActivityType
import com.levelupirl.domain.activity.ActivityUnit
import com.levelupirl.domain.assessment.Cooldown
import com.levelupirl.domain.assessment.TestBattery
import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.avatar.HairStyle
import com.levelupirl.domain.cosmetics.CosmeticCatalog
import com.levelupirl.domain.economy.Difficulty
import com.levelupirl.domain.economy.Economy
import com.levelupirl.domain.goals.AwardFact
import com.levelupirl.domain.goals.GoalPeriod
import com.levelupirl.domain.goals.GoalSpec
import com.levelupirl.domain.goals.GoalSuggestions
import com.levelupirl.domain.goals.Periods
import com.levelupirl.domain.habits.StreakRules
import com.levelupirl.domain.progression.TrainingRules
import com.levelupirl.domain.progression.XpCurve
import com.levelupirl.domain.stats.AgeBand
import com.levelupirl.domain.stats.DecayEngine
import com.levelupirl.domain.stats.Sex
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatAggregator
import com.levelupirl.domain.stats.StatCategory
import com.levelupirl.domain.stats.StatScale
import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.stats.subStatOrNull
import com.levelupirl.domain.training.Body
import com.levelupirl.domain.training.BodyLimits
import com.levelupirl.domain.training.Calories
import com.levelupirl.domain.training.Intensity
import com.levelupirl.domain.training.ProgramProgress
import com.levelupirl.domain.training.Sport
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.WorkoutResult
import com.levelupirl.domain.willpower.Willpower
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * The single entry point for game actions. Every action runs in one database
 * transaction, so XP, coins, stats and habit state never get out of sync.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GameRepository(
    private val db: LevelUpDatabase,
    private val time: TimeProvider = TimeProvider.System,
    private val decay: DecayEngine = DecayEngine(),
) {
    private val profileDao = db.profileDao()
    private val statDao = db.statDao()
    private val habitDao = db.habitDao()
    private val awardDao = db.awardDao()
    private val coinDao = db.coinDao()
    private val rewardDao = db.rewardDao()
    private val assessmentDao = db.assessmentDao()
    private val goalDao = db.goalDao()
    private val goalEngine = GoalEngine(db)
    private val cosmeticDao = db.cosmeticDao()
    private val workoutDao = db.workoutDao()

    // ---- Observation -------------------------------------------------------

    /** The current day. Re-checked every minute while observed, so open screens roll over at midnight. */
    val todayFlow: Flow<Long> = flow {
        while (true) {
            emit(time.today())
            delay(DAY_CHECK_MILLIS)
        }
    }.distinctUntilChanged()

    val hasProfile: Flow<ProfileEntity?> = profileDao.observe()

    val player: Flow<PlayerState?> = combine(
        profileDao.observe(),
        statDao.observeSubStats(),
        statDao.observeCategoryActivity(),
        coinDao.observeBalance(),
        todayFlow,
    ) { profile, subs, categories, coins, today ->
        profile ?: return@combine null
        val lastActive = categories.associate { it.category to it.lastActiveDay }
        val warnings = StatCategory.entries.mapNotNull { category ->
            val inactive = (today - (lastActive[category.name] ?: profile.createdDay)).toInt()
            val left = decay.daysUntilDecay(inactive)
            if (left <= 1) category to left else null
        }.toMap()
        PlayerState(
            name = profile.name,
            avatar = profile.avatar(),
            level = XpCurve.levelFor(profile.totalXp),
            levelProgress = XpCurve.progressInLevel(profile.totalXp),
            totalXp = profile.totalXp,
            coins = coins,
            subStats = subs.mapNotNull { e -> SubStat.entries.firstOrNull { it.name == e.subStat }?.let { it to e.value } }.toMap(),
            decayWarnings = warnings,
        )
    }

    val habits: Flow<List<HabitEntity>> = habitDao.observeActive()
    val rewards: Flow<List<RewardEntity>> = rewardDao.observeActive()
    val recentRedemptions: Flow<List<RedemptionEntity>> = rewardDao.observeRecentRedemptions(20)
    val coins: Flow<Long> = coinDao.observeBalance()

    fun todaysAwards(): Flow<List<AwardEntity>> = todayFlow.flatMapLatest { awardDao.observeForDay(it) }

    fun today(): Long = time.today()

    // ---- Onboarding --------------------------------------------------------

    /** [heightCm] and [weightKg] are only for the calorie counter and can stay unknown. */
    suspend fun createProfile(name: String, birthYear: Int, sex: Sex, avatar: AvatarConfig, heightCm: Double? = null, weightKg: Double? = null) = db.withTransaction {
        val today = time.today()
        require(heightCm == null || heightCm in BodyLimits.CM)
        require(weightKg == null || weightKg in BodyLimits.KG)
        profileDao.upsert(
            ProfileEntity(
                name = name.trim(),
                birthYear = birthYear,
                sex = sex.name,
                hairStyle = avatar.hairStyle.name,
                hairColor = avatar.hairColor,
                skinTone = avatar.skinTone,
                outfitColor = avatar.outfitColor,
                pantsColor = avatar.pantsColor,
                createdDay = today,
                lastTickDay = today,
                heightCm = heightCm,
            ),
        )
        weightKg?.let { workoutDao.upsertWeights(listOf(BodyWeightEntity(today, it))) }
        statDao.upsertSubStats(SubStat.entries.map { SubStatEntity(it.name, StatScale.AVERAGE, StatScale.AVERAGE) })
        statDao.upsertCategoryActivity(StatCategory.entries.map { CategoryActivityEntity(it.name, today) })
        snapshotStats(today)
    }

    suspend fun updateAvatar(avatar: AvatarConfig) = db.withTransaction {
        val p = profileDao.get() ?: return@withTransaction
        profileDao.upsert(
            p.copy(
                hairStyle = avatar.hairStyle.name,
                hairColor = avatar.hairColor,
                skinTone = avatar.skinTone,
                outfitColor = avatar.outfitColor,
                pantsColor = avatar.pantsColor,
            ),
        )
    }

    // ---- Activities --------------------------------------------------------

    /**
     * Logs a real-life activity. Returns the award, or null if the activity id is unknown.
     * Minutes of physical training also become a workout, for history and calories.
     */
    suspend fun logActivity(activityId: String, amount: Int, sport: Sport? = null, intensity: Intensity = Intensity.MODERATE): AwardEntity? = db.withTransaction {
        require(amount > 0) { "amount must be positive" }
        val activity = ActivityCatalog.find(activityId) ?: return@withTransaction null
        val raw = activity.gainPerUnit.mapValues { it.value * amount }
        grant(
            source = AwardEntity.SOURCE_ACTIVITY,
            refId = if (isTraining(activity)) addLoggedWorkout(activity, amount, sport, intensity) else null,
            label = activity.id,
            amount = amount,
            xp = (activity.xpPerUnit * amount).roundToLong(),
            coins = (activity.coinsPerUnit * amount).roundToLong(),
            rawGains = raw,
            reason = "Activity: ${activity.name}",
        )
    }

    private fun isTraining(activity: ActivityType) = activity.unit == ActivityUnit.MINUTES && Calories.forActivity(activity.id, Sport.OTHER) != null

    private suspend fun addLoggedWorkout(activity: ActivityType, minutes: Int, sport: Sport?, intensity: Intensity): Long {
        val now = time.nowMillis()
        val kg = workoutDao.latestWeight()?.kg
        val body = profileDao.get()?.let { p -> kg?.let { Body(it, p.heightCm, LocalDate.ofEpochDay(time.today()).year - p.birthYear, p.sex == Sex.MALE.name) } }
        val met = Calories.forActivity(activity.id, sport ?: Sport.OTHER, intensity)
        return workoutDao.insert(
            WorkoutEntity(
                day = time.today(), startedAt = now - minutes * 60_000L, endedAt = now, title = if (activity.id == "sports" && sport != null) sport.label else activity.name,
                type = WorkoutEntity.TYPE_LOGGED, activityId = activity.id, intensity = intensity.name, seconds = minutes * 60,
                kcal = if (met != null && body != null) Calories.active(met, body, minutes * 60) else null, bodyKg = kg,
            ),
        )
    }

    /** Pays for a saved workout as one activity, crediting the skills its exercises trained. */
    internal suspend fun rewardWorkout(result: WorkoutResult, workoutId: Long): AwardEntity {
        val activity = checkNotNull(ActivityCatalog.find(result.activityId)) { "Unknown activity ${result.activityId}" }
        return grant(
            source = AwardEntity.SOURCE_ACTIVITY,
            refId = workoutId,
            label = activity.id,
            amount = result.minutes,
            xp = (activity.xpPerUnit * result.minutes).roundToLong(),
            coins = (activity.coinsPerUnit * result.minutes).roundToLong(),
            rawGains = result.gains,
            reason = "Workout: ${activity.name}",
        )
    }

    /** Deletes a workout's rows. With [program], its step has to be done again. */
    internal suspend fun removeWorkout(id: Long, program: Boolean) {
        val workout = workoutDao.get(id) ?: return
        workoutDao.deleteSets(id)
        workoutDao.deleteRoute(id)
        workoutDao.delete(id)
        val step = workout.programStep ?: return
        val row = workout.programRow?.takeIf { program }?.let { workoutDao.program(it) } ?: return
        val progress = WorkoutRepository.decode(ProgramProgress.serializer(), row.progress)?.takeIf { it.done == step + 1 } ?: return
        val status = if (row.status == ProgramEntity.STATUS_FINISHED && workoutDao.activeProgram() == null) ProgramEntity.STATUS_ACTIVE else row.status
        workoutDao.upsertProgram(row.copy(progress = WorkoutRepository.json.encodeToString(ProgramProgress.serializer(), progress.copy(done = step, lastDay = null)), status = status))
    }

    /** Skills and exercises that were tested, for building workouts. */
    data class Measured(val scores: Map<SubStat, Double>, val maxes: Map<String, Int>, val willpower: Double)

    suspend fun measured(): Measured {
        val results = latestTestResults.first()
        val maxes = MEASURED_EXERCISES.mapNotNull { (test, exercise) -> results[test]?.let { exercise to it.raw.toInt() } }.toMap()
        return Measured(measuredSubStats(), maxes, willpower())
    }

    /** Current values of the skills that were tested; the others are only assumed to be average. */
    private suspend fun measuredSubStats(): Map<SubStat, Double> {
        val tested = latestTestResults.first().keys.mapNotNull { TestBattery.find(it)?.subStat }.toSet()
        return player.first()?.subStats.orEmpty().filterKeys { it in tested }
    }

    /** The player's most used activities over the last month, padded with sensible defaults. */
    suspend fun favoriteActivities(count: Int): List<String> {
        val recent = awardDao.frequentActivities(time.today() - 30, count)
        return (recent + listOf("push_ups", "reading", "running", "drawing")).distinct()
            .filter { ActivityCatalog.find(it) != null }.take(count)
    }

    // ---- Habits ------------------------------------------------------------

    suspend fun addHabit(name: String, subStat: SubStat, difficulty: Difficulty): Long =
        habitDao.insert(HabitEntity(name = name.trim(), subStat = subStat.name, difficulty = difficulty.name, createdDay = time.today()))

    suspend fun archiveHabit(id: Long) = db.withTransaction {
        habitDao.get(id)?.let { habitDao.update(it.copy(archived = true)) }
    }

    /** Checks a habit off for today. Returns null if it was already done today. */
    suspend fun completeHabit(id: Long): AwardEntity? = db.withTransaction {
        val habit = habitDao.get(id) ?: return@withTransaction null
        val today = time.today()
        if (habit.lastCompletedDay == today) return@withTransaction null
        val streak = StreakRules.afterCompletion(habit.lastCompletedDay, today, habit.streak)
        val difficulty = Difficulty.valueOf(habit.difficulty)
        val subStat = subStatOrNull(habit.subStat) // null if its stat was removed from the game
        habitDao.update(habit.copy(streak = streak, bestStreak = maxOf(habit.bestStreak, streak), lastCompletedDay = today))
        grant(
            source = AwardEntity.SOURCE_HABIT,
            refId = habit.id,
            label = habit.name,
            amount = 1,
            xp = Economy.HABIT_XP,
            coins = Economy.habitCoins(difficulty, streak),
            rawGains = subStat?.let { mapOf(it to Economy.HABIT_STAT_GAIN) } ?: emptyMap(),
            reason = "Habit: ${habit.name}",
            prevStreak = habit.streak,
            prevLastCompletedDay = habit.lastCompletedDay,
            prevBestStreak = habit.bestStreak,
        )
    }

    fun isDoneToday(habit: HabitEntity): Boolean = habit.lastCompletedDay == time.today()

    /** Unchecks a habit completed today. */
    suspend fun uncompleteHabit(id: Long) = db.withTransaction {
        val award = awardDao.find(AwardEntity.SOURCE_HABIT, id, time.today()) ?: return@withTransaction
        undoAward(award.id)
    }

    // ---- Undo --------------------------------------------------------------

    /** Reverses an award from today exactly: XP, coins, stat gains and habit state. */
    suspend fun undoAward(awardId: Long) = db.withTransaction {
        val award = awardDao.get(awardId) ?: return@withTransaction
        if (award.day != time.today()) return@withTransaction
        val profile = profileDao.get() ?: return@withTransaction
        profileDao.upsert(profile.copy(totalXp = (profile.totalXp - award.xp).coerceAtLeast(0)))
        coinDao.deleteForAward(award.id)
        val gains = Gains.decode(award.gains)
        val subs = statDao.subStats().associateBy { it.subStat }
        statDao.upsertSubStats(
            gains.mapNotNull { (sub, gain) -> subs[sub.name]?.let { it.copy(value = (it.value - gain).coerceAtLeast(StatScale.MIN)) } },
        )
        if (award.source == AwardEntity.SOURCE_HABIT && award.refId != null) {
            habitDao.get(award.refId)?.let {
                habitDao.update(
                    it.copy(
                        streak = award.prevStreak ?: 0,
                        lastCompletedDay = award.prevLastCompletedDay,
                        bestStreak = award.prevBestStreak ?: it.bestStreak,
                    ),
                )
            }
        }
        if (award.source == AwardEntity.SOURCE_ACTIVITY && award.refId != null) removeWorkout(award.refId, program = true)
        awardDao.delete(award.id)
        restoreLastActive(Gains.decode(award.rawGains).keys.map { it.parent.category }.toSet(), profile.createdDay)
        goalEngine.reconcile(time.today(), time.nowMillis())
        snapshotStats(time.today())
    }

    /** After an undo, a category was last active on the day of its latest remaining award. */
    private suspend fun restoreLastActive(categories: Set<StatCategory>, createdDay: Long) {
        if (categories.isEmpty()) return
        val awards = awardDao.all().sortedByDescending { it.day }
        statDao.upsertCategoryActivity(
            categories.map { category ->
                val last = awards.firstOrNull { a -> Gains.decode(a.rawGains).keys.any { it.parent.category == category } }
                CategoryActivityEntity(category.name, last?.day ?: createdDay)
            },
        )
    }

    // ---- Rewards -----------------------------------------------------------

    suspend fun addReward(title: String, price: Long, repeatable: Boolean): Long {
        require(price > 0)
        return rewardDao.insert(RewardEntity(title = title.trim(), price = price, repeatable = repeatable))
    }

    suspend fun archiveReward(id: Long) = db.withTransaction {
        rewardDao.get(id)?.let { rewardDao.update(it.copy(archived = true)) }
    }

    sealed interface RedeemResult {
        data object Success : RedeemResult
        data class NotEnoughCoins(val missing: Long) : RedeemResult
        data object NotFound : RedeemResult
    }

    suspend fun redeem(rewardId: Long): RedeemResult = db.withTransaction {
        val reward = rewardDao.get(rewardId)?.takeIf { !it.archived } ?: return@withTransaction RedeemResult.NotFound
        val balance = coinDao.balance()
        if (balance < reward.price) return@withTransaction RedeemResult.NotEnoughCoins(reward.price - balance)
        val now = time.nowMillis()
        coinDao.insert(CoinTransactionEntity(amount = -reward.price, reason = "Reward: ${reward.title}", at = now))
        rewardDao.insertRedemption(RedemptionEntity(rewardId = reward.id, title = reward.title, price = reward.price, at = now))
        if (!reward.repeatable) rewardDao.update(reward.copy(archived = true))
        checkAchievements()
        RedeemResult.Success
    }

    // ---- Assessment --------------------------------------------------------

    /** Latest result per test id. */
    val latestTestResults: Flow<Map<String, TestResultEntity>> =
        assessmentDao.observeLatest().map { list -> list.associateBy { it.testId } }

    /** Days until a test can be retaken (0 = available). */
    fun cooldownDaysLeft(testId: String, latest: TestResultEntity?, today: Long = time.today()): Int =
        Cooldown.daysLeft(checkNotNull(TestBattery.find(testId)), latest?.day, today)

    sealed interface TestOutcome {
        data class Scored(val result: TestResultEntity) : TestOutcome
        data class OnCooldown(val daysLeft: Int) : TestOutcome
        data object Invalid : TestOutcome
    }

    /**
     * Records a finished test: normalizes the raw result against the player's norm group
     * and re-anchors the sub-stat (value and baseline) to the measured score.
     */
    suspend fun recordTestResult(testId: String, raw: Double): TestOutcome = db.withTransaction {
        val test = TestBattery.find(testId) ?: return@withTransaction TestOutcome.Invalid
        if (raw < 0 || raw > test.maxRaw) return@withTransaction TestOutcome.Invalid
        val latest = assessmentDao.latest(testId)
        // The screen may ask again after being recreated (rotation) while saving: same answer, saved once.
        if (latest != null && latest.day == time.today() && latest.raw == raw) return@withTransaction TestOutcome.Scored(latest)
        val left = Cooldown.daysLeft(test, latest?.day, time.today())
        if (left > 0) return@withTransaction TestOutcome.OnCooldown(left)
        val profile = profileDao.get() ?: return@withTransaction TestOutcome.Invalid

        val score = test.score(raw, ageBand(profile), Sex.valueOf(profile.sex))
        val current = statDao.subStats().firstOrNull { it.subStat == test.subStat.name }
        statDao.upsertSubStats(listOf(SubStatEntity(test.subStat.name, value = score, baseline = score)))
        val result = TestResultEntity(
            testId = test.id, subStat = test.subStat.name, raw = raw, score = score,
            previousValue = current?.value ?: StatScale.AVERAGE, day = time.today(), at = time.nowMillis(),
        )
        val saved = result.copy(id = assessmentDao.insertResult(result))
        profileDao.upsert(profile.copy(willpower = Willpower.afterFinishingTest(profile.willpower)))
        snapshotStats(time.today())
        checkAchievements()
        TestOutcome.Scored(saved)
    }

    /** The player quit in the middle of a running test: patience (hidden willpower) drops. */
    suspend fun recordTestAbandoned(testId: String) = db.withTransaction {
        val profile = profileDao.get() ?: return@withTransaction
        assessmentDao.insertPatienceEvent(PatienceEventEntity(testId = testId, at = time.nowMillis()))
        profileDao.upsert(profile.copy(willpower = Willpower.afterAbandoningTest(profile.willpower)))
    }

    /** Hidden willpower, for task generation only. Never display it. */
    suspend fun willpower(): Double = profileDao.get()?.willpower ?: StatScale.AVERAGE

    private fun ageBand(profile: ProfileEntity): AgeBand =
        AgeBand.of(LocalDate.ofEpochDay(time.today()).year - profile.birthYear)

    // ---- Goals & quests ----------------------------------------------------

    /** This week's and this month's goals with live progress and today's quests. */
    fun currentGoals(): Flow<List<GoalView>> = todayFlow.flatMapLatest { goalsOn(it) }

    private fun goalsOn(today: Long): Flow<List<GoalView>> {
        val week = Periods.range(GoalPeriod.WEEK, today)
        val month = Periods.range(GoalPeriod.MONTH, today)
        val from = minOf(week.start, month.start)
        return combine(
            goalDao.observeForPeriod(GoalPeriod.WEEK.name, week.start),
            goalDao.observeForPeriod(GoalPeriod.MONTH.name, month.start),
            goalDao.observeAwardsBetween(from, today),
        ) { weekly, monthly, awards ->
            (weekly + monthly).map { goalView(it, awards.filter { a -> a.day >= it.periodStart }, today) }
        }
    }

    /** The first period (week before month) that still needs a goal, or null. */
    fun periodNeedingGoal(): Flow<GoalPeriod?> = todayFlow.flatMapLatest { today ->
        combine(
            goalDao.observeForPeriod(GoalPeriod.WEEK.name, Periods.range(GoalPeriod.WEEK, today).start),
            goalDao.observeForPeriod(GoalPeriod.MONTH.name, Periods.range(GoalPeriod.MONTH, today).start),
        ) { weekly, monthly ->
            when {
                weekly.isEmpty() -> GoalPeriod.WEEK
                monthly.isEmpty() -> GoalPeriod.MONTH
                else -> null
            }
        }
    }

    suspend fun goalSuggestions(period: GoalPeriod): List<GoalSpec> {
        val state = player.first() ?: return emptyList()
        return GoalSuggestions.suggest(
            period,
            Stat.entries.associateWith { state.stat(it) },
            state.decayWarnings.keys,
            willpower(),
            assessmentDao.latest("push_ups_max")?.takeIf { it.raw >= 1 }?.let {
                GoalSuggestions.PushUpMax(it.raw.toInt(), ((time.today() - it.day) / 7).toInt())
            },
        )
    }

    /** Sets a goal for the current [period]. */
    suspend fun setGoal(period: GoalPeriod, spec: GoalSpec): Long = db.withTransaction {
        val range = Periods.range(period, time.today())
        val id = goalDao.insert(
            GoalEntity(
                period = period.name, periodStart = range.start, periodEnd = range.end,
                title = spec.title.trim(), metric = spec.metric.name, target = spec.target,
                activityIds = spec.activityIds.joinToString(","), category = spec.category?.name, stat = spec.stat?.name,
            ),
        )
        goalEngine.reconcile(time.today(), time.nowMillis())
        id
    }

    /** Core stat values per day for the last [days] days (oldest first). */
    fun statHistory(days: Int): Flow<Map<Stat, List<Pair<Long, Double>>>> =
        goalDao.observeSnapshotsSince(time.today() - days).map { rows ->
            rows.mapNotNull { r -> Stat.entries.firstOrNull { it.name == r.stat }?.let { it to (r.day to r.value) } }
                .groupBy({ it.first }, { it.second })
        }

    private suspend fun snapshotStats(day: Long) {
        val subs = statDao.subStats().mapNotNull { e -> subStatOrNull(e.subStat)?.let { it to e.value } }.toMap()
        goalDao.upsertSnapshots(Stat.entries.map { StatSnapshotEntity(day, it.name, StatAggregator.aggregate(it, subs)) })
    }

    // ---- Cosmetics & achievements -----------------------------------------

    val inventory: Flow<List<InventoryEntity>> = cosmeticDao.observeInventory()
    val achievements: Flow<List<AchievementEntity>> = cosmeticDao.observeAchievements()

    sealed interface BuyResult {
        data object Success : BuyResult
        data class NotEnoughCoins(val missing: Long) : BuyResult
        data class LevelTooLow(val required: Int) : BuyResult
        data object AlreadyOwned : BuyResult
        data object NotFound : BuyResult
    }

    /** Buys a cosmetic and equips it right away. */
    suspend fun buyCosmetic(itemId: String): BuyResult = db.withTransaction {
        val item = CosmeticCatalog.find(itemId) ?: return@withTransaction BuyResult.NotFound
        val owned = cosmeticDao.inventory()
        if (owned.any { it.itemId == itemId }) return@withTransaction BuyResult.AlreadyOwned
        val profile = profileDao.get() ?: return@withTransaction BuyResult.NotFound
        val level = XpCurve.levelFor(profile.totalXp)
        if (level < item.levelRequired) return@withTransaction BuyResult.LevelTooLow(item.levelRequired)
        val balance = coinDao.balance()
        if (balance < item.price) return@withTransaction BuyResult.NotEnoughCoins(item.price - balance)
        val now = time.nowMillis()
        coinDao.insert(CoinTransactionEntity(amount = -item.price, reason = "Cosmetic: ${item.name}", at = now))
        cosmeticDao.upsertItems(
            owned.filter { it.slot == item.slot.name && it.equipped }.map { it.copy(equipped = false) } +
                InventoryEntity(item.id, item.slot.name, equipped = true, ownedAt = now),
        )
        checkAchievements()
        BuyResult.Success
    }

    /** Equips an owned item (unequipping its slot), or unequips it if already equipped. */
    suspend fun toggleEquipped(itemId: String) = db.withTransaction {
        val owned = cosmeticDao.inventory()
        val item = owned.firstOrNull { it.itemId == itemId } ?: return@withTransaction
        cosmeticDao.upsertItems(
            if (item.equipped) listOf(item.copy(equipped = false))
            else owned.filter { it.slot == item.slot && it.equipped }.map { it.copy(equipped = false) } + item.copy(equipped = true),
        )
    }

    /** Unlocks every badge the journey now earns, paying each one's coins once. */
    private suspend fun checkAchievements() {
        val profile = profileDao.get() ?: return
        val subs = statDao.subStats().mapNotNull { e -> subStatOrNull(e.subStat)?.let { it to e.value } }.toMap()
        val journey = Journey(
            level = XpCurve.levelFor(profile.totalXp),
            habitChecks = cosmeticDao.habitChecks(),
            bestStreak = cosmeticDao.bestStreak(),
            activitiesLogged = cosmeticDao.activitiesLogged(),
            testsTaken = cosmeticDao.testsTaken(),
            totalTests = TestBattery.all.size,
            goalsReached = cosmeticDao.goalsReached(),
            rewardsClaimed = cosmeticDao.rewardsClaimed(),
            coinsEarned = cosmeticDao.coinsEarned(),
            cosmeticsOwned = cosmeticDao.inventory().size,
            highestStat = Stat.entries.maxOf { StatAggregator.aggregate(it, subs) },
            workouts = workoutDao.countLongerThan(AwardFact.MIN_WORKOUT_MINUTES * 60 - 30),
            workoutTypes = workoutDao.types().size,
            totalWorkoutTypes = TrainingType.entries.size,
            programsFinished = workoutDao.programsFinished(),
            recordWorkouts = workoutDao.withRecords(),
        )
        val have = cosmeticDao.achievements().map { it.id }.toSet()
        val new = Achievements.earnedBy(journey) - have
        if (new.isEmpty()) return
        cosmeticDao.insertAchievements(new.map { AchievementEntity(it, time.today()) })
        new.mapNotNull { Achievements.find(it) }.forEach {
            coinDao.insert(CoinTransactionEntity(amount = it.coins, reason = "Badge: ${it.name}", at = time.nowMillis()))
        }
    }

    // ---- Daily tick --------------------------------------------------------

    /**
     * Applies decay and breaks streaks for every day since the last tick (catching up after the
     * phone was off). Idempotent: running it twice on the same day does nothing the second time.
     */
    suspend fun runDailyTick() = db.withTransaction {
        val profile = profileDao.get() ?: return@withTransaction
        val today = time.today()
        if (profile.lastTickDay >= today) return@withTransaction

        val lastActive = statDao.categoryActivity().associate { it.category to it.lastActiveDay }
        val subs = statDao.subStats().associateBy { it.subStat }.toMutableMap()
        val firstDay = maxOf(profile.lastTickDay + 1, today - MAX_CATCH_UP_DAYS)
        for (day in firstDay..today) {
            for ((name, entity) in subs) {
                val sub = SubStat.entries.firstOrNull { it.name == name } ?: continue
                val category = sub.parent.category
                val inactive = (day - (lastActive[category.name] ?: profile.createdDay)).toInt()
                val loss = decay.dailyDecay(entity.value, entity.baseline, inactive)
                if (loss > 0) subs[name] = entity.copy(value = entity.value - loss)
            }
        }
        statDao.upsertSubStats(subs.values.toList())

        val broken = habitDao.all().filter { it.streak > 0 && StreakRules.isBroken(it.lastCompletedDay, today) }
        if (broken.isNotEmpty()) habitDao.updateAll(broken.map { it.copy(streak = 0) })

        goalEngine.finalize(today)
        snapshotStats(today)
        checkAchievements()
        profileDao.upsert(profile.copy(lastTickDay = today))
    }

    // ---- Internals ---------------------------------------------------------

    private suspend fun grant(
        source: String,
        refId: Long?,
        label: String,
        amount: Int,
        xp: Long,
        coins: Long,
        rawGains: Map<SubStat, Double>,
        reason: String,
        prevStreak: Int? = null,
        prevLastCompletedDay: Long? = null,
        prevBestStreak: Int? = null,
    ): AwardEntity {
        val today = time.today()
        val now = time.nowMillis()
        val profile = checkNotNull(profileDao.get()) { "No profile" }

        // Diminishing returns: how much raw training each sub-stat already got today.
        val rawToday = mutableMapOf<SubStat, Double>()
        awardDao.forDay(today).forEach { a ->
            Gains.decode(a.rawGains).forEach { (sub, v) -> rawToday.merge(sub, v, Double::plus) }
        }
        val effective = rawGains.mapValues { (sub, raw) -> TrainingRules.effectiveGain(raw, rawToday[sub] ?: 0.0) }

        val subs = statDao.subStats().associateBy { it.subStat }
        statDao.upsertSubStats(
            effective.map { (sub, gain) ->
                val current = subs[sub.name] ?: SubStatEntity(sub.name, StatScale.AVERAGE, StatScale.AVERAGE)
                current.copy(value = current.value + gain)
            },
        )
        statDao.upsertCategoryActivity(
            rawGains.keys.map { it.parent.category }.distinct().map { CategoryActivityEntity(it.name, today) },
        )

        val award = AwardEntity(
            source = source, refId = refId, label = label, amount = amount, day = today, at = now,
            xp = xp, coins = coins, gains = Gains.encode(effective), rawGains = Gains.encode(rawGains),
            prevStreak = prevStreak, prevLastCompletedDay = prevLastCompletedDay, prevBestStreak = prevBestStreak,
        )
        val awardId = awardDao.insert(award)
        if (coins != 0L) coinDao.insert(CoinTransactionEntity(amount = coins, reason = reason, at = now, awardId = awardId))

        // XP and level-up bonus (paid once per level, never revoked).
        val newXp = profile.totalXp + xp
        val newLevel = XpCurve.levelFor(newXp)
        var highestRewarded = profile.highestLevelRewarded
        while (highestRewarded < newLevel) {
            highestRewarded++
            coinDao.insert(CoinTransactionEntity(amount = Economy.levelUpCoins(highestRewarded), reason = "Level $highestRewarded reached", at = now))
        }
        profileDao.upsert(profile.copy(totalXp = newXp, highestLevelRewarded = highestRewarded))
        goalEngine.reconcile(today, now)
        snapshotStats(today)
        checkAchievements()
        return award.copy(id = awardId)
    }

    private companion object {
        const val MAX_CATCH_UP_DAYS = 365L

        /** Tests that measure the maximum of an exercise directly. */
        val MEASURED_EXERCISES = mapOf("push_ups_max" to "push_up", "plank_hold" to "plank", "wall_sit" to "wall_sit")
        const val DAY_CHECK_MILLIS = 60_000L
    }
}

internal fun ProfileEntity.avatar() = AvatarConfig(
    hairStyle = HairStyle.entries.firstOrNull { it.name == hairStyle } ?: HairStyle.SHORT,
    hairColor = hairColor,
    skinTone = skinTone,
    outfitColor = outfitColor,
    pantsColor = pantsColor,
)
