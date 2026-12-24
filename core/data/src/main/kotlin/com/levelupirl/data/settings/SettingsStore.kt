package com.levelupirl.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.levelupirl.domain.training.Equipment
import com.levelupirl.domain.training.Workout
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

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
    /** What the player can train with, picked in the equipment room. */
    val equipment: Set<Equipment> = emptySet(),
) {
    fun notificationsActive(today: Long): Boolean = notificationsOn && (pausedUntilDay == null || today > pausedUntilDay)
}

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
        equipment = Equipment.parse(prefs.getStringSet(EQUIPMENT, null).orEmpty()),
    )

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
            .putStringSet(EQUIPMENT, s.equipment.map { it.name }.toSet())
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

    /** The workout in progress, or null. */
    var workout: Workout?
        get() = prefs.getString(WORKOUT, null)?.let { Workout.decode(it) }
        set(value) = prefs.edit().putString(WORKOUT, value?.encode()).apply()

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
        const val SEEN_LEVEL = "int_seen_level"
    }
}
