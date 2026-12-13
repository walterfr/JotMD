package io.github.walterfr.jotmd.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OutlineCursorTest {

    // Índice: 0 H1(b1) · 1 H2(b3) · 2 H3(b4) · 3 H2(b6) · 4 H3(b7) · 5 H4(b8) · 6 H1(b10)
    private val outline = text(
        "p\n\n# A\n\np\n\n## B\n\n### C\n\np\n\n## D\n\n### E\n\n#### F\n\np\n\n# G",
    )

    private fun text(src: String) = outlineOf(parse(src))

    @Test
    fun `título atual`() {
        assertEquals(listOf(1, 3, 4, 6, 7, 8, 10), outline.map { it.blockIndex })
        assertEquals(-1, currentOutlineEntry(outline, 0))
        assertEquals(-1, currentOutlineEntry(outline, -1))
        assertEquals(0, currentOutlineEntry(outline, 1))
        assertEquals(0, currentOutlineEntry(outline, 2))
        assertEquals(2, currentOutlineEntry(outline, 5))
        assertEquals(5, currentOutlineEntry(outline, 9))
        assertEquals(6, currentOutlineEntry(outline, 99))
        assertEquals(-1, currentOutlineEntry(emptyList(), 3))
    }

    @Test
    fun `entradas visíveis com recolhidos aninhados`() {
        assertEquals((0..6).toList(), visibleOutlineEntries(outline, emptySet()))
        assertEquals(listOf(0, 6), visibleOutlineEntries(outline, setOf(0)))
        assertEquals(listOf(0, 1, 3, 6), visibleOutlineEntries(outline, setOf(1, 3)))
        assertEquals(listOf(0, 1, 2, 3, 4, 6), visibleOutlineEntries(outline, setOf(4)))
        // Recolhido dentro de recolhido: o externo manda.
        assertEquals(listOf(0, 6), visibleOutlineEntries(outline, setOf(0, 3)))
        assertEquals(listOf(0, 1, 2, 3, 6), visibleOutlineEntries(outline, setOf(3, 4)))
        // Folha recolhida não esconde nada.
        assertEquals((0..6).toList(), visibleOutlineEntries(outline, setOf(2, 6)))
    }

    @Test
    fun `tem filhos`() {
        assertTrue(outlineHasChildren(outline, 0))
        assertTrue(outlineHasChildren(outline, 1))
        assertFalse(outlineHasChildren(outline, 2))
        assertTrue(outlineHasChildren(outline, 4))
        assertFalse(outlineHasChildren(outline, 5))
        assertFalse(outlineHasChildren(outline, 6))
        assertFalse(outlineHasChildren(outline, -1))
        assertFalse(outlineHasChildren(outline, 7))
    }
}
