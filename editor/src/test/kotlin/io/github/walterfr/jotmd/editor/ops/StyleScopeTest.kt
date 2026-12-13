package io.github.walterfr.jotmd.editor.ops

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StyleScopeTest {

    private fun pick(src: String, start: Int, end: Int = start): String? =
        styleScopeSelection(src, start, end)?.let { src.substring(it.first, it.last + 1) }

    @Test
    fun cursorInStrongSelectsContentThenMarkers() {
        val src = "a **bold** c"
        assertEquals("bold", pick(src, 6))
        assertEquals("**bold**", pick(src, 4, 8))
    }

    @Test
    fun reversedSelectionIsNormalized() {
        assertEquals("**bold**", pick("a **bold** c", 8, 4))
    }

    @Test
    fun nestedSpansExpandFromInnermostOutward() {
        val src = "x **a *b* c** y"
        val b = src.indexOf('b')
        assertEquals("b", pick(src, b))
        assertEquals("*b*", pick(src, b, b + 1))
        assertEquals("a *b* c", pick(src, b - 1, b + 2))
        assertEquals("**a *b* c**", pick(src, 4, 11))
        assertNull(pick(src, 2, 13))
    }

    @Test
    fun otherInlineStyles() {
        assertEquals("riscado", pick("~~riscado~~", 4))
        assertEquals("cod", pick("a `cod` b", 4))
        assertEquals("texto", pick("[texto](http://x.y)", 3))
        assertEquals("marca", pick("um ==marca== dois", 7))
        assertEquals("sub", pick("<u>sub</u>", 4))
        assertEquals("it", pick("_it_", 2))
    }

    @Test
    fun noSpanOrPunctuationOnlyReturnsNull() {
        assertNull(pick("texto simples", 3))
        // Armadilha 1: `*` solto e parênteses não são marcadores.
        assertNull(pick("2*3=6 e a (b) c", 2))
        // `==` dentro de código não é realce.
        assertEquals("a ==b== c", pick("`a ==b== c`", 5))
    }
}
