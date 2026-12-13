package io.github.walterfr.jotmd.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EmojiTest {

    @Test
    fun `consulta por código`() {
        assertEquals("😄", emojiForShortcode("smile"))
        assertEquals("👍", emojiForShortcode("+1"))
        assertEquals("👍", emojiForShortcode("thumbsup"))
        assertEquals("👎", emojiForShortcode("-1"))
        assertEquals("🇧🇷", emojiForShortcode("brazil"))
        assertEquals("💯", emojiForShortcode("100"))
        assertNull(emojiForShortcode("naoexiste"))
        assertNull(emojiForShortcode("Smile"))
    }

    @Test
    fun `trechos com faixa incluindo os dois-pontos`() {
        val src = "oi :smile: e :tada:"
        assertEquals(listOf(3..9 to "😄", 13..18 to "🎉"), emojiShortcodeSpansIn(src))
        assertEquals(":smile:", src.substring(3..9))
    }

    @Test
    fun `código e cerca ignorados`() {
        assertEquals(emptyList(), emojiShortcodeSpansIn("`:smile:`"))
        assertEquals(emptyList(), emojiShortcodeSpansIn("```\n:smile:\n```"))
        assertEquals(1, emojiShortcodeSpansIn("`x` :fire:").size)
    }

    @Test
    fun `URL, horas e nomes desconhecidos ignorados`() {
        assertEquals(emptyList(), emojiShortcodeSpansIn("http://a:b:c"))
        assertEquals(emptyList(), emojiShortcodeSpansIn("x:smile:"))
        assertEquals(emptyList(), emojiShortcodeSpansIn("10:100:45"))
        assertEquals(emptyList(), emojiShortcodeSpansIn(":naoexiste: : smile :"))
    }

    @Test
    fun `códigos colados e após pontuação`() {
        assertEquals(listOf(0..6 to "😄", 7..12 to "😉"), emojiShortcodeSpansIn(":smile::wink:"))
        assertEquals(listOf(1..6 to "🔥"), emojiShortcodeSpansIn("(:fire:)"))
        // Código sem fechamento não atrapalha o seguinte.
        assertEquals(listOf(5..10 to "🔥"), emojiShortcodeSpansIn(":foo :fire:"))
    }
}
