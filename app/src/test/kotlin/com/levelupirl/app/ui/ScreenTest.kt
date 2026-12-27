package com.levelupirl.app.ui

import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.levelupirl.app.TestLevelUpApp
import com.levelupirl.designsystem.LevelUpTheme
import com.levelupirl.designsystem.woodPlanks
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.robolectric.Shadows.shadowOf
import java.io.File

/** Shows single screens and writes pictures of them to build/screenshots for review. */
abstract class ScreenTest {
    @get:Rule val compose = createComposeRule()

    protected val app: TestLevelUpApp get() = ApplicationProvider.getApplicationContext()

    protected fun show(content: @Composable () -> Unit) {
        compose.setContent {
            LevelUpTheme { Box(Modifier.fillMaxSize().woodPlanks()) { content() } }
        }
        compose.waitForIdle()
    }

    protected fun render(name: String, content: @Composable () -> Unit) {
        show(content)
        snapshot(name)
    }

    /** For work outside of Compose, like saving. */
    protected fun waitFor(done: suspend () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (runBlocking { done() }) return
            Thread.sleep(10)
        }
        throw AssertionError("Still not done after 5 seconds")
    }

    /** Room delivers queries on its own threads, which Compose's idling doesn't track. */
    protected fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    protected fun tap(text: String, scroll: Boolean = true) {
        waitForText(text)
        compose.onNodeWithText(text).let { if (scroll) it.performScrollTo() else it }.performClick()
        compose.waitForIdle()
    }

    protected fun snapshot(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
