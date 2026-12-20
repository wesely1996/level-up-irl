package com.levelupirl.data.repo

import com.levelupirl.domain.avatar.AvatarConfig
import com.levelupirl.domain.stats.Stat
import com.levelupirl.domain.stats.StatAggregator
import com.levelupirl.domain.stats.StatCategory
import com.levelupirl.domain.stats.SubStat

/** Everything the character sheet shows. Willpower is deliberately absent: it is hidden. */
data class PlayerState(
    val name: String,
    val avatar: AvatarConfig,
    val level: Int,
    val levelProgress: Float,
    val totalXp: Long,
    val coins: Long,
    val subStats: Map<SubStat, Double>,
    /** Categories that are decaying now (0) or will start tomorrow (1), with days left. */
    val decayWarnings: Map<StatCategory, Int>,
) {
    fun stat(stat: Stat): Double = StatAggregator.aggregate(stat, subStats)
}
