package io.github.walterfr.jotmd.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrlfParseTest {

    @Test
    fun `paragrafos com CRLF nao deixam CR no fim de source e fazem roundtrip`() {
        val text = "Primeiro parágrafo.\r\n\r\nSegundo parágrafo.\r\n\r\nTerceiro.\r\n"
        val doc = parse(text)
        assertEquals(3, doc.blocks.size)
        for (block in doc.blocks) {
            assertFalse(block.source.endsWith('\r'), "source terminou em CR: ${block.source}")
        }
        assertEquals("Primeiro parágrafo.", doc.blocks[0].source)
        assertEquals("\r\n\r\n", doc.blocks[0].trailing)
        assertEquals("Terceiro.", doc.blocks[2].source)
        assertEquals("\r\n", doc.blocks[2].trailing)
        assertEquals(text, serialize(doc))
    }

    @Test
    fun `headings listas e codigo com CRLF preservam fronteiras e roundtrip`() {
        val text = "\r\n\r\n# Título\r\n\r\n- item 1\r\n- item 2\r\n\r\n```kt\r\nval x = 1\r\n```\r\n"
        val doc = parse(text)
        assertEquals("\r\n\r\n", doc.leading)
        assertEquals(listOf(BlockType.HEADING, BlockType.UNORDERED_LIST, BlockType.CODE_FENCE), doc.blocks.map { it.type })
        for (block in doc.blocks) {
            assertFalse(block.source.endsWith('\r'), "source terminou em CR: ${block.source}")
        }
        assertEquals("# Título", doc.blocks[0].source)
        assertEquals("- item 1\r\n- item 2", doc.blocks[1].source)
        assertEquals("```kt\r\nval x = 1\r\n```", doc.blocks[2].source)
        assertEquals(text, serialize(doc))
    }

    @Test
    fun `front matter com CRLF e BOM preserva fronteiras e roundtrip`() {
        val text = "\uFEFF---\r\ntitle: Nota\r\ntags: [a, b]\r\n---\r\n\r\n# Cabeçalho\r\n\r\nCorpo.\r\n"
        val doc = parse(text)
        assertEquals("\uFEFF", doc.leading)
        assertEquals(
            listOf(BlockType.FRONT_MATTER, BlockType.HEADING, BlockType.PARAGRAPH),
            doc.blocks.map { it.type },
        )
        for (block in doc.blocks) {
            assertFalse(block.source.endsWith('\r'), "source terminou em CR: ${block.source}")
        }
        assertEquals("\r\n\r\n", doc.blocks[0].trailing)
        assertEquals("# Cabeçalho", doc.blocks[1].source)
        assertEquals(text, serialize(doc))
    }

    @Test
    fun `exportToPdfWithReport conta caracteres nao WinAnsi e aceita i18n`() {
        val cjk = exportToPdfWithReport("Texto 日本語")
        assertTrue(cjk.unsupportedCharCount >= 3)
        assertTrue(cjk.bytes.decodeToString().startsWith("%PDF-1.4"))

        val latin = exportToPdfWithReport("Olá, café São €10? Sim!")
        assertEquals(0, latin.unsupportedCharCount)

        val english = exportToPdfWithReport(
            markdown = "[TOC]\n\n# Overview\n\nBody text.",
            title = "English Doc",
            outlineHeading = "Outline",
            pageFooter = { p, t -> "Page $p of $t" },
        )
        assertEquals(0, english.unsupportedCharCount)
        val pdfText = english.bytes.toString(Charsets.ISO_8859_1)
        assertTrue(pdfText.contains("(Outline) Tj"))
        assertTrue(pdfText.contains("Page 1 of 1"))
    }
}
