package com.levelupirl.app.training

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.levelupirl.app.sound.Sfx
import com.levelupirl.app.sound.Sound
import com.levelupirl.data.settings.SettingsStore
import java.util.Locale

/** What the player hears and feels during a workout. */
interface Cues {
    fun play(sound: Sound, vibrate: Boolean = false)
    fun say(text: String)

    /** The workout is over, so the voice isn't needed any more. */
    fun release()
}

/** Sounds, vibration and the phone's own voice, as chosen in the settings. */
class PhoneCues(private val context: Context, private val settings: SettingsStore) : Cues {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** Makes music quieter while the voice speaks. */
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes).build()
    private var voice: TextToSpeech? = null
    private var ready = false
    private var waiting: String? = null

    override fun play(sound: Sound, vibrate: Boolean) {
        if (settings.current().soundEffects) Sfx.play(sound)
        if (vibrate) {
            runCatching { context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(350, VibrationEffect.DEFAULT_AMPLITUDE)) }
        }
    }

    override fun say(text: String) {
        if (!settings.current().spokenCues) return
        if (voice == null) voice = create()
        if (ready) speak(text) else waiting = text
    }

    private fun create() = TextToSpeech(context) { status ->
        if (status != TextToSpeech.SUCCESS) return@TextToSpeech
        voice?.apply {
            language = Locale.ENGLISH
            setAudioAttributes(attributes)
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) = quiet()
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) = quiet()
                override fun onStop(id: String?, interrupted: Boolean) = quiet()
            })
        }
        ready = true
        waiting?.let { speak(it) }
        waiting = null
    }

    private fun quiet() {
        audio.abandonAudioFocusRequest(focus)
    }

    private fun speak(text: String) {
        audio.requestAudioFocus(focus)
        voice?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
    }

    override fun release() {
        // Not in the middle of the last sentence.
        val old = voice ?: return
        voice = null
        ready = false
        waiting = null
        if (!old.isSpeaking) old.shutdown() else old.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            private fun end() {
                quiet()
                old.shutdown()
            }

            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = end()
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = end()
        })
    }
}
