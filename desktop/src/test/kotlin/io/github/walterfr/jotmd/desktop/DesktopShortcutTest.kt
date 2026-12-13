package io.github.walterfr.jotmd.desktop

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopShortcutTest {
    private fun ctrl(key: Key, shift: Boolean = false, alt: Boolean = false) =
        desktopShortcutFor(key, ctrl = true, shift = shift, alt = alt)

    private fun bare(key: Key) = desktopShortcutFor(key, ctrl = false, shift = false, alt = false)

    @Test
    fun arquivoEExibicaoDoTypora() {
        assertEquals(DesktopShortcut.NEW_TAB, ctrl(Key.N))
        assertEquals(DesktopShortcut.OPEN, ctrl(Key.O))
        assertEquals(DesktopShortcut.SAVE_AS, ctrl(Key.S, shift = true))
        assertEquals(DesktopShortcut.CLOSE_TAB, ctrl(Key.W))
        assertEquals(DesktopShortcut.REOPEN_CLOSED_TAB, ctrl(Key.T, shift = true))
        assertEquals(DesktopShortcut.NEXT_TAB, ctrl(Key.Tab))
        assertEquals(DesktopShortcut.PREV_TAB, ctrl(Key.Tab, shift = true))
        assertEquals(DesktopShortcut.REPLACE, ctrl(Key.H))
        assertEquals(DesktopShortcut.NEW_WINDOW, ctrl(Key.N, shift = true))
        assertEquals(DesktopShortcut.PREFERENCES, ctrl(Key.Comma))
        assertEquals(DesktopShortcut.TOGGLE_SIDEBAR, ctrl(Key.L, shift = true))
        assertEquals(DesktopShortcut.SIDEBAR_OUTLINE, ctrl(Key.One, shift = true))
        assertEquals(DesktopShortcut.SIDEBAR_FILES, ctrl(Key.Three, shift = true))
        assertEquals(DesktopShortcut.FOCUS_MODE, bare(Key.F8))
        assertEquals(DesktopShortcut.TYPEWRITER_MODE, bare(Key.F9))
        assertEquals(DesktopShortcut.FULLSCREEN, bare(Key.F11))
        assertEquals(DesktopShortcut.ZOOM_IN, ctrl(Key.Equals, shift = true))
        assertEquals(DesktopShortcut.ZOOM_OUT, ctrl(Key.Minus, shift = true))
        assertEquals(DesktopShortcut.ZOOM_RESET, ctrl(Key.Zero, shift = true))
        assertEquals(DesktopShortcut.READ_MODE, ctrl(Key.E, shift = true))
    }

    @Test
    fun atalhosExistentesContinuam() {
        assertEquals(DesktopShortcut.SAVE, ctrl(Key.S))
        assertEquals(DesktopShortcut.FIND, ctrl(Key.F))
        assertEquals(DesktopShortcut.QUICK_OPEN, ctrl(Key.P))
        assertEquals(DesktopShortcut.TOGGLE_SOURCE, ctrl(Key.Slash))
        assertEquals(DesktopShortcut.RICH_PASTE, ctrl(Key.V, shift = true))
        assertEquals(DesktopShortcut.INSERT_TABLE, ctrl(Key.T))
        assertEquals(DesktopShortcut.ESCAPE, bare(Key.Escape))
    }

    @Test
    fun atalhosDoEditorPassamAdiante() {
        // Tratados pelo editor compartilhado: a janela não pode engolir.
        for (key in listOf(Key.B, Key.I, Key.U, Key.K, Key.Z, Key.Y, Key.L, Key.D, Key.J, Key.Backslash,
            Key.Zero, Key.One, Key.Six, Key.Equals, Key.Minus, Key.LeftBracket, Key.RightBracket,
            Key.MoveHome, Key.MoveEnd)) {
            assertEquals(null, ctrl(key), "Ctrl+$key")
        }
        for (key in listOf(Key.Q, Key.LeftBracket, Key.RightBracket, Key.Grave, Key.I, Key.K, Key.M)) {
            assertEquals(null, ctrl(key, shift = true), "Ctrl+Shift+$key")
        }
        assertEquals(null, desktopShortcutFor(Key.Five, ctrl = false, shift = true, alt = true))
        assertEquals(null, bare(Key.A))
        assertEquals(null, ctrl(Key.N, alt = true))
    }
}
