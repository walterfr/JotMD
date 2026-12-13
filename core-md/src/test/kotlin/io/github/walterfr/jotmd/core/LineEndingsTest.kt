package io.github.walterfr.jotmd.core

import kotlin.test.Test
import kotlin.test.assertEquals

class LineEndingsTest {

    @Test
    fun `detecta final predominante`() {
        assertEquals(LineEnding.LF, detectLineEnding(""))
        assertEquals(LineEnding.LF, detectLineEnding("sem quebra"))
        assertEquals(LineEnding.LF, detectLineEnding("a\nb\n"))
        assertEquals(LineEnding.CRLF, detectLineEnding("a\r\nb\r\n"))
        assertEquals(LineEnding.CRLF, detectLineEnding("a\r\nb\r\nc\n"))
        assertEquals(LineEnding.LF, detectLineEnding("a\r\nb\nc\n"))
        // Empate vira LF.
        assertEquals(LineEnding.LF, detectLineEnding("a\r\nb\n"))
    }

    @Test
    fun `converte CRLF misto e CR solto`() {
        val mixed = "a\r\nb\nc\rd\r\n"
        assertEquals("a\nb\nc\nd\n", convertLineEndings(mixed, LineEnding.LF))
        assertEquals("a\r\nb\r\nc\r\nd\r\n", convertLineEndings(mixed, LineEnding.CRLF))
        assertEquals("", convertLineEndings("", LineEnding.CRLF))
    }

    @Test
    fun `conversao preserva BOM no inicio`() {
        assertEquals("﻿---\r\nx: 1\r\n---\r\n", convertLineEndings("﻿---\nx: 1\n---\n", LineEnding.CRLF))
    }

    @Test
    fun `quebra final so quando falta`() {
        assertEquals("", ensureFinalNewline(""))
        assertEquals("a\n", ensureFinalNewline("a"))
        assertEquals("a\r\nb\r\n", ensureFinalNewline("a\r\nb"))
        assertEquals("a\n", ensureFinalNewline("a\n"))
        assertEquals("a\n\n\n", ensureFinalNewline("a\n\n\n"))
        assertEquals("a\r\n", ensureFinalNewline("a\r\n"))
    }
}
