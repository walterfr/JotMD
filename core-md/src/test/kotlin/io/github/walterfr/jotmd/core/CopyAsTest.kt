package io.github.walterfr.jotmd.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CopyAsTest {

    @Test
    fun `fragmento HTML sem documento nem CSS`() {
        val html = markdownToHtmlFragment("# Título\n\nUm **forte**.")
        assertFalse(html.contains("<html"))
        assertFalse(html.contains("<style"))
        assertFalse(html.contains("id=\"write\""))
        assertTrue(html.startsWith("<h1"), html)
        assertTrue(html.endsWith("<p>Um <strong>forte</strong>.</p>"), html)
    }

    @Test
    fun `fragmento HTML de trecho vazio`() {
        assertEquals("", markdownToHtmlFragment(""))
    }

    @Test
    fun `fragmento HTML de trecho parcial`() {
        assertEquals("<p>meio <em>de</em> frase</p>", markdownToHtmlFragment("meio *de* frase"))
    }

    @Test
    fun `texto puro remove marcadores de bloco`() {
        assertEquals("Título\n\nSub", markdownToPlainText("# Título\n\n## Sub"))
        assertEquals("Setext", markdownToPlainText("Setext\n==="))
        assertEquals("citação\nsegue", markdownToPlainText("> citação\n> segue"))
        assertEquals("um\ndois", markdownToPlainText("- um\n- dois"))
        assertEquals("um\ndois", markdownToPlainText("1. um\n2. dois"))
        assertEquals("feito\naberto", markdownToPlainText("- [x] feito\n- [ ] aberto"))
    }

    @Test
    fun `texto puro remove enfase aninhada`() {
        assertEquals("a b c d e", markdownToPlainText("a **b *c* d** e"))
        assertEquals("riscado e realce e sub", markdownToPlainText("~~riscado~~ e ==realce== e <u>sub</u>"))
        assertEquals("x _y_ z", markdownToPlainText("x `_y_` z"))
    }

    @Test
    fun `texto puro preserva pontuacao literal`() {
        assertEquals("2*3=6", markdownToPlainText("2*3=6"))
        assertEquals("a (b) c", markdownToPlainText("a (b) c"))
        assertEquals("a * b _ c [d]", markdownToPlainText("a * b _ c [d]"))
        assertEquals("1*2", markdownToPlainText("1\\*2"))
        assertEquals("nota[^1]", markdownToPlainText("nota[^1]"))
    }

    @Test
    fun `texto puro de links e imagens`() {
        assertEquals("veja site aqui", markdownToPlainText("veja [site](https://x.y \"t\") aqui"))
        assertEquals("foto", markdownToPlainText("![foto](img.png)"))
        assertEquals("https://x.y", markdownToPlainText("<https://x.y>"))
        assertEquals("ref", markdownToPlainText("[ref][1]\n\n[1]: https://x.y"))
    }

    @Test
    fun `texto puro de tabela usa tab`() {
        assertEquals(
            "A\tB\n1\t2\n3\t4",
            markdownToPlainText("| A | B |\n|---|:-:|\n| 1 | **2** |\n| 3 | 4 |"),
        )
    }

    @Test
    fun `texto puro de codigo mantem conteudo`() {
        assertEquals("val x = *1*\n  y", markdownToPlainText("```kotlin\nval x = *1*\n  y\n```"))
        assertEquals("a == b ==", markdownToPlainText("```\na == b ==\n```"))
        assertEquals("", markdownToPlainText("```\n```"))
        assertEquals("code\n  more", markdownToPlainText("    code\n      more"))
    }

    @Test
    fun `texto puro mantem paragrafos e remove comentarios`() {
        assertEquals("um\n\ndois", markdownToPlainText("um\n\ndois"))
        assertEquals("a  b", markdownToPlainText("a <!-- nota --> b"))
        assertEquals("", markdownToPlainText("<!-- só comentário -->"))
    }
}
