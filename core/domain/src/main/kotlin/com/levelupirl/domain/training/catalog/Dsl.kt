package com.levelupirl.domain.training.catalog

import com.levelupirl.domain.training.CardioFormat
import com.levelupirl.domain.training.CardioKind
import com.levelupirl.domain.training.CardioStyle
import com.levelupirl.domain.training.Dose
import com.levelupirl.domain.training.DoseUnit
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Exercise
import com.levelupirl.domain.training.ExerciseTag
import com.levelupirl.domain.training.Interval
import com.levelupirl.domain.training.Muscle
import com.levelupirl.domain.training.Pattern
import com.levelupirl.domain.training.Worked

internal fun reps(range: IntRange, perSide: Boolean = false) = Dose(DoseUnit.REPS, range.first, range.last, perSide)

internal fun seconds(range: IntRange, perSide: Boolean = false) = Dose(DoseUnit.SECONDS, range.first, range.last, perSide)

internal fun work(main: Muscle, vararg helping: Muscle) = Worked(setOf(main), helping.toSet())

internal fun work(main: Set<Muscle>, vararg helping: Muscle) = Worked(main, helping.toSet())

internal fun ex(
    id: String,
    name: String,
    pattern: Pattern,
    level: Int,
    dose: Dose,
    worked: Worked,
    how: String,
    steps: List<String>,
    mistakes: List<String>,
    easier: String? = null,
    tags: Set<ExerciseTag> = emptySet(),
    needs: Set<Equipment> = emptySet(),
) = Exercise(id, name, pattern, level, dose, worked, how, steps, mistakes, easier, tags, needs)

internal fun cardio(
    id: String,
    name: String,
    kind: CardioKind,
    format: CardioFormat,
    level: Int,
    activityId: String,
    worked: Worked,
    how: String,
    steps: List<String>,
    mistakes: List<String>,
    interval: Interval? = null,
    easier: String? = null,
    tags: Set<ExerciseTag> = emptySet(),
    needs: Set<Equipment> = emptySet(),
) = Exercise(
    id, name, Pattern.CARDIO, level, Dose(DoseUnit.MINUTES, 5, 120), worked, how, steps, mistakes, easier, tags, needs,
    activityId, CardioStyle(kind, format, interval),
)
