package io.github.walterfr.jotmd.core

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class TextEncodingTest {

    @Test
    fun `decodifica UTF-8 valido mantendo charset UTF-8`() {
        val raw = "Olá, coração 🎉\n".toByteArray(Charsets.UTF_8)
        val decoded = decodeTextPreservingEncoding(raw)
        assertEquals("Olá, coração 🎉\n", decoded.text)
        assertEquals(Charsets.UTF_8, decoded.charset)
    }

    @Test
    fun `decodifica UTF-8 com BOM mantendo charset UTF-8`() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val raw = bom + "# Título\n".toByteArray(Charsets.UTF_8)
        val decoded = decodeTextPreservingEncoding(raw)
        assertEquals("\uFEFF# Título\n", decoded.text)
        assertEquals(Charsets.UTF_8, decoded.charset)
    }

    @Test
    fun `decodifica Latin-1 e Windows-1252 sem gerar U+FFFD`() {
        val sample = "café São"
        val raw = sample.toByteArray(WINDOWS_1252)
        val decoded = decodeTextPreservingEncoding(raw)
        assertEquals(sample, decoded.text)
        assertEquals(WINDOWS_1252, decoded.charset)
        assertFalse('\uFFFD' in decoded.text)
    }

    @Test
    fun `roundtrip de edicao em Windows-1252 preserva bytes originais`() {
        val original = "café São"
        val raw = original.toByteArray(WINDOWS_1252)
        val decoded = decodeTextPreservingEncoding(raw)
        val edited = "${decoded.text} Paulo"
        val reencoded = encodeTextWithCharset(edited, decoded.charset)
        assertContentEquals(edited.toByteArray(WINDOWS_1252), reencoded)
    }

    @Test
    fun `promove para UTF-8 com seguranca ao adicionar emoji ou CJK em nota Windows-1252`() {
        val decoded = decodeTextPreservingEncoding("café São".toByteArray(WINDOWS_1252))
        assertEquals(WINDOWS_1252, decoded.charset)

        val withEmoji = "${decoded.text} 🎉"
        assertContentEquals(
            withEmoji.toByteArray(Charsets.UTF_8),
            encodeTextWithCharset(withEmoji, decoded.charset),
        )

        val withCjk = "${decoded.text} 日本語"
        assertContentEquals(
            withCjk.toByteArray(Charsets.UTF_8),
            encodeTextWithCharset(withCjk, decoded.charset),
        )
    }
}
