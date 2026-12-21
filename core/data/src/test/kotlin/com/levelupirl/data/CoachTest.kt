package com.levelupirl.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.levelupirl.data.coach.AiException
import com.levelupirl.data.coach.ClaudeClient
import com.levelupirl.data.coach.GeminiClient
import com.levelupirl.data.coach.LessonLibrary
import com.levelupirl.data.coach.OpenAiClient
import com.levelupirl.data.coach.TextFetcher
import com.levelupirl.data.db.LevelUpDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClaudeClientTest {
    private fun message(stopReason: String, text: String) = """
        {"id":"msg_1","type":"message","role":"assistant","model":"claude-opus-5-5",
         "content":[{"type":"text","text":"$text"}],
         "stop_reason":"$stopReason","stop_sequence":null,
         "usage":{"input_tokens":10,"output_tokens":20}}
    """.trimIndent()

    @Test fun sendsKeyModelAndFallbacksAndReadsText() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(message("end_turn", "# Lesson")))
            server.start()
            val text = ClaudeClient("sk-test", "claude-opus-5-5", server.url("/").toString()).complete("sys", "teach me")
            assertEquals("# Lesson", text)

            val request = server.takeRequest()
            assertTrue(request.path!!.startsWith("/v1/messages"))
            // The SDK decides how to send the credential (x-api-key or a Bearer header).
            assertTrue(request.getHeader("x-api-key") == "sk-test" || request.getHeader("Authorization") == "Bearer sk-test")
            assertTrue(request.getHeader("anthropic-beta")!!.contains("server-side-fallback-2026-07-01"))
            val body = JSONObject(request.body.readUtf8())
            assertEquals("claude-opus-5-5", body.getString("model"))
            assertEquals("default", body.getString("fallbacks"))
            assertEquals("sys", body.getString("system"))
        }
    }

    @Test fun refusalBecomesAFriendlyError() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(message("refusal", "")))
            server.start()
            try {
                ClaudeClient("sk-test", "claude-opus-5-5", server.url("/").toString()).complete("sys", "x")
                fail("expected AiException")
            } catch (e: AiException) {
                assertTrue(e.message!!.contains("declined"))
            }
        }
    }

    @Test fun badKeyIsReported() = runTest {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse().setResponseCode(401).setHeader("Content-Type", "application/json")
                    .setBody("""{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}"""),
            )
            server.start()
            try {
                ClaudeClient("bad", "claude-opus-5-5", server.url("/").toString()).complete("sys", "x")
                fail("expected AiException")
            } catch (e: AiException) {
                assertTrue(e.message!!.contains("API key"))
            }
        }
    }
}

class ProviderParsingTest {
    @Test fun openAi() = assertEquals(
        "hello",
        OpenAiClient.parseOpenAi(JSONObject("""{"choices":[{"message":{"role":"assistant","content":" hello "}}]}""")),
    )

    @Test fun gemini() = assertEquals(
        "ab",
        GeminiClient.parseGemini(JSONObject("""{"candidates":[{"content":{"parts":[{"text":"a"},{"text":"b"}]}}]}""")),
    )
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LessonLibraryTest {
    private val manifest = """{"version":1,"lessons":[
        {"id":"a","title":"A","subStat":"CORE","summary":"s","file":"a.md","bytes":5},
        {"id":"b","title":"B","subStat":"CARDIO","summary":"s","file":"b.md","bytes":5}]}"""

    @Test fun downloadsOnDemandCleansUpAndRespectsPins() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries().build()
        val fetched = mutableListOf<String>()
        val fetcher = TextFetcher { url -> fetched += url; if (url.endsWith("manifest.json")) manifest else "# ${url.takeLast(4)}" }
        val time = FakeTime(day = 100)
        val dir = File(System.getProperty("java.io.tmpdir"), "lessons-${System.nanoTime()}").apply { mkdirs() }
        val library = LessonLibrary(db, "https://example.test/lessons", dir, fetcher, time)

        val lessons = library.manifest()
        assertEquals(listOf("a", "b"), lessons.map { it.id })
        library.open(lessons[0])
        library.open(lessons[0]) // second open comes from the device
        assertEquals(1, fetched.count { it.endsWith("a.md") })

        library.open(lessons[1])
        library.setPinned("b", true)
        time.day += 8
        assertEquals(1, library.cleanup(days = 7)) // "a" removed, pinned "b" kept
        assertNull(db.lessonDao().get("a"))
        assertEquals(0, library.cleanup(days = 0)) // "never" keeps everything

        assertEquals(1, library.downloadAll()) // only "a" was missing
        assertEquals(2, library.saved.first().size)
        db.close()
    }

    @Test fun generatedLessonsTakeTheirTitleFromTheHeading() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries().build()
        val library = LessonLibrary(db, "x", File(System.getProperty("java.io.tmpdir")), { "" }, FakeTime())
        val lesson = library.saveGenerated("CORE", "intro\n# Plank Power\n## Why")
        assertEquals("Plank Power", lesson.title)
        db.close()
    }

    @Test fun theIndexIsRefreshedDailyAndSurvivesBadDownloads() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries().build()
        var server = """{"lessons":[{"id":"a","title":"A","subStat":"CORE","file":"a.md"}]}"""
        var fetches = 0
        val time = FakeTime(day = 100)
        val dir = File(System.getProperty("java.io.tmpdir"), "lessons-${System.nanoTime()}").apply { mkdirs() }
        val library = LessonLibrary(db, "x", dir, { fetches++; server }, time)

        assertNull(library.cachedManifest())
        assertEquals(1, library.manifest().size)
        server = manifest
        assertEquals("same day: no download", 1, library.manifest().size)
        assertEquals(1, fetches)
        time.day += 1
        assertEquals(1, library.cachedManifest()!!.size) // shown at once…
        assertEquals(2, library.manifest().size) // …then refreshed
        time.day += 1
        server = "<html>Sign in to this Wi-Fi</html>"
        assertEquals(2, library.manifest().size)
        assertEquals(2, library.cachedManifest()!!.size)
        db.close()
    }

    @Test fun lessonsWrittenForThePlayerAreOnlyDeletedByThePlayer() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries().build()
        val time = FakeTime(day = 100)
        val library = LessonLibrary(db, "x", File(System.getProperty("java.io.tmpdir")), { "" }, time)
        val lesson = library.saveGenerated("CORE", "# Mine")
        time.day += 30
        assertEquals(0, library.cleanup(days = 7))
        assertEquals(0, library.deleteAllUnpinned())
        library.delete(lesson.id)
        assertNull(db.lessonDao().get(lesson.id))
        db.close()
    }

    @Test fun improvedLessonsReplaceSavedOnesAndKeepThePin() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries().build()
        var text = "# Old"
        fun manifest() = """{"lessons":[{"id":"a","title":"A","subStat":"CORE","file":"a.md","level":2,"minutes":3,"sha256":"${LessonLibrary.sha256(text)}"}]}"""
        var offline = false
        val time = FakeTime(day = 100)
        val dir = File(System.getProperty("java.io.tmpdir"), "lessons-${System.nanoTime()}").apply { mkdirs() }
        val library = LessonLibrary(db, "x", dir, { url ->
            if (offline) throw java.io.IOException("offline")
            if (url.endsWith("manifest.json")) manifest() else text
        }, time)
        library.open(library.manifest().single())
        library.setPinned("a", true)

        text = "# New and better"
        time.day += 1
        val lesson = library.manifest().single()
        offline = true
        assertEquals("offline the saved text stays", "# Old", library.open(lesson).markdown)
        offline = false
        val updated = library.open(lesson)
        assertEquals("# New and better", updated.markdown)
        assertTrue(updated.pinned && db.lessonDao().get("a")!!.pinned)
        assertEquals("nothing left to download", 0, library.downloadAll())

        text = "# Third"
        assertEquals("download all also updates", 1, library.downloadAll())
        text = "<html>Sign in to this Wi-Fi</html>"
        library.delete("a")
        assertTrue(runCatching { library.open(lesson) }.isFailure)
        assertNull(db.lessonDao().get("a"))
        db.close()
    }

    @Test fun practiceTicksSurviveCleanupAndFinishTheLesson() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LevelUpDatabase::class.java)
            .allowMainThreadQueries().build()
        val library = LessonLibrary(db, "x", File(System.getProperty("java.io.tmpdir")), { "" }, FakeTime())
        val tasks = listOf("Run", "Rest")
        library.saveDoneTasks("a", tasks, setOf("Run", "Something the lesson no longer says"))
        assertEquals(setOf("Run"), library.doneTasks("a"))
        assertEquals(emptySet<String>(), library.finished.first())
        library.saveDoneTasks("a", tasks, tasks.toSet())
        library.deleteAllUnpinned()
        assertEquals(setOf("a"), library.finished.first())
        library.saveDoneTasks("a", tasks, setOf("Rest"))
        assertEquals(emptySet<String>(), library.finished.first())
        assertEquals(emptySet<String>(), library.doneTasks("never opened"))
        db.close()
    }
}
