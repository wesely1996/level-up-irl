package com.levelupirl.domain.coach

/** One displayable part of a lesson. */
sealed interface LessonBlock {
    data class Title(val text: String) : LessonBlock
    data class Heading(val text: String) : LessonBlock
    data class Paragraph(val text: String) : LessonBlock

    /** A list item; [marker] is "•" or "1.". */
    data class Item(val marker: String, val text: String) : LessonBlock

    /** A practice task the reader can tick. */
    data class Task(val text: String) : LessonBlock

    /** A highlighted remark, such as a tip or a safety note. */
    data class Note(val label: String, val text: String) : LessonBlock

    /** A self-check question; the answer stays hidden until asked for. */
    data class Question(val question: String, val answer: String) : LessonBlock
}

/**
 * Reads the small part of Markdown that lessons use. Everything beyond plain Markdown (notes and
 * questions) also reads fine as ordinary text in app versions that don't know about it.
 */
object LessonText {
    private val numbered = Regex("""^(\d+\.)\s+(.*)$""")
    private val note = Regex("""^\*\*(Tip|Safety):\*\*\s*(.*)$""")
    private const val QUESTION = "**Q:** "
    private const val ANSWER = "**A:** "

    fun parse(markdown: String): List<LessonBlock> {
        val blocks = mutableListOf<LessonBlock>()
        var question: String? = null
        fun flushQuestion() { question?.let { blocks += LessonBlock.Item("•", it) }; question = null }
        markdown.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            val item = if (line.startsWith("- ") || line.startsWith("* ")) line.drop(2).trim() else null
            val q = question
            if (q != null && item?.startsWith(ANSWER) == true) {
                blocks += LessonBlock.Question(q, item.removePrefix(ANSWER))
                question = null
                return@forEach
            }
            flushQuestion()
            val number = numbered.find(line)
            val remark = note.find(line)
            when {
                line.startsWith("# ") -> blocks += LessonBlock.Title(line.drop(2).trim())
                line.startsWith("#") -> blocks += LessonBlock.Heading(line.trimStart('#').trim())
                item != null && (item.startsWith("[ ] ") || item.startsWith("[x] ")) -> blocks += LessonBlock.Task(item.drop(4))
                item?.startsWith(QUESTION) == true -> question = item.removePrefix(QUESTION)
                item != null -> blocks += LessonBlock.Item("•", item)
                number != null -> blocks += LessonBlock.Item(number.groupValues[1], number.groupValues[2])
                remark != null -> blocks += LessonBlock.Note(remark.groupValues[1], remark.groupValues[2])
                else -> blocks += LessonBlock.Paragraph(line)
            }
        }
        flushQuestion()
        return blocks
    }

    fun tasks(markdown: String): List<String> = parse(markdown).filterIsInstance<LessonBlock.Task>().map { it.text }

    /** Reading time at an easy pace. */
    fun minutes(markdown: String): Int = (markdown.split(Regex("\\s+")).size / WORDS_PER_MINUTE).coerceAtLeast(1)

    private const val WORDS_PER_MINUTE = 150
}
