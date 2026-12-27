package com.levelupirl.app.training

import com.levelupirl.domain.training.DoneSet
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Exercise

/** Weight and repetitions as they are filled in before the player changes them. */
data class SetInput(val weightKg: Double?, val reps: Int) {
    fun toSet(r: RunningWorkout): DoneSet? {
        val step = r.step ?: return null
        return DoneSet(step.exerciseId ?: return null, step.item, reps = reps, weightKg = weightKg?.takeIf { it > 0 })
    }

    companion object {
        /** From the last set of the same exercise, or else from the plan. */
        fun of(r: RunningWorkout, barKg: Double = 20.0): SetInput {
            val exercise = r.exercise
            val item = r.step?.let { r.plan.items.getOrNull(it.item) }
            val last = r.session.done.lastOrNull { it.item == r.step?.item && !it.warmUp && it.exerciseId == exercise?.id }
            val weight = if (exercise?.hasWeight == true) last?.weightKg ?: item?.weightKg ?: start(exercise, barKg) else null
            return SetInput(weight, last?.reps ?: item?.amount ?: 10)
        }

        /** Something light, before the first try. */
        private fun start(exercise: Exercise, barKg: Double) = when {
            Equipment.BARBELL in exercise.needs -> barKg
            Equipment.MACHINES in exercise.needs || Equipment.CABLES in exercise.needs -> 10.0
            else -> 5.0
        }
    }
}
