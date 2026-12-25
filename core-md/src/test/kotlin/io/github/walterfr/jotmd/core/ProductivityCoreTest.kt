package io.github.walterfr.jotmd.core

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProductivityCoreTest {

    @Test
    fun `dailyNote gera nome e conteudo inicial no formato ISO`() {
        val date = LocalDate.of(2026, 3, 7)
        assertEquals("2026-03-07.md", dailyNoteFilename(date))
        assertEquals("# 2026-03-07\n\n", dailyNoteInitialContent(date))
    }

    @Test
    fun `expandTemplate substitui marcadores literalmente sem erro de regex`() {
        val dt = LocalDateTime.of(2026, 12, 25, 9, 5)
        val template = "# {{title}}\nData: {{date}} | Hora: {{time}} | Carimbo: {{datetime}}"
        val trickyTitle = "C:\\notas\\$1 \\0 \${grupo} {{date}}"

        val result = expandTemplate(template, title = trickyTitle, dateTime = dt)

        assertEquals(
            "# C:\\notas\\$1 \\0 \${grupo} {{date}}\nData: 2026-12-25 | Hora: 09:05 | Carimbo: 2026-12-25 09:05",
            result,
        )
    }

    @Test
    fun `contentFingerprint e deterministico e distingue textos`() {
        val h1 = contentFingerprint("Olá, JotMD!")
        val h2 = contentFingerprint("Olá, JotMD!")
        val h3 = contentFingerprint("Olá, JotMD?")
        val empty = contentFingerprint("")

        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
        assertNotEquals(0, empty)
    }

    @Test
    fun `ScrollPositionStore salva restaura valida hash e faz eviccao LRU`() {
        val store = ScrollPositionStore(maxEntries = 2)
        val hashA = contentFingerprint("texto A")
        val hashB = contentFingerprint("texto B")
        val hashC = contentFingerprint("texto C")

        store.save("   ", 3, 10, hashA)
        assertTrue(store.entries().isEmpty())

        store.save("a.md", -4, -12, hashA)
        store.save("b.md", 2, 48, hashB)

        val restoredA = store.restore("a.md", hashA)
        assertEquals(ScrollPosition(0, 0, hashA), restoredA)
        assertNull(store.restore("a.md", contentFingerprint("alterado")))

        // a.md foi acessada por ultimo, entao b.md e a mais antiga e deve ser removida ao inserir c.md
        store.save("c.md", 5, 120, hashC)
        assertNull(store.restore("b.md", hashB))
        assertEquals(ScrollPosition(0, 0, hashA), store.restore("a.md", hashA))
        assertEquals(ScrollPosition(5, 120, hashC), store.restore("c.md", hashC))
    }

    @Test
    fun `ScrollPositionStore serializa chaves com caracteres especiais e ignora linhas invalidas`() {
        val store = ScrollPositionStore(maxEntries = 10)
        val specialKey = "pasta/nota:\tcom espaço\ne quebra"
        val hash1 = contentFingerprint("conteudo 1")
        val hash2 = contentFingerprint("conteudo 2")

        store.save(specialKey, 7, 35, hash1)
        store.save("normal.md", 1, 0, hash2)

        val serialized = store.serialize()
        val withGarbage = buildString {
            appendLine("")
            appendLine("linha-sem-tabs")
            appendLine("%%%nao-base64%%%\t1\t2\t3")
            appendLine("dGVzdGU\tnaoInt\t2\t3")
            appendLine("   \t1\t2\t3")
            append(serialized)
        }

        val parsed = ScrollPositionStore.parse(withGarbage, maxEntries = 10)
        assertEquals(2, parsed.entries().size)
        assertEquals(ScrollPosition(7, 35, hash1), parsed.restore(specialKey, hash1))
        assertEquals(ScrollPosition(1, 0, hash2), parsed.restore("normal.md", hash2))
        assertTrue(ScrollPositionStore.parse(null).entries().isEmpty())
    }

    @Test
    fun `readingProgress trata lista vazia parcial e fim do documento`() {
        assertEquals(0f, readingProgress(0, 0, 0))
        assertEquals(0f, readingProgress(2, 5, -3))
        assertEquals(1f, readingProgress(0, 10, 10))
        assertEquals(1f, readingProgress(0, 15, 10))
        assertEquals(1f, readingProgress(7, 4, 10))
        assertEquals(0.5f, readingProgress(2, 3, 10))
        assertEquals(0f, readingProgress(0, 0, 10))
    }

    @Test
    fun `FavoritesStore alterna preservando ordem e faz roundtrip CRLF e LF`() {
        var favs = setOf<String>()
        favs = toggleFavorite(favs, "  ")
        assertTrue(favs.isEmpty())

        favs = toggleFavorite(favs, "notas/a.md")
        favs = toggleFavorite(favs, "notas/b.md")
        favs = toggleFavorite(favs, "notas/c.md")
        assertEquals(listOf("notas/a.md", "notas/b.md", "notas/c.md"), favs.toList())

        favs = toggleFavorite(favs, "notas/b.md")
        assertEquals(listOf("notas/a.md", "notas/c.md"), favs.toList())

        val serialized = serializeFavorites(favs + "   ")
        assertEquals("notas/a.md\nnotas/c.md", serialized)

        val parsed = parseFavorites("  notas/a.md \r\n\r\n  notas/c.md  \n ")
        assertEquals(listOf("notas/a.md", "notas/c.md"), parsed.toList())
        assertTrue(parseFavorites(null).isEmpty())
    }
}
