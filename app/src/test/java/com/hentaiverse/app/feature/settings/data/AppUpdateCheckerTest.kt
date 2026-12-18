package com.hentaiverse.app.feature.settings.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun compareVersions_handlesStableAndBetaOrdering() {
        assertTrue(AppUpdateChecker.compareVersions("v0.3.0-beta1", "0.2.0") > 0)
        assertTrue(AppUpdateChecker.compareVersions("v0.3.0-beta2", "0.3.0-beta1") > 0)
        assertTrue(AppUpdateChecker.compareVersions("v0.3.0", "0.3.0-beta1") > 0)
        assertEquals(0, AppUpdateChecker.compareVersions("v0.3.0-beta1", "0.3.0-beta1"))
        assertTrue(AppUpdateChecker.compareVersions("v0.2.0", "0.3.0-beta1") < 0)
    }

    @Test
    fun parseLatestRelease_skipsDraftAndExtractsApkUrl() {
        val json = """
            [
              {
                "tag_name": "v0.3.0-draft",
                "draft": true,
                "prerelease": true,
                "html_url": "https://github.com/1235789gzy1/HentaiverseAPP/releases/tag/v0.3.0-draft"
              },
              {
                "tag_name": "v0.3.0-beta1",
                "name": "HentaiverseApp v0.3.0-beta1",
                "body": "Beta 1 release notes",
                "draft": false,
                "prerelease": true,
                "html_url": "https://github.com/1235789gzy1/HentaiverseAPP/releases/tag/v0.3.0-beta1",
                "assets": [
                  {
                    "name": "app-release-unsigned.apk",
                    "browser_download_url": "https://example.com/app-release-unsigned.apk"
                  },
                  {
                    "name": "app-debug.apk",
                    "browser_download_url": "https://example.com/app-debug.apk"
                  },
                  {
                    "name": "app-release.apk",
                    "browser_download_url": "https://example.com/app-release.apk"
                  }
                ]
              }
            ]
        """.trimIndent()

        val release = AppUpdateChecker.parseLatestRelease(json)
        assertNotNull(release)
        assertEquals("v0.3.0-beta1", release!!.tagName)
        assertTrue(release.isPrerelease)
        assertEquals("https://example.com/app-release.apk", release.apkDownloadUrl)
    }
}
