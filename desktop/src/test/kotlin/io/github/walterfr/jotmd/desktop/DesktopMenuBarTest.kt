package io.github.walterfr.jotmd.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopMenuBarTest {
    @Test
    fun parseWindowsAppsUseLightThemeReturnsFalseForDarkZero() {
        val output = """
            HKEY_CURRENT_USER\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize
                AppsUseLightTheme    REG_DWORD    0x0
        """.trimIndent()

        assertEquals(false, parseWindowsAppsUseLightTheme(output))
    }

    @Test
    fun parseWindowsAppsUseLightThemeReturnsTrueForLightOne() {
        val output = """
            HKEY_CURRENT_USER\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize
                AppsUseLightTheme    REG_DWORD    0x1
        """.trimIndent()

        assertEquals(true, parseWindowsAppsUseLightTheme(output))
    }

    @Test
    fun parseWindowsAppsUseLightThemeHandlesSpacingCaseAndZeroPaddedHex() {
        val darkOutput = "  appsuselighttheme\t  reg_dword   0X00000000  "
        val lightOutput = "    AppsUseLightTheme    REG_DWORD    0x00000001   "

        assertEquals(false, parseWindowsAppsUseLightTheme(darkOutput))
        assertEquals(true, parseWindowsAppsUseLightTheme(lightOutput))
    }

    @Test
    fun parseWindowsAppsUseLightThemeReturnsNullForEmptyInvalidOrMissingKey() {
        assertNull(parseWindowsAppsUseLightTheme(""))
        assertNull(parseWindowsAppsUseLightTheme("ERROR: The system was unable to find the specified registry key or value."))
        assertNull(parseWindowsAppsUseLightTheme("    SystemUsesLightTheme    REG_DWORD    0x0"))
        assertNull(parseWindowsAppsUseLightTheme("    AppsUseLightTheme    REG_SZ    0x0"))
        assertNull(parseWindowsAppsUseLightTheme("    AppsUseLightTheme    REG_DWORD    0x2"))
        assertNull(parseWindowsAppsUseLightTheme("    AppsUseLightTheme    REG_DWORD    not_hex"))
    }
}
