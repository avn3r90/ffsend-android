package com.antigravity.ffsend

import com.antigravity.ffsend.update.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun versionComparisonWorksCorrectly() {
        assertTrue(AppUpdater.isNewerVersion("v1.0.5", "1.0.4"))
        assertTrue(AppUpdater.isNewerVersion("1.1.0", "1.0.9"))
        assertTrue(AppUpdater.isNewerVersion("v2.0.0", "1.9.9"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.4", "1.0.4"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.3", "1.0.4"))
    }

    @Test
    fun parseReleaseSelectsApkAssetWhenNewer() {
        val json = """
            {
              "tag_name": "v1.0.5",
              "name": "FFSend Android v1.0.5",
              "body": "Poprawki i nowości",
              "html_url": "https://github.com/avn3r90/ffsend-android/releases/tag/v1.0.5",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "ffsend-android-v1.0.5.apk",
                  "size": 17000000,
                  "browser_download_url": "https://github.com/avn3r90/ffsend-android/releases/download/v1.0.5/ffsend-android-v1.0.5.apk"
                }
              ]
            }
        """.trimIndent()

        val update = AppUpdater.parseRelease(json, "1.0.4")
        assertNotNull(update)
        assertEquals("1.0.5", update!!.versionName)
        assertEquals("ffsend-android-v1.0.5.apk", update.apkName)
        assertEquals(17000000L, update.apkSizeBytes)

        assertNull(AppUpdater.parseRelease(json, "1.0.5"))
        assertNull(AppUpdater.parseRelease(json, "1.0.6"))
    }
}
