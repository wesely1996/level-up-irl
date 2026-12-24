package com.levelupirl.app.update

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import com.levelupirl.app.ui.TestLevelUpApp
import com.levelupirl.designsystem.LevelUpTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestLevelUpApp::class)
class PlayUpdatePanelTest {
    @get:Rule val compose = createComposeRule()

    private val play = FakeAppUpdateManager(ApplicationProvider.getApplicationContext())

    private fun open() {
        compose.setContent { LevelUpTheme { Column { UpdatePanel(play) } } }
        compose.waitForIdle()
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    @Test fun anUpdateIsDownloadedAndThenInstalled() {
        play.setUpdateAvailable(99_00_00)
        open()
        tap("Check for updates")
        assertTrue(play.isConfirmationDialogVisible)
        play.userAcceptsUpdate()
        play.downloadStarts()
        compose.waitForIdle()
        compose.onNodeWithText("Downloading the update…").assertExists()
        play.downloadCompletes()
        compose.waitForIdle()
        tap("Install and restart")
        assertTrue(play.isInstallSplashScreenVisible)
    }

    @Test fun anUpdateDownloadedEarlierCanStillBeInstalled() {
        play.setUpdateAvailable(99_00_00)
        val info = play.appUpdateInfo
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        play.startUpdateFlow(info.result, androidx.activity.ComponentActivity(), com.google.android.play.core.appupdate.AppUpdateOptions.defaultOptions(0))
        play.userAcceptsUpdate()
        play.downloadStarts()
        play.downloadCompletes()
        open()
        compose.onNodeWithText("Install and restart").assertExists()
    }

    @Test fun noUpdate() {
        play.setUpdateNotAvailable()
        open()
        tap("Check for updates")
        compose.onNodeWithText("You have the latest version.").assertExists()
    }
}
