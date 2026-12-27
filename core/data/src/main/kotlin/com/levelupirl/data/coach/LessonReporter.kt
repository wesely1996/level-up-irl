package com.levelupirl.data.coach

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

enum class ReportReason(val label: String) {
    OFFENSIVE("Offensive"),
    DANGEROUS("Dangerous advice"),
    WRONG("Wrong information"),
    OTHER("Something else"),
}

/** Sends reports about AI lessons to the developer's private Google Form, without leaving the app. */
class LessonReporter private constructor(private val url: String, private val fields: Map<String, String>) {

    /** Throws [IOException] when the report didn't arrive. */
    suspend fun send(reason: ReportReason, note: String, lesson: String, appVersion: String) = withContext(Dispatchers.IO) {
        val answers = mapOf(REASON to reason.label, NOTE to note.trim(), LESSON to lesson.take(MAX_LESSON), VERSION to appVersion)
        val body = answers.entries.joinToString("&") { (name, text) -> fields.getValue(name) + "=" + URLEncoder.encode(text, "UTF-8") }
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            c.outputStream.use { it.write(body.toByteArray()) }
            // A closed form, or one that needs a sign-in, redirects to another page instead of failing.
            if (c.responseCode != 200 || c.url.path != URL(url).path) throw IOException("Report not accepted (${c.responseCode})")
        } finally {
            c.disconnect()
        }
    }

    companion object {
        private const val REASON = "REASON"
        private const val NOTE = "NOTE"
        private const val LESSON = "LESSON"
        private const val VERSION = "VERSION"
        private const val MAX_LESSON = 12_000

        /**
         * Reads a "pre-filled link" of the form in which every answer is the name of its field: REASON, NOTE, LESSON
         * and VERSION, in capitals or not. Null when there is no such link, which turns reporting off. Setup: docs/PLAY_STORE.md.
         */
        fun of(prefilledLink: String): LessonReporter? {
            val page = prefilledLink.substringBefore('?')
            if (!page.endsWith("/viewform")) return null
            val fields = prefilledLink.substringAfter('?', "").split('&')
                .filter { it.startsWith("entry.") }
                .associate { URLDecoder.decode(it.substringAfter('='), "UTF-8").trim().uppercase() to it.substringBefore('=') }
            if (!fields.keys.containsAll(listOf(REASON, NOTE, LESSON, VERSION))) return null
            return LessonReporter(page.removeSuffix("viewform") + "formResponse", fields)
        }
    }
}
