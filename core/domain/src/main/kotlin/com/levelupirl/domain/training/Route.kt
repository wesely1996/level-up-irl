package com.levelupirl.domain.training

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One GPS position. [start] begins a new part, for example after a pause: the way there doesn't count. */
data class RoutePoint(val time: Long, val lat: Double, val lon: Double, val accuracy: Float, val start: Boolean = false)

/**
 * Distance and moving time worked out from GPS positions.
 *
 * @param splits seconds of moving time for each full kilometer or mile
 * @param line positions that count, in parts, for drawing the route
 */
data class Route(val meters: Double, val movingSeconds: Int, val splits: List<Int>, val standing: Boolean, val line: List<List<RoutePoint>>) {
    companion object {
        /** Positions less exact than this are useless for measuring. */
        private const val MAX_ACCURACY = 35f

        /** GPS wobbles while standing; smaller moves than this aren't moves. */
        private const val MIN_MOVE = 6.0

        /** Standing longer than this pauses the moving time by itself. */
        const val STANDING_SECONDS = 15

        /** Without a signal for longer than this, the way in between is unknown. */
        private const val MAX_GAP_SECONDS = 120
        private const val EARTH_RADIUS = 6_371_000.0

        /** Faster than this in meters per second is a GPS jump. */
        private fun maxSpeed(kind: CardioKind) = when (kind) {
            CardioKind.WALK -> 4.0
            CardioKind.RIDE -> 25.0
            else -> 9.0
        }

        /**
         * @param splitMeters length of a split: a kilometer or a mile
         * @param now to know if the player has been standing since the last position
         */
        fun of(points: List<RoutePoint>, kind: CardioKind, splitMeters: Double, now: Long? = null): Route {
            var meters = 0.0
            var moving = 0.0
            var splitStart = 0.0
            val splits = mutableListOf<Int>()
            val line = mutableListOf<MutableList<RoutePoint>>()
            var anchor: RoutePoint? = null
            points.forEach { p ->
                val from = anchor
                if (p.start || from == null) {
                    if (p.accuracy > MAX_ACCURACY) {
                        if (p.start) anchor = null
                        return@forEach
                    }
                    anchor = p
                    line += mutableListOf(p)
                    return@forEach
                }
                if (p.accuracy > MAX_ACCURACY || p.time <= from.time) return@forEach
                val step = distance(from, p)
                val seconds = (p.time - from.time) / 1_000.0
                if (step < max(MIN_MOVE, p.accuracy / 2.0)) return@forEach
                if (step / seconds > maxSpeed(kind)) return@forEach
                if (seconds > MAX_GAP_SECONDS) {
                    anchor = p
                    line += mutableListOf(p)
                    return@forEach
                }
                // A long time for a short way means standing at a traffic light first.
                val time = if (seconds > STANDING_SECONDS && step / seconds < SLOWEST) step / NORMAL_WALK else seconds
                val before = meters
                meters += step
                while (meters >= (splits.size + 1) * splitMeters) {
                    val share = ((splits.size + 1) * splitMeters - before) / step
                    val at = moving + time * share
                    splits += (at - splitStart).toInt()
                    splitStart = at
                }
                moving += time
                anchor = p
                line.last() += p
            }
            val standing = now != null && anchor?.let { now - it.time > STANDING_SECONDS * 1_000L } == true
            return Route(meters, moving.toInt(), splits, standing, line.filter { it.size > 1 })
        }

        private const val SLOWEST = 0.5
        private const val NORMAL_WALK = 1.3

        /** Meters between two positions on the globe (haversine). */
        fun distance(a: RoutePoint, b: RoutePoint): Double {
            val dLat = Math.toRadians(b.lat - a.lat)
            val dLon = Math.toRadians(b.lon - a.lon)
            val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
            return 2 * EARTH_RADIUS * asin(sqrt(h.coerceIn(0.0, 1.0)))
        }
    }
}
