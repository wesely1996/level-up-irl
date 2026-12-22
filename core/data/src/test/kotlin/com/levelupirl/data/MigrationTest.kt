package com.levelupirl.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.levelupirl.data.db.LevelUpDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), LevelUpDatabase::class.java)

    @Test fun migrate1To2KeepsDataAndAddsAssessmentTables() {
        helper.createDatabase("migration-test", 1).apply {
            execSQL("INSERT INTO reward (title, price, repeatable, archived) VALUES ('Chocolate', 80, 1, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("migration-test", 2, true)
        db.query("SELECT title FROM reward").use { c ->
            c.moveToFirst()
            assertEquals("Chocolate", c.getString(0))
        }
        db.query("SELECT COUNT(*) FROM test_result").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
    }

    @Test fun migrate2To3AddsGoalTables() {
        helper.createDatabase("migration-test-3", 2).apply {
            execSQL("INSERT INTO coin_transaction (amount, reason, at) VALUES (10, 'x', 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("migration-test-3", 3, true)
        db.query("SELECT claimId FROM coin_transaction").use { c ->
            c.moveToFirst()
            assertEquals(true, c.isNull(0))
        }
    }

    @Test fun migrate3To4AddsCosmeticTables() {
        helper.createDatabase("migration-test-4", 3).close()
        helper.runMigrationsAndValidate("migration-test-4", 4, true).close()
    }

    @Test fun migrate4To5AddsLessons() {
        helper.createDatabase("migration-test-5", 4).close()
        helper.runMigrationsAndValidate("migration-test-5", 5, true).close()
    }

    @Test fun migrate5To6AddsLessonProgressAndKeepsLessons() {
        helper.createDatabase("migration-test-6", 5).apply {
            execSQL("INSERT INTO lesson (id, title, subStat, source, markdown, savedAt, lastViewedAt, pinned) VALUES ('ai-1', 'Mine', 'CORE', 'AI', '# Mine', 0, 0, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("migration-test-6", 6, true)
        db.query("SELECT title FROM lesson").use { c ->
            c.moveToFirst()
            assertEquals("Mine", c.getString(0))
        }
    }
}
