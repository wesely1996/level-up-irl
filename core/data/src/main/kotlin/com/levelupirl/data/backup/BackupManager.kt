package com.levelupirl.data.backup

import androidx.room.withTransaction
import com.levelupirl.data.db.AwardEntity
import com.levelupirl.data.db.CategoryActivityEntity
import com.levelupirl.data.db.CoinTransactionEntity
import com.levelupirl.data.db.HabitEntity
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.db.ProfileEntity
import com.levelupirl.data.db.RedemptionEntity
import com.levelupirl.data.db.RewardEntity
import com.levelupirl.data.db.SubStatEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupFile(
    val format: String = FORMAT,
    val formatVersion: Int = FORMAT_VERSION,
    val exportedAt: Long,
    val profile: List<ProfileEntity>,
    val subStats: List<SubStatEntity>,
    val categoryActivity: List<CategoryActivityEntity>,
    val habits: List<HabitEntity>,
    val awards: List<AwardEntity>,
    val coins: List<CoinTransactionEntity>,
    val rewards: List<RewardEntity>,
    val redemptions: List<RedemptionEntity>,
) {
    companion object {
        const val FORMAT = "level-up-irl-backup"
        const val FORMAT_VERSION = 1
    }
}

/** Exports and restores all player data as a single JSON document. There is no cloud. */
class BackupManager(private val db: LevelUpDatabase) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun export(nowMillis: Long): String = db.withTransaction {
        val file = BackupFile(
            exportedAt = nowMillis,
            profile = db.profileDao().all(),
            subStats = db.statDao().subStats(),
            categoryActivity = db.statDao().categoryActivity(),
            habits = db.habitDao().all(),
            awards = db.awardDao().all(),
            coins = db.coinDao().all(),
            rewards = db.rewardDao().all(),
            redemptions = db.rewardDao().allRedemptions(),
        )
        json.encodeToString(BackupFile.serializer(), file)
    }

    /** Replaces all data with the backup. Throws [IllegalArgumentException] if the file isn't a valid backup. */
    suspend fun import(text: String) {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: Exception) {
            throw IllegalArgumentException("Not a Level Up IRL backup", e)
        }
        require(file.format == BackupFile.FORMAT) { "Not a Level Up IRL backup" }
        require(file.formatVersion <= BackupFile.FORMAT_VERSION) { "Backup is from a newer app version" }
        require(file.profile.size == 1) { "Backup has no character" }

        db.withTransaction {
            val m = db.maintenanceDao()
            m.clearRedemptions(); m.clearRewards(); m.clearCoins(); m.clearAwards()
            m.clearHabits(); m.clearCategoryActivity(); m.clearSubStats(); m.clearProfile()
            db.profileDao().upsert(file.profile.single())
            db.statDao().upsertSubStats(file.subStats)
            db.statDao().upsertCategoryActivity(file.categoryActivity)
            db.habitDao().insertAll(file.habits)
            db.awardDao().insertAll(file.awards)
            db.coinDao().insertAll(file.coins)
            db.rewardDao().insertAll(file.rewards)
            db.rewardDao().insertRedemptions(file.redemptions)
        }
    }
}
