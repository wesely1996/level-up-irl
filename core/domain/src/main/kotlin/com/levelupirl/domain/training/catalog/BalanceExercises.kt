package com.levelupirl.domain.training.catalog

import com.levelupirl.domain.training.Equipment.*
import com.levelupirl.domain.training.Exercise
import com.levelupirl.domain.training.ExerciseTag.*
import com.levelupirl.domain.training.Muscle.*
import com.levelupirl.domain.training.Pattern

/** Balance. Ids are persisted: never rename one. */
internal val balanceExercises: List<Exercise> = listOf(
    ex(
        "heel_toe_walk", "Heel-to-toe walk", Pattern.BALANCE, 1, seconds(20..40), work(CALVES, GLUTES),
        "Walk on a line, heel touching toe. Turn around slowly.",
        steps = listOf(
            "Stand on a line on the floor.",
            "Put your heel right in front of your other toes.",
            "Walk along the line and look ahead.",
            "Turn around slowly.",
        ),
        mistakes = listOf("Looking down all the time.", "Rushing."),
        tags = setOf(LOW_IMPACT),
    ),
    ex(
        "one_leg_stand", "One-leg stand", Pattern.BALANCE, 1, seconds(20..40, perSide = true), work(setOf(GLUTES, CALVES), ABS),
        "Soft knee, eyes on one fixed point. Keep a wall within reach.",
        steps = listOf(
            "Stand near a wall.",
            "Lift one foot and keep your knee soft.",
            "Look at one fixed point.",
            "Breathe calmly and switch sides.",
        ),
        mistakes = listOf("A locked knee.", "Hips tilting to one side."),
        tags = setOf(LOW_IMPACT),
    ),
    ex(
        "standing_leg_lift", "Standing leg lifts", Pattern.BALANCE, 1, reps(8..12, perSide = true), work(GLUTES, CALVES),
        "Stand on one leg and lift the other to the side, slowly and without leaning.",
        steps = listOf(
            "Stand on one leg near a wall.",
            "Lift the other leg to the side.",
            "Hold for a second without leaning.",
            "Lower it slowly.",
        ),
        mistakes = listOf("Leaning away.", "Swinging the leg."),
        tags = setOf(LOW_IMPACT),
    ),
    ex(
        "tandem_stand", "Heel-to-toe stand", Pattern.BALANCE, 1, seconds(20..45), work(CALVES, GLUTES, ABS),
        "Stand with one foot right in front of the other.",
        steps = listOf(
            "Stand near a wall.",
            "Put one foot right in front of the other, heel to toe.",
            "Look ahead and breathe.",
            "Switch feet halfway.",
        ),
        mistakes = listOf("Holding your breath.", "Stiff knees."),
        tags = setOf(LOW_IMPACT),
    ),
    ex(
        "one_leg_head_turns", "One-leg stand with head turns", Pattern.BALANCE, 2, seconds(20..40, perSide = true), work(setOf(GLUTES, CALVES), ABS),
        "Look slowly left and right while you balance.",
        steps = listOf(
            "Stand on one leg near a wall.",
            "Look slowly to the left.",
            "Look slowly to the right.",
            "Switch legs after the set.",
        ),
        mistakes = listOf("Turning too fast.", "A locked knee."),
        easier = "one_leg_stand", tags = setOf(LOW_IMPACT),
    ),
    ex(
        "one_leg_reach", "One-leg reaches", Pattern.BALANCE, 2, reps(6..10, perSide = true), work(setOf(GLUTES, FRONT_THIGHS), CALVES),
        "Stand on one leg and tap the floor in front, beside and behind you with the other.",
        steps = listOf(
            "Stand on one leg with a soft knee.",
            "Tap the floor in front of you with the other foot.",
            "Tap beside you, then behind you.",
            "Come back to the middle each time.",
        ),
        mistakes = listOf("Putting weight on the tapping foot.", "The knee moving inward."),
        easier = "one_leg_stand", tags = setOf(LOW_IMPACT),
    ),
    ex(
        "one_leg_catch", "One-leg ball catch", Pattern.BALANCE, 2, seconds(20..40, perSide = true), work(setOf(GLUTES, CALVES), ABS),
        "Stand on one leg and throw a ball against a wall or into the air.",
        steps = listOf(
            "Stand on one leg near a wall with a small ball.",
            "Throw it up or at the wall.",
            "Catch it without putting your foot down.",
            "Switch legs after the set.",
        ),
        mistakes = listOf("Throwing too hard at first.", "A locked knee."),
        easier = "one_leg_head_turns", tags = setOf(REACTION),
    ),
    ex(
        "one_leg_eyes_closed", "One-leg stand, eyes closed", Pattern.BALANCE, 3, seconds(10..30, perSide = true), work(setOf(GLUTES, CALVES), ABS),
        "Stand in a corner so you can catch yourself.",
        steps = listOf(
            "Stand in a corner, so you can catch yourself.",
            "Lift one foot and find your balance.",
            "Close your eyes and breathe.",
            "Switch legs after the set.",
        ),
        mistakes = listOf("Doing it in the middle of a room.", "Holding your breath."),
        easier = "one_leg_head_turns",
    ),
    ex(
        "airplane", "Airplane", Pattern.BALANCE, 3, reps(3..8, perSide = true), work(setOf(GLUTES, BACK_THIGHS), ABS),
        "Tip forward on one leg and turn your hips open and closed.",
        steps = listOf(
            "Stand on one leg and tip forward, arms out like wings.",
            "Keep your back flat.",
            "Turn your hips and chest open slowly.",
            "Turn them back to the floor.",
        ),
        mistakes = listOf("Rounding your back.", "Rushing the turn."),
        easier = "one_leg_reach",
    ),
    ex(
        "ball_sit_march", "Ball marches", Pattern.BALANCE, 1, reps(8..12, perSide = true), work(ABS, FRONT_THIGHS, GLUTES),
        "Sit tall on the ball and lift one foot at a time.",
        steps = listOf(
            "Sit tall in the middle of the ball.",
            "Tighten your belly.",
            "Lift one foot a little and hold for a second.",
            "Switch feet.",
        ),
        mistakes = listOf("Slouching.", "A ball without enough air."),
        tags = setOf(LOW_IMPACT), needs = setOf(STABILITY_BALL),
    ),
)
