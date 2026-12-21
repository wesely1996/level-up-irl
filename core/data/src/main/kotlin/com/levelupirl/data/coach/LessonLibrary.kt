package com.levelupirl.data.coach

import com.levelupirl.data.db.LessonEntity
import com.levelupirl.data.db.LessonProgressEntity
import com.levelupirl.data.db.LevelUpDatabase
import com.levelupirl.data.repo.TimeProvider
import com.levelupirl.domain.coach.LessonLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.abs

/** One entry of the lesson library manifest. [sha256] is null in manifests from before 1.3.0. */
data class LibraryLesson(
    val id: String,
    val title: String,
    val subStat: String,
    val summary: String,
    val file: String,
    val bytes: Int,
    val level: LessonLevel = LessonLevel.BASICS,
    val minutes: Int = 0,
    val sha256: String? = null,
)

/** Downloads text over HTTPS. Swappable in tests (and later for Drive or a CDN). */
fun interface TextFetcher {
    fun fetch(url: String): String
}

val HttpTextFetcher = TextFetcher { url ->
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        if (c.responseCode != 200) throw AiException("Download failed (${c.responseCode})")
        c.inputStream.bufferedReader().use { it.readText() }
    } finally {
        c.disconnect()
    }
}

/**
 * The lesson library lives in the app's GitHub repository (`content/lessons/`) and is
 * downloaded on demand. Library lessons not viewed for the configured number of days are removed.
 */
class LessonLibrary(
    private val db: LevelUpDatabase,
    private val baseUrl: String,
    private val cacheDir: File,
    private val fetcher: TextFetcher = HttpTextFetcher,
    private val time: TimeProvider = TimeProvider.System,
) {
    private val dao = db.lessonDao()
    private val manifestFile get() = File(cacheDir, "lesson-manifest.json")

    val saved: Flow<List<LessonEntity>> = dao.observeAll()
    val bytesUsed: Flow<Long> = dao.observeBytes()

    /** Ids of lessons whose practice tasks are all done. */
    val finished: Flow<Set<String>> = dao.observeProgress().map { all -> all.filter { it.finishedAt != null }.map { it.lessonId }.toSet() }

    /** The last downloaded index, to show something right away. Null before the first download. */
    suspend fun cachedManifest(): List<LibraryLesson>? = withContext(Dispatchers.IO) {
        runCatching { parseManifest(manifestFile.readText()) }.getOrNull()
    }

    /** The library index, downloaded again when it is older than a day; offline, the cached copy. */
    suspend fun manifest(refresh: Boolean = false): List<LibraryLesson> {
        val cached = cachedManifest()
        return withContext(Dispatchers.IO) {
            val fresh = abs(time.nowMillis() - manifestFile.lastModified()) < DAY_MS
            if (cached != null && fresh && !refresh) return@withContext cached
            try {
                val text = fetcher.fetch("$baseUrl/manifest.json")
                parseManifest(text).also { // parsed first, so a broken download never replaces a good copy
                    manifestFile.writeText(text)
                    manifestFile.setLastModified(time.nowMillis())
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                cached ?: throw e
            }
        }
    }

    /**
     * Returns a saved lesson, downloading it first if needed, and marks it as viewed. A lesson that was
     * improved since it was saved is downloaded again; offline, the saved text is still there.
     */
    suspend fun open(lesson: LibraryLesson): LessonEntity = withContext(Dispatchers.IO) {
        val now = time.nowMillis()
        val saved = dao.get(lesson.id)
        val current = when {
            saved == null -> download(lesson, null)
            isOutdated(saved, lesson) -> try {
                download(lesson, saved)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                saved
            }
            else -> saved
        }
        dao.markViewed(lesson.id, now)
        current.copy(lastViewedAt = now)
    }

    suspend fun openSaved(id: String): LessonEntity? {
        val lesson = dao.get(id) ?: return null
        dao.markViewed(id, time.nowMillis())
        return lesson
    }

    /** Downloads every new or improved library lesson, for keeping everything offline. Returns how many were fetched. */
    suspend fun downloadAll(): Int = withContext(Dispatchers.IO) {
        val have = dao.all().associateBy { it.id }
        manifest(refresh = true)
            .filter { lesson -> have[lesson.id]?.let { isOutdated(it, lesson) } ?: true }
            .onEach { download(it, have[it.id]) }.size
    }

    /** The ticked practice tasks of a lesson. */
    suspend fun doneTasks(id: String): Set<String> = dao.progress(id)?.doneTasks?.lines()?.filter { it.isNotEmpty() }?.toSet().orEmpty()

    /** Saves the ticked tasks; with all of [tasks] done, the lesson counts as finished. */
    suspend fun saveDoneTasks(id: String, tasks: List<String>, done: Set<String>) {
        val finished = tasks.isNotEmpty() && done.containsAll(tasks)
        val finishedAt = if (finished) dao.progress(id)?.finishedAt ?: time.nowMillis() else null
        dao.upsertProgress(listOf(LessonProgressEntity(id, tasks.filter { it in done }.joinToString("\n"), finishedAt)))
    }

    suspend fun saveGenerated(subStat: String, markdown: String): LessonEntity {
        val now = time.nowMillis()
        val title = markdown.lineSequence().firstOrNull { it.startsWith("# ") }?.removePrefix("# ")?.trim() ?: "Coach's lesson"
        val lesson = LessonEntity("ai-$now", title, subStat, LessonEntity.SOURCE_AI, markdown, now, now)
        dao.upsert(lesson)
        return lesson
    }

    suspend fun setPinned(id: String, pinned: Boolean) = dao.setPinned(id, pinned)

    suspend fun delete(id: String) {
        dao.delete(id)
        dao.deleteProgress(id)
    }

    /**
     * Removes unpinned library lessons not viewed for [days] days; 0 keeps everything. Lessons
     * written by the AI can't be downloaded again, so only the player removes those.
     */
    suspend fun cleanup(days: Int): Int =
        if (days <= 0) 0 else dao.deleteUnviewedSince(time.nowMillis() - days * DAY_MS)

    suspend fun deleteAllUnpinned(): Int = dao.deleteUnpinned()

    private fun isOutdated(saved: LessonEntity, lesson: LibraryLesson) =
        lesson.sha256 != null && saved.source == LessonEntity.SOURCE_LIBRARY && sha256(saved.markdown) != lesson.sha256

    /** Replaces [old], keeping its pin. */
    private suspend fun download(lesson: LibraryLesson, old: LessonEntity?): LessonEntity {
        val markdown = fetcher.fetch("$baseUrl/${lesson.file}")
        // A Wi-Fi login page also answers with 200. The checksum isn't required to match: right after an
        // update the server can still deliver the previous text, which the next opening then replaces.
        if (!markdown.startsWith("# ")) throw AiException("Download failed (not a lesson)")
        val now = time.nowMillis()
        return LessonEntity(lesson.id, lesson.title, lesson.subStat, LessonEntity.SOURCE_LIBRARY, markdown, now, now, old?.pinned ?: false)
            .also { dao.upsert(it) }
    }

    companion object {
        const val DAY_MS = 86_400_000L

        fun parseManifest(text: String): List<LibraryLesson> {
            val arr = JSONObject(text).getJSONArray("lessons")
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                LibraryLesson(
                    o.getString("id"), o.getString("title"), o.getString("subStat"), o.optString("summary"), o.getString("file"), o.optInt("bytes"),
                    LessonLevel.of(o.optInt("level", 1)), o.optInt("minutes"), o.optString("sha256").ifEmpty { null },
                )
            }
        }

        fun sha256(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
