package com.levelupirl.data

import com.levelupirl.data.coach.LessonReporter
import com.levelupirl.data.coach.ReportReason
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class LessonReporterTest {
    private val query = "?usp=pp_url&entry.11=REASON&entry.22=NOTE&entry.33=LESSON&entry.44=VERSION"

    private fun MockWebServer.reporter() = LessonReporter.of(url("/forms/d/e/abc/viewform").toString() + query)!!

    @Test fun answersGoToTheRightFields() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("Thanks"))
            server.start()
            server.reporter().send(ReportReason.WRONG, " 2 + 2 = 5 & more ", "# Lesson\nü", "1.3.1")
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/forms/d/e/abc/formResponse", request.path)
            assertEquals(
                "entry.11=Wrong+information&entry.22=2+%2B+2+%3D+5+%26+more&entry.33=%23+Lesson%0A%C3%BC&entry.44=1.3.1",
                request.body.readUtf8(),
            )
        }
    }

    @Test fun aRefusedOrClosedFormIsAnError() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(400))
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/forms/d/e/abc/closedform"))
            server.enqueue(MockResponse().setBody("This form is closed"))
            server.start()
            repeat(2) {
                val result = runCatching { server.reporter().send(ReportReason.OTHER, "", "text", "1") }
                assertTrue("${result.exceptionOrNull()}", result.exceptionOrNull() is IOException)
            }
        }
    }

    @Test fun onlyACompleteLinkTurnsReportingOn() {
        val form = "https://docs.google.com/forms/d/e/abc/viewform"
        assertNotNull(LessonReporter.of(form + query))
        assertNotNull(LessonReporter.of(form + query.replace("REASON", "reason").replace("NOTE", "Note")))
        listOf("", form, form + query.replace("NOTE", "Note?"), "https://forms.gle/abc").forEach { assertNull(it, LessonReporter.of(it)) }
    }
}
