package com.levelupirl.app.update

import com.levelupirl.domain.update.AppVersion
import com.levelupirl.domain.update.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Test

class GitHubUpdateCheckerTest {
    private val release = """
        {
          "tag_name": "v0.2.0",
          "html_url": "https://github.com/o/r/releases/tag/v0.2.0",
          "assets": [
            { "name": "notes.txt", "browser_download_url": "https://x/notes.txt" },
            { "name": "level-up-irl-0.2.0.apk", "browser_download_url": "https://x/app.apk" }
          ]
        }
    """.trimIndent()

    @Test fun newerReleaseLinksToApk() = assertEquals(
        UpdateCheckResult.Available(AppVersion(0, 2, 0), "https://x/app.apk"),
        GitHubUpdateChecker.parse(release, AppVersion(0, 1, 0)),
    )

    @Test fun sameVersionIsUpToDate() = assertEquals(
        UpdateCheckResult.UpToDate,
        GitHubUpdateChecker.parse(release, AppVersion(0, 2, 0)),
    )
}
