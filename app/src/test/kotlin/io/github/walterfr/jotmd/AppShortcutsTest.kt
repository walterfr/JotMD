package io.github.walterfr.jotmd

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppShortcutsTest {

    private fun ctrl(key: Key) = appShortcutFor(key, ctrl = true, shift = false, alt = false)
    private fun ctrlShift(key: Key) = appShortcutFor(key, ctrl = true, shift = true, alt = false)

    @Test
    fun `atalhos de arquivo e exibicao do Typora`() {
        assertEquals(AppShortcut.NEW_TAB, ctrl(Key.N))
        assertEquals(AppShortcut.OPEN, ctrl(Key.O))
        assertEquals(AppShortcut.SAVE, ctrl(Key.S))
        assertEquals(AppShortcut.SAVE_AS, ctrlShift(Key.S))
        assertEquals(AppShortcut.CLOSE_TAB, ctrl(Key.W))
        assertEquals(AppShortcut.REOPEN_CLOSED_TAB, ctrlShift(Key.T))
        assertEquals(AppShortcut.NEXT_TAB, ctrl(Key.Tab))
        assertEquals(AppShortcut.PREV_TAB, ctrlShift(Key.Tab))
        assertEquals(AppShortcut.FIND, ctrl(Key.F))
        assertEquals(AppShortcut.REPLACE, ctrl(Key.H))
        assertEquals(AppShortcut.PREFERENCES, ctrl(Key.Comma))
        assertEquals(AppShortcut.TOGGLE_SIDEBAR, ctrlShift(Key.L))
        assertEquals(AppShortcut.SIDEBAR_OUTLINE, ctrlShift(Key.One))
        assertEquals(AppShortcut.SIDEBAR_FILES, ctrlShift(Key.Three))
        assertEquals(AppShortcut.ZOOM_IN, ctrlShift(Key.Equals))
        assertEquals(AppShortcut.ZOOM_IN, ctrlShift(Key.Plus))
        assertEquals(AppShortcut.ZOOM_OUT, ctrlShift(Key.Minus))
        assertEquals(AppShortcut.ZOOM_RESET, ctrlShift(Key.Zero))
        assertEquals(AppShortcut.READ_MODE, ctrlShift(Key.E))
        assertNull(ctrl(Key.E), "Ctrl+E fica livre para o editor")
        assertNull(ctrlShift(Key.C), "Ctrl+Shift+C (copiar como Markdown) fica livre para o editor")
        assertEquals(AppShortcut.FOCUS_MODE, appShortcutFor(Key.F8, ctrl = false, shift = false, alt = false))
        assertEquals(AppShortcut.TYPEWRITER_MODE, appShortcutFor(Key.F9, ctrl = false, shift = false, alt = false))
    }

    @Test
    fun `atalhos do editor nao sao capturados pelo shell`() {
        for (k in listOf(Key.B, Key.I, Key.U, Key.K, Key.T, Key.Z, Key.Y, Key.Slash, Key.Backslash, Key.L, Key.D,
            Key.J, Key.LeftBracket, Key.RightBracket, Key.Equals, Key.Minus, Key.MoveHome, Key.MoveEnd)) {
            assertNull(ctrl(k), "Ctrl+$k")
        }
        for (d in listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six)) {
            assertNull(ctrl(d), "Ctrl+$d")
        }
        for (k in listOf(Key.Q, Key.LeftBracket, Key.RightBracket, Key.Grave, Key.I, Key.K, Key.M, Key.Z)) {
            assertNull(ctrlShift(k), "Ctrl+Shift+$k")
        }
        assertNull(appShortcutFor(Key.Five, ctrl = false, shift = true, alt = true))
        assertNull(appShortcutFor(Key.S, ctrl = true, shift = false, alt = true))
    }

    @Test
    fun `teclas sem modificador nao disparam atalho`() {
        assertNull(appShortcutFor(Key.N, ctrl = false, shift = false, alt = false))
        assertNull(appShortcutFor(Key.Tab, ctrl = false, shift = false, alt = false))
        assertNull(appShortcutFor(Key.F8, ctrl = false, shift = true, alt = false))
        assertNull(appShortcutFor(Key.F8, ctrl = true, shift = false, alt = false))
    }
}
