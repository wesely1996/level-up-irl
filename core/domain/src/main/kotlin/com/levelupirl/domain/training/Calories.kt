package com.levelupirl.domain.training

import kotlin.math.roundToInt

/** Energy an activity takes compared to sitting still, with its code in the Compendium. */
data class Met(val value: Double, val code: String)

/** What the calorie counter needs to know about the player. */
data class Body(val kg: Double, val heightCm: Double? = null, val age: Int, val male: Boolean)

/**
 * Active calories: what training burns on top of resting.
 *
 * MET values are unchanged from the 2024 Adult Compendium of Physical Activities (Herrmann SD et al., J Sport
 * Health Sci 2024;13(1):6-12, https://pacompendium.com). They are averages for adults, so results are estimates.
 */
object Calories {
    private const val HOURS_PER_DAY = 24

    /** Resting energy in kcal per hour: Harris-Benedict, or 1 kcal per kg without a height. */
    fun restingPerHour(body: Body): Double {
        val cm = body.heightCm ?: return body.kg
        val perDay = if (body.male) {
            66.4730 + 5.0033 * cm + 13.7516 * body.kg - 6.7550 * body.age
        } else {
            655.0955 + 1.8496 * cm + 9.5634 * body.kg - 4.6756 * body.age
        }
        return perDay / HOURS_PER_DAY
    }

    fun active(met: Met, body: Body, seconds: Int): Double =
        ((met.value * body.kg - restingPerHour(body)) * seconds / 3_600.0).coerceAtLeast(0.0)

    /** Rounded to 5, because more digits would look more exact than they are. */
    fun round(kcal: Double): Int = (kcal / 5).roundToInt() * 5

    fun of(plan: WorkoutPlan, body: Body, seconds: Int, book: ExerciseBook, meters: Double? = null): Double {
        val cardio = plan.items.firstNotNullOfOrNull { book.find(it.exerciseId)?.cardio }
        return active(met(plan.spec, cardio, meters, seconds), body, seconds)
    }

    fun met(spec: WorkoutSpec, cardio: CardioStyle? = null, meters: Double? = null, seconds: Int = 0): Met = when (spec.type) {
        TrainingType.STRENGTH -> spec.intensity.pick(Met(3.5, "02054"), Met(3.5, "02054"), Met(6.0, "02050"))
        TrainingType.CALISTHENICS -> spec.intensity.pick(Met(2.8, "02024"), Met(3.8, "02022"), Met(6.5, "02057"))
        TrainingType.HIIT -> spec.intensity.pick(Met(3.5, "02034"), Met(7.0, "02210"), Met(11.0, "02214"))
        TrainingType.FLEXIBILITY -> when (spec.flex) {
            FlexStyle.YOGA -> spec.intensity.pick(Met(2.3, "02150"), Met(2.7, "02185"), Met(4.0, "02160"))
            else -> MILD_STRETCHING
        }
        // The Compendium has no balance training; jumps and footwork are light to moderate circuits.
        TrainingType.BALANCE -> if (spec.balance == BalanceKind.BALANCE) MILD_STRETCHING else spec.intensity.pick(Met(3.5, "02034"), Met(3.5, "02034"), Met(5.0, "02035"))
        TrainingType.CARDIO -> cardio(cardio?.kind ?: spec.cardio, cardio?.format ?: spec.format, spec.intensity, meters, seconds)
    }

    private fun cardio(kind: CardioKind, format: CardioFormat, intensity: Intensity, meters: Double?, seconds: Int): Met {
        val mph = if (meters != null && meters >= 100 && seconds >= 60) meters / 1_609.344 / (seconds / 3_600.0) else null
        if (mph != null && format != CardioFormat.HILLS) {
            when (kind) {
                CardioKind.WALK -> return nearest(WALKING, mph)
                CardioKind.RUN -> return if (mph < RUNNING.first().first - 0.5) nearest(WALKING, mph) else nearest(RUNNING, mph)
                CardioKind.TREADMILL -> return if (mph < 4.0) nearest(TREADMILL_WALKING, mph) else nearest(RUNNING, mph)
                CardioKind.RIDE -> return nearest(CYCLING, mph)
                else -> Unit
            }
        }
        return when (kind) {
            CardioKind.WALK -> when (format) {
                CardioFormat.HILLS -> intensity.pick(Met(5.3, "17034"), Met(7.0, "17035"), Met(8.8, "17036"))
                else -> intensity.pick(Met(3.5, "17160"), Met(4.8, "17200"), Met(5.5, "17220"))
            }
            CardioKind.RUN -> when (format) {
                CardioFormat.INTERVALS -> intensity.pick(Met(6.0, "12010"), Met(6.0, "12010"), Met(8.0, "12150"))
                CardioFormat.HILLS -> Met(10.3, "12255")
                CardioFormat.STEADY -> intensity.pick(Met(7.5, "12020"), Met(8.0, "12150"), Met(10.5, "12145"))
            }
            CardioKind.RIDE -> intensity.pick(Met(4.3, "01015"), Met(7.0, "01016"), Met(9.0, "01017"))
            CardioKind.TREADMILL -> when (format) {
                CardioFormat.HILLS -> intensity.pick(Met(5.3, "17034"), Met(7.0, "17035"), Met(7.0, "17035"))
                CardioFormat.INTERVALS -> intensity.pick(Met(6.0, "12010"), Met(7.5, "12020"), Met(9.3, "12050"))
                CardioFormat.STEADY -> intensity.pick(Met(3.8, "17355"), Met(7.5, "12020"), Met(9.3, "12050"))
            }
            CardioKind.BIKE -> if (format == CardioFormat.INTERVALS && intensity == Intensity.HARD) Met(8.8, "01305") else intensity.pick(Met(4.0, "01214"), Met(6.0, "01220"), Met(8.0, "01228"))
            CardioKind.ROWER -> intensity.pick(Met(5.0, "02071"), Met(5.0, "02071"), Met(7.3, "02070"))
            CardioKind.ELLIPTICAL -> intensity.pick(Met(5.0, "02048"), Met(5.0, "02048"), Met(9.0, "02049"))
            CardioKind.STAIRS -> intensity.pick(Met(4.5, "17133"), Met(6.8, "17131"), Met(9.3, "17134"))
            CardioKind.ROPE -> intensity.pick(Met(8.3, "15552"), Met(11.8, "15551"), Met(12.3, "15550"))
            CardioKind.STEP -> intensity.pick(Met(3.5, "02034"), Met(5.0, "02035"), Met(7.5, "02040"))
            CardioKind.BOXING -> intensity.pick(Met(5.8, "15110"), Met(7.0, "15113"), Met(8.5, "15115"))
            CardioKind.AT_HOME -> intensity.pick(Met(3.5, "02034"), Met(5.0, "02035"), Met(5.0, "02035"))
            CardioKind.SWIM -> intensity.pick(Met(5.8, "18292"), Met(8.0, "18290"), Met(9.8, "18230"))
        }
    }

    /** For activities logged by hand in the Log tab; null for everything that isn't physical or is counted in repetitions. */
    fun forActivity(activityId: String, sport: Sport? = null, intensity: Intensity = Intensity.MODERATE): Met? = when (activityId) {
        "strength_workout" -> Met(3.5, "02054")
        "plank" -> Met(2.8, "02024")
        "running" -> Met(7.5, "12020")
        "walking" -> Met(3.5, "17160")
        "cycling" -> Met(7.0, "01014")
        "swimming" -> Met(6.0, "18310")
        "rowing" -> Met(5.0, "02071")
        "yoga" -> Met(2.3, "02175")
        "sports" -> sport?.met(intensity)
        else -> null
    }

    private fun nearest(table: List<Pair<Double, Met>>, mph: Double): Met = table.minBy { kotlin.math.abs(it.first - mph) }.second

    internal fun <T> Intensity.pick(light: T, moderate: T, hard: T): T = when (this) {
        Intensity.LIGHT -> light
        Intensity.MODERATE -> moderate
        Intensity.HARD -> hard
    }

    private val MILD_STRETCHING = Met(2.3, "02101")

    // The middle of each listed speed range, in miles per hour as the Compendium has it.
    private val WALKING = listOf(
        1.5 to Met(2.3, "17151"), 2.2 to Met(2.8, "17152"), 2.5 to Met(3.0, "17170"), 3.1 to Met(3.8, "17190"),
        3.7 to Met(4.8, "17200"), 4.2 to Met(5.5, "17220"), 4.7 to Met(7.0, "17230"), 5.25 to Met(8.5, "17231"),
    )
    private val TREADMILL_WALKING = listOf(
        0.8 to Met(2.1, "17340"), 1.0 to Met(2.3, "17343"), 1.55 to Met(2.8, "17346"), 2.2 to Met(3.0, "17349"),
        2.7 to Met(3.5, "17352"), 3.2 to Met(3.8, "17355"), 3.7 to Met(4.8, "17358"),
    )
    private val RUNNING = listOf(
        4.1 to Met(6.5, "12028"), 4.55 to Met(7.8, "12029"), 5.1 to Met(8.5, "12030"), 5.65 to Met(9.0, "12045"),
        6.15 to Met(9.3, "12050"), 6.7 to Met(10.5, "12060"), 7.0 to Met(11.0, "12070"), 7.5 to Met(11.8, "12080"),
        8.0 to Met(12.0, "12090"), 8.6 to Met(12.5, "12100"), 9.0 to Met(13.0, "12110"), 9.45 to Met(14.8, "12115"),
        10.0 to Met(14.8, "12120"), 11.0 to Met(16.8, "12130"), 12.0 to Met(18.5, "12132"),
    )
    private val CYCLING = listOf(
        5.5 to Met(3.5, "01018"), 9.4 to Met(5.8, "01019"), 11.0 to Met(6.8, "01020"), 13.0 to Met(8.0, "01030"),
        15.0 to Met(10.0, "01040"), 17.5 to Met(12.0, "01050"), 21.0 to Met(16.8, "01060"),
    )
}

/** Sports for the Log tab. They are logged as the activity "sports"; names are persisted, never rename them. */
enum class Sport(val label: String, private val light: Met, private val moderate: Met = light, private val hard: Met = moderate) {
    FOOTBALL("Football (soccer)", Met(3.5, "15615"), Met(7.0, "15610"), Met(9.5, "15605")),
    BASKETBALL("Basketball", Met(5.0, "15070"), Met(7.5, "15055"), Met(8.0, "15040")),
    VOLLEYBALL("Volleyball", Met(3.0, "15720"), Met(4.0, "15710"), Met(6.0, "15711")),
    BEACH_VOLLEYBALL("Beach volleyball", Met(8.0, "15725")),
    HANDBALL("Handball", Met(8.0, "15330"), Met(8.0, "15330"), Met(12.0, "15320")),
    TENNIS("Tennis", Met(5.0, "15695"), Met(6.8, "15675"), Met(8.0, "15676")),
    TABLE_TENNIS("Table tennis", Met(4.0, "15660")),
    BADMINTON("Badminton", Met(5.5, "15030"), Met(7.0, "15020"), Met(9.0, "15025")),
    SQUASH("Squash", Met(7.3, "15652"), Met(7.3, "15652"), Met(12.0, "15650")),
    AMERICAN_FOOTBALL("American football", Met(4.0, "15232"), Met(8.0, "15230"), Met(8.0, "15210")),
    RUGBY("Rugby", Met(6.3, "15562"), Met(6.3, "15562"), Met(8.3, "15560")),
    BASEBALL("Baseball or softball", Met(4.0, "15625"), Met(5.0, "15620")),
    CRICKET("Cricket", Met(4.8, "15150")),
    FIELD_HOCKEY("Field hockey", Met(7.8, "15350")),
    ICE_HOCKEY("Ice hockey", Met(8.0, "15360"), Met(8.0, "15360"), Met(10.0, "15362")),
    GOLF("Golf", Met(4.3, "15265"), Met(4.5, "15255")),
    ULTIMATE("Frisbee", Met(3.0, "15240"), Met(3.0, "15240"), Met(8.0, "15250")),
    CLIMBING("Climbing", Met(5.8, "15537"), Met(7.3, "15535"), Met(8.8, "15534")),
    MARTIAL_ARTS("Martial arts", Met(5.3, "15425"), Met(5.3, "15425"), Met(10.3, "15430")),
    BOXING("Boxing", Met(5.8, "15110"), Met(7.8, "15120"), Met(9.3, "15125")),
    TAI_CHI("Tai chi", Met(3.3, "15670")),
    GYMNASTICS("Gymnastics", Met(3.8, "15300")),
    DANCING("Dancing", Met(3.0, "03040"), Met(5.0, "03033"), Met(9.8, "03031")),
    HIKING("Hiking", Met(3.8, "17081"), Met(5.3, "17082"), Met(7.8, "17012")),
    SKATING("Inline skating", Met(7.0, "15590"), Met(7.5, "15591"), Met(9.8, "15592")),
    ICE_SKATING("Ice skating", Met(5.5, "19020"), Met(7.0, "19030"), Met(9.0, "19040")),
    SKATEBOARDING("Skateboarding", Met(5.0, "15580"), Met(5.0, "15580"), Met(6.0, "15582")),
    SKIING("Skiing or snowboarding", Met(4.3, "19150"), Met(6.3, "19160"), Met(8.0, "19170")),
    CROSS_COUNTRY("Cross-country skiing", Met(6.8, "19080"), Met(8.5, "19090"), Met(11.3, "19100")),
    RIDING("Horse riding", Met(3.8, "15400"), Met(5.5, "15370"), Met(7.3, "15395")),
    WATER_AEROBICS("Water aerobics", Met(5.5, "18355"), Met(5.5, "18355"), Met(7.5, "18358")),
    BOWLING("Bowling", Met(3.8, "15092")),
    OTHER("Something else", Met(3.5, "02034"), Met(5.0, "02035"), Met(7.5, "02040")),
    ;

    fun met(intensity: Intensity): Met = when (intensity) {
        Intensity.LIGHT -> light
        Intensity.MODERATE -> moderate
        Intensity.HARD -> hard
    }
}
