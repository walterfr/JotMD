package io.github.walterfr.jotmd

import androidx.compose.ui.input.key.Key

/**
 * Atalhos de arquivo/exibição do Typora (Windows/Linux, DESIGN.md §7) tratados
 * no shell Android. Os de edição/parágrafo/formato ficam no `BlockEditor`.
 */
enum class AppShortcut {
    NEW_TAB, OPEN, SAVE, SAVE_AS, CLOSE_TAB, REOPEN_CLOSED_TAB, NEXT_TAB, PREV_TAB,
    FIND, REPLACE, PREFERENCES,
    TOGGLE_SIDEBAR, SIDEBAR_OUTLINE, SIDEBAR_FILES,
    FOCUS_MODE, TYPEWRITER_MODE, READ_MODE,
    ZOOM_IN, ZOOM_OUT, ZOOM_RESET,
}

/** Mapeamento puro tecla → ação; `null` deixa o evento seguir para o editor. */
fun appShortcutFor(key: Key, ctrl: Boolean, shift: Boolean, alt: Boolean): AppShortcut? {
    if (alt) return null
    if (!ctrl) {
        if (shift) return null
        return when (key) {
            Key.F8 -> AppShortcut.FOCUS_MODE
            Key.F9 -> AppShortcut.TYPEWRITER_MODE
            else -> null
        }
    }
    return if (shift) {
        when (key) {
            Key.S -> AppShortcut.SAVE_AS
            Key.T -> AppShortcut.REOPEN_CLOSED_TAB
            Key.Tab -> AppShortcut.PREV_TAB
            Key.L -> AppShortcut.TOGGLE_SIDEBAR
            Key.One -> AppShortcut.SIDEBAR_OUTLINE
            Key.Three -> AppShortcut.SIDEBAR_FILES
            // Modo leitura: sem equivalente no Typora; Ctrl+Shift+E não colide com nada.
            Key.E -> AppShortcut.READ_MODE
            // Ctrl+Shift+= chega como Equals (com Shift) ou Plus, conforme o layout.
            Key.Equals, Key.Plus, Key.NumPadAdd -> AppShortcut.ZOOM_IN
            Key.Minus, Key.NumPadSubtract -> AppShortcut.ZOOM_OUT
            Key.Zero -> AppShortcut.ZOOM_RESET
            else -> null
        }
    } else {
        when (key) {
            Key.N -> AppShortcut.NEW_TAB
            Key.O -> AppShortcut.OPEN
            Key.S -> AppShortcut.SAVE
            Key.W -> AppShortcut.CLOSE_TAB
            Key.Tab -> AppShortcut.NEXT_TAB
            Key.F -> AppShortcut.FIND
            Key.H -> AppShortcut.REPLACE
            Key.Comma -> AppShortcut.PREFERENCES
            else -> null
        }
    }
}
