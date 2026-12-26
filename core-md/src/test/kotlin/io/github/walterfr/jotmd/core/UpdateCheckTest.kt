package io.github.walterfr.jotmd.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateCheckTest {
    @Test
    fun parseReleaseLeTagEAssetsDoRepo() {
        val json = """
            {"html_url":"https://x","tag_name":"v0.10.0","author":{"html_url":"https://github.com/walterfr"},
             "assets":[
               {"name":"jotmd-android-0.10.0.apk","browser_download_url":"https://github.com/walterfr/JotMD/releases/download/v0.10.0/jotmd-android-0.10.0.apk"},
               {"name":"SHA256SUMS.txt","browser_download_url":"https://github.com/walterfr/JotMD/releases/download/v0.10.0/SHA256SUMS.txt"},
               {"name":"mal","browser_download_url":"https://evil.example/jotmd-windows-0.10.0.msi"}
             ]}
        """.trimIndent()
        val r = UpdateCheck.parseRelease(json)!!
        assertEquals("0.10.0", r.version)
        assertEquals("https://github.com/walterfr/JotMD/releases/tag/v0.10.0", r.pageUrl)
        assertEquals(setOf("jotmd-android-0.10.0.apk", "SHA256SUMS.txt"), r.assets.keys)
        assertNull(UpdateCheck.parseRelease("""{"tag_name":"nightly"}"""))
    }

    @Test
    fun isNewerComparaNumericamente() {
        assertTrue(UpdateCheck.isNewer("0.9.1", "0.10.0"))
        assertTrue(UpdateCheck.isNewer("0.9", "0.9.1"))
        assertFalse(UpdateCheck.isNewer("0.10.0", "0.9.9"))
        assertFalse(UpdateCheck.isNewer("0.9.1", "v0.9.1"))
    }

    @Test
    fun sha256ForAchaSoONomeExato() {
        val h = "a".repeat(64)
        val sums = "${"b".repeat(64)}  jotmd-android-1.0.0.apk.bak\n$h  jotmd-android-1.0.0.apk\n"
        assertEquals(h, UpdateCheck.sha256For(sums, "jotmd-android-1.0.0.apk"))
        assertNull(UpdateCheck.sha256For("xyz  jotmd.apk", "jotmd.apk"))
    }
}
