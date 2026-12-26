package io.github.walterfr.jotmd.editor

import androidx.compose.ui.text.font.FontFamily
import kotlin.test.Test
import kotlin.test.assertEquals

class MdThemeFontTest {

    @Test
    fun `BodyFont THEME usa themeSansFontFamily em GITHUB, WHITEY e NIGHT`() {
        val prevPreset = MdTokens.themePreset
        val prevBodyFont = MdTokens.bodyFont
        val prevSans = MdTokens.themeSansFontFamily
        val prevSerif = MdTokens.themeSerifFontFamily
        try {
            val customSans = FontFamily.Cursive
            val customSerif = FontFamily.Monospace
            MdTokens.themeSansFontFamily = customSans
            MdTokens.themeSerifFontFamily = customSerif
            MdTokens.bodyFont = BodyFont.THEME

            for (preset in listOf(MdThemePreset.GITHUB, MdThemePreset.WHITEY, MdThemePreset.NIGHT)) {
                MdTokens.themePreset = preset
                assertEquals(customSans, MdTokens.bodyFontFamily)
            }
        } finally {
            MdTokens.themePreset = prevPreset
            MdTokens.bodyFont = prevBodyFont
            MdTokens.themeSansFontFamily = prevSans
            MdTokens.themeSerifFontFamily = prevSerif
        }
    }

    @Test
    fun `BodyFont THEME usa themeSerifFontFamily em NEWSPRINT e PIXYLL`() {
        val prevPreset = MdTokens.themePreset
        val prevBodyFont = MdTokens.bodyFont
        val prevSans = MdTokens.themeSansFontFamily
        val prevSerif = MdTokens.themeSerifFontFamily
        try {
            val customSans = FontFamily.Cursive
            val customSerif = FontFamily.Monospace
            MdTokens.themeSansFontFamily = customSans
            MdTokens.themeSerifFontFamily = customSerif
            MdTokens.bodyFont = BodyFont.THEME

            for (preset in listOf(MdThemePreset.NEWSPRINT, MdThemePreset.PIXYLL)) {
                MdTokens.themePreset = preset
                assertEquals(customSerif, MdTokens.bodyFontFamily)
            }
        } finally {
            MdTokens.themePreset = prevPreset
            MdTokens.bodyFont = prevBodyFont
            MdTokens.themeSansFontFamily = prevSans
            MdTokens.themeSerifFontFamily = prevSerif
        }
    }

    @Test
    fun `BodyFont SANS, SERIF e MONO respeitam override independente do preset`() {
        val prevPreset = MdTokens.themePreset
        val prevBodyFont = MdTokens.bodyFont
        val prevSans = MdTokens.themeSansFontFamily
        val prevSerif = MdTokens.themeSerifFontFamily
        try {
            val customSans = FontFamily.Cursive
            val customSerif = FontFamily.Default
            MdTokens.themeSansFontFamily = customSans
            MdTokens.themeSerifFontFamily = customSerif

            for (preset in MdThemePreset.entries) {
                MdTokens.themePreset = preset

                MdTokens.bodyFont = BodyFont.SANS
                assertEquals(customSans, MdTokens.bodyFontFamily)

                MdTokens.bodyFont = BodyFont.SERIF
                assertEquals(customSerif, MdTokens.bodyFontFamily)

                MdTokens.bodyFont = BodyFont.MONO
                assertEquals(FontFamily.Monospace, MdTokens.bodyFontFamily)
            }
        } finally {
            MdTokens.themePreset = prevPreset
            MdTokens.bodyFont = prevBodyFont
            MdTokens.themeSansFontFamily = prevSans
            MdTokens.themeSerifFontFamily = prevSerif
        }
    }
}
