package io.github.walterfr.jotmd.desktop

import androidx.compose.ui.text.font.FontFamily
import io.github.walterfr.jotmd.editor.MdTokens
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

class DesktopFontsTest {

    @Test
    fun `installDesktopThemeFonts configures sans and serif families without throwing`() {
        installDesktopThemeFonts()

        assertNotNull(MdTokens.themeSansFontFamily)
        assertNotNull(MdTokens.themeSerifFontFamily)
        assertNotEquals(FontFamily.Default, MdTokens.themeSansFontFamily)
        assertNotEquals(FontFamily.Default, MdTokens.themeSerifFontFamily)
    }
}
