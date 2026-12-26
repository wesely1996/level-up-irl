package com.levelupirl.app.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/**
 * Tiny chiptune sound effects synthesized in code: no audio files, no APK weight.
 * Original note patterns (soft square-ish tones with a short decay).
 */
enum class Sound(val notes: List<Pair<Double, Int>>, val volume: Double = 0.25) {
    /** A short two-note chime for coins and logging. */
    COIN(listOf(988.0 to 60, 1319.0 to 140)),

    /** A soft tick for checking off a habit. */
    CHECK(listOf(784.0 to 50, 1047.0 to 70)),

    /** A rising arpeggio for a level-up. */
    LEVEL_UP(listOf(523.0 to 90, 659.0 to 90, 784.0 to 90, 1047.0 to 260)),

    /** The last three seconds of a rest or an interval. */
    TICK(listOf(880.0 to 90), 0.6),

    /** Go! */
    GO(listOf(1319.0 to 120, 1760.0 to 380), 0.7),

    /** Rest, or the easy part. */
    REST(listOf(784.0 to 140, 523.0 to 320), 0.6),

    /** A set time or distance is reached. */
    GOAL(listOf(1047.0 to 110, 1319.0 to 110, 1568.0 to 300), 0.6),
}

object Sfx {
    private const val RATE = 22_050
    private val cache = mutableMapOf<Sound, ShortArray>()

    private fun synth(sound: Sound): ShortArray {
        val out = ArrayList<Short>()
        sound.notes.forEach { (freq, ms) ->
            val n = RATE * ms / 1000
            for (i in 0 until n) {
                val t = i.toDouble() / RATE
                val env = (1.0 - i.toDouble() / n).let { it * it }
                // Square-ish: fundamental plus a softened third harmonic.
                val v = sin(2 * PI * freq * t) + 0.3 * sin(6 * PI * freq * t)
                out += (v * env * sound.volume * 0.77 * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return out.toShortArray()
    }

    fun play(sound: Sound) {
        runCatching {
            val pcm = cache.getOrPut(sound) { synth(sound) }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
            track.write(pcm, 0, pcm.size)
            track.setNotificationMarkerPosition(pcm.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack) = t.release()
                override fun onPeriodicNotification(t: AudioTrack) = Unit
            })
            track.play()
        }
    }
}
