package io.github.walterfr.jotmd.editor.ops

import io.github.walterfr.jotmd.editor.EditorState
import io.github.walterfr.jotmd.editor.fenceOf
import io.github.walterfr.jotmd.editor.inlineText
import io.github.walterfr.jotmd.editor.listRows
import kotlin.test.assertEquals
import kotlin.test.Test

class TapMappingTest {

    /** Toca antes de [needle] no renderizado e devolve o fonte a partir do cursor. */
    private fun tapBefore(source: String, needle: String): String {
        val rendered = inlineText(source).text
        return source.substring(renderedToSourceOffset(rendered, source, rendered.indexOf(needle)))
    }

    private fun tapAfter(source: String, needle: String): Int {
        val rendered = inlineText(source).text
        return renderedToSourceOffset(rendered, source, rendered.indexOf(needle) + needle.length)
    }

    @Test
    fun `negrito`() {
        val source = "um **negrito** aqui"
        assertEquals("grito** aqui", tapBefore(source, "grito"))
        assertEquals("negrito** aqui", tapBefore(source, "negrito"))
        assertEquals(source.indexOf("** aqui"), tapAfter(source, "negrito"))
        assertEquals("qui", tapBefore(source, "qui"))
    }

    @Test
    fun `link nao casa com letras da url`() {
        val source = "veja [a](http://agora.com) agora"
        assertEquals("gora", tapBefore(source, "gora"))
        assertEquals(source.indexOf("](http"), tapAfter(source, "veja a"))
    }

    @Test
    fun `wikilink com apelido e tag html`() {
        assertEquals("elido]] fim", tapBefore("[[alvo|apelido]] fim", "elido"))
        assertEquals("nder</u>", tapBefore("<u>under</u>", "nder"))
    }

    @Test
    fun `titulo`() {
        assertEquals("X", tapBefore("## X", "X"))
        assertEquals(4, tapAfter("## X", "X"))
    }

    @Test
    fun `citacao multi-linha`() {
        assertEquals("dois", tapBefore("> um\n> dois", "dois"))
    }

    @Test
    fun `item de lista cai na linha dele`() {
        val source = "- a\n- [ ] b"
        val row = listRows(source)[1]
        val from = row.sourceStart!!
        assertEquals(source.length, from + renderedToSourceOffset(row.content.text, source.substring(from), 1))
        assertEquals("b", source.substring(from + renderedToSourceOffset(row.content.text, source.substring(from), 0)))
    }

    @Test
    fun `codigo cercado`() {
        val source = "```kotlin\nval a = 1\nval b = 2\n```"
        val code = fenceOf(source).code
        val from = source.indexOf('\n') + 1
        val offset = from + renderedToSourceOffset(code, source.substring(from), code.indexOf("b ="))
        assertEquals(source.indexOf("b ="), offset)
    }

    @Test
    fun `sem correspondencia cai no fim`() {
        assertEquals(3, renderedToSourceOffset("zzz", "abc", 2))
    }

    @Test
    fun `focus aceita offset e mantem o padrao`() {
        val state = EditorState("abc")
        state.focus(state.doc.blocks[0], 1)
        assertEquals(1, state.editValue.selection.start)
        assertEquals(state.doc.blocks[0].id, state.lastFocusedId)
        state.release(state.doc.blocks[0].id)
        state.focus(state.doc.blocks[0])
        assertEquals(3, state.editValue.selection.start)
    }
}
