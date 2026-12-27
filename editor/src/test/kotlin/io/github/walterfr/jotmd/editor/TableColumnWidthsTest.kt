package io.github.walterfr.jotmd.editor

import kotlin.test.Test
import kotlin.test.assertEquals

class TableColumnWidthsTest {

    @Test
    fun `sobra repartida na proporção e soma exata`() {
        val widths = tableColumnWidths(listOf(100, 300), available = 801)
        assertEquals(listOf(200, 601), widths)
        assertEquals(801, widths.sum())
    }

    @Test
    fun `tabela larga mantém largura natural`() {
        assertEquals(listOf(500, 600), tableColumnWidths(listOf(500, 600), available = 800))
        assertEquals(listOf(50), tableColumnWidths(listOf(50), available = 0))
    }
}
