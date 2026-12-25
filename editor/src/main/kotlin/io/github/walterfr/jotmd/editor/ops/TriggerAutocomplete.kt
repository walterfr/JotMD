package io.github.walterfr.jotmd.editor.ops

import io.github.walterfr.jotmd.core.emojiSuggestions

/** Gatilho de autocompletar detectado antes do cursor. */
enum class TriggerKind { SLASH, WIKILINK, TAG, EMOJI }

/** Gatilho ativo na linha atual, com deslocamento inicial no texto do bloco. */
data class ActiveTrigger(
    val kind: TriggerKind,
    val startOffset: Int,
    val query: String,
)

/** Item exibido no popup de autocompletar e aplicado ao bloco quando selecionado. */
data class AutocompleteItem(
    val label: String,
    val detail: String,
    val replacement: String,
    val cursorOffsetFromStart: Int? = null,
)

private val SLASH_REGEX = Regex("""^\s*/([a-z0-9_-]*)$""", RegexOption.IGNORE_CASE)
private val EMOJI_REGEX = Regex("""(?:^|[\s(\[]):([a-z0-9_+-]{2,})$""")
private val TAG_REGEX = Regex("""(?:^|\s)#([a-zA-Z0-9_\-\u00C0-\u024F]*)$""")

/**
 * Detecta um gatilho de autocompletar imediatamente antes de [cursor] na linha atual.
 * Prioridade: `[[wikilink` > `/comando` > `:emoji` > `#tag`.
 */
fun detectTrigger(text: String, cursor: Int): ActiveTrigger? {
    if (cursor < 0 || cursor > text.length) return null
    val lineStart = if (cursor == 0) 0 else text.lastIndexOf('\n', cursor - 1) + 1
    val linePrefix = text.substring(lineStart, cursor)

    // 1. Wikilink aberto na mesma linha, sem `]]` antes do cursor.
    val openWiki = linePrefix.lastIndexOf("[[")
    if (openWiki >= 0) {
        val afterOpen = linePrefix.substring(openWiki + 2)
        if (!afterOpen.contains("]]")) {
            return ActiveTrigger(TriggerKind.WIKILINK, lineStart + openWiki, afterOpen)
        }
    }

    // 2. Comando slash no início da linha (permite indentação antes da barra).
    SLASH_REGEX.matchEntire(linePrefix)?.let { match ->
        val slashRel = linePrefix.indexOf('/')
        return ActiveTrigger(TriggerKind.SLASH, lineStart + slashRel, match.groupValues[1])
    }

    // 3. Emoji `:codigo` com >= 2 caracteres, sem disparar após outro `:`.
    EMOJI_REGEX.find(linePrefix)?.let { match ->
        val queryGroup = match.groups[1]!!
        val colonRel = queryGroup.range.first - 1
        return ActiveTrigger(TriggerKind.EMOJI, lineStart + colonRel, queryGroup.value)
    }

    // 4. Tag `#nome`, ignorando títulos `##`.
    TAG_REGEX.find(linePrefix)?.let { match ->
        val queryGroup = match.groups[1]!!
        val hashRel = queryGroup.range.first - 1
        if (hashRel == 0 || linePrefix[hashRel - 1] != '#') {
            return ActiveTrigger(TriggerKind.TAG, lineStart + hashRel, queryGroup.value)
        }
    }

    return null
}

/** Comandos padrão do menu `/`. */
fun defaultSlashItems(): List<AutocompleteItem> = listOf(
    AutocompleteItem("/h1", "Título 1", "# "),
    AutocompleteItem("/h2", "Título 2", "## "),
    AutocompleteItem("/h3", "Título 3", "### "),
    AutocompleteItem("/task", "Tarefa", "- [ ] "),
    AutocompleteItem("/quote", "Citação", "> "),
    AutocompleteItem("/alert", "Alerta", "> [!NOTE]\n> "),
    AutocompleteItem("/code", "Bloco de código", "```\n\n```", cursorOffsetFromStart = 4),
    AutocompleteItem("/math", "Bloco matemático", "$$\n\n$$", cursorOffsetFromStart = 3),
    AutocompleteItem(
        "/table",
        "Tabela",
        "| Col 1 | Col 2 | Col 3 |\n| --- | --- | --- |\n|  |  |  |",
    ),
    AutocompleteItem("/rule", "Linha horizontal", "---"),
    AutocompleteItem("/toc", "Sumário", "[TOC]"),
)

/** Monta sugestões filtradas e ordenadas para o [trigger] ativo, respeitando [limit]. */
fun suggestionsFor(
    trigger: ActiveTrigger,
    noteNames: List<String>,
    tags: List<String>,
    slashItems: List<AutocompleteItem> = defaultSlashItems(),
    limit: Int = 8,
): List<AutocompleteItem> {
    if (limit <= 0) return emptyList()
    val query = trigger.query.trim()
    return when (trigger.kind) {
        TriggerKind.SLASH -> {
            if (query.isEmpty()) {
                slashItems.take(limit)
            } else {
                slashItems.filter {
                    it.label.contains(query, ignoreCase = true) ||
                        it.detail.contains(query, ignoreCase = true)
                }.take(limit)
            }
        }

        TriggerKind.WIKILINK -> {
            val clean = noteNames.asSequence()
                .filter { it.isNotBlank() }
                .distinct()
                .toList()
            rankByPrefixThenContains(clean, query)
                .take(limit)
                .map { name -> AutocompleteItem(label = name, detail = "", replacement = "[[$name]]") }
        }

        TriggerKind.TAG -> {
            val cleanQuery = query.removePrefix("#")
            val clean = tags.asSequence()
                .map { it.trim().removePrefix("#") }
                .filter { it.isNotEmpty() }
                .distinct()
                .toList()
            rankByPrefixThenContains(clean, cleanQuery)
                .take(limit)
                .map { tag -> AutocompleteItem(label = "#$tag", detail = "", replacement = "#$tag ") }
        }

        TriggerKind.EMOJI -> {
            emojiSuggestions(query, limit)
                .take(limit)
                .map { (name, emoji) ->
                    AutocompleteItem(label = ":$name:", detail = emoji, replacement = ":$name:")
                }
        }
    }
}

private fun rankByPrefixThenContains(candidates: List<String>, query: String): List<String> {
    if (query.isEmpty()) return candidates
    val starts = ArrayList<String>()
    val contains = ArrayList<String>()
    for (item in candidates) {
        when {
            item.startsWith(query, ignoreCase = true) -> starts += item
            item.contains(query, ignoreCase = true) -> contains += item
        }
    }
    return starts + contains
}

/**
 * Substitui o trecho do gatilho (`trigger.startOffset..cursor`) por `item.replacement`
 * e devolve o novo texto junto à posição final do cursor.
 */
fun applyAutocomplete(
    text: String,
    cursor: Int,
    trigger: ActiveTrigger,
    item: AutocompleteItem,
): Pair<String, Int> {
    val start = trigger.startOffset.coerceIn(0, text.length)
    val end = cursor.coerceIn(start, text.length)
    val newText = text.substring(0, start) + item.replacement + text.substring(end)
    val newCursor = (start + (item.cursorOffsetFromStart ?: item.replacement.length))
        .coerceIn(0, newText.length)
    return newText to newCursor
}
