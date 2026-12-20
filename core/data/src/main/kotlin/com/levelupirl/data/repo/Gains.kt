package com.levelupirl.data.repo

import com.levelupirl.domain.stats.SubStat

/** Compact, stable text encoding for sub-stat → amount maps stored in the award table. */
internal object Gains {
    fun encode(gains: Map<SubStat, Double>): String =
        gains.entries.joinToString(";") { (sub, amount) -> "${sub.name}=$amount" }

    fun decode(text: String): Map<SubStat, Double> =
        if (text.isBlank()) emptyMap()
        else text.split(";").mapNotNull { part ->
            val (name, amount) = part.split("=").takeIf { it.size == 2 } ?: return@mapNotNull null
            val sub = SubStat.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
            sub to (amount.toDoubleOrNull() ?: return@mapNotNull null)
        }.toMap()
}
