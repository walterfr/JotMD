package io.github.walterfr.jotmd

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExternalChangeTest {

    private val old = FileStamp(modified = 1_000, size = 3)
    private val new = FileStamp(modified = 2_000, size = 5)

    @Test
    fun `sem carimbo ou com carimbo igual nao le o arquivo`() {
        val read = { error("não devia ler") }
        assertFalse(isExternalChange(null, new, "abc", read))
        assertFalse(isExternalChange(old, null, "abc", read))
        assertFalse(isExternalChange(old, old.copy(), "abc", read))
    }

    @Test
    fun `carimbo mudou e conteudo tambem e conflito`() {
        assertTrue(isExternalChange(old, new, "abc") { "outro" })
        assertTrue(isExternalChange(old, new, "abc") { null })
    }

    @Test
    fun `carimbo mudou com o mesmo conteudo nao e conflito`() {
        assertFalse(isExternalChange(old, new, "abc") { "abc" })
        // Gravado com "nova linha no final ao salvar".
        assertFalse(isExternalChange(old, new, "abc") { "abc\n" })
    }

    @Test
    fun `conflito fica na aba e some ao vincular arquivo`() {
        val manager = TabManager()
        val id = manager.activeTabId
        manager.updateConflict(id, true)
        manager.updateSaveState(id, saveFailed = true)
        assertTrue(manager.activeTab.externalConflict)
        manager.bindFile(id, "content://x", "x.md")
        assertEquals(false, manager.activeTab.externalConflict)
    }
}
