package io.github.walterfr.jotmd

import kotlin.test.Test
import kotlin.test.assertEquals

class RecentFilesTest {

    private fun f(i: Int) = RecentFile("content://doc/$i", "nota$i.md")

    @Test
    fun `mais recente primeiro sem duplicar`() {
        val list = pushRecentFile(pushRecentFile(pushRecentFile(emptyList(), f(1)), f(2)), f(1))
        assertEquals(listOf(f(1), f(2)), list)
    }

    @Test
    fun `limite de 10`() {
        val list = (1..12).fold(emptyList<RecentFile>()) { acc, i -> pushRecentFile(acc, f(i)) }
        assertEquals(RECENT_FILES_MAX, list.size)
        assertEquals(f(12), list.first())
        assertEquals(f(3), list.last())
    }

    @Test
    fun `remove uri que falhou ao abrir`() {
        assertEquals(listOf(f(2)), removeRecentFile(listOf(f(1), f(2)), f(1).uri))
    }

    @Test
    fun `codifica e decodifica`() {
        val list = listOf(f(1), RecentFile("content://x", "com\ttab"))
        assertEquals(listOf(f(1), RecentFile("content://x", "com tab")), decodeRecentFiles(encodeRecentFiles(list)))
        assertEquals(emptyList(), decodeRecentFiles(null))
        assertEquals(listOf(f(1)), decodeRecentFiles("${f(1).uri}\t${f(1).name}\n${f(1).uri}\toutro\n\n"))
    }
}
