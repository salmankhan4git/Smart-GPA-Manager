package com.salman.gpamanager

import com.salman.gpamanager.config.AppLinks
import com.salman.gpamanager.util.UpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManagerTest {

    @Test
    fun testAppLinksAreExactRealValues() {
        assertEquals("https://github.com/salmankhan4git/Smart-GPA-Manager/releases/latest/download/smartgpa.apk", AppLinks.APK_DOWNLOAD_URL)
        assertEquals("https://github.com/salmankhan4git/Smart-GPA-Manager/releases/latest/download/version.json", AppLinks.VERSION_FILE_URL)
        assertEquals("https://github.com/salmankhan4git/Smart-GPA-Manager/releases/latest", AppLinks.RELEASE_PAGE_URL)
    }

    @Test
    fun testVersionJsonParserAcceptsValidFormat() {
        val jsonStr = """
            {
                "versionCode": 6,
                "versionName": "4.2.1",
                "minVersionCode": 1,
                "apkUrl": "https://github.com/salmankhan4git/Smart-GPA-Manager/releases/latest/download/smartgpa.apk",
                "sha256": "abcdef123456",
                "notes": "Bug fixes"
            }
        """.trimIndent()

        val result = UpdateManager.parseVersionInfo(jsonStr)
        assertTrue(result.isSuccess)
        val info = result.getOrNull()!!
        assertEquals(6, info.versionCode)
        assertEquals("4.2.1", info.versionName)
        assertEquals(1, info.minVersionCode)
        assertEquals("https://github.com/salmankhan4git/Smart-GPA-Manager/releases/latest/download/smartgpa.apk", info.apkUrl)
        assertEquals("abcdef123456", info.sha256)
        assertEquals("Bug fixes", info.notes)
    }

    @Test
    fun testVersionJsonParserRejectsInvalidFormat() {
        val badJsonStr = """
            {
                "versionCode": "not_an_int"
            }
        """.trimIndent()

        val result = UpdateManager.parseVersionInfo(badJsonStr)
        assertTrue(result.isFailure)
    }
}
