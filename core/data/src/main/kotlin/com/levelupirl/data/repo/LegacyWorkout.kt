package com.levelupirl.data.repo

import com.levelupirl.domain.training.ExerciseBook
import com.levelupirl.domain.training.PlanItem
import com.levelupirl.domain.training.Session
import com.levelupirl.domain.training.Target
import com.levelupirl.domain.training.TrainingType
import com.levelupirl.domain.training.WorkoutPlan
import com.levelupirl.domain.training.WorkoutSpec

/** Reads a workout that was running when the app was updated from a version before 2.0. */
internal object LegacyWorkout {
    /** "FOCUS|exercise,sets,amount,done;…" becomes a workout with ticks, just like it was. */
    fun decode(text: String, now: Long): Session? = runCatching {
        val (focus, items) = text.split('|')
        val done = mutableSetOf<Int>()
        val plan = items.split(';').mapIndexed { i, line ->
            val (id, sets, amount, ticked) = line.split(',')
            checkNotNull(ExerciseBook.DEFAULT.find(id))
            if (ticked == "1") done += i
            PlanItem(id, sets.toInt(), amount.toInt())
        }
        val spec = when (focus) {
            "UPPER_BODY" -> WorkoutSpec(target = Target.UPPER_BODY)
            "LOWER_BODY" -> WorkoutSpec(target = Target.LOWER_BODY)
            "CORE_ONLY" -> WorkoutSpec(target = Target.CORE)
            "BALANCE_MOBILITY" -> WorkoutSpec(TrainingType.FLEXIBILITY)
            "CARDIO_AGILITY" -> WorkoutSpec(TrainingType.BALANCE)
            else -> WorkoutSpec()
        }
        Session(WorkoutPlan(spec.title, spec, plan), now, simple = true, ticked = done)
    }.getOrNull()
}
