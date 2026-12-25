package io.github.walterfr.jotmd.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WidgetRenderTest {

    @Test
    fun `ignora front matter e hr e extrai titulos listas e tarefas`() {
        val md = """
            ---
            title: Teste
            ---

            # Nota do Dia

            Primeiro parágrafo
            segunda linha

            ---

            - [ ] Comprar café
            - [x] Revisar PR
            - Item comum
              - Subitem
        """.trimIndent()

        val lines = widgetLinesOf(md)
        assertEquals(
            listOf(
                WidgetLine(text = "Nota do Dia", isHeading = true),
                WidgetLine(text = "Primeiro parágrafo"),
                WidgetLine(text = "segunda linha"),
                WidgetLine(text = "Comprar café", isTask = true, checked = false, blockIndex = 4, itemIndex = 0),
                WidgetLine(text = "Revisar PR", isTask = true, checked = true, blockIndex = 4, itemIndex = 1),
                WidgetLine(text = "• Item comum"),
                WidgetLine(text = "  • Subitem"),
            ),
            lines,
        )
    }

    @Test
    fun `respeita limite maxLines`() {
        val md = """
            # Título

            - [ ] Tarefa 1
            - [ ] Tarefa 2
            - [ ] Tarefa 3
            - [ ] Tarefa 4
        """.trimIndent()

        val lines = widgetLinesOf(md, maxLines = 3)
        assertEquals(3, lines.size)
        assertTrue(lines[0].isHeading)
        assertEquals("Tarefa 1", lines[1].text)
        assertEquals("Tarefa 2", lines[2].text)
        assertEquals(emptyList(), widgetLinesOf(md, maxLines = 0))
    }

    @Test
    fun `toggleWidgetTask alterna checkbox preservando CRLF byte a byte`() {
        val md = "---\r\ntitle: Diário\r\n---\r\n\r\n# Hoje\r\n\r\n- [ ] Tarefa A\r\n- [x] Tarefa B\r\n- Item comum\r\n"
        val lines = widgetLinesOf(md)
        val firstTask = lines.first { it.isTask && !it.checked }
        val secondTask = lines.first { it.isTask && it.checked }

        val checked = toggleWidgetTask(md, firstTask.blockIndex, firstTask.itemIndex)
        assertEquals(
            "---\r\ntitle: Diário\r\n---\r\n\r\n# Hoje\r\n\r\n- [x] Tarefa A\r\n- [x] Tarefa B\r\n- Item comum\r\n",
            checked,
        )

        val unchecked = toggleWidgetTask(checked!!, secondTask.blockIndex, secondTask.itemIndex)
        assertEquals(
            "---\r\ntitle: Diário\r\n---\r\n\r\n# Hoje\r\n\r\n- [x] Tarefa A\r\n- [ ] Tarefa B\r\n- Item comum\r\n",
            unchecked,
        )
        assertFalse(widgetLinesOf(unchecked!!).first { it.text == "Tarefa B" }.checked)
    }

    @Test
    fun `toggleWidgetTask devolve null para indices invalidos ou item sem checkbox`() {
        val md = "# Título\n\n- [ ] Tarefa\n- Item normal\n"
        val lines = widgetLinesOf(md)
        val task = lines.first { it.isTask }

        assertNull(toggleWidgetTask(md, -1, 0))
        assertNull(toggleWidgetTask(md, 99, 0))
        assertNull(toggleWidgetTask(md, 0, 0))
        assertNull(toggleWidgetTask(md, task.blockIndex, 1))
        assertNull(toggleWidgetTask(md, task.blockIndex, 99))
    }
}
