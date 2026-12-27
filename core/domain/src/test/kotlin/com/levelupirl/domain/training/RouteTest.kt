package com.levelupirl.domain.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RouteTest {
    private val metersPerDegree = 111_194.9

    /** North from the equator: [meters] at [second], with an error of up to [noise] meters. */
    private fun point(second: Int, meters: Double, accuracy: Float = 5f, noise: Double = 0.0, random: Random = Random(second), start: Boolean = false) =
        RoutePoint(second * 1_000L, (meters + random.nextDouble(-1.0, 1.0) * noise) / metersPerDegree, random.nextDouble(-1.0, 1.0) * noise / metersPerDegree, accuracy, start)

    private fun run(points: List<RoutePoint>, now: Long? = null) = Route.of(points, CardioKind.RUN, 1_000.0, now)

    @Test fun aSteadyRunIsMeasuredWithSplits() {
        val route = run((0..1_800).map { point(it, it * 2.8) })
        assertEquals(1_800 * 2.8, route.meters, 15.0)
        assertEquals(1_800.0, route.movingSeconds.toDouble(), 5.0)
        assertEquals(5, route.splits.size)
        route.splits.forEach { assertEquals(357.0, it.toDouble(), 4.0) }
    }

    @Test fun wobblingWhileStandingAddsNothing() {
        val route = run((0..600).map { point(it, 0.0, accuracy = 12f, noise = 2.5) }, now = 600_000)
        assertEquals(0.0, route.meters, 0.0)
        assertTrue(route.standing)
        assertTrue(route.line.isEmpty())
    }

    @Test fun aNoisyRunIsCloseToTheTruth() {
        val route = run((0..1_800 step 2).map { point(it, it * 2.8, accuracy = 8f, noise = 3.0) })
        assertEquals(5_040.0, route.meters, 5_040 * 0.06)
    }

    @Test fun jumpsAndBadSignalAreIgnored() {
        val clean = (0..300).map { point(it, it * 2.8) }
        val dirty = clean.map { if (it.time == 100_000L) it.copy(lat = it.lat + 0.02) else if (it.time in 150_000L..160_000L) it.copy(lat = it.lat + 0.001, accuracy = 80f) else it }
        assertEquals(run(clean).meters, run(dirty).meters, 12.0)
    }

    @Test fun trafficLightsDontCountAsMovingTime() {
        val route = run((0..300).map { point(it, it * 2.8) } + (301..420).map { point(it, 840.0) } + (421..720).map { point(it, 840.0 + (it - 420) * 2.8) })
        assertEquals(1_680.0, route.meters, 15.0)
        assertTrue("${route.movingSeconds}", route.movingSeconds in 595..620)
        assertFalse(run(listOf(point(0, 0.0), point(5, 14.0)), now = 6_000).standing)
    }

    @Test fun theWayDuringAPauseDoesntCount() {
        val route = run((0..100).map { point(it, it * 2.8) } + point(400, 2_000.0, start = true) + (401..500).map { point(it, 2_000.0 + (it - 400) * 2.8) })
        assertEquals(560.0, route.meters, 15.0)
        assertEquals(2, route.line.size)
        // A tunnel longer than two minutes: the way through it is unknown.
        val tunnel = run((0..100).map { point(it, it * 2.8) } + (400..500).map { point(it, it * 2.8) })
        assertEquals(560.0, tunnel.meters, 15.0)
    }

    @Test fun walkingRidingAndMiles() {
        val ride = (0..600).map { point(it, it * 7.0) }
        assertEquals(4_200.0, Route.of(ride, CardioKind.RIDE, 1_609.344).meters, 15.0)
        assertEquals(2, Route.of(ride, CardioKind.RIDE, 1_609.344).splits.size)
        // On foot that speed is impossible, so it was a car or a bad signal.
        assertTrue(Route.of(ride, CardioKind.WALK, 1_000.0).meters < 1_500)
    }
}
