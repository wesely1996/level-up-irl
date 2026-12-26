package com.levelupirl.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.levelupirl.domain.training.Plates
import com.levelupirl.domain.training.Units
import com.levelupirl.domain.training.WorkoutSpec
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.Json
import java.util.Locale

/** Player preferences. Small and synchronous, so plain SharedPreferences is enough. */
data class Settings(
    /** Master switch for all notifications. */
    val notificationsOn: Boolean = true,
    /** Epoch day until which notifications are paused (inclusive), or null. */
    val pausedUntilDay: Long? = null,
    val habitReminders: Boolean = true,
    val habitReminderHour: Int = 19,
    val decayWarnings: Boolean = true,
    val goalPrompts: Boolean = true,
    /** Days a downloaded lesson is kept after its last view; 0 = keep forever. */
    val lessonCleanupDays: Int = 7,
    val soundEffects: Boolean = true,
    /** Bring-your-own-key AI provider name (AiProvider), or null when off. The key itself is in ApiKeyStore. */
    val aiProvider: String? = null,
    /** Model id for the AI provider; blank = the provider's default. */
    val aiModel: String = "",
    val units: Units = Units.METRIC,
    /** Null until the player decides: then adults see calories and players under 18 don't. */
    val showCalories: Boolean? = null,
    /** The workout player reads out exercises and intervals. */
    val spokenCues: Boolean = false,
    /** Workouts as a list with ticks, without timers. */
    val simpleWorkouts: Boolean = false,
    /** Smallest step for weights, or null for the usual ones. */
    val weightStepKg: Double? = null,
    val barKg: Double = Plates.BAR_KG,
    /** Routes show where the player lives, so backups leave them out unless wanted. */
    val routesInBackup: Boolean = false,
) {
    /** Smallest step for weights, or null for the usual ones: 2.5 kg, and 5 kg for the legs. */
    val stepKg: Double? get() = weightStepKg ?: if (units == Units.IMPERIAL) units.toKg(5.0) else null

    /** Other units come with their own usual bar and weights. */
    fun withUnits(new: Units): Settings = if (new == units) this else copy(units = new, barKg = usualBar(new), weightStepKg = null)

    fun notificationsActive(today: Long): Boolean = notificationsOn && (pausedUntilDay == null || today > pausedUntilDay)
}

private fun usualBar(units: Units): Double = if (units == Units.METRIC) Plates.BAR_KG else units.toKg(Plates.BAR_LB)

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun current(): Settings = Settings(
        notificationsOn = prefs.getBoolean(NOTIFICATIONS_ON, true),
        pausedUntilDay = prefs.getLong(PAUSED_UNTIL, -1).takeIf { it >= 0 },
        habitReminders = prefs.getBoolean(HABIT_REMINDERS, true),
        habitReminderHour = prefs.getInt(HABIT_HOUR, 19),
        decayWarnings = prefs.getBoolean(DECAY_WARNINGS, true),
        goalPrompts = prefs.getBoolean(GOAL_PROMPTS, true),
        lessonCleanupDays = prefs.getInt(LESSON_CLEANUP_DAYS, 7),
        soundEffects = prefs.getBoolean(SOUND_EFFECTS, true),
        aiProvider = prefs.getString(AI_PROVIDER, null),
        aiModel = prefs.getString(AI_MODEL, "") ?: "",
        units = Units.entries.firstOrNull { it.name == prefs.getString(UNITS, null) } ?: Units.forCountry(Locale.getDefault().country),
        showCalories = if (prefs.contains(SHOW_CALORIES)) prefs.getBoolean(SHOW_CALORIES, true) else null,
        spokenCues = prefs.getBoolean(SPOKEN_CUES, false),
        simpleWorkouts = prefs.getBoolean(SIMPLE_WORKOUTS, false),
        weightStepKg = prefs.getFloat(WEIGHT_STEP, 0f).takeIf { it > 0 }?.toDouble(),
        routesInBackup = prefs.getBoolean(ROUTES_IN_BACKUP, false),
    ).let { it.copy(barKg = if (prefs.contains(BAR)) prefs.getFloat(BAR, 0f).toDouble() else usualBar(it.units)) }

    val settings: Flow<Settings> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(current()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(current())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun update(transform: (Settings) -> Settings) {
        val s = transform(current())
        prefs.edit()
            .putBoolean(NOTIFICATIONS_ON, s.notificationsOn)
            .putLong(PAUSED_UNTIL, s.pausedUntilDay ?: -1)
            .putBoolean(HABIT_REMINDERS, s.habitReminders)
            .putInt(HABIT_HOUR, s.habitReminderHour.coerceIn(0, 23))
            .putBoolean(DECAY_WARNINGS, s.decayWarnings)
            .putBoolean(GOAL_PROMPTS, s.goalPrompts)
            .putInt(LESSON_CLEANUP_DAYS, s.lessonCleanupDays.coerceAtLeast(0))
            .putBoolean(SOUND_EFFECTS, s.soundEffects)
            .putString(AI_PROVIDER, s.aiProvider)
            .putString(AI_MODEL, s.aiModel.trim())
            .putString(UNITS, s.units.name)
            .apply { s.showCalories?.let { putBoolean(SHOW_CALORIES, it) } ?: remove(SHOW_CALORIES) }
            .putBoolean(SPOKEN_CUES, s.spokenCues)
            .putBoolean(SIMPLE_WORKOUTS, s.simpleWorkouts)
            .putFloat(WEIGHT_STEP, s.weightStepKg?.toFloat() ?: 0f)
            .putFloat(BAR, s.barKg.toFloat())
            .putBoolean(ROUTES_IN_BACKUP, s.routesInBackup)
            .apply()
    }

    /** One-shot markers, e.g. "habit reminder sent on day X". */
    fun lastSentDay(kind: String): Long = prefs.getLong("sent_$kind", -1)
    fun markSent(kind: String, day: Long) = prefs.edit().putLong("sent_$kind", day).apply()

    fun flag(name: String): Boolean = prefs.getBoolean("flag_$name", false)
    fun setFlag(name: String) = prefs.edit().putBoolean("flag_$name", true).apply()

    /** The highest level the player was congratulated on; 0 = none yet. */
    var seenLevel: Int
        get() = prefs.getInt(SEEN_LEVEL, 0)
        set(value) = prefs.edit().putInt(SEEN_LEVEL, value).apply()

    /** The choices for the last new workout. */
    var workoutSpec: WorkoutSpec?
        get() = prefs.getString(WORKOUT_SPEC, null)?.let { runCatching { json.decodeFromString(WorkoutSpec.serializer(), it) }.getOrNull() }
        set(value) = prefs.edit().putString(WORKOUT_SPEC, value?.let { json.encodeToString(WorkoutSpec.serializer(), it) }).apply()

    // Before version 2.0, equipment and the running workout were settings. They are in the database now.
    internal fun oldEquipment(): Set<String> = prefs.getStringSet(EQUIPMENT, null).orEmpty()
    internal fun oldWorkout(): String? = prefs.getString(WORKOUT, null)
    internal fun forgetOldTraining() = prefs.edit().remove(EQUIPMENT).remove(WORKOUT).apply()

    private val json = Json { ignoreUnknownKeys = true }

    private companion object {
        const val NOTIFICATIONS_ON = "notifications_on"
        const val PAUSED_UNTIL = "paused_until"
        const val HABIT_REMINDERS = "habit_reminders"
        const val HABIT_HOUR = "habit_hour"
        const val DECAY_WARNINGS = "decay_warnings"
        const val GOAL_PROMPTS = "goal_prompts"
        const val LESSON_CLEANUP_DAYS = "lesson_cleanup_days"
        const val SOUND_EFFECTS = "sound_effects"
        const val AI_PROVIDER = "ai_provider"
        const val AI_MODEL = "ai_model"
        const val EQUIPMENT = "equipment"
        const val WORKOUT = "workout"
        const val WORKOUT_SPEC = "workout_spec"
        const val UNITS = "units"
        const val SHOW_CALORIES = "show_calories"
        const val SPOKEN_CUES = "spoken_cues"
        const val SIMPLE_WORKOUTS = "simple_workouts"
        const val WEIGHT_STEP = "weight_step"
        const val BAR = "bar_kg"
        const val ROUTES_IN_BACKUP = "routes_in_backup"
        const val SEEN_LEVEL = "int_seen_level"
    }
}
