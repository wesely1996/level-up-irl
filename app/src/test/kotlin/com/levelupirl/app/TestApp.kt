package com.levelupirl.app

import com.levelupirl.app.sound.Sound
import com.levelupirl.app.training.Cues
import com.levelupirl.app.training.GpsSource
import com.levelupirl.data.repo.TimeProvider
import com.levelupirl.data.repo.epochDayOf
import com.levelupirl.domain.training.RoutePoint

/** The phone's clock until a test sets its own time with [set]; then it only moves with [add]. */
class TestClock : TimeProvider {
    private var fixed: Long? = null

    override fun nowMillis() = fixed ?: System.currentTimeMillis()
    override fun today() = epochDayOf(nowMillis())

    fun set(millis: Long) { fixed = millis }
    fun add(seconds: Number) { fixed = nowMillis() + (seconds.toDouble() * 1_000).toLong() }
}

class TestCues : Cues {
    val played = mutableListOf<Sound>()
    val said = mutableListOf<String>()
    override fun play(sound: Sound, vibrate: Boolean) { played += sound }
    override fun say(text: String) { said += text }
    override fun release() = Unit
}

class TestGps : GpsSource {
    var allowed = true
    var listener: ((RoutePoint) -> Unit)? = null
    override fun isAllowed() = allowed
    override fun isOn() = true
    override fun start(onPoint: (RoutePoint) -> Unit) { listener = onPoint }
    override fun stop() { listener = null }
}

/** Test application without WorkManager, with a clock, cues and GPS that tests control. */
class TestLevelUpApp : LevelUpApp() {
    val clock = TestClock()
    val cues = TestCues()
    val gps = TestGps()

    override fun createContainer() = AppContainer(this, clock, cues, gps)
    override fun scheduleBackgroundWork() = Unit
}
