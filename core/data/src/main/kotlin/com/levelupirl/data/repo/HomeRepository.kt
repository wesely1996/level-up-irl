package com.levelupirl.data.repo

import androidx.room.withTransaction
import com.levelupirl.data.db.HomeThingEntity
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.domain.home.HomeSection
import com.levelupirl.domain.home.HomeThing
import com.levelupirl.domain.home.HomeThings
import com.levelupirl.domain.home.OwnThing
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

/** What the player has at home for arts, music, cooking and so on. Workout equipment is in [WorkoutRepository]. */
class HomeRepository(private val db: LevelUpDatabase) {
    private val dao = db.homeDao()

    val things: Flow<HomeThings> = dao.observe().map { rows ->
        val names = rows.filter { it.name == null }.map { it.id }.toSet()
        // Things and sections this version doesn't know stay in the database, but aren't shown.
        HomeThings(
            HomeThing.entries.filter { it.name in names }.toSet(),
            rows.mapNotNull { row ->
                val section = HomeSection.entries.firstOrNull { it.name == row.section }
                row.name?.let { name -> section?.let { OwnThing(row.id, it, name) } }
            },
        )
    }

    suspend fun set(thing: HomeThing, there: Boolean) =
        if (there) dao.insertAll(listOf(HomeThingEntity(thing.name))) else dao.delete(thing.name)

    /** Adds something in the player's own words, unless it's already in this section. */
    suspend fun addOwn(section: HomeSection, name: String) {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(OwnThing.MAX_NAME)
        if (clean.isEmpty()) return
        db.withTransaction {
            if (things.first().own(section).none { it.name.equals(clean, ignoreCase = true) }) {
                dao.insertAll(listOf(HomeThingEntity(OwnThing.PREFIX + UUID.randomUUID(), section.name, clean)))
            }
        }
    }

    suspend fun removeOwn(id: String) = dao.delete(id)
}
