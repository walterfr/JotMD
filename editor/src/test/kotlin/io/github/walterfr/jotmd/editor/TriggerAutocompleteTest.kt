package io.github.walterfr.jotmd.editor

import io.github.walterfr.jotmd.core.emojiSuggestions
import io.github.walterfr.jotmd.editor.ops.ActiveTrigger
import io.github.walterfr.jotmd.editor.ops.AutocompleteItem
import io.github.walterfr.jotmd.editor.ops.TriggerKind
import io.github.walterfr.jotmd.editor.ops.applyAutocomplete
import io.github.walterfr.jotmd.editor.ops.defaultSlashItems
import io.github.walterfr.jotmd.editor.ops.detectTrigger
import io.github.walterfr.jotmd.editor.ops.suggestionsFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TriggerAutocompleteTest {

    @Test
    fun detectSlashTriggers() {
        assertEquals(ActiveTrigger(TriggerKind.SLASH, 0, ""), detectTrigger("/", 1))
        assertEquals(ActiveTrigger(TriggerKind.SLASH, 0, "h2"), detectTrigger("/h2", 3))
        assertEquals(ActiveTrigger(TriggerKind.SLASH, 2, "h2"), detectTrigger("  /h2", 5))
        assertEquals(ActiveTrigger(TriggerKind.SLASH, 4, "code"), detectTrigger("abc\n/code", 9))
        assertNull(detectTrigger("texto /h2", 9))
    }

    @Test
    fun detectWikilinkTriggers() {
        assertEquals(ActiveTrigger(TriggerKind.WIKILINK, 0, ""), detectTrigger("[[", 2))
        assertEquals(ActiveTrigger(TriggerKind.WIKILINK, 0, "Nota"), detectTrigger("[[Nota", 6))
        assertEquals(ActiveTrigger(TriggerKind.WIKILINK, 4, "ab"), detectTrigger("ver [[ab", 8))
        assertNull(detectTrigger("[[Nota]]", 8))
        assertNull(detectTrigger("[[\nNota", 7))
        // Prioridade: `[[` aberto vence `/`, `:` e `#`.
        assertEquals(TriggerKind.WIKILINK, detectTrigger("[[#tag", 6)?.kind)
    }

    @Test
    fun detectTagTriggersAndIgnoreHeadings() {
        assertEquals(ActiveTrigger(TriggerKind.TAG, 0, ""), detectTrigger("#", 1))
        assertEquals(ActiveTrigger(TriggerKind.TAG, 0, "tag"), detectTrigger("#tag", 4))
        assertEquals(ActiveTrigger(TriggerKind.TAG, 6, "ação"), detectTrigger("texto #ação", 11))
        assertNull(detectTrigger("## heading", 10))
        assertNull(detectTrigger("##", 2))
        assertNull(detectTrigger("# heading", 9))
    }

    @Test
    fun detectEmojiTriggersAndIgnoreUrlsOrTimes() {
        assertEquals(ActiveTrigger(TriggerKind.EMOJI, 0, "ro"), detectTrigger(":ro", 3))
        assertEquals(ActiveTrigger(TriggerKind.EMOJI, 4, "ro"), detectTrigger("olá :ro", 7))
        assertEquals(ActiveTrigger(TriggerKind.EMOJI, 1, "ro"), detectTrigger("(:ro", 4))
        assertEquals(ActiveTrigger(TriggerKind.EMOJI, 1, "ro"), detectTrigger("[:ro", 4))
        assertNull(detectTrigger(":r", 2))
        assertNull(detectTrigger("http://a:bc", 11))
        assertNull(detectTrigger("10:30", 5))
        assertNull(detectTrigger("::ro", 4))
    }

    @Test
    fun detectTriggerRejectsOutOfBoundsCursor() {
        assertNull(detectTrigger("abc", -1))
        assertNull(detectTrigger("abc", 4))
    }

    @Test
    fun suggestionsForAllKindsRespectLimitAndRanking() {
        val slash = suggestionsFor(
            ActiveTrigger(TriggerKind.SLASH, 0, "h"),
            noteNames = emptyList(),
            tags = emptyList(),
            limit = 2,
        )
        assertEquals(2, slash.size)
        assertTrue(slash.all { it.label.contains("h", ignoreCase = true) || it.detail.contains("h", ignoreCase = true) })

        val wiki = suggestionsFor(
            ActiveTrigger(TriggerKind.WIKILINK, 0, "no"),
            noteNames = listOf("", "  ", "Minha Nota", "Notas", "Nota Diária", "Notas", "Outra"),
            tags = emptyList(),
            limit = 2,
        )
        assertEquals(listOf("Notas", "Nota Diária"), wiki.map { it.label })
        assertEquals(listOf("[[Notas]]", "[[Nota Diária]]"), wiki.map { it.replacement })

        val wikiAll = suggestionsFor(
            ActiveTrigger(TriggerKind.WIKILINK, 0, "no"),
            noteNames = listOf("Minha Nota", "Notas", "Nota Diária"),
            tags = emptyList(),
            limit = 8,
        )
        assertEquals(listOf("Notas", "Nota Diária", "Minha Nota"), wikiAll.map { it.label })

        val tagItems = suggestionsFor(
            ActiveTrigger(TriggerKind.TAG, 0, "dev"),
            noteNames = emptyList(),
            tags = listOf("projeto-dev", "#DevOps", "dev", "DevOps", "#mobile", " "),
            limit = 3,
        )
        assertEquals(listOf("#DevOps", "#dev", "#projeto-dev"), tagItems.map { it.label })
        assertEquals(listOf("#DevOps ", "#dev ", "#projeto-dev "), tagItems.map { it.replacement })

        val expectedEmoji = emojiSuggestions("rock", limit = 4)
        val emojiItems = suggestionsFor(
            ActiveTrigger(TriggerKind.EMOJI, 0, "rock"),
            noteNames = emptyList(),
            tags = emptyList(),
            limit = 4,
        )
        assertEquals(expectedEmoji.size, emojiItems.size)
        assertTrue(emojiItems.any { it.label == ":rocket:" && it.detail == "🚀" && it.replacement == ":rocket:" })
        assertEquals(expectedEmoji.map { ":${it.first}:" }, emojiItems.map { it.label })
    }

    @Test
    fun applyAutocompletePlacesCursorInsideCodeAndMathAndClampsBounds() {
        val items = defaultSlashItems().associateBy { it.label }
        val codeItem = assertNotNull(items["/code"])
        val mathItem = assertNotNull(items["/math"])

        val (codeText, codeCursor) = applyAutocomplete(
            text = "/co",
            cursor = 3,
            trigger = ActiveTrigger(TriggerKind.SLASH, 0, "co"),
            item = codeItem,
        )
        assertEquals("```\n\n```", codeText)
        assertEquals(4, codeCursor)

        val (mathText, mathCursor) = applyAutocomplete(
            text = "antes\n/ma",
            cursor = 9,
            trigger = ActiveTrigger(TriggerKind.SLASH, 6, "ma"),
            item = mathItem,
        )
        assertEquals("antes\n$$\n\n$$", mathText)
        assertEquals(9, mathCursor)

        val (wikiText, wikiCursor) = applyAutocomplete(
            text = "ver [[No e depois",
            cursor = 8,
            trigger = ActiveTrigger(TriggerKind.WIKILINK, 4, "No"),
            item = AutocompleteItem("Nota", "", "[[Nota]]"),
        )
        assertEquals("ver [[Nota]] e depois", wikiText)
        assertEquals(12, wikiCursor)

        val (clampedText, clampedCursor) = applyAutocomplete(
            text = "abc",
            cursor = 99,
            trigger = ActiveTrigger(TriggerKind.TAG, -5, "x"),
            item = AutocompleteItem("#x", "", "#x ", cursorOffsetFromStart = 999),
        )
        assertEquals("#x ", clampedText)
        assertEquals(clampedText.length, clampedCursor)
    }
}
