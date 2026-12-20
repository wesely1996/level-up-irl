package com.levelupirl.domain.assessment

import kotlin.random.Random

enum class Emotion(val label: String) {
    HAPPY("Happy"), SAD("Sad"), ANGRY("Angry"), SURPRISED("Surprised"), AFRAID("Afraid"), DISGUSTED("Disgusted"),
}

/** A multiple-choice item. [points] has one entry per option. [face] is shown for emotion items. */
data class Question(
    val prompt: String,
    val options: List<String>,
    val points: List<Int>,
    val face: Emotion? = null,
) {
    init {
        require(options.size == points.size && options.size >= 2)
        require(options.toSet().size == options.size) { "duplicate options in: $prompt" }
    }

    val maxPoints: Int get() = points.max()
}

/** A self-report statement for LIKERT tests. Reverse-coded items are scored 6 − answer. */
data class Statement(val text: String, val reverse: Boolean = false)

/** Builds the questions for a test run. Uses [random] so runs differ but tests are reproducible. */
object QuestionSource {
    fun multipleChoice(testId: String, random: Random): List<Question> = when (testId) {
        "quiz_science" -> quiz(QuestionBank.science, random)
        "quiz_history" -> quiz(QuestionBank.history, random)
        "quiz_geography" -> quiz(QuestionBank.geography, random)
        "quiz_language" -> quiz(QuestionBank.language, random)
        "quiz_math" -> quiz(QuestionBank.math, random)
        "sequences" -> List(TestBattery.PUZZLE_QUESTIONS) { i -> Generators.sequence(random, i) }
        "logic_puzzles" -> List(TestBattery.PUZZLE_QUESTIONS) { i -> Generators.ordering(random, i) }
        "word_problems" -> List(TestBattery.PUZZLE_QUESTIONS) { i -> Generators.wordProblem(random, i) }
        "emotion_faces" -> emotionFaces(random)
        "empathy_scenarios" -> Scenarios.empathy.map { it.shuffled(random) }
        "regulation_scenarios" -> Scenarios.regulation.map { it.shuffled(random) }
        else -> error("$testId is not a multiple-choice test")
    }

    fun statements(testId: String): List<Statement> = when (testId) {
        "expression_self" -> SelfReport.expression
        "social_self" -> SelfReport.social
        "awareness_self" -> SelfReport.awareness
        else -> error("$testId is not a self-report test")
    }

    /** Everyday objects for the creativity test. */
    val ideaObjects = listOf("a brick", "a paperclip", "a shoe", "a newspaper", "a spoon", "a towel", "an empty bottle", "a sock")

    /** Mean of 1–5 answers, applying reverse coding. */
    fun likertScore(statements: List<Statement>, answers: List<Int>): Double {
        require(statements.size == answers.size && answers.all { it in 1..5 })
        return statements.zip(answers).map { (s, a) -> if (s.reverse) 6 - a else a }.average()
    }

    private fun quiz(bank: List<Question>, random: Random): List<Question> =
        bank.shuffled(random).take(TestBattery.QUIZ_QUESTIONS).map { it.shuffled(random) }

    private fun emotionFaces(random: Random): List<Question> {
        val faces = (Emotion.entries + Emotion.entries.shuffled(random).take(TestBattery.PUZZLE_QUESTIONS - Emotion.entries.size))
            .shuffled(random)
        return faces.map { emotion ->
            val options = (listOf(emotion) + (Emotion.entries - emotion).shuffled(random).take(3)).shuffled(random)
            Question("How does this person feel?", options.map { it.label }, options.map { if (it == emotion) 1 else 0 }, face = emotion)
        }
    }
}

/** Shuffles options while keeping their points attached. */
fun Question.shuffled(random: Random): Question {
    val order = options.indices.shuffled(random)
    return copy(options = order.map { options[it] }, points = order.map { points[it] })
}

/** Helper for authored items: the first option is the correct one. */
internal fun q(prompt: String, correct: String, vararg wrong: String) =
    Question(prompt, listOf(correct) + wrong, listOf(1) + wrong.map { 0 })
