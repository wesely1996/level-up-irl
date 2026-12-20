package com.levelupirl.domain.assessment

import com.levelupirl.domain.assessment.Norms.physical
import com.levelupirl.domain.assessment.Norms.single
import com.levelupirl.domain.stats.SubStat

/** The full assessment: one test per sub-stat. Ids are persisted, never rename them. */
object TestBattery {
    const val QUIZ_QUESTIONS = 10
    const val PUZZLE_QUESTIONS = 8

    val all: List<AssessmentTest> = listOf(
        // ---- STR
        AssessmentTest(
            "push_ups_max", "Push-up test", SubStat.UPPER_BODY, TestKind.COUNT_UNTIMED,
            "Do as many push-ups as you can with good form, without stopping to rest. " +
                "Chest close to the floor, body straight. Knee push-ups don't count.",
            unit = "reps", maxRaw = 200.0,
            norm = physical(male = 27.0 to 12.0, female = 17.0 to 10.0, age = Norms.strength),
        ),
        AssessmentTest(
            "squats_60", "Squat test", SubStat.LOWER_BODY, TestKind.COUNT_TIMED,
            "Do as many bodyweight squats as you can in 60 seconds. Thighs parallel to the floor, stand fully up each time.",
            unit = "reps", durationSeconds = 60, maxRaw = 100.0,
            norm = physical(male = 40.0 to 9.0, female = 35.0 to 9.0, age = Norms.endurance),
        ),
        AssessmentTest(
            "plank_hold", "Plank hold", SubStat.CORE, TestKind.HOLD,
            "Hold a forearm plank with a straight body for as long as you can. Start the stopwatch when you're in position, stop it when your hips drop.",
            unit = "s", maxRaw = 1200.0,
            norm = physical(male = 90.0 to 45.0, female = 75.0 to 40.0, age = Norms.endurance),
        ),
        AssessmentTest(
            "wall_sit", "Wall sit", SubStat.MUSCULAR_ENDURANCE, TestKind.HOLD,
            "Lean your back on a wall with knees bent at 90°, like sitting on an invisible chair. Hold as long as you can.",
            unit = "s", maxRaw = 1200.0,
            norm = physical(male = 60.0 to 30.0, female = 50.0 to 25.0, age = Norms.endurance),
        ),
        // ---- DEX
        AssessmentTest(
            "line_hops_30", "Line hops", SubStat.AGILITY, TestKind.COUNT_TIMED,
            "Feet together, hop sideways over a line (a rope, a tape, a floor seam) and back as fast as you can for 30 seconds. Count every crossing.",
            unit = "hops", durationSeconds = 30, maxRaw = 150.0,
            norm = physical(male = 40.0 to 10.0, female = 36.0 to 10.0, age = Norms.endurance),
        ),
        AssessmentTest(
            "jumping_jacks_60", "Jumping jacks", SubStat.CARDIO, TestKind.COUNT_TIMED,
            "Do as many full jumping jacks as you can in 60 seconds.",
            unit = "reps", durationSeconds = 60, maxRaw = 150.0,
            norm = physical(male = 50.0 to 12.0, female = 45.0 to 12.0, age = Norms.endurance),
        ),
        AssessmentTest(
            "reaction_time", "Reaction test", SubStat.REACTION, TestKind.REACTION,
            "Tap the panel as soon as it turns gold. Don't tap early! Five rounds; your average counts.",
            unit = "ms", lowerIsBetter = true, maxRaw = 2000.0,
            norm = Norms.reaction(mean = 285.0, sd = 45.0),
        ),
        AssessmentTest(
            "balance_eyes_closed", "Balance test", SubStat.BALANCE, TestKind.HOLD,
            "Stand on one leg with your eyes closed and hands on your hips. Start the stopwatch, then stop it when you touch down or open your eyes. Have a wall nearby.",
            unit = "s", maxRaw = 600.0,
            norm = physical(male = 15.0 to 10.0, female = 15.0 to 10.0, age = Norms.balance),
        ),
        // ---- INT
        quiz("quiz_science", "Science quiz", SubStat.SCIENCE),
        quiz("quiz_history", "History quiz", SubStat.HISTORY),
        quiz("quiz_geography", "Geography quiz", SubStat.GEOGRAPHY),
        quiz("quiz_language", "Language & literature quiz", SubStat.LANGUAGE),
        quiz("quiz_math", "Math quiz", SubStat.MATH),
        // ---- WIS
        AssessmentTest(
            "logic_puzzles", "Logic puzzles", SubStat.LOGIC, TestKind.MULTIPLE_CHOICE,
            "Solve $PUZZLE_QUESTIONS ordering puzzles. Read carefully: every clue matters.",
            maxRaw = PUZZLE_QUESTIONS.toDouble(), norm = single(5.0, 1.8),
        ),
        AssessmentTest(
            "sequences", "Number patterns", SubStat.PATTERN_RECOGNITION, TestKind.MULTIPLE_CHOICE,
            "Find the next number in $PUZZLE_QUESTIONS sequences.",
            maxRaw = PUZZLE_QUESTIONS.toDouble(), norm = single(4.5, 1.8),
        ),
        AssessmentTest(
            "digit_span", "Memory test", SubStat.WORKING_MEMORY, TestKind.DIGIT_SPAN,
            "Digits appear one at a time. Type them back in the same order. They get longer until you miss twice in a row.",
            unit = "digits", maxRaw = 20.0, norm = single(6.5, 1.2),
        ),
        AssessmentTest(
            "word_problems", "Problem solving", SubStat.PROBLEM_SOLVING, TestKind.MULTIPLE_CHOICE,
            "Solve $PUZZLE_QUESTIONS short word problems. Paper is allowed, calculators aren't.",
            maxRaw = PUZZLE_QUESTIONS.toDouble(), norm = single(5.0, 1.8),
        ),
        // ---- CHA
        AssessmentTest(
            "alternate_uses", "Creativity test", SubStat.CREATIVITY, TestKind.IDEAS,
            "List as many different uses for an everyday object as you can in 2 minutes. Unusual ideas are welcome; repeats don't count.",
            unit = "ideas", durationSeconds = 120, maxRaw = 100.0, norm = single(6.0, 3.0),
        ),
        likert("expression_self", "Expression check-in", SubStat.EXPRESSION),
        likert("social_self", "Social confidence check-in", SubStat.SOCIAL_CONFIDENCE),
        // ---- EQ
        likert("awareness_self", "Self-awareness check-in", SubStat.SELF_AWARENESS),
        AssessmentTest(
            "empathy_scenarios", "Empathy scenarios", SubStat.EMPATHY, TestKind.MULTIPLE_CHOICE,
            "Pick the most helpful response in each situation. There are no trick questions.",
            maxRaw = 12.0, norm = single(8.0, 2.0),
        ),
        AssessmentTest(
            "emotion_faces", "Reading faces", SubStat.EMOTION_RECOGNITION, TestKind.MULTIPLE_CHOICE,
            "Which emotion does each face show?",
            maxRaw = PUZZLE_QUESTIONS.toDouble(), norm = single(6.0, 1.3),
        ),
        AssessmentTest(
            "regulation_scenarios", "Staying calm scenarios", SubStat.SELF_REGULATION, TestKind.MULTIPLE_CHOICE,
            "Pick the response that handles each situation best.",
            maxRaw = 12.0, norm = single(8.0, 2.0),
        ),
    )

    private fun quiz(id: String, name: String, subStat: SubStat) = AssessmentTest(
        id, name, subStat, TestKind.MULTIPLE_CHOICE,
        "Answer $QUIZ_QUESTIONS questions. Take your time; there's no timer.",
        maxRaw = QUIZ_QUESTIONS.toDouble(), norm = single(5.5, 2.0),
    )

    private fun likert(id: String, name: String, subStat: SubStat) = AssessmentTest(
        id, name, subStat, TestKind.LIKERT,
        "Rate how much each statement sounds like you, from 1 (not at all) to 5 (very much). Be honest: this is for you.",
        maxRaw = 5.0, norm = single(3.3, 0.7),
    )

    private val byId = all.associateBy { it.id }

    fun find(id: String): AssessmentTest? = byId[id]

    fun forSubStat(subStat: SubStat): AssessmentTest = all.first { it.subStat == subStat }
}
