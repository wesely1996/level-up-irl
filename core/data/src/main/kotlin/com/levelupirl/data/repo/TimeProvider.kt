package com.levelupirl.data.repo

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Injectable clock so game rules that depend on "today" can be tested. */
interface TimeProvider {
    fun nowMillis(): Long
    fun today(): Long

    object System : TimeProvider {
        override fun nowMillis(): Long = java.lang.System.currentTimeMillis()
        override fun today(): Long = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
    }
}

fun epochDayOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()
