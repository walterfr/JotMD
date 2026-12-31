package io.github.walterfr.jotmd.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.github.walterfr.jotmd.core.Block
import io.github.walterfr.jotmd.core.BlockId
import io.github.walterfr.jotmd.core.BlockIdSource
import io.github.walterfr.jotmd.core.BlockType
import io.github.walterfr.jotmd.core.DocMatch
import io.github.walterfr.jotmd.core.DocState
import io.github.walterfr.jotmd.core.htmlToMarkdown
import io.github.walterfr.jotmd.core.parse
import io.github.walterfr.jotmd.core.replaceAllInText
import io.github.walterfr.jotmd.core.replaceRangeInText
import io.github.walterfr.jotmd.core.serialize
import io.github.walterfr.jotmd.editor.ops.SmartBackspace
import io.github.walterfr.jotmd.editor.ops.SmartDelete
import io.github.walterfr.jotmd.editor.ops.SmartEnter
import io.github.walterfr.jotmd.editor.ops.ActiveTrigger
import io.github.walterfr.jotmd.editor.ops.AutocompleteItem
import io.github.walterfr.jotmd.editor.ops.HeadingChange
import io.github.walterfr.jotmd.editor.ops.applyAutocomplete as computeAutocomplete
import io.github.walterfr.jotmd.editor.ops.changeHeadingLevel as headingLevelStep
import io.github.walterfr.jotmd.editor.ops.clearInlineFormat
import io.github.walterfr.jotmd.editor.ops.insertFencedBlock
import io.github.walterfr.jotmd.editor.ops.unwrapFencedBlock
import io.github.walterfr.jotmd.editor.ops.setHeadingLevel as headingLevelSet
import io.github.walterfr.jotmd.editor.ops.UndoFrame
import io.github.walterfr.jotmd.editor.ops.UndoStack
import io.github.walterfr.jotmd.editor.ops.activeLine1Based
import io.github.walterfr.jotmd.editor.ops.addTableColumn
import io.github.walterfr.jotmd.editor.ops.addTableRow
import io.github.walterfr.jotmd.editor.ops.applySmartPair
import io.github.walterfr.jotmd.editor.ops.cycleTableColumnAlignment
import io.github.walterfr.jotmd.editor.ops.isFrontMatterTrigger
import io.github.walterfr.jotmd.editor.ops.mergeWithPrevious
import io.github.walterfr.jotmd.editor.ops.moveTableColumn
import io.github.walterfr.jotmd.editor.ops.moveTableRow
import io.github.walterfr.jotmd.editor.ops.newTableMarkdown
import io.github.walterfr.jotmd.editor.ops.removeTableColumn
import io.github.walterfr.jotmd.editor.ops.removeTableRow
import io.github.walterfr.jotmd.editor.ops.reparse
import io.github.walterfr.jotmd.editor.ops.smartBackspace
import io.github.walterfr.jotmd.editor.ops.smartDeleteAtEnd
import io.github.walterfr.jotmd.editor.ops.smartEnter
import io.github.walterfr.jotmd.editor.ops.smartSplitInline
import io.github.walterfr.jotmd.editor.ops.smartTab
import io.github.walterfr.jotmd.editor.ops.splitAt
import io.github.walterfr.jotmd.editor.ops.styleScopeSelection
import io.github.walterfr.jotmd.editor.ops.toggleTask

/**
 * Estado de edição por bloco. F3: Enter divide o bloco (`splitAt`), Backspace
 * no offset 0 funde com o anterior (`mergeWithPrevious`), `↑`/`↓` nas bordas
 * pulam de bloco, Ctrl+Z/Ctrl+Shift+Z desfazem com coalescência.
 *
 * [ids] é uma ÚNICA fonte de IDs para a vida inteira do documento carregado —
 * toda operação estrutural (split, merge, reparse) usa a mesma instância.
 * Chamar `parse()` de novo com uma fonte nova no meio da edição recomeçaria os
 * IDs do zero e colidiria com os que já existem em [doc], quebrando a unicidade
 * que o `LazyColumn(key = ...)` depende.
 *
 * [doc] é sincronizado a cada tecla, não só ao perder o foco — ver histórico
 * de por quê em EditorStateTest e no commit do F2 (toolbar disputando foco com
 * o BasicTextField).
 */
class EditorState(initialText: String = "") {
    private var ids = BlockIdSource()
    private val undo = UndoStack()
    private var staleEchoText: String? = null
    private var staleEchoTarget: String? = null
    private var staleEchoUntilMs: Long = 0L

    var autoPairEnabled: Boolean = true
    var indentSize: Int = 2
        set(value) {
            field = value.coerceIn(2, 8)
        }
    var isSourceMode: Boolean by mutableStateOf(false)
    var isFocusMode: Boolean by mutableStateOf(false)
        private set
    var isTypewriterMode: Boolean by mutableStateOf(false)
        private set

    /** Modo leitura: tocar não foca nem abre teclado; links e checkboxes seguem funcionando. */
    var isReadMode: Boolean by mutableStateOf(false)
        private set

    fun toggleReadMode() {
        isReadMode = !isReadMode
        if (isReadMode) focusedId = null
    }

    /**
     * Guarda única do modo leitura nos mutadores alcançáveis sem bloco focado (undo/redo,
     * substituir, colar, tabela, fusão). [toggleTask] fica liberado: o toque é deliberado.
     */
    private val readOnly: Boolean get() = isReadMode

    /**
     * `Ctrl+E` do Typora: seleciona o trecho de estilo inline sob o cursor (ex.: o conteúdo de `**x**`);
     * repetir expande (ver [styleScopeSelection]); sem trecho, seleciona a linha como [selectLine].
     */
    fun selectStyleScope(): Boolean {
        if (focusedId == null) return false
        val sel = editValue.selection
        val range = styleScopeSelection(editValue.text, sel.start, sel.end) ?: return selectLine()
        editValue = editValue.copy(selection = TextRange(range.first, range.last + 1))
        return true
    }

    /** "Insert Paragraph Before/After": parágrafo vazio antes/depois do bloco focado, já focado. */
    fun insertParagraph(before: Boolean): Boolean {
        val id = focusedId ?: return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false
        recordUndoCheckpoint(force = true)
        val block = doc.blocks[index]
        val sep = if (block.trailing.contains("\n\n") || block.trailing.contains("\r\n\r\n")) block.trailing else blankLine()
        val replacement = if (before) {
            listOf(Block(ids.next(), BlockType.PARAGRAPH, "", sep), block)
        } else {
            // O parágrafo herda o separador original: o que vem depois fica byte a byte igual.
            val paragraph = Block(ids.next(), BlockType.PARAGRAPH, "", block.trailing)
            listOf(block.copy(trailing = sep), paragraph)
        }
        doc = doc.copy(blocks = doc.blocks.subList(0, index) + replacement + doc.blocks.subList(index + 1, doc.blocks.size))
        focusedId = replacement[if (before) 0 else 1].id
        editValue = TextFieldValue("", TextRange(0))
        clearStaleEcho()
        return true
    }

    /** Markdown para "Copiar como": seleção do bloco focado ou, sem seleção, o bloco inteiro; "" sem foco. */
    fun markdownForCopy(): String {
        if (focusedId == null) return ""
        return if (editValue.selection.collapsed) editValue.text else selectedText()
    }
    var scrollRequestNonce: Int by mutableStateOf(0)
        private set
    var scrollRequestBlockIndex: Int? = null
        private set
    var focusRequestNonce: Int by mutableStateOf(0)
        private set

    var searchHighlightQuery: String by mutableStateOf("")
        private set
    var searchHighlightCaseSensitive: Boolean by mutableStateOf(false)
        private set
    var searchHighlightWholeWord: Boolean by mutableStateOf(false)
        private set
    var searchHighlightRegex: Boolean by mutableStateOf(false)
        private set
    var activeSearchMatch: DocMatch? by mutableStateOf(null)
        private set

    var doc: DocState by mutableStateOf(parse(initialText, ids))
        private set
    private var focusedIdState: BlockId? by mutableStateOf(null)

    /** Bloco em edição. Em [isReadMode] fica sempre `null`: ponto único que barra foco vindo de qualquer caminho. */
    var focusedId: BlockId?
        get() = focusedIdState
        private set(value) {
            focusedIdState = if (isReadMode) null else value
            focusedIdState?.let { lastFocusedId = it }
        }

    /** Último bloco que teve foco: mantém os controles da tabela visíveis depois de sair dela. */
    var lastFocusedId: BlockId? by mutableStateOf(null)
        private set
    var editValue: TextFieldValue by mutableStateOf(TextFieldValue(""))
        private set

    fun applyPreferences(prefs: EditorPrefs) {
        val normalized = prefs.normalized()
        autoPairEnabled = normalized.autoPairEnabled
        indentSize = normalized.indentSize
    }

    fun toggleSourceMode() {
        isSourceMode = !isSourceMode
    }

    fun toggleFocusMode() {
        isFocusMode = !isFocusMode
    }

    fun toggleTypewriterMode() {
        isTypewriterMode = !isTypewriterMode
    }

    fun setSearchHighlight(
        query: String,
        caseSensitive: Boolean = false,
        wholeWord: Boolean = false,
        regex: Boolean = false,
        activeMatch: DocMatch? = null,
    ) {
        searchHighlightQuery = query
        searchHighlightCaseSensitive = caseSensitive
        searchHighlightWholeWord = wholeWord
        searchHighlightRegex = regex
        activeSearchMatch = activeMatch
    }

    fun clearSearchHighlight() {
        searchHighlightQuery = ""
        searchHighlightCaseSensitive = false
        searchHighlightWholeWord = false
        searchHighlightRegex = false
        activeSearchMatch = null
    }

    /** Linha em branco entre blocos novos, no final de linha do documento (CRLF não ganha `\n` solto). */
    private fun blankLine(): String =
        if (doc.blocks.any { "\r\n" in it.trailing || "\r\n" in it.source }) "\r\n\r\n" else "\n\n"

    /** Documento inteiro como texto, byte a byte — o que vai pro arquivo ao gravar. */
    fun text(): String = serialize(doc)

    fun load(text: String) {
        ids = BlockIdSource()
        doc = parse(text, ids)
        focusedId = null
        lastFocusedId = null // ids recomeçam do zero no documento novo
        editValue = TextFieldValue("")
        scrollRequestBlockIndex = null
        clearSearchHighlight()
        undo.clear()
        clearStaleEcho()
    }

    /** [sourceOffset] = posição do toque no markdown cru; `null` põe o cursor no fim. */
    fun focus(block: Block, sourceOffset: Int? = null) {
        if (isReadMode) return
        if (focusedId == block.id) {
            focusRequestNonce++
            return
        }
        focusedId = block.id
        val cursor = (sourceOffset ?: block.source.length).coerceIn(0, block.source.length)
        editValue = TextFieldValue(block.source, TextRange(cursor))
        focusRequestNonce++
        clearStaleEcho()
    }

    /**
     * Garante um bloco editável focado (criando um parágrafo vazio se o documento
     * estiver sem blocos) e incrementa [focusRequestNonce] para solicitar IME.
     */
    fun focusOrCreateBlock() {
        if (isReadMode) return
        val currentId = focusedId
        if (currentId != null && doc.blocks.any { it.id == currentId }) {
            focusRequestNonce++
            return
        }
        val target = doc.blocks.lastOrNull() ?: Block(ids.next(), BlockType.PARAGRAPH, "", "").also { empty ->
            doc = doc.copy(blocks = listOf(empty))
        }
        focusedId = target.id
        editValue = TextFieldValue(target.source, TextRange(target.source.length))
        focusRequestNonce++
        clearStaleEcho()
    }

    /**
     * [from] = bloco cujo campo emitiu o valor. O IME (SwiftKey) pode entregar o
     * commit da composição ao campo antigo DEPOIS que um toque já trocou o foco;
     * sem o filtro esse texto sobrescreveria o bloco recém-focado.
     */
    fun edit(value: TextFieldValue, from: BlockId? = focusedId) {
        if (from == null || from != focusedId) return
        if (isStaleImeEcho(value)) return
        clearStaleEcho()

        val prev = editValue

        // No teclado virtual Android (SwiftKey/Gboard), Backspace e às vezes Enter
        // chegam via InputConnection -> onValueChange em vez de onPreviewKeyEvent.
        if (isSingleCharDeleteBeforeCursor(prev, value)) {
            val index = doc.blocks.indexOfFirst { it.id == from }
            val sb = if (index >= 0) smartBackspace(prev.text, prev.selection.start) else null
            if (sb != null) {
                applySmartBackspaceResult(index, sb)
                markStaleEchoIfRewritten(value.text)
                return
            }
        }
        if (isSingleNewlineInsertAtCursor(prev, value)) {
            val block = doc.blocks.find { it.id == from }
            if (block != null) {
                when {
                    block.type == BlockType.FRONT_MATTER && exitFrontMatterOnEnter() -> {
                        markStaleEchoIfRewritten(value.text)
                        return
                    }
                    (block.type == BlockType.UNORDERED_LIST ||
                        block.type == BlockType.ORDERED_LIST ||
                        block.type == BlockType.BLOCKQUOTE) && smartEnterAtCursor() -> {
                        markStaleEchoIfRewritten(value.text)
                        return
                    }
                    block.type == BlockType.PARAGRAPH || block.type == BlockType.HEADING -> {
                        splitAtCursor()
                        markStaleEchoIfRewritten(value.text)
                        return
                    }
                }
            }
        }

        val paired = if (autoPairEnabled && value.text != prev.text) {
            applySmartPair(
                prev.text,
                prev.selection.start,
                prev.selection.end,
                value.text,
                value.selection.start,
                value.selection.end,
            )
        } else {
            null
        }
        recordUndoCheckpoint()
        editValue = if (paired != null) {
            TextFieldValue(paired.text, TextRange(paired.selectionStart, paired.selectionEnd))
        } else {
            value
        }
        if (paired != null) markStaleEchoIfRewritten(value.text)
        syncDocFromEdit()
    }

    /** Limpa o foco só se [id] ainda for o bloco focado — evita apagar um foco novo. */
    fun release(id: BlockId) {
        if (focusedId == id) focusedId = null
    }

    /** Texto selecionado no bloco focado (lidando com seleção invertida), ou `""` sem seleção. */
    fun selectedText(): String {
        if (focusedId == null) return ""
        val range = editValue.selection
        if (range.collapsed) return ""
        val text = editValue.text
        val start = minOf(range.start, range.end).coerceIn(0, text.length)
        val end = maxOf(range.start, range.end).coerceIn(start, text.length)
        return text.substring(start, end)
    }

    /** Envolve a seleção atual do bloco focado com [prefix]/[suffix]. Sem bloco focado, não faz nada. */
    fun wrapSelection(prefix: String, suffix: String = prefix) {
        if (focusedId == null) return
        recordUndoCheckpoint()
        val value = editValue
        val range = value.selection
        val text = value.text
        val newText = text.substring(0, range.start) + prefix +
            text.substring(range.start, range.end) + suffix +
            text.substring(range.end)
        editValue = TextFieldValue(
            text = newText,
            selection = TextRange(range.start + prefix.length, range.end + prefix.length),
        )
        syncDocFromEdit()
    }

    /**
     * Alterna o nível de título da linha ativa no ciclo `"" -> "# " -> "## " -> "### " -> ""`
     * (removendo qualquer marcador `#{1,6}` existente) e atualiza o tipo do bloco sem perder o foco.
     */
    fun cycleHeadingLevel(): Boolean = transformActiveLine { line ->
        val match = HEADING_MARKER_REGEX.find(line)
        val markerLen = match?.value?.length ?: 0
        val level = match?.groupValues?.get(1)?.length ?: 0
        val nextPrefix = when (level) {
            0 -> "# "
            1 -> "## "
            2 -> "### "
            else -> ""
        }
        ActiveLineEdit(localEditOffset = 0, removeLen = markerLen, insert = nextPrefix)
    }

    /**
     * Alterna prefixo de linha (`"- "`, `"- [ ] "`, `"> "`) na linha ativa preservando
     * indentação inicial, removendo marcador conflitante e atualizando o tipo do bloco.
     */
    fun toggleLinePrefix(prefix: String): Boolean {
        if (prefix.isEmpty()) return false
        return transformActiveLine { line ->
            val indentLen = line.indexOfFirst { it != ' ' && it != '\t' }.let { if (it < 0) line.length else it }
            val body = line.substring(indentLen)
            val (removeLen, insert) = when {
                body.startsWith(prefix) -> prefix.length to ""
                prefix == "- [ ] " && TASK_MARKER_REGEX.containsMatchIn(body) ->
                    TASK_MARKER_REGEX.find(body)!!.value.length to ""
                else -> {
                    val conflict = TASK_MARKER_REGEX.find(body)
                        ?: BULLET_MARKER_REGEX.find(body)
                        ?: ORDERED_MARKER_REGEX.find(body)
                        ?: QUOTE_MARKER_REGEX.find(body)
                    (conflict?.value?.length ?: 0) to prefix
                }
            }
            ActiveLineEdit(localEditOffset = indentLen, removeLen = removeLen, insert = insert)
        }
    }

    /** Aplica uma sugestão de autocomplete (`[[`, `#`, `:`, `/`) no bloco focado com suporte a undo. */
    fun applyAutocomplete(trigger: ActiveTrigger, item: AutocompleteItem): Boolean {
        if (readOnly) return false
        val id = focusedId ?: return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false
        val prevText = editValue.text
        val (newText, newCursor) = computeAutocomplete(prevText, editValue.selection.max, trigger, item)
        replaceFocusedSource(index, doc.blocks[index], newText, newCursor)
        markStaleEchoIfRewritten(prevText)
        return true
    }

    /** `Ctrl+=` / `Ctrl+-` do Typora (ver [headingLevelStep]). Só parágrafo e título. */
    fun stepHeadingLevel(increase: Boolean): Boolean =
        applyHeadingChange { text, cursor -> headingLevelStep(text, cursor, increase) }

    /** `Ctrl+1..6` / `Ctrl+0` do Typora (ver [headingLevelSet]); mesmo nível alterna para parágrafo. */
    fun applyHeadingLevel(level: Int): Boolean =
        applyHeadingChange { text, cursor -> headingLevelSet(text, cursor, level) }

    private fun applyHeadingChange(compute: (String, Int) -> HeadingChange?): Boolean {
        val id = focusedId ?: return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false
        val block = doc.blocks[index]
        // Typora: em lista, citação, tabela etc. o atalho de título não faz nada.
        if (block.type != BlockType.PARAGRAPH && block.type != BlockType.HEADING) return false
        val text = editValue.text
        val change = compute(text, editValue.selection.start.coerceIn(0, text.length)) ?: return false
        replaceFocusedSource(index, block, change.text, change.cursor.coerceIn(0, change.text.length))
        return true
    }

    /** `Ctrl+\` do Typora: tira a formatação inline do bloco focado inteiro (ver [clearInlineFormat]). */
    fun clearFormat(): Boolean {
        val id = focusedId ?: return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false
        val text = editValue.text
        val cleared = clearInlineFormat(text)
        if (cleared == text) return false
        val cursor = editValue.selection.end.coerceIn(0, cleared.length)
        replaceFocusedSource(index, doc.blocks[index], cleared, cursor)
        return true
    }

    /**
     * `Ctrl+L` do Typora: seleciona a linha do cursor no bloco focado, sem o marcador de
     * bloco (`#`, `>`, `- `, `1. `, `- [ ] `) — no Typora ele fica escondido e não entra
     * na seleção; incluí-lo faria `Alt+Shift+5` virar `~~- item~~` e quebrar a lista.
     */
    fun selectLine(): Boolean {
        if (focusedId == null) return false
        val text = editValue.text
        val cursor = editValue.selection.min.coerceIn(0, text.length)
        var start = text.lastIndexOf('\n', cursor - 1) + 1
        val end = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
        while (start < end && (text[start] == ' ' || text[start] == '\t')) start++
        val rest = text.substring(start, end)
        val marker = listOf(HEADING_MARKER_REGEX, QUOTE_MARKER_REGEX, TASK_MARKER_REGEX, BULLET_MARKER_REGEX, ORDERED_MARKER_REGEX)
            .firstNotNullOfOrNull { it.find(rest) }?.value?.length ?: 0
        if (marker < rest.length) start += marker
        editValue = editValue.copy(selection = TextRange(start, end))
        return true
    }

    /** `Ctrl+D` do Typora: seleciona a palavra sob o cursor (letras, dígitos e `_`). */
    fun selectWord(): Boolean {
        val range = wordRangeAtCursor() ?: return false
        editValue = editValue.copy(selection = TextRange(range.first, range.last + 1))
        return true
    }

    /** `Ctrl+Shift+D` do Typora: apaga a palavra sob o cursor. */
    fun deleteWord(): Boolean {
        val range = wordRangeAtCursor() ?: return false
        val id = focusedId ?: return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false
        val text = editValue.text
        replaceFocusedSource(index, doc.blocks[index], text.removeRange(range), range.first)
        return true
    }

    private fun wordRangeAtCursor(): IntRange? {
        if (focusedId == null) return null
        val text = editValue.text
        val cursor = editValue.selection.min.coerceIn(0, text.length)
        fun isWord(c: Char) = c.isLetterOrDigit() || c == '_'
        var start = cursor
        while (start > 0 && isWord(text[start - 1])) start--
        var end = cursor
        while (end < text.length && isWord(text[end])) end++
        return if (start == end) null else start until end
    }

    /**
     * `Ctrl+Shift+K` (cerca ` ``` `) / `Ctrl+Shift+M` (bloco `$$`) do Typora: em cerca do
     * mesmo tipo, desfaz (vira parágrafo); em cerca do outro tipo, troca o tipo; senão insere
     * (ver [insertFencedBlock]).
     */
    fun toggleFencedBlock(open: String, close: String = open): Boolean {
        val id = focusedId ?: return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false
        val block = doc.blocks[index]
        if (block.type == BlockType.FRONT_MATTER) return false
        val text = editValue.text
        val inner = unwrapFencedBlock(text)
        if (inner != null) {
            val sameKind = text.trimStart().startsWith(open)
            val newText = if (sameKind) inner else "$open\n$inner\n$close"
            val cursor = if (sameKind) inner.length else open.length + 1 + inner.length
            replaceFocusedSource(index, block, newText, cursor)
            return true
        }
        val sel = editValue.selection
        val splittable = block.type == BlockType.PARAGRAPH || block.type == BlockType.HEADING
        val r = insertFencedBlock(text, sel.start, sel.end, splittable, open, close)
        replaceFocusedSource(index, block, r.text, r.cursor.coerceIn(0, r.text.length))
        return true
    }

    /** `Ctrl+Home` do Typora: primeiro bloco, cursor no início. */
    fun jumpToTop(): Boolean {
        if (doc.blocks.isEmpty()) return false
        focusBlockIndex(0)
        return true
    }

    /** `Ctrl+End` do Typora: último bloco, cursor no fim. */
    fun jumpToBottom(): Boolean {
        val last = doc.blocks.lastIndex
        if (last < 0) return false
        focusBlockIndex(last)
        val block = doc.blocks[last]
        editValue = TextFieldValue(block.source, TextRange(block.source.length))
        return true
    }

    /** `Ctrl+J` do Typora: rola a viewport até o bloco do cursor, sem mexer na seleção. */
    fun jumpToSelection(): Boolean {
        val id = focusedId ?: return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false
        scrollRequestBlockIndex = index
        scrollRequestNonce++
        return true
    }

    /**
     * Insere link Markdown no bloco focado: envolve a seleção como `[seleção]()` com o cursor
     * dentro de `()`, ou insere `[]()` com o cursor dentro de `[]` quando não há seleção.
     */
    fun insertLink(): Boolean {
        if (focusedId == null) return false
        recordUndoCheckpoint()
        val value = editValue
        val text = value.text
        val start = minOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
        val end = maxOf(value.selection.start, value.selection.end).coerceIn(start, text.length)
        val selected = text.substring(start, end)
        val newText: String
        val cursor: Int
        if (selected.isNotEmpty()) {
            newText = text.substring(0, start) + "[" + selected + "]()" + text.substring(end)
            cursor = start + selected.length + 3
        } else {
            newText = text.substring(0, start) + "[]()" + text.substring(end)
            cursor = start + 1
        }
        editValue = TextFieldValue(newText, TextRange(cursor))
        clearStaleEcho()
        syncDocFromEdit()
        return true
    }

    /** Enter no cursor: divide o bloco focado em dois e reparseia a cauda (Armadilha 1). */
    /**
     * Enter em lista/numerada/tarefa/citação (ver [smartEnter]). Devolve false
     * quando a linha do cursor não tem marcador — o chamador segue o Enter padrão.
     */
    fun smartEnterAtCursor(): Boolean {
        val id = focusedId ?: return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0 || !editValue.selection.collapsed) return false
        when (val r = smartEnter(editValue.text, editValue.selection.start) ?: return false) {
            is SmartEnter.Insert -> edit(TextFieldValue(r.text, TextRange(r.cursor)))
            is SmartEnter.Exit -> {
                recordUndoCheckpoint()
                val block = doc.blocks[index]
                val paragraph = Block(ids.next(), BlockType.PARAGRAPH, "", block.trailing)
                val replacement = if (r.text.isEmpty()) {
                    // Só havia o item vazio: a própria estrutura vira o parágrafo.
                    listOf(paragraph)
                } else {
                    listOf(block.copy(source = r.text, trailing = blankLine()), paragraph)
                }
                doc = doc.copy(blocks = doc.blocks.subList(0, index) + replacement + doc.blocks.subList(index + 1, doc.blocks.size))
                focusedId = paragraph.id
                editValue = TextFieldValue("", TextRange(0))
            }
        }
        return true
    }

    fun splitAtCursor() {
        val id = focusedId ?: return
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return
        val offset = editValue.selection.start.coerceIn(0, editValue.text.length)

        if (isFrontMatterTrigger(index, editValue.text, offset)) {
            recordUndoCheckpoint()
            val original = doc.blocks[index]
            val fm = Block(ids.next(), BlockType.FRONT_MATTER, "---\n\n---", "\n\n")
            val next = Block(ids.next(), BlockType.PARAGRAPH, "", original.trailing)
            doc = doc.copy(
                blocks = listOf(fm, next) + doc.blocks.subList(1, doc.blocks.size),
            )
            focusedId = fm.id
            editValue = TextFieldValue(fm.source, TextRange(4))
            return
        }

        recordUndoCheckpoint()

        val (rawBefore, rawAfter) = splitAt(doc.blocks[index], offset, ids, blankLine())
        var before = rawBefore
        var after = rawAfter
        var splitCursor = 0
        if (before.type == BlockType.PARAGRAPH || before.type == BlockType.HEADING) {
            smartSplitInline(before.source, after.source)?.let { (closedBefore, reopenedAfter, cursorAfter) ->
                before = before.copy(
                    type = parse(closedBefore, frontMatter = false).blocks.firstOrNull()?.type ?: before.type,
                    source = closedBefore,
                )
                after = after.copy(
                    type = parse(reopenedAfter, frontMatter = false).blocks.firstOrNull()?.type ?: after.type,
                    source = reopenedAfter,
                )
                splitCursor = cursorAfter
            }
        }

        val spliced = doc.blocks.toMutableList().apply {
            set(index, before)
            add(index + 1, after)
        }

        // Enter no fim do texto — o caso mais comum. `after` fica vazio, e
        // reparse o absorveria: parse() nunca cria bloco pra texto vazio, então
        // o foco cairia direto no PRÓXIMO bloco real, pulando o parágrafo em
        // branco que o usuário queria abrir pra digitar. Pula o reparse aqui.
        //
        // Exceto CODE_FENCE: uma cerca sem fechar precisa continuar cascateando
        // (Armadilha 1).
        if (after.source.isEmpty() && before.type != BlockType.CODE_FENCE) {
            doc = doc.copy(blocks = spliced)
            focusedId = after.id
            editValue = TextFieldValue("", TextRange(0))
            return
        }

        // Otimização 5k+ linhas: split entre dois parágrafos puros sem sintaxe
        // de cerca não altera o parse dos milhares de blocos seguintes.
        if (before.type == BlockType.PARAGRAPH && after.type == BlockType.PARAGRAPH &&
            !hasFenceOpener(before.source) && !hasFenceOpener(after.source)
        ) {
            doc = doc.copy(blocks = spliced)
            focusedId = after.id
            editValue = TextFieldValue(after.source, TextRange(splitCursor.coerceIn(0, after.source.length)))
            return
        }

        val result = reparse(spliced, index, ids)
        doc = doc.copy(blocks = result)
        focusAtOffset(result, index, before.source.length + before.trailing.length + splitCursor)
    }

    /**
     * Sai do bloco YAML front matter para um parágrafo abaixo quando o cursor
     * está no final após linha vazia (`\n\n---`), como no Typora (`DESIGN.md`).
     */
    fun exitFrontMatterOnEnter(): Boolean {
        val id = focusedId ?: return false
        if (!editValue.selection.collapsed) return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false
        val block = doc.blocks[index]
        if (block.type != BlockType.FRONT_MATTER) return false

        val text = editValue.text
        val offset = editValue.selection.start
        if (!text.endsWith("\n\n---") || offset < text.length - 4) return false

        recordUndoCheckpoint()
        val cleaned = if (text.length > 8) text.removeSuffix("\n\n---") + "\n---" else text
        val updatedFm = block.copy(source = cleaned, trailing = blankLine())
        val paragraph = Block(ids.next(), BlockType.PARAGRAPH, "", block.trailing)
        doc = doc.copy(
            blocks = doc.blocks.subList(0, index) + listOf(updatedFm, paragraph) + doc.blocks.subList(index + 1, doc.blocks.size),
        )
        focusedId = paragraph.id
        editValue = TextFieldValue("", TextRange(0))
        return true
    }

    /** Backspace no offset 0: funde [id] com o bloco anterior e reparseia. No-op sem anterior. */
    fun mergeWithPreviousBlock(id: BlockId) {
        if (readOnly) return
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index <= 0) return
        recordUndoCheckpoint()

        val mergeOffset = doc.blocks[index - 1].source.length
        val merged = mergeWithPrevious(doc.blocks, id, ids)
        val result = reparse(merged, index - 1, ids)
        doc = doc.copy(blocks = result)
        focusAtOffset(result, index - 1, mergeOffset)
    }

    /**
     * Backspace no cursor: remove marcador/indentação em cascata ou par vazio
     * ([smartBackspace]); no offset 0 sem marcador, apaga HR/bloco em branco
     * anterior ou funde com o anterior. Devolve false para o Backspace padrão.
     */
    fun backspaceAtCursor(): Boolean {
        val id = focusedId ?: return false
        if (!editValue.selection.collapsed) return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false

        val r = smartBackspace(editValue.text, editValue.selection.start)
        if (r != null) {
            applySmartBackspaceResult(index, r)
            return true
        }

        if (editValue.selection.start == 0) {
            if (index > 0) {
                val prev = doc.blocks[index - 1]
                if (prev.type == BlockType.HORIZONTAL_RULE || (prev.source.isBlank() && editValue.text.isNotBlank())) {
                    recordUndoCheckpoint()
                    val remaining = doc.blocks.toMutableList().apply { removeAt(index - 1) }
                    val current = remaining[index - 1]
                    val result = if (current.source.isBlank()) remaining else reparse(remaining, index - 1, ids)
                    doc = doc.copy(blocks = result)
                    val target = result.find { it.id == id } ?: result.getOrNull(index - 1)
                    if (target != null) {
                        focusedId = target.id
                        editValue = TextFieldValue(target.source, TextRange(0))
                    } else {
                        focusedId = null
                        editValue = TextFieldValue("")
                    }
                } else {
                    mergeWithPreviousBlock(id)
                }
            }
            return true
        }

        return false
    }

    /** Indentação/desindentação com `Tab` / `Shift+Tab` no bloco focado. */
    fun tab(shift: Boolean = false): Boolean = tabAtCursor(shift)

    /** Indentação/desindentação com `Tab` / `Shift+Tab` no bloco focado. */
    fun tabAtCursor(shift: Boolean = false): Boolean {
        val id = focusedId ?: return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false

        val r = smartTab(editValue.text, editValue.selection.start, editValue.selection.end, shift, indentSize = indentSize)
            ?: return false
        recordUndoCheckpoint()
        val block = doc.blocks[index]
        val newType = if (block.type == BlockType.FRONT_MATTER ||
            block.type == BlockType.CODE_FENCE ||
            block.type == BlockType.CODE_INDENTED
        ) {
            block.type
        } else {
            parse(r.text, frontMatter = false).blocks.firstOrNull()?.type ?: BlockType.PARAGRAPH
        }
        editValue = TextFieldValue(r.text, TextRange(r.selectionStart, r.selectionEnd))
        doc = doc.copy(
            blocks = doc.blocks.map { if (it.id == id) it.copy(type = newType, source = r.text) else it },
        )
        return true
    }

    /** `Delete` no fim do bloco focado ou em bloco vazio: apaga bloco seguinte ou funde. */
    fun deleteAtCursor(): Boolean {
        val id = focusedId ?: return false
        if (!editValue.selection.collapsed || editValue.selection.start != editValue.text.length) return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false

        return when (val result = smartDeleteAtEnd(doc.blocks, index)) {
            null -> false
            is SmartDelete.RemoveBlock -> {
                recordUndoCheckpoint()
                doc = doc.copy(blocks = result.blocks)
                val target = result.focusId?.let { fid -> result.blocks.find { it.id == fid } }
                if (target != null) {
                    focusedId = target.id
                    editValue = TextFieldValue(
                        target.source,
                        TextRange(result.cursor.coerceIn(0, target.source.length)),
                    )
                } else {
                    focusedId = null
                    editValue = TextFieldValue("")
                }
                true
            }
            is SmartDelete.MergeNext -> {
                mergeWithPreviousBlock(result.nextId)
                true
            }
        }
    }

    /** Foca [blockIndex] e seleciona o trecho encontrado pela busca local na nota. */
    fun focusMatch(blockIndex: Int, rangeInBlock: IntRange) {
        val block = doc.blocks.getOrNull(blockIndex) ?: return
        focusedId = block.id
        val start = rangeInBlock.first.coerceIn(0, block.source.length)
        val end = (rangeInBlock.last + 1).coerceIn(start, block.source.length)
        editValue = TextFieldValue(block.source, TextRange(start, end))
    }

    /**
     * Foca o bloco [blockIndex] no início e solicita rolagem na viewport (Outline / `[TOC]`).
     * Em [isReadMode] só rola (o setter de [focusedId] barra o foco).
     */
    fun focusBlockIndex(blockIndex: Int) {
        val block = doc.blocks.getOrNull(blockIndex) ?: return
        focusedId = block.id
        editValue = TextFieldValue(block.source, TextRange(0))
        clearStaleEcho()
        scrollRequestBlockIndex = blockIndex
        scrollRequestNonce++
    }

    /**
     * Substitui uma única ocorrência [match] por [replacement], preservando
     * `FRONT_MATTER` e `CODE_FENCE` e gravando um checkpoint próprio de undo.
     */
    fun replaceMatch(match: DocMatch, replacement: String): Boolean {
        if (readOnly) return false
        val block = doc.blocks.getOrNull(match.blockIndex) ?: return false
        if (block.id != match.blockId) return false
        val start = match.rangeInBlock.first
        val endExclusive = match.rangeInBlock.last + 1
        if (start < 0 || endExclusive < start || endExclusive > block.source.length) return false

        recordUndoCheckpoint(force = true)
        val updatedSource = replaceRangeInText(block.source, match.rangeInBlock, replacement)
        val newType = if (block.type == BlockType.FRONT_MATTER || block.type == BlockType.CODE_FENCE) {
            block.type
        } else {
            parse(updatedSource, frontMatter = false).blocks.firstOrNull()?.type ?: block.type
        }
        doc = doc.copy(
            blocks = doc.blocks.mapIndexed { i, b ->
                if (i == match.blockIndex) b.copy(type = newType, source = updatedSource) else b
            },
        )
        val cursor = (start + replacement.length).coerceIn(0, updatedSource.length)
        focusedId = block.id
        editValue = TextFieldValue(updatedSource, TextRange(cursor))
        clearStaleEcho()
        return true
    }

    /**
     * Substitui todas as ocorrências na nota inteira em um único passo de undo
     * (como `replaceAll` do `SearchPanel` no Typora), mantendo a fonte de IDs.
     */
    fun replaceAll(
        query: String,
        replacement: String,
        caseSensitive: Boolean = false,
        wholeWord: Boolean = false,
        regex: Boolean = false,
    ): Int {
        if (readOnly) return 0
        val (updated, count) = replaceAllInText(text(), query, replacement, caseSensitive, wholeWord, regex)
        if (count == 0) return 0

        val prevIndex = focusedId?.let { fid -> doc.blocks.indexOfFirst { it.id == fid } } ?: -1
        recordUndoCheckpoint(force = true)
        val newDoc = parse(updated, ids)
        doc = newDoc
        val target = if (prevIndex in newDoc.blocks.indices) newDoc.blocks[prevIndex] else null
        if (target != null) {
            focusedId = target.id
            editValue = TextFieldValue(target.source, TextRange(target.source.length))
        } else {
            focusedId = null
            editValue = TextFieldValue("")
        }
        return count
    }

    /** Toque no checkbox do item [itemIndex] de uma lista: só o `source` do bloco muda; `trailing` fica. */
    fun toggleTask(blockId: BlockId, itemIndex: Int) {
        val block = doc.blocks.find { it.id == blockId } ?: return
        val toggled = toggleTask(block.source, itemIndex)
        if (toggled == block.source) return
        recordUndoCheckpoint()
        doc = doc.copy(blocks = doc.blocks.map { if (it.id == blockId) it.copy(source = toggled) else it })
    }

    /** Insere tabela GFM vazia no bloco focado (ou ao fim do documento) e a mantém focada. */
    fun insertTable(cols: Int = 3, dataRows: Int = 3): Boolean {
        if (readOnly) return false
        val tableMd = newTableMarkdown(cols, dataRows)
        recordUndoCheckpoint(force = true)
        val fid = focusedId
        val index = if (fid != null) doc.blocks.indexOfFirst { it.id == fid } else -1
        if (index < 0) {
            val newTable = Block(ids.next(), BlockType.TABLE, tableMd, "\n")
            if (doc.blocks.isEmpty()) {
                doc = DocState(leading = doc.leading, blocks = listOf(newTable))
            } else {
                val last = doc.blocks.last()
                val sep = if (last.trailing.contains("\n\n") || last.trailing.contains("\r\n\r\n")) {
                    last.trailing
                } else {
                    blankLine()
                }
                doc = doc.copy(blocks = doc.blocks.dropLast(1) + last.copy(trailing = sep) + newTable)
            }
            focusTableBlock(newTable)
            return true
        }

        val block = doc.blocks[index]
        val currentText = editValue.text
        if (currentText.isBlank()) {
            val tableBlock = block.copy(type = BlockType.TABLE, source = tableMd)
            doc = doc.copy(blocks = doc.blocks.mapIndexed { i, b -> if (i == index) tableBlock else b })
            focusTableBlock(tableBlock)
            return true
        }

        if (block.type == BlockType.FRONT_MATTER || block.type == BlockType.CODE_FENCE) {
            val tableBlock = Block(ids.next(), BlockType.TABLE, tableMd, block.trailing)
            val updatedBlock = block.copy(trailing = blankLine())
            doc = doc.copy(
                blocks = doc.blocks.subList(0, index) +
                    listOf(updatedBlock, tableBlock) +
                    doc.blocks.subList(index + 1, doc.blocks.size),
            )
            focusTableBlock(tableBlock)
            return true
        }

        val selStart = minOf(editValue.selection.start, editValue.selection.end).coerceIn(0, currentText.length)
        val selEnd = maxOf(editValue.selection.start, editValue.selection.end).coerceIn(selStart, currentText.length)
        val before = currentText.substring(0, selStart)
        val after = currentText.substring(selEnd)
        val tableId = if (before.isEmpty() && after.isEmpty()) block.id else ids.next()
        val tableBlock = Block(
            id = tableId,
            type = BlockType.TABLE,
            source = tableMd,
            trailing = if (after.isEmpty()) block.trailing else blankLine(),
        )
        val replacement = buildList {
            if (before.isNotEmpty()) {
                val beforeType = parse(before, frontMatter = false).blocks.firstOrNull()?.type ?: block.type
                add(block.copy(type = beforeType, source = before, trailing = blankLine()))
            }
            add(tableBlock)
            if (after.isNotEmpty()) {
                val afterType = parse(after, frontMatter = false).blocks.firstOrNull()?.type ?: BlockType.PARAGRAPH
                add(Block(ids.next(), afterType, after, block.trailing))
            }
        }
        doc = doc.copy(
            blocks = doc.blocks.subList(0, index) + replacement + doc.blocks.subList(index + 1, doc.blocks.size),
        )
        focusTableBlock(tableBlock)
        return true
    }

    /**
     * Cola [markdown] no cursor/seleção do bloco focado (reparseando se formar
     * blocos compostos) ou anexa ao documento quando nada estiver focado.
     */
    fun pasteMarkdownAtCursor(markdown: String): Boolean {
        if (readOnly) return false
        if (markdown.isEmpty()) return false
        val normalized = markdown.replace("\r\n", "\n")
        val fid = focusedId
        val index = if (fid != null) doc.blocks.indexOfFirst { it.id == fid } else -1

        recordUndoCheckpoint(force = true)
        if (index < 0) {
            val parsed = parse(normalized, ids, frontMatter = false)
            val inserted = parsed.blocks.ifEmpty {
                listOf(Block(ids.next(), BlockType.PARAGRAPH, normalized, ""))
            }
            if (doc.blocks.isEmpty()) {
                doc = DocState(leading = doc.leading + parsed.leading, blocks = inserted)
            } else {
                val last = doc.blocks.last()
                val sep = if (last.trailing.contains("\n\n") || last.trailing.contains("\r\n\r\n")) {
                    last.trailing
                } else {
                    blankLine()
                }
                doc = doc.copy(blocks = doc.blocks.dropLast(1) + last.copy(trailing = sep) + inserted)
            }
            val lastInserted = inserted.last()
            focusedId = lastInserted.id
            editValue = TextFieldValue(lastInserted.source, TextRange(lastInserted.source.length))
            clearStaleEcho()
            return true
        }

        val block = doc.blocks[index]
        val currentText = editValue.text
        val selStart = minOf(editValue.selection.start, editValue.selection.end).coerceIn(0, currentText.length)
        val selEnd = maxOf(editValue.selection.start, editValue.selection.end).coerceIn(selStart, currentText.length)
        val updated = currentText.substring(0, selStart) + normalized + currentText.substring(selEnd)
        val cursorAfter = selStart + normalized.length

        val keepSingleRawBlock = block.type == BlockType.FRONT_MATTER || block.type == BlockType.CODE_FENCE
        val parsedUpdated = if (keepSingleRawBlock || updated.isBlank()) null else parse(updated, frontMatter = false).blocks
        val needsReparse = !keepSingleRawBlock && updated.isNotBlank() && (
            normalized.contains("\n\n") ||
                hasFenceOpener(normalized) ||
                (parsedUpdated?.size ?: 0) != 1 ||
                parsedUpdated?.firstOrNull()?.type != block.type
            )

        if (!needsReparse) {
            editValue = TextFieldValue(updated, TextRange(cursorAfter.coerceIn(0, updated.length)))
            clearStaleEcho()
            syncDocFromEdit()
            return true
        }

        val spliced = doc.blocks.mapIndexed { i, b ->
            if (i == index) b.copy(source = updated) else b
        }
        val reparsed = reparse(spliced, index, ids)
        if (reparsed.isEmpty()) {
            val fallback = block.copy(type = BlockType.PARAGRAPH, source = updated)
            doc = doc.copy(blocks = listOf(fallback))
            focusedId = fallback.id
            editValue = TextFieldValue(updated, TextRange(cursorAfter.coerceIn(0, updated.length)))
            clearStaleEcho()
            return true
        }
        doc = doc.copy(blocks = reparsed)
        focusAtOffset(reparsed, index, cursorAfter)
        clearStaleEcho()
        return true
    }

    /** Converte [html] em Markdown e cola no cursor atual. */
    fun pasteHtmlAtCursor(html: String): Boolean =
        pasteMarkdownAtCursor(htmlToMarkdown(html))

    /** Insere imagem Markdown `![alt](destination)` no cursor atual. */
    fun insertImageMarkdown(alt: String, destination: String): Boolean {
        if (destination.isBlank()) return false
        return pasteMarkdownAtCursor("![$alt]($destination)")
    }

    fun tableAddRow(blockId: BlockId, afterRowIndex: Int? = null): Boolean =
        applyTableEdit(blockId) { addTableRow(it, afterRowIndex) }

    fun tableRemoveRow(blockId: BlockId, rowIndex: Int? = null): Boolean =
        applyTableEdit(blockId) { removeTableRow(it, rowIndex) }

    fun tableAddColumn(blockId: BlockId, afterColIndex: Int? = null): Boolean =
        applyTableEdit(blockId) { addTableColumn(it, afterColIndex) }

    fun tableRemoveColumn(blockId: BlockId, colIndex: Int? = null): Boolean =
        applyTableEdit(blockId) { removeTableColumn(it, colIndex) }

    fun tableMoveRow(blockId: BlockId, delta: Int): Boolean = applyTableEdit(blockId) { source ->
        val table = tableOf(source) ?: return@applyTableEdit null
        if (table.rows.size <= 1) return@applyTableEdit null
        val rowIndex = if (focusedId == blockId) {
            val lineIndex = activeLine1Based(editValue.text, editValue.selection.start) - 1
            if (lineIndex >= 2) (lineIndex - 2).coerceAtMost(table.rows.lastIndex) else 0
        } else {
            0
        }
        moveTableRow(source, rowIndex, delta)
    }

    fun tableMoveColumn(blockId: BlockId, colIndex: Int, delta: Int): Boolean =
        applyTableEdit(blockId) { moveTableColumn(it, colIndex, delta) }

    fun tableCycleAlignment(blockId: BlockId, colIndex: Int = 0): Boolean =
        applyTableEdit(blockId) { cycleTableColumnAlignment(it, colIndex) }

    private fun focusTableBlock(tableBlock: Block) {
        focusedId = tableBlock.id
        val firstCellCursor = if (tableBlock.source.startsWith("| ")) 2 else 0
        editValue = TextFieldValue(tableBlock.source, TextRange(firstCellCursor.coerceIn(0, tableBlock.source.length)))
        clearStaleEcho()
    }

    private fun applyTableEdit(blockId: BlockId, transform: (String) -> String?): Boolean {
        if (readOnly) return false
        val index = doc.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return false
        val block = doc.blocks[index]
        val updated = transform(block.source) ?: return false
        recordUndoCheckpoint()
        doc = doc.copy(
            blocks = doc.blocks.mapIndexed { i, b -> if (i == index) b.copy(source = updated) else b },
        )
        if (focusedId == blockId) {
            val start = editValue.selection.start.coerceIn(0, updated.length)
            val end = editValue.selection.end.coerceIn(start, updated.length)
            editValue = TextFieldValue(updated, TextRange(start, end))
            clearStaleEcho()
        }
        return true
    }

    /** `↑` na borda de cima: pula pro bloco anterior, cursor no fim. No-op no primeiro bloco. */
    fun focusPrevious(id: BlockId) {
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index <= 0) return
        focus(doc.blocks[index - 1])
    }

    /** `↓` na borda de baixo: pula pro bloco seguinte, cursor no início. No-op no último bloco. */
    fun focusNext(id: BlockId) {
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0 || index == doc.blocks.size - 1) return
        val next = doc.blocks[index + 1]
        focusedId = next.id
        editValue = TextFieldValue(next.source, TextRange(0))
    }

    fun undo() {
        if (readOnly) return
        val restored = undo.undo(currentFrame()) ?: return
        applyFrame(restored)
    }

    fun redo() {
        if (readOnly) return
        val restored = undo.redo(currentFrame()) ?: return
        applyFrame(restored)
    }

    private fun currentFrame() = UndoFrame(doc, focusedId, System.currentTimeMillis())

    private fun applyFrame(frame: UndoFrame) {
        doc = frame.doc
        focusedId = frame.focusedId
        val block = frame.focusedId?.let { fid -> doc.blocks.find { it.id == fid } }
        editValue = if (block != null) TextFieldValue(block.source, TextRange(block.source.length)) else TextFieldValue("")
        clearStaleEcho()
    }

    private fun recordUndoCheckpoint(force: Boolean = false) {
        undo.recordBeforeChange(currentFrame(), force = force)
    }

    private fun applySmartBackspaceResult(index: Int, r: SmartBackspace) {
        recordUndoCheckpoint()
        val block = doc.blocks[index]
        val newType = if (block.type == BlockType.FRONT_MATTER || block.type == BlockType.CODE_FENCE) {
            block.type
        } else {
            parse(r.text, frontMatter = false).blocks.firstOrNull()?.type ?: BlockType.PARAGRAPH
        }
        editValue = TextFieldValue(r.text, TextRange(r.cursor))
        doc = doc.copy(
            blocks = doc.blocks.mapIndexed { i, b -> if (i == index) b.copy(type = newType, source = r.text) else b },
        )
    }

    private fun isSingleCharDeleteBeforeCursor(prev: TextFieldValue, next: TextFieldValue): Boolean {
        if (!prev.selection.collapsed || !next.selection.collapsed) return false
        val c = prev.selection.start
        return c > 0 &&
            next.selection.start == c - 1 &&
            next.text.length == prev.text.length - 1 &&
            next.text.regionMatches(0, prev.text, 0, c - 1) &&
            next.text.regionMatches(c - 1, prev.text, c, prev.text.length - c)
    }

    private fun isSingleNewlineInsertAtCursor(prev: TextFieldValue, next: TextFieldValue): Boolean {
        if (!prev.selection.collapsed || !next.selection.collapsed) return false
        val c = prev.selection.start
        return next.selection.start == c + 1 &&
            next.text.length == prev.text.length + 1 &&
            next.text.getOrNull(c) == '\n' &&
            next.text.regionMatches(0, prev.text, 0, c) &&
            next.text.regionMatches(c + 1, prev.text, c, prev.text.length - c)
    }

    private fun markStaleEchoIfRewritten(rawInputText: String) {
        if (rawInputText != editValue.text) {
            staleEchoText = rawInputText
            staleEchoTarget = editValue.text
            staleEchoUntilMs = System.currentTimeMillis() + 120L
        }
    }

    private fun isStaleImeEcho(value: TextFieldValue): Boolean {
        val echo = staleEchoText ?: return false
        return System.currentTimeMillis() <= staleEchoUntilMs &&
            value.text == echo &&
            editValue.text == staleEchoTarget
    }

    private fun clearStaleEcho() {
        staleEchoText = null
        staleEchoTarget = null
        staleEchoUntilMs = 0L
    }

    private fun hasFenceOpener(text: String): Boolean = text.contains("```") || text.contains("~~~")

    /** Acha, a partir de [fromIndex], o bloco que contém o [targetOffset]-ésimo caractere da cauda, e foca ali. */
    private fun focusAtOffset(blocks: List<Block>, fromIndex: Int, targetOffset: Int) {
        var remaining = targetOffset
        for (i in fromIndex until blocks.size) {
            val block = blocks[i]
            if (remaining <= block.source.length) {
                focusedId = block.id
                editValue = TextFieldValue(block.source, TextRange(remaining.coerceIn(0, block.source.length)))
                return
            }
            remaining -= block.source.length + block.trailing.length
        }
        val last = blocks.lastOrNull() ?: return
        focusedId = last.id
        editValue = TextFieldValue(last.source, TextRange(last.source.length))
    }

    private fun syncDocFromEdit() {
        val id = focusedId ?: return
        doc = doc.copy(
            blocks = doc.blocks.map { if (it.id == id) it.copy(source = editValue.text) else it },
        )
    }

    private data class ActiveLineEdit(
        val localEditOffset: Int,
        val removeLen: Int,
        val insert: String,
    )

    private fun transformActiveLine(compute: (line: String) -> ActiveLineEdit): Boolean {
        val id = focusedId ?: return false
        val index = doc.blocks.indexOfFirst { it.id == id }
        if (index < 0) return false
        val block = doc.blocks[index]
        if (block.type == BlockType.CODE_FENCE || block.type == BlockType.FRONT_MATTER) return false

        val text = editValue.text
        val cursor = editValue.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', cursor - 1) + 1
        val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)

        val lineEdit = compute(line)
        val editOffset = lineStart + lineEdit.localEditOffset
        val newText = text.substring(0, editOffset) +
            lineEdit.insert +
            text.substring(editOffset + lineEdit.removeLen)

        val delta = lineEdit.insert.length - lineEdit.removeLen
        fun adjust(pos: Int): Int {
            val clamped = pos.coerceIn(0, text.length)
            return when {
                clamped < editOffset -> clamped
                clamped <= editOffset + lineEdit.removeLen -> editOffset + lineEdit.insert.length
                else -> clamped + delta
            }.coerceIn(0, newText.length)
        }
        val newStart = adjust(editValue.selection.start)
        val newEnd = adjust(editValue.selection.end)
        replaceFocusedSource(index, block, newText, newStart, newEnd)
        return true
    }

    /**
     * Troca o texto inteiro do bloco focado (com undo) e reclassifica o tipo; se o
     * novo texto virou vários blocos (ex.: título no meio de um parágrafo), reparseia
     * a cauda e foca onde o cursor caiu.
     */
    private fun replaceFocusedSource(index: Int, block: Block, newText: String, newStart: Int, newEnd: Int = newStart) {
        recordUndoCheckpoint()
        editValue = TextFieldValue(newText, TextRange(newStart, newEnd))
        clearStaleEcho()
        syncDocFromEdit()

        val parsed = if (newText.isBlank()) emptyList() else parse(newText, frontMatter = false).blocks
        if (parsed.size <= 1) {
            val newType = parsed.firstOrNull()?.type ?: BlockType.PARAGRAPH
            if (newType != block.type) {
                doc = doc.copy(
                    blocks = doc.blocks.mapIndexed { i, b -> if (i == index) b.copy(type = newType) else b },
                )
            }
        } else {
            val reparsed = reparse(doc.blocks, index, ids)
            if (reparsed.isNotEmpty()) {
                doc = doc.copy(blocks = reparsed)
                focusAtOffset(reparsed, index, newStart)
                clearStaleEcho()
            }
        }
    }

    private companion object {
        val HEADING_MARKER_REGEX = Regex("""^[ \t]*(#{1,6})[^\S\r\n]+""")
        val TASK_MARKER_REGEX = Regex("""^[-*+] \[[ xX]] """)
        val BULLET_MARKER_REGEX = Regex("""^[-*+] """)
        val ORDERED_MARKER_REGEX = Regex("""^\d{1,9}[.)] """)
        val QUOTE_MARKER_REGEX = Regex("""^(?:>[^\S\r\n]?)+""")
    }
}
