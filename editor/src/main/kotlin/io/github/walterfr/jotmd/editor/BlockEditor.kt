package io.github.walterfr.jotmd.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.walterfr.jotmd.core.Block
import io.github.walterfr.jotmd.core.BlockType
import io.github.walterfr.jotmd.core.DocRefs
import io.github.walterfr.jotmd.core.OutlineEntry
import io.github.walterfr.jotmd.core.extractMathBlock
import io.github.walterfr.jotmd.editor.ops.activeLine1Based
import io.github.walterfr.jotmd.editor.ops.formatSourceGutter
import io.github.walterfr.jotmd.editor.ops.highlightMarkdownSource

/**
 * Um bloco editável: focado mostra o markdown cru num [BasicTextField],
 * desfocado mostra o [BlockRenderer]. Parágrafo, título, lista e citação focados
 * mantêm a fonte do corpo (o texto não reflui); cerca, tabela, front matter, math,
 * HTML e o modo código-fonte inteiro usam monoespaçada.
 *
 * Aproximação por bloco inteiro, não por span como o Typora hoje: expõe a
 * sintaxe do bloco todo, não só do trecho sob o cursor. Deliberado, ver
 * DESIGN.md "Modelo de foco".
 */
@Composable
fun BlockEditor(
    block: Block,
    state: EditorState,
    modifier: Modifier = Modifier,
    outline: List<OutlineEntry> = emptyList(),
    refs: DocRefs = DocRefs.EMPTY,
    onCopyCode: ((String) -> Unit)? = null,
    onOpenImageLightbox: ((ImageRef) -> Unit)? = null,
) {
    val itemModifier = if (state.isFocusMode && state.focusedId != null && state.focusedId != block.id) {
        modifier.alpha(0.38f)
    } else {
        modifier
    }
    // Modo leitura: tocar não foca (sem `clickable`) e os controles de edição de tabela somem.
    val editable = !state.isReadMode
    // O texto tocado grava aqui a posição no fonte (ver SourceText) e o `clickable` a consome.
    // A limpeza roda na passagem Initial, antes do filho: toque fora do texto = cursor no fim.
    val tapOffset = remember(block.id) { arrayOfNulls<Int>(1) }
    val onSourceTap: (Int) -> Unit = remember(tapOffset) { { tapOffset[0] = it } }
    val tapToFocus = if (editable) {
        Modifier
            .pointerInput(tapOffset) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    tapOffset[0] = null
                }
            }
            .clickable {
                state.focus(block, tapOffset[0])
                tapOffset[0] = null
            }
    } else {
        Modifier
    }
    val activeSearchRange = state.activeSearchMatch
        ?.takeIf { it.blockId == block.id }
        ?.rangeInBlock

    when {
        state.focusedId == block.id -> {
            val text = state.editValue.text
            val totalLines = text.count { it == '\n' } + 1
            val activeLine = activeLine1Based(text, state.editValue.selection.start)
            Column(itemModifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth()) {
                    if (state.isSourceMode) {
                        SourceGutter(formatSourceGutter(totalLines, activeLine))
                        Spacer(Modifier.width(8.dp))
                    }
                    key(block.id) {
                        FocusedBlockField(block, state, activeSearchRange, Modifier.weight(1f))
                    }
                }
                // Em toque não há hover: a tabela focada leva os controles junto.
                if (block.type == BlockType.TABLE && !state.isSourceMode) {
                    TableControls(
                        onAddRow = { state.tableAddRow(block.id) },
                        onRemoveRow = { state.tableRemoveRow(block.id) },
                        onMoveRow = { state.tableMoveRow(block.id, it) },
                        onAddColumn = { state.tableAddColumn(block.id) },
                        onRemoveColumn = { state.tableRemoveColumn(block.id) },
                        onMoveColumn = { state.tableMoveColumn(block.id, if (it < 0) 1 else 0, it) },
                        onCycleAlign = { state.tableCycleAlignment(block.id, it) },
                    )
                }
            }
        }
        state.isSourceMode -> {
            val totalLines = block.source.count { it == '\n' } + 1
            val highlighted = remember(
                block.source,
                MdTokens.themePreset,
                state.searchHighlightQuery,
                state.searchHighlightCaseSensitive,
                state.searchHighlightWholeWord,
                state.searchHighlightRegex,
                activeSearchRange,
            ) {
                buildSourceHighlight(block.source, state, activeSearchRange)
            }
            Row(itemModifier.fillMaxWidth().then(tapToFocus)) {
                SourceGutter(formatSourceGutter(totalLines, activeLine1Based = null))
                Spacer(Modifier.width(8.dp))
                CompositionLocalProvider(LocalSourceTap provides onSourceTap) {
                    SourceText(
                        text = highlighted,
                        source = block.source,
                        modifier = Modifier.weight(1f),
                        style = sourceStyle,
                    )
                }
            }
        }
        else -> CompositionLocalProvider(LocalSourceTap provides onSourceTap) {
            BlockRenderer(
                block = block,
                modifier = itemModifier.fillMaxWidth().then(tapToFocus),
                onToggleTask = { state.toggleTask(block.id, it) },
                outline = outline,
                onSelectHeading = { state.focusBlockIndex(it) },
                onTableAddRow = if (editable) ({ state.tableAddRow(block.id) }) else null,
                onTableRemoveRow = if (editable) ({ state.tableRemoveRow(block.id) }) else null,
                onTableAddColumn = if (editable) ({ state.tableAddColumn(block.id) }) else null,
                onTableRemoveColumn = if (editable) ({ state.tableRemoveColumn(block.id) }) else null,
                onTableCycleAlign = if (editable) ({ col -> state.tableCycleAlignment(block.id, col) }) else null,
                refs = refs,
                searchQuery = state.searchHighlightQuery,
                searchCaseSensitive = state.searchHighlightCaseSensitive,
                searchWholeWord = state.searchHighlightWholeWord,
                searchRegex = state.searchHighlightRegex,
                activeSearchRange = activeSearchRange,
                onTableMoveRow = if (editable) ({ delta -> state.tableMoveRow(block.id, delta) }) else null,
                onTableMoveColumn = if (editable) {
                    { delta -> state.tableMoveColumn(block.id, if (delta < 0) 1 else 0, delta) }
                } else {
                    null
                },
                onCopyCode = onCopyCode,
                onOpenImageLightbox = onOpenImageLightbox,
                isReadMode = state.isReadMode,
                keepTableControls = state.lastFocusedId == block.id,
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun FocusedBlockField(
    block: Block,
    state: EditorState,
    activeSearchRange: IntRange?,
    modifier: Modifier = Modifier,
) {
    var hadFocus by remember(block.id) { mutableStateOf(false) }
    val focusRequester = remember(block.id) { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(block.id, state.focusRequestNonce) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    val visualTransformation = remember(
        state.isSourceMode,
        MdTokens.themePreset,
        state.searchHighlightQuery,
        state.searchHighlightCaseSensitive,
        state.searchHighlightWholeWord,
        state.searchHighlightRegex,
        activeSearchRange,
    ) {
        if (!state.isSourceMode) {
            VisualTransformation.None
        } else {
            VisualTransformation { text ->
                TransformedText(
                    buildSourceHighlight(text.text, state, activeSearchRange),
                    OffsetMapping.Identity,
                )
            }
        }
    }
    BasicTextField(
        value = state.editValue,
        onValueChange = { state.edit(it, block.id) },
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { info ->
                if (info.isFocused) hadFocus = true
                else if (hadFocus) state.release(block.id)
            }
            // No Android o teclado virtual (ex.: SwiftKey) recebe a tecla ANTES da view e
            // engole Ctrl+0..9; os atalhos com Ctrl/Alt precisam ser tratados antes dele.
            .onPreInterceptKeyBeforeSoftKeyboard { event ->
                (event.isCtrlPressed || event.isAltPressed) && handleKey(event, block, state, clipboard)
            }
            .onPreviewKeyEvent { event -> handleKey(event, block, state, clipboard) },
        textStyle = if (usesBodyFont(block, state)) bodyStyle else sourceStyle,
        cursorBrush = SolidColor(MdTokens.link),
        visualTransformation = visualTransformation,
    )
}

/** Texto corrido mantém a fonte do renderizado ao ganhar foco. */
private fun usesBodyFont(block: Block, state: EditorState): Boolean = !state.isSourceMode &&
    when (block.type) {
        BlockType.PARAGRAPH -> extractMathBlock(block.source) == null &&
            !block.source.trimStart().startsWith("$$")
        BlockType.HEADING, BlockType.UNORDERED_LIST, BlockType.ORDERED_LIST, BlockType.BLOCKQUOTE -> true
        else -> false
    }

private fun buildSourceHighlight(
    source: String,
    state: EditorState,
    activeSearchRange: IntRange?,
): AnnotatedString {
    val base = highlightMarkdownSource(source)
    if (state.searchHighlightQuery.isEmpty()) return base
    val activeOcc = activeOccurrenceIndex(
        source,
        activeSearchRange,
        state.searchHighlightQuery,
        state.searchHighlightCaseSensitive,
        state.searchHighlightWholeWord,
        state.searchHighlightRegex,
    )
    return applySearchHighlight(
        base,
        state.searchHighlightQuery,
        state.searchHighlightCaseSensitive,
        state.searchHighlightWholeWord,
        state.searchHighlightRegex,
        activeOcc,
    )
}

@Composable
private fun SourceGutter(text: String) {
    BasicText(
        text = text,
        modifier = Modifier.width(36.dp),
        style = sourceStyle.copy(
            color = MdTokens.muted,
            textAlign = TextAlign.End,
        ),
        softWrap = false,
    )
}

/**
 * Enter, Backspace no início, Delete no fim, `Tab`/`Shift+Tab`, `↑`/`↓` nas
 * bordas e atalhos `Ctrl+*` (`B`, `I`, `U`, `K`, `T`, `Z`, `Y`, `Shift+Z`, `/`) e os de
 * Parágrafo/Formato/seleção do Typora (`0..6`, `=`, `-`, `\`, `Shift+Q/[/]/\``/I`,
 * `[`, `]`, `L`, `D`, `E`, `Shift+C/D/K/M`, `Home`, `End`, `J`, `Alt+Shift+5`) — tabela em DESIGN.md §7.
 */
private fun handleKey(event: KeyEvent, block: Block, state: EditorState, clipboard: ClipboardManager): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val cursor = state.editValue.selection
    val text = state.editValue.text

    return when {
        event.isCtrlPressed && event.key == Key.Z && event.isShiftPressed -> {
            state.redo()
            true
        }
        event.isCtrlPressed && event.key == Key.Y -> {
            state.redo()
            true
        }
        event.isCtrlPressed && event.key == Key.Z -> {
            state.undo()
            true
        }
        // Atalhos de Parágrafo/Formato do Typora (Windows/Linux) — DESIGN.md §7.
        event.isCtrlPressed && !event.isShiftPressed && event.key in HEADING_KEYS ->
            state.applyHeadingLevel(HEADING_KEYS.getValue(event.key))
        event.isCtrlPressed && !event.isShiftPressed && event.key == Key.Equals -> state.stepHeadingLevel(increase = true)
        event.isCtrlPressed && !event.isShiftPressed && event.key == Key.Minus -> state.stepHeadingLevel(increase = false)
        event.isCtrlPressed && event.key == Key.Backslash -> state.clearFormat()
        event.isCtrlPressed && event.isShiftPressed && event.key == Key.Q -> state.toggleLinePrefix("> ")
        event.isCtrlPressed && event.isShiftPressed && event.key == Key.LeftBracket -> state.toggleLinePrefix("1. ")
        event.isCtrlPressed && event.isShiftPressed && event.key == Key.RightBracket -> state.toggleLinePrefix("- ")
        event.isCtrlPressed && !event.isShiftPressed && event.key == Key.LeftBracket -> state.tabAtCursor(shift = false)
        event.isCtrlPressed && !event.isShiftPressed && event.key == Key.RightBracket -> state.tabAtCursor(shift = true)
        event.isCtrlPressed && event.isShiftPressed && event.key == Key.Grave -> {
            state.wrapSelection("`")
            true
        }
        event.isAltPressed && event.isShiftPressed && event.key == Key.Five -> {
            state.wrapSelection("~~")
            true
        }
        event.isCtrlPressed && event.isShiftPressed && event.key == Key.I -> {
            state.wrapSelection("![", "]()")
            true
        }
        event.isCtrlPressed && !event.isShiftPressed && event.key == Key.L -> state.selectLine()
        event.isCtrlPressed && !event.isShiftPressed && event.key == Key.D -> state.selectWord()
        event.isCtrlPressed && event.isShiftPressed && event.key == Key.D -> state.deleteWord()
        event.isCtrlPressed && event.isShiftPressed && event.key == Key.K -> state.toggleFencedBlock("```")
        event.isCtrlPressed && event.isShiftPressed && event.key == Key.M -> state.toggleFencedBlock("$$")
        event.isCtrlPressed && event.key == Key.MoveHome -> state.jumpToTop()
        event.isCtrlPressed && event.key == Key.MoveEnd -> state.jumpToBottom()
        event.isCtrlPressed && !event.isShiftPressed && event.key == Key.J -> state.jumpToSelection()
        event.isCtrlPressed && !event.isShiftPressed && event.key == Key.E -> state.selectStyleScope()
        event.isCtrlPressed && event.isShiftPressed && event.key == Key.C -> {
            val markdown = state.markdownForCopy()
            if (markdown.isNotEmpty()) clipboard.setText(AnnotatedString(markdown))
            markdown.isNotEmpty()
        }
        event.isCtrlPressed && event.key == Key.B -> {
            state.wrapSelection("**")
            true
        }
        event.isCtrlPressed && event.key == Key.I -> {
            state.wrapSelection("*")
            true
        }
        event.isCtrlPressed && event.key == Key.U -> {
            state.wrapSelection("<u>", "</u>")
            true
        }
        event.isCtrlPressed && event.key == Key.K -> {
            state.wrapSelection("[", "]()")
            true
        }
        event.isCtrlPressed && event.key == Key.T -> state.insertTable()
        event.isCtrlPressed && event.key == Key.Slash -> {
            state.toggleSourceMode()
            true
        }
        event.key == Key.Tab -> state.tabAtCursor(shift = event.isShiftPressed)
        event.key == Key.Enter && block.type == BlockType.FRONT_MATTER && cursor.collapsed ->
            state.exitFrontMatterOnEnter()
        event.key == Key.Enter && cursor.collapsed && hasLineMarkers(block.type) &&
            state.smartEnterAtCursor() -> true
        event.key == Key.Enter && cursor.collapsed && isSplittable(block.type) -> {
            state.splitAtCursor()
            true
        }
        event.key == Key.Backspace && cursor.collapsed && state.backspaceAtCursor() -> true
        event.key == Key.Delete && cursor.collapsed && cursor.start == text.length &&
            state.deleteAtCursor() -> true
        event.key == Key.DirectionUp && cursor.collapsed && cursor.start == 0 -> {
            state.focusPrevious(block.id)
            true
        }
        event.key == Key.DirectionDown && cursor.collapsed && cursor.start == text.length -> {
            state.focusNext(block.id)
            true
        }
        else -> false
    }
}

/** `Ctrl+0` = parágrafo, `Ctrl+1..6` = H1..H6. */
private val HEADING_KEYS = mapOf(
    Key.Zero to 0, Key.One to 1, Key.Two to 2, Key.Three to 3, Key.Four to 4, Key.Five to 5, Key.Six to 6,
)

private fun isSplittable(type: BlockType) = type == BlockType.PARAGRAPH || type == BlockType.HEADING

/** Blocos cujo Enter continua o marcador da linha, como o Typora (ver ops/SmartEnter.kt). */
private fun hasLineMarkers(type: BlockType) =
    type == BlockType.UNORDERED_LIST || type == BlockType.ORDERED_LIST || type == BlockType.BLOCKQUOTE

private val sourceStyle: TextStyle
    get() = TextStyle(
        color = MdTokens.text,
        fontSize = MdTokens.base,
        lineHeight = MdTokens.bodyLineHeight,
        fontFamily = FontFamily.Monospace,
    )
