package io.github.walterfr.jotmd.editor.ops

import io.github.walterfr.jotmd.core.BlockType
import io.github.walterfr.jotmd.core.extractMathBlock
import io.github.walterfr.jotmd.core.parse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Ctrl+Shift+K / Ctrl+Shift+M como o `Stylize.insertBlock` do Typora. */
class FenceOpsTest {

    private fun code(s: String, a: Int, b: Int = a, split: Boolean = true) =
        insertFencedBlock(s, a, b, split, "```", "```")

    private fun math(s: String, a: Int, b: Int = a, split: Boolean = true) =
        insertFencedBlock(s, a, b, split, "$$", "$$")

    @Test
    fun `cursor no meio parte o paragrafo em volta de cerca vazia`() {
        val r = code("ab", 1)
        assertEquals("a\n\n```\n\n```\n\nb", r.text)
        assertEquals(7, r.cursor) // linha vazia dentro da cerca
    }

    @Test
    fun `selecao vira o conteudo da cerca e cursor no fim dela`() {
        val r = code("um dois tres", 3, 7)
        assertEquals("um \n\n```\ndois\n```\n\n tres", r.text) // só quebras de linha são aparadas
        assertEquals(r.text.indexOf("dois") + 4, r.cursor)
    }

    @Test
    fun `selecao invertida e normalizada`() {
        assertEquals(code("um dois tres", 3, 7), code("um dois tres", 7, 3))
    }

    @Test
    fun `offsets fora do texto sao limitados`() {
        assertEquals(FenceInsert("abc\n\n```\n\n```", 9), code("abc", 99))
        assertEquals(FenceInsert("```\nabc\n```", 7), code("abc", -5, 99))
    }

    @Test
    fun `metades vazias somem`() {
        assertEquals(FenceInsert("```\n\n```\n\nabc", 4), code("abc", 0))
        assertEquals(FenceInsert("abc\n\n```\n\n```", 9), code("abc", 3))
        assertEquals(FenceInsert("```\n\n```", 4), code("", 0))
    }

    @Test
    fun `selecao multilinha`() {
        val r = code("a\nb\nc", 2, 3) // seleciona "b"
        assertEquals("a\n\n```\nb\n```\n\nc", r.text)
        val all = code("x\ny", 0, 3)
        assertEquals(FenceInsert("```\nx\ny\n```", 7), all)
    }

    @Test
    fun `titulo e dividido`() {
        val r = code("# Titulo", 4)
        assertEquals("# Ti\n\n```\n\n```\n\ntulo", r.text)
    }

    @Test
    fun `bloco matematico usa cifroes`() {
        val r = math("a x^2 b", 2, 5)
        assertEquals("a \n\n$$\nx^2\n$$\n\n b", r.text)
        assertEquals(r.text.indexOf("x^2") + 3, r.cursor)
    }

    @Test
    fun `bloco nao divisivel ganha cerca vazia depois e ignora selecao`() {
        val r = code("- item", 2, 4, split = false)
        assertEquals("- item\n\n```\n\n```", r.text)
        assertEquals(12, r.cursor)
        val m = math("> q", 0, 3, split = false)
        assertEquals(FenceInsert("> q\n\n$$\n\n$$", 8), m)
    }

    @Test
    fun `texto produzido reparseia como paragrafo cerca paragrafo`() {
        val types = parse(code("ab", 1).text, frontMatter = false).blocks.map { it.type }
        assertEquals(listOf(BlockType.PARAGRAPH, BlockType.CODE_FENCE, BlockType.PARAGRAPH), types)
        val sel = parse(code("um dois tres", 3, 7).text, frontMatter = false).blocks.map { it.type }
        assertEquals(listOf(BlockType.PARAGRAPH, BlockType.CODE_FENCE, BlockType.PARAGRAPH), sel)
    }

    @Test
    fun `bloco matematico produzido e reconhecido`() {
        val blocks = parse(math("a x^2 b", 2, 5).text, frontMatter = false).blocks
        assertEquals(3, blocks.size)
        assertEquals("x^2", assertNotNull(extractMathBlock(blocks[1].source)))
    }

    @Test
    fun `desfaz cercas`() {
        assertEquals("a\nb", unwrapFencedBlock("```kotlin\na\nb\n```"))
        assertEquals("x", unwrapFencedBlock("~~~\nx\n~~~"))
        assertEquals("x", unwrapFencedBlock("  ```\nx\n   ````"))
        assertEquals("", unwrapFencedBlock("```\n```"))
        assertEquals("", unwrapFencedBlock("```\n\n```"))
    }

    @Test
    fun `desfaz bloco matematico`() {
        assertEquals("x^2", unwrapFencedBlock("$$\nx^2\n$$"))
        assertEquals("x", unwrapFencedBlock("\$\$x\$\$"))
    }

    @Test
    fun `nao desfaz o que nao e cerca`() {
        assertNull(unwrapFencedBlock("```\nsem fim"))
        assertNull(unwrapFencedBlock("````\nx\n```")) // fechamento mais curto
        assertNull(unwrapFencedBlock("```\nx\n~~~")) // caractere diferente
        assertNull(unwrapFencedBlock("paragrafo"))
        assertNull(unwrapFencedBlock("antes\n```\nx\n```"))
        assertNull(unwrapFencedBlock("    ```\nx\n```")) // 4 espaços = código indentado
        assertNull(unwrapFencedBlock("$$\nx"))
    }
}
