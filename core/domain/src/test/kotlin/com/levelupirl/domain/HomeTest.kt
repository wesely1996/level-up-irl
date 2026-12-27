package com.levelupirl.domain

import com.levelupirl.domain.activity.ActivityCatalog
import com.levelupirl.domain.activity.ActivityUnit
import com.levelupirl.domain.home.HomeSection
import com.levelupirl.domain.home.HomeThing
import com.levelupirl.domain.home.HomeThings
import com.levelupirl.domain.home.Idea
import com.levelupirl.domain.home.IdeaCatalog
import com.levelupirl.domain.home.OwnThing
import com.levelupirl.domain.home.ThingGroup
import com.levelupirl.domain.stats.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTest {
    private val nothing = HomeThings()
    private val everything = HomeThings(HomeThing.entries.toSet())

    @Test fun ideasAreComplete() {
        assertEquals(IdeaCatalog.all.size, IdeaCatalog.all.map { it.id }.toSet().size)
        IdeaCatalog.all.forEach {
            assertEquals(it.id, ActivityUnit.MINUTES, ActivityCatalog.find(it.activityId)!!.unit)
            assertTrue(it.id, it.steps.size in 3..4 && it.minutes in 10..120)
            assertTrue(it.id, it.needs.all { need -> need.isNotEmpty() })
            (it.steps + listOfNotNull(it.safety)).forEach { text -> assertTrue("${it.id}: $text", text.last() in ".?!" || text.endsWith("…")) }
        }
    }

    /** Ticking something must never be pointless. */
    @Test fun everyThingIsGoodForSomething() {
        val used = IdeaCatalog.all.flatMap { it.needs }.flatten().toSet()
        assertEquals(emptyList<HomeThing>(), HomeThing.entries.filter { it !in used })
        ThingGroup.entries.forEach { assertTrue(it.name, it.things.isNotEmpty()) }
        HomeSection.entries.filter { it != HomeSection.WORKOUTS }.forEach { assertTrue(it.name, it.groups.size >= 2) }
    }

    @Test fun aPenAndANotebookAreEnoughForEverySection() {
        val sections = Idea.possible(nothing).map { it.section }.toSet()
        assertEquals(HomeSection.entries.toSet() - HomeSection.WORKOUTS, sections)
    }

    @Test fun dangerousToolsComeWithAWarning() {
        val dangerous = setOf(HomeThing.CARVING_KNIFE, HomeThing.SAW, HomeThing.DRILL, HomeThing.SOLDERING_IRON, HomeThing.TELESCOPE, HomeThing.OVEN, HomeThing.EXPERIMENT_KIT)
        IdeaCatalog.all.filter { idea -> idea.needs.flatten().any { it in dangerous } }.forEach { assertTrue(it.id, it.safety != null) }
    }

    @Test fun onlyPossibleIdeasAreOffered() {
        val canvas = HomeThings(setOf(HomeThing.CANVAS))
        assertFalse(Idea.possible(canvas).any { it.id == "still_life" })
        assertTrue(Idea.almost(canvas).any { it.id == "still_life" })
        assertTrue(Idea.possible(canvas.copy(things = canvas.things + HomeThing.ACRYLICS)).any { it.id == "still_life" })
        // One of several is enough.
        val ukulele = HomeThings(setOf(HomeThing.UKULELE))
        val chords = Idea.possible(ukulele).single { it.id == "three_chords" }
        assertEquals(listOf("ukulele"), chords.uses(ukulele.things))
        assertEquals(listOf("guitar or ukulele"), chords.uses(emptySet()))
        assertEquals(IdeaCatalog.all.size, Idea.possible(everything).size)
        assertTrue(Idea.almost(everything).isEmpty())
    }

    @Test fun picksStayForADayAndAreVaried() {
        val today = Idea.pick(everything, 5, 100)
        assertEquals(today, Idea.pick(everything, 5, 100))
        assertNotEquals(today, Idea.pick(everything, 5, 101))
        assertEquals(5, today.map { it.section }.toSet().size)
        assertTrue("things of the player first", today.all { it.needs.isNotEmpty() })
        assertEquals(Idea.possible(nothing).size, Idea.pick(nothing, 999, 1).size)
    }

    @Test fun ownThingsGiveIdeasAndGoIntoLessons() {
        val home = HomeThings(setOf(HomeThing.CHARCOAL, HomeThing.CHESS), listOf(OwnThing("own_1", HomeSection.MUSIC, "Banjo"), OwnThing("own_2", HomeSection.WORKOUTS, "Sandbag")))
        assertEquals("Practice with: Banjo", Idea.find("own_1", home)!!.title)
        assertNull("the workout builder doesn't know it", Idea.find("own_2", home))
        HomeSection.entries.mapNotNull { Idea.of(OwnThing("own_3", it, "X")) }.forEach { assertEquals(it.title, ActivityUnit.MINUTES, ActivityCatalog.find(it.activityId)!!.unit) }
        assertEquals(listOf("charcoal", "Banjo"), home.forLessons(Stat.CHA))
        assertEquals(listOf("chess set"), home.forLessons(Stat.WIS))
        assertEquals(listOf("Sandbag"), home.forLessons(Stat.STR))
        assertEquals(1, home.count(HomeSection.MUSIC))
    }
}
