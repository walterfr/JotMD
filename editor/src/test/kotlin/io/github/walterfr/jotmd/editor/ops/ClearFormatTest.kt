package io.github.walterfr.jotmd.editor.ops

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** Limpar formatação `Ctrl+\` do Typora (ver DESIGN.md, "7. Rodada de 2026-12-02"). */
class ClearFormatTest {

    private fun clear(s: String) = clearInlineFormat(s)

    @Test
    fun `negrito e italico com asterisco e sublinhado`() {
        assertEquals("a b c d", clear("**a** __b__ *c* _d_"))
    }

    @Test
    fun `riscado`() {
        assertEquals("x y", clear("~~x~~ y"))
    }

    @Test
    fun `codigo inline com qualquer numero de crases`() {
        assertEquals("x e a`b e `a`", clear("`x` e ``a`b`` e `` `a` ``"))
    }

    @Test
    fun `sublinhado html`() {
        assertEquals("ver isto", clear("ver <u>isto</u>"))
    }

    @Test
    fun `marca texto sobrescrito e subscrito`() {
        assertEquals("ver H2O e X2", clear("==ver== H~2~O e X^2^"))
    }

    @Test
    fun `links inline referencia e autolink`() {
        assertEquals("site", clear("[site](https://a.b \"titulo\")"))
        assertEquals("site", clear("[site][ref]"))
        assertEquals("https://a.b", clear("<https://a.b>"))
    }

    @Test
    fun `aninhamento`() {
        assertEquals("x", clear("***x***"))
        assertEquals("a b c", clear("**a *b* c**"))
        assertEquals("x", clear("[**x**](u)"))
        assertEquals("a b", clear("~~**a** `b`~~"))
    }

    @Test
    fun `pontuacao literal sobrevive`() {
        for (s in listOf("2*3=6", "a (b) c", "x_y_z", "~ approx", "a ^ b", "x == y", "use * e _ soltos")) {
            assertSame(s, clear(s), s)
        }
    }

    @Test
    fun `trechos preservados ficam intactos`() {
        for (
            s in listOf(
                "![alt *x*](img.png)",
                "math \$a*b*c\$ fim",
                "<!-- **nota** -->",
                "ref[^id] aqui",
                "[[nota|alias]]",
                "#tag_com_traco",
                "\\*nao\\*",
            )
        ) {
            assertSame(s, clear(s), s)
        }
    }

    @Test
    fun `preservados convivem com formatacao ao redor`() {
        assertEquals("a ![i](p.png) b \$x\$ c[^1]", clear("**a** ![i](p.png) *b* \$x\$ `c`[^1]"))
    }

    @Test
    fun `bloco de codigo volta inalterado`() {
        val fence = "```kotlin\nval x = **a**\n```"
        assertSame(fence, clear(fence))
        val indented = "    **a** `b`"
        assertSame(indented, clear(indented))
    }

    @Test
    fun `marcadores de bloco ficam`() {
        assertEquals("# Titulo forte", clear("# Titulo **forte**"))
        assertEquals("Titulo\n======", clear("*Titulo*\n======"))
        assertEquals("- a\n- b\n- c", clear("- **a**\n- *b*\n- `c`"))
        assertEquals("1. a\n2. b", clear("1. ~~a~~\n2. [b](u)"))
        assertEquals("> a\n> b", clear("> **a**\n> _b_"))
        assertEquals("- [ ] a\n- [x] b", clear("- [ ] **a**\n- [x] ==b=="))
        assertEquals("| a | b |\n|---|:-:|\n| c | d |", clear("| **a** | b |\n|---|:-:|\n| `c` | [d](u) |"))
    }

    @Test
    fun `idempotente`() {
        val samples = listOf(
            "**a *b* c** [x](u) `y` ==z== ~~w~~ <u>v</u> H~2~O X^2^",
            "- **a**\n- [ ] *b*",
            "*Titulo*\n======",
        )
        for (s in samples) {
            val once = clear(s)
            assertSame(once, clear(once), s)
        }
    }
}
