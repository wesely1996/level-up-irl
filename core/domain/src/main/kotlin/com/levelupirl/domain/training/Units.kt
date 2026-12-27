package com.levelupirl.domain.training

import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

/** How weights and distances are shown. Everything is saved in kilograms and meters. */
enum class Units(val label: String, val weight: String, val far: String, private val kgPerUnit: Double, private val metersPerUnit: Double) {
    METRIC("kg, cm, km", "kg", "km", 1.0, 1_000.0),
    IMPERIAL("lb, ft, mi", "lb", "mi", 0.45359237, 1_609.344),
    ;

    fun fromKg(kg: Double): Double = kg / kgPerUnit

    fun toKg(value: Double): Double = value * kgPerUnit

    fun fromMeters(meters: Double): Double = meters / metersPerUnit

    fun toMeters(value: Double): Double = value * metersPerUnit

    /** "62.5 kg" */
    fun weight(kg: Double): String = "${number(fromKg(kg))} $weight"

    /** "5.02 km" */
    fun distance(meters: Double): String {
        val value = fromMeters(meters)
        return (if (value < 10) String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.') else number(value)) + " $far"
    }

    /** Minutes per kilometer or mile, "5:30 /km". */
    fun pace(meters: Double, seconds: Int): String? {
        if (meters < 100 || seconds <= 0) return null
        val perUnit = (seconds / fromMeters(meters)).roundToInt()
        return "${perUnit / 60}:${(perUnit % 60).toString().padStart(2, '0')} /$far"
    }

    fun speed(meters: Double, seconds: Int): String? {
        if (meters < 100 || seconds <= 0) return null
        return "${number(fromMeters(meters) / seconds * 3_600)} $far/h"
    }

    fun height(cm: Double): String {
        if (this == METRIC) return "${cm.roundToInt()} cm"
        val inches = (cm / CM_PER_INCH).roundToInt()
        return "${inches / 12} ft ${inches % 12} in"
    }

    companion object {
        const val CM_PER_INCH = 2.54

        /** Countries that lift in pounds and run in miles. */
        fun forCountry(country: String): Units = if (country.uppercase() in setOf("US", "LR", "MM")) IMPERIAL else METRIC

        /** At most one decimal, none when it's a whole number. */
        fun number(value: Double): String {
            val rounded = floor(value * 10 + 0.5) / 10
            return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else String.format(Locale.US, "%.1f", rounded)
        }

        /** Understands "72,5" and "72.5". */
        fun parse(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

        fun clock(seconds: Int): String {
            val s = seconds.coerceAtLeast(0)
            val tail = "${(s % 60).toString().padStart(2, '0')}"
            return if (s >= 3_600) "${s / 3_600}:${(s / 60 % 60).toString().padStart(2, '0')}:$tail" else "${s / 60}:$tail"
        }
    }
}

/** Weight and height the app accepts. */
object BodyLimits {
    val KG = 25.0..300.0
    val CM = 100.0..250.0
}
