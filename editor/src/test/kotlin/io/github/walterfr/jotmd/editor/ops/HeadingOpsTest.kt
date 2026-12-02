package io.github.walterfr.jotmd.editor.ops

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Comportamento do Typora (ver DESIGN.md, "Rodada de 2026-12-02"). */
class HeadingOpsTest {

    private fun set(text: String, cursor: Int, level: Int) = setHeadingLevel(text, cursor, level)
    private fun up(text: String, cursor: Int = 0) = changeHeadingLevel(text, cursor, increase = true)
    private fun down(text: String, cursor: Int = 0) = changeHeadingLevel(text, cursor, increase = false)

    @Test
    fun `parágrafo de uma linha vira título`() {
        assertEquals(HeadingChange("## texto", 8), set("texto", 5, 2))
        assertEquals(HeadingChange("# texto", 4), set("texto", 2, 1))
        assertEquals(HeadingChange("# ", 2), set("", 0, 1))
    }

    @Test
    fun `parágrafo de várias linhas - só a linha do cursor vira título`() {
        assertEquals(HeadingChange("a\n\n## b\n\nc", 6), set("a\nb\nc", 2, 2))
        assertEquals(HeadingChange("a\n\n## b\n\nc", 7), set("a\nb\nc", 3, 2))
        assertEquals(HeadingChange("# a\n\nb", 2), set("a\nb", 0, 1))
        assertEquals(HeadingChange("a\n\n### b", 8), set("a\nb", 3, 3))
    }

    @Test
    fun `linha de continuação perde a indentação`() {
        assertEquals(HeadingChange("a\n\n## b", 6), set("a\n  b", 4, 2))
        assertEquals(HeadingChange("a\n\n## b", 6), set("a\n  b", 2, 2))
    }

    @Test
    fun `ATX troca a sequência de cerquilhas e mantém o cursor no texto`() {
        assertEquals(HeadingChange("#### título", 7), set("## título", 5, 4))
        assertEquals(HeadingChange("# título", 3), set("### título", 5, 1))
        assertEquals(HeadingChange("  ## a", 5), set("  # a", 4, 2))
    }

    @Test
    fun `ATX com fechamento troca as duas sequências`() {
        assertEquals(HeadingChange("### a ###", 4), set("## a ##", 3, 3))
        assertEquals(HeadingChange("# a #", 3), set("## a ##", 7, 1))
    }

    @Test
    fun `título para parágrafo remove marcadores`() {
        assertEquals(HeadingChange("título", 2), set("## título", 5, 0))
        assertEquals(HeadingChange("a", 1), set("## a ##", 7, 0))
        assertEquals(HeadingChange("a", 0), set("## a ##", 0, 0))
        assertEquals(HeadingChange("Título", 6), set("Título\n===", 9, 0))
        assertEquals(HeadingChange("a", 1), set("a\n---", 1, 0))
    }

    @Test
    fun `mesmo nível alterna para parágrafo`() {
        assertEquals(HeadingChange("a", 1), set("## a", 4, 2))
        assertEquals(HeadingChange("Título", 3), set("Título\n===", 3, 1))
        assertEquals(HeadingChange("a", 0), set("a\n---", 0, 2))
    }

    @Test
    fun `setext continua setext nos níveis 1 e 2`() {
        assertEquals(HeadingChange("Título\n---", 3), set("Título\n===", 3, 2))
        assertEquals(HeadingChange("Título\n======", 3), set("Título\n------", 3, 1))
        assertEquals(HeadingChange("a\n=== ", 1), set("a\n--- ", 1, 1))
    }

    @Test
    fun `setext nos níveis 3 a 6 vira ATX`() {
        assertEquals(HeadingChange("### Título", 6), set("Título\n===", 2, 3))
        assertEquals(HeadingChange("###### a", 8), set("a\n---", 5, 6))
        assertEquals(HeadingChange("### a b", 6), set("a\nb\n---", 2, 3))
    }

    @Test
    fun `Ctrl+= aumenta o nível`() {
        assertEquals(HeadingChange("###### a", 7), up("a"))
        assertEquals(HeadingChange("# a", 3), up("## a", 4))
        assertEquals(HeadingChange("a\n===", 0), up("a\n---"))
        assertNull(up("# a"))
        assertNull(up("a\n==="))
    }

    @Test
    fun `Ctrl+- diminui o nível`() {
        assertEquals(HeadingChange("## a", 3), down("# a"))
        assertEquals(HeadingChange("a", 0), down("###### a"))
        assertEquals(HeadingChange("a\n---", 0), down("a\n==="))
        assertEquals(HeadingChange("### a", 4), down("a\n---"))
        assertNull(down("a"))
        assertNull(down("a\nb"))
    }

    @Test
    fun `Ctrl+= em parágrafo de várias linhas usa a linha do cursor`() {
        assertEquals(HeadingChange("a\n\n###### b", 10), up("a\nb", 2))
    }

    @Test
    fun `nada a fazer devolve null`() {
        assertNull(set("a", 0, 0))
        assertNull(set("a\nb", 0, 0))
        assertNull(set("a", 0, 7))
        assertNull(set("## a", 0, -1))
    }

    @Test
    fun `cerquilha sem espaço é parágrafo`() {
        assertEquals(HeadingChange("## #tag", 3), set("#tag", 0, 2))
    }
}
