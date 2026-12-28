package io.github.walterfr.jotmd.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.walterfr.jotmd.core.Block
import io.github.walterfr.jotmd.core.BlockType
import io.github.walterfr.jotmd.core.DocRefs
import io.github.walterfr.jotmd.core.OutlineEntry
import io.github.walterfr.jotmd.core.extractMathBlock
import io.github.walterfr.jotmd.core.frontMatterOf
import io.github.walterfr.jotmd.core.isFootnoteDefinitionBlock
import io.github.walterfr.jotmd.core.isTocMarker
import io.github.walterfr.jotmd.core.parseFootnoteDefinition
import io.github.walterfr.jotmd.core.renderLatexToUnicode
import io.github.walterfr.jotmd.editor.ops.highlightCode
import io.github.walterfr.jotmd.editor.ops.renderedToSourceOffset

/**
 * Um bloco renderizado, sem edição. F1 do roadmap.
 *
 * Tipo sem tratamento cai no ramo de parágrafo, que mostra o markdown inline do
 * jeito que der.
 */
@Composable
fun BlockRenderer(
    block: Block,
    modifier: Modifier = Modifier,
    onToggleTask: (itemIndex: Int) -> Unit = {},
    outline: List<OutlineEntry> = emptyList(),
    onSelectHeading: ((blockIndex: Int) -> Unit)? = null,
    onTableAddRow: (() -> Unit)? = null,
    onTableRemoveRow: (() -> Unit)? = null,
    onTableAddColumn: (() -> Unit)? = null,
    onTableRemoveColumn: (() -> Unit)? = null,
    onTableCycleAlign: ((Int) -> Unit)? = null,
    refs: DocRefs = DocRefs.EMPTY,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
    onTableMoveRow: ((Int) -> Unit)? = null,
    onTableMoveColumn: ((Int) -> Unit)? = null,
    onCopyCode: ((String) -> Unit)? = null,
    onOpenImageLightbox: ((ImageRef) -> Unit)? = null,
    isReadMode: Boolean = false,
    keepTableControls: Boolean = false,
) {
    when (block.type) {
        BlockType.HEADING -> HeadingBlock(
            source = block.source,
            modifier = modifier,
            refs = refs,
            searchQuery = searchQuery,
            searchCaseSensitive = searchCaseSensitive,
            searchWholeWord = searchWholeWord,
            searchRegex = searchRegex,
            activeSearchRange = activeSearchRange,
        )
        BlockType.BLOCKQUOTE -> QuoteBlock(
            source = block.source,
            modifier = modifier,
            refs = refs,
            searchQuery = searchQuery,
            searchCaseSensitive = searchCaseSensitive,
            searchWholeWord = searchWholeWord,
            searchRegex = searchRegex,
            activeSearchRange = activeSearchRange,
        )
        BlockType.UNORDERED_LIST, BlockType.ORDERED_LIST -> ListBlock(
            source = block.source,
            modifier = modifier,
            onToggleTask = onToggleTask,
            searchQuery = searchQuery,
            searchCaseSensitive = searchCaseSensitive,
            searchWholeWord = searchWholeWord,
            searchRegex = searchRegex,
            activeSearchRange = activeSearchRange,
        )
        BlockType.TABLE -> TableBlock(
            source = block.source,
            modifier = modifier,
            onAddRow = onTableAddRow,
            onRemoveRow = onTableRemoveRow,
            onMoveRow = onTableMoveRow,
            onAddColumn = onTableAddColumn,
            onRemoveColumn = onTableRemoveColumn,
            onMoveColumn = onTableMoveColumn,
            onCycleAlign = onTableCycleAlign,
            keepControls = keepTableControls,
            refs = refs,
            searchQuery = searchQuery,
            searchCaseSensitive = searchCaseSensitive,
            searchWholeWord = searchWholeWord,
            searchRegex = searchRegex,
            activeSearchRange = activeSearchRange,
        )
        BlockType.CODE_FENCE -> CodeBlock(
            source = block.source,
            fenced = true,
            modifier = modifier,
            searchQuery = searchQuery,
            searchCaseSensitive = searchCaseSensitive,
            searchWholeWord = searchWholeWord,
            searchRegex = searchRegex,
            activeSearchRange = activeSearchRange,
            onCopyCode = onCopyCode,
        )
        BlockType.CODE_INDENTED -> CodeBlock(
            source = block.source,
            fenced = false,
            modifier = modifier,
            searchQuery = searchQuery,
            searchCaseSensitive = searchCaseSensitive,
            searchWholeWord = searchWholeWord,
            searchRegex = searchRegex,
            activeSearchRange = activeSearchRange,
            onCopyCode = onCopyCode,
        )
        BlockType.HORIZONTAL_RULE -> RuleBlock(modifier)
        BlockType.FRONT_MATTER -> MetaBlock(
            source = block.source,
            modifier = modifier,
            searchQuery = searchQuery,
            searchCaseSensitive = searchCaseSensitive,
            searchWholeWord = searchWholeWord,
            searchRegex = searchRegex,
            activeSearchRange = activeSearchRange,
        )
        BlockType.LINK_DEFINITION -> if (isFootnoteDefinitionBlock(block.source)) {
            FootnoteDefBlock(
                source = block.source,
                refs = refs,
                modifier = modifier,
                searchQuery = searchQuery,
                searchCaseSensitive = searchCaseSensitive,
                searchWholeWord = searchWholeWord,
                searchRegex = searchRegex,
                activeSearchRange = activeSearchRange,
            )
        } else {
            LinkDefBlock(
                source = block.source,
                modifier = modifier,
                searchQuery = searchQuery,
                searchCaseSensitive = searchCaseSensitive,
                searchWholeWord = searchWholeWord,
                searchRegex = searchRegex,
                activeSearchRange = activeSearchRange,
            )
        }
        BlockType.PARAGRAPH -> when {
            isTocMarker(block.source) -> TocBlock(outline, modifier, onSelectHeading)
            isFootnoteDefinitionBlock(block.source) -> FootnoteDefBlock(
                source = block.source,
                refs = refs,
                modifier = modifier,
                searchQuery = searchQuery,
                searchCaseSensitive = searchCaseSensitive,
                searchWholeWord = searchWholeWord,
                searchRegex = searchRegex,
                activeSearchRange = activeSearchRange,
            )
            else -> {
                val mathExpr = remember(block.source) { extractMathBlock(block.source) }
                if (mathExpr != null) {
                    MathBlock(
                        latex = mathExpr,
                        rawSource = block.source,
                        modifier = modifier,
                        searchQuery = searchQuery,
                        searchCaseSensitive = searchCaseSensitive,
                        searchWholeWord = searchWholeWord,
                        searchRegex = searchRegex,
                        activeSearchRange = activeSearchRange,
                    )
                } else {
                    val image = remember(block.source) { soleImage(block.source) }
                    if (image != null) {
                        val currentLightbox = rememberUpdatedState(onOpenImageLightbox)
                        val currentImage = rememberUpdatedState(image)
                        val previewMod = if (onOpenImageLightbox != null && isReadMode) {
                            modifier.pointerInput(Unit) {
                                detectTapGestures(onTap = { currentLightbox.value?.invoke(currentImage.value) })
                            }
                        } else {
                            modifier
                        }
                        Box(previewMod) {
                            ImagePreview(image, Modifier.fillMaxWidth())
                            if (onOpenImageLightbox != null) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(18.dp)
                                        .background(MdTokens.metaBackground.copy(alpha = 0.88f), RoundedCornerShape(4.dp))
                                        .border(1.dp, MdTokens.codeBorder, RoundedCornerShape(4.dp))
                                        .pointerInput(Unit) {
                                            detectTapGestures(onTap = { currentLightbox.value?.invoke(currentImage.value) })
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    BasicText(
                                        AnnotatedString("⤢"),
                                        style = bodyStyle.copy(fontSize = MdTokens.base * 0.8f, color = MdTokens.muted),
                                    )
                                }
                            }
                        }
                    } else {
                        ParagraphBlock(
                            source = block.source,
                            modifier = modifier,
                            refs = refs,
                            searchQuery = searchQuery,
                            searchCaseSensitive = searchCaseSensitive,
                            searchWholeWord = searchWholeWord,
                            searchRegex = searchRegex,
                            activeSearchRange = activeSearchRange,
                        )
                    }
                }
            }
        }
        else -> when {
            isFootnoteDefinitionBlock(block.source) -> FootnoteDefBlock(
                source = block.source,
                refs = refs,
                modifier = modifier,
                searchQuery = searchQuery,
                searchCaseSensitive = searchCaseSensitive,
                searchWholeWord = searchWholeWord,
                searchRegex = searchRegex,
                activeSearchRange = activeSearchRange,
            )
            else -> {
                val mathExpr = remember(block.source) { extractMathBlock(block.source) }
                if (mathExpr != null) {
                    MathBlock(
                        latex = mathExpr,
                        rawSource = block.source,
                        modifier = modifier,
                        searchQuery = searchQuery,
                        searchCaseSensitive = searchCaseSensitive,
                        searchWholeWord = searchWholeWord,
                        searchRegex = searchRegex,
                        activeSearchRange = activeSearchRange,
                    )
                } else {
                    ParagraphBlock(
                        source = block.source,
                        modifier = modifier,
                        refs = refs,
                        searchQuery = searchQuery,
                        searchCaseSensitive = searchCaseSensitive,
                        searchWholeWord = searchWholeWord,
                        searchRegex = searchRegex,
                        activeSearchRange = activeSearchRange,
                    )
                }
            }
        }
    }
}

internal val bodyStyle: TextStyle
    get() = TextStyle(
        color = MdTokens.text,
        fontSize = MdTokens.base,
        lineHeight = MdTokens.bodyLineHeight,
        fontFamily = MdTokens.bodyFontFamily,
    )

@Composable
private fun rememberInlineText(
    source: String,
    refs: DocRefs,
    searchQuery: String,
    searchCaseSensitive: Boolean,
    searchWholeWord: Boolean,
    searchRegex: Boolean,
    activeSearchRange: IntRange?,
): AnnotatedString = remember(
    source,
    refs,
    MdTokens.themePreset,
    searchQuery,
    searchCaseSensitive,
    searchWholeWord,
    searchRegex,
    activeSearchRange,
) {
    val base = inlineText(source, refs)
    if (searchQuery.isEmpty()) {
        base
    } else {
        val activeOcc = activeOccurrenceIndex(
            source,
            activeSearchRange,
            searchQuery,
            searchCaseSensitive,
            searchWholeWord,
            searchRegex,
        )
        applySearchHighlight(
            base,
            searchQuery,
            searchCaseSensitive,
            searchWholeWord,
            searchRegex,
            activeOcc,
        )
    }
}

@Composable
private fun ParagraphBlock(
    source: String,
    modifier: Modifier = Modifier,
    refs: DocRefs = DocRefs.EMPTY,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
) {
    val text = rememberInlineText(
        source,
        refs,
        searchQuery,
        searchCaseSensitive,
        searchWholeWord,
        searchRegex,
        activeSearchRange,
    )
    SourceText(text, source, modifier.fillMaxWidth())
}

@Composable
private fun HeadingBlock(
    source: String,
    modifier: Modifier = Modifier,
    refs: DocRefs = DocRefs.EMPTY,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
) {
    val level = remember(source) { headingLevel(source) }
    val text = rememberInlineText(
        source,
        refs,
        searchQuery,
        searchCaseSensitive,
        searchWholeWord,
        searchRegex,
        activeSearchRange,
    )
    val scale = MdTokens.headingScale[level - 1]

    Column(modifier.fillMaxWidth()) {
        SourceText(
            text,
            source,
            style = bodyStyle.copy(
                fontSize = MdTokens.base * scale,
                lineHeight = MdTokens.base * scale * MdTokens.headingLineHeight[level - 1],
                fontWeight = FontWeight.Bold,
                color = if (level == 6) MdTokens.muted else MdTokens.headingText,
            ),
        )
        if (MdTokens.hasRule(level)) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(MdTokens.headingRule))
        }
    }
}

private fun alertColor(type: QuoteAlertType): Color = when (type) {
    QuoteAlertType.NOTE -> MdTokens.palette.alertNote
    QuoteAlertType.TIP -> MdTokens.palette.alertTip
    QuoteAlertType.IMPORTANT -> MdTokens.palette.alertImportant
    QuoteAlertType.WARNING -> MdTokens.palette.alertWarning
    QuoteAlertType.CAUTION -> MdTokens.palette.alertCaution
}

@Composable
private fun QuoteBlock(
    source: String,
    modifier: Modifier = Modifier,
    refs: DocRefs = DocRefs.EMPTY,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
) {
    val alert = remember(source) { quoteAlertOf(source) }
    val barColor = if (alert != null) alertColor(alert.type) else MdTokens.quoteBar
    // IntrinsicSize.Min faz a Row medir a altura do texto primeiro, e só então a
    // barra pode acompanhá-la com fillMaxHeight.
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .width(MdTokens.quoteBarWidth)
                .fillMaxHeight()
                .background(barColor),
        )
        if (alert != null) {
            val accent = alertColor(alert.type)
            Column(Modifier.padding(horizontal = MdTokens.quotePadding)) {
                BasicText(
                    AnnotatedString(alert.type.label),
                    style = bodyStyle.copy(color = accent, fontWeight = FontWeight.Bold),
                )
                if (alert.bodySource.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    val body = rememberInlineText(
                        alert.bodySource,
                        refs,
                        searchQuery,
                        searchCaseSensitive,
                        searchWholeWord,
                        searchRegex,
                        activeSearchRange = null,
                    )
                    // O corpo começa depois de `[!TIPO]`; os `>` são pulados pelo mapeamento.
                    SourceText(body, source, from = source.indexOf(']') + 1)
                }
            }
        } else {
            val text = rememberInlineText(
                source,
                refs,
                searchQuery,
                searchCaseSensitive,
                searchWholeWord,
                searchRegex,
                activeSearchRange,
            )
            SourceText(
                text,
                source,
                Modifier.padding(horizontal = MdTokens.quotePadding),
                style = bodyStyle.copy(color = MdTokens.muted),
            )
        }
    }
}

@Composable
private fun ListBlock(
    source: String,
    modifier: Modifier = Modifier,
    onToggleTask: (Int) -> Unit = {},
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
) {
    val currentToggle = rememberUpdatedState(onToggleTask)
    val rows = remember(
        source,
        MdTokens.themePreset,
        searchQuery,
        searchCaseSensitive,
        searchWholeWord,
        searchRegex,
        activeSearchRange,
    ) {
        val rawRows = listRows(source)
        if (searchQuery.isEmpty()) {
            rawRows
        } else {
            val blockActiveOcc = activeOccurrenceIndex(
                source,
                activeSearchRange,
                searchQuery,
                searchCaseSensitive,
                searchWholeWord,
                searchRegex,
            )
            var seenHits = 0
            rawRows.map { row ->
                val hitCount = findSearchMatchRanges(
                    row.content.text,
                    searchQuery,
                    searchCaseSensitive,
                    searchWholeWord,
                    searchRegex,
                ).size
                val localActive = blockActiveOcc?.let { it - seenHits }?.takeIf { it in 0 until hitCount }
                seenHits += hitCount
                row.copy(
                    content = applySearchHighlight(
                        row.content,
                        searchQuery,
                        searchCaseSensitive,
                        searchWholeWord,
                        searchRegex,
                        localActive,
                    ),
                )
            }
        }
    }
    Column(modifier.fillMaxWidth()) {
        for ((index, row) in rows.withIndex()) {
            if (index > 0) Spacer(Modifier.height(4.dp))
            Row(Modifier.padding(start = MdTokens.listIndent * row.depth)) {
                // pointerInput(Unit) + detectTapGestures, não clickable: clickable tira o foco
                // do BasicTextField antes do toque chegar (ver ToolbarButton). Área >= 40dp.
                val tap = if (row.checked != null) {
                    Modifier
                        .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { currentToggle.value(index) })
                        }
                } else {
                    Modifier.width(28.dp)
                }
                val label = markerLabel(row)
                if (label == "•" || label == "◦") {
                    // `list-style: disc` do navegador é maior que o glifo "•" na mesma fonte
                    // (~0.35em); desenha o disco centrado na 1ª linha, como o Typora.
                    val lineHeight = with(LocalDensity.current) { MdTokens.bodyLineHeight.toDp() }
                    val color = MdTokens.text
                    val filled = label == "•"
                    Box(
                        tap.height(lineHeight).drawBehind {
                            val r = MdTokens.base.toPx() * 0.175f
                            val center = Offset(r + 6.dp.toPx(), size.height / 2)
                            if (filled) drawCircle(color, r, center)
                            else drawCircle(color, r - 0.5.dp.toPx(), center, style = Stroke(1.dp.toPx()))
                        },
                    )
                } else {
                    BasicText(AnnotatedString(label), tap, style = bodyStyle)
                }
                val start = row.sourceStart
                if (start != null) {
                    SourceText(row.content, source, Modifier.weight(1f), from = start)
                } else {
                    BasicText(row.content, style = bodyStyle)
                }
            }
        }
    }
}

@Composable
private fun TocBlock(
    outline: List<OutlineEntry>,
    modifier: Modifier = Modifier,
    onSelectHeading: ((Int) -> Unit)? = null,
) {
    val shape = RoundedCornerShape(MdTokens.cornerRadius)
    Column(
        modifier
            .fillMaxWidth()
            .background(MdTokens.metaBackground, shape)
            .border(1.dp, MdTokens.codeBorder, shape)
            .padding(12.dp),
    ) {
        BasicText(
            AnnotatedString(LocalJotStrings.current.outline),
            style = bodyStyle.copy(fontWeight = FontWeight.Bold, color = MdTokens.headingText),
        )
        Spacer(Modifier.height(6.dp))
        if (outline.isEmpty()) {
            BasicText(
                AnnotatedString(LocalJotStrings.current.noHeadings),
                style = bodyStyle.copy(color = MdTokens.muted, fontSize = MdTokens.base * 0.9f),
            )
        } else {
            for (entry in outline) {
                TocEntryRow(entry, onSelectHeading)
            }
        }
    }
}

@Composable
private fun TocEntryRow(entry: OutlineEntry, onSelectHeading: ((Int) -> Unit)?) {
    val currentIndex = rememberUpdatedState(entry.blockIndex)
    val currentSelect = rememberUpdatedState(onSelectHeading)
    val indent = ((entry.level - 1).coerceAtLeast(0) * 14).dp
    BasicText(
        AnnotatedString(entry.title),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indent, top = 3.dp, bottom = 3.dp)
            .then(
                if (onSelectHeading != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(onTap = { currentSelect.value?.invoke(currentIndex.value) })
                    }
                } else {
                    Modifier
                },
            ),
        style = bodyStyle.copy(color = MdTokens.link, fontSize = MdTokens.base * 0.95f),
    )
}

@Composable
private fun TableBlock(
    source: String,
    modifier: Modifier = Modifier,
    onAddRow: (() -> Unit)? = null,
    onRemoveRow: (() -> Unit)? = null,
    onMoveRow: ((Int) -> Unit)? = null,
    onAddColumn: (() -> Unit)? = null,
    onRemoveColumn: (() -> Unit)? = null,
    onMoveColumn: ((Int) -> Unit)? = null,
    onCycleAlign: ((Int) -> Unit)? = null,
    keepControls: Boolean = false,
    refs: DocRefs = DocRefs.EMPTY,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
) {
    val table = remember(source) { tableOf(source) }
    if (table == null) {
        ParagraphBlock(
            source = source,
            modifier = modifier,
            refs = refs,
            searchQuery = searchQuery,
            searchCaseSensitive = searchCaseSensitive,
            searchWholeWord = searchWholeWord,
            searchRegex = searchRegex,
            activeSearchRange = activeSearchRange,
        )
        return
    }
    val hasActions = onAddRow != null ||
        onRemoveRow != null ||
        onMoveRow != null ||
        onAddColumn != null ||
        onRemoveColumn != null ||
        onMoveColumn != null ||
        onCycleAlign != null

    val content: @Composable (Modifier) -> Unit = { rowModifier ->
        // Coluna por coluna, não linha por linha: cada coluna tem a largura da célula
        // mais larga, e as células preenchem essa largura. Célula com largura própria
        // por linha desalinhava as colunas e deixava centro/direita sem efeito.
        // Como `#write table { width: 100% }` do Typora: a sobra da linha é repartida
        // entre as colunas na proporção da largura natural; tabela mais larga que a
        // coluna de texto mantém a largura natural e rola na horizontal.
        BoxWithConstraints(rowModifier.fillMaxWidth()) {
            val available = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
            val minColumn = with(LocalDensity.current) { 72.dp.roundToPx() }
            Layout(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                content = {
            table.headers.indices.forEach { col ->
                val align = when (table.alignments.getOrNull(col)) {
                    TableAlignment.CENTER -> TextAlign.Center
                    TableAlignment.RIGHT -> TextAlign.End
                    else -> TextAlign.Start
                }
                Column {
                    TableCell(
                        text = table.headers[col],
                        align = align,
                        header = true,
                        firstColumn = col == 0,
                        refs = refs,
                        searchQuery = searchQuery,
                        searchCaseSensitive = searchCaseSensitive,
                        searchWholeWord = searchWholeWord,
                        searchRegex = searchRegex,
                    )
                    for ((rowIndex, row) in table.rows.withIndex()) {
                        TableCell(
                            text = row[col],
                            align = align,
                            striped = rowIndex % 2 == 1,
                            firstColumn = col == 0,
                            refs = refs,
                            searchQuery = searchQuery,
                            searchCaseSensitive = searchCaseSensitive,
                            searchWholeWord = searchWholeWord,
                            searchRegex = searchRegex,
                        )
                    }
                }
            }
                },
            ) { measurables, _ ->
                val widths = tableColumnWidths(
                    natural = measurables.map { maxOf(it.maxIntrinsicWidth(Constraints.Infinity), minColumn) },
                    available = available,
                )
                val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixedWidth(widths[i])) }
                layout(widths.sum(), placeables.maxOfOrNull { it.height } ?: 0) {
                    var x = 0
                    placeables.forEach { it.place(x, 0); x += it.width }
                }
            }
        }
    }

    if (!hasActions) {
        content(modifier)
        return
    }

    // Controles só com o ponteiro sobre a tabela ou se ela foi a última focada. Ficam
    // abaixo para o hover não empurrar a tabela debaixo do ponteiro.
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Column(modifier.fillMaxWidth().hoverable(hover)) {
        content(Modifier)
        if (hovered || keepControls) {
            TableControls(
                onAddRow = onAddRow,
                onRemoveRow = onRemoveRow,
                onMoveRow = onMoveRow,
                onAddColumn = onAddColumn,
                onRemoveColumn = onRemoveColumn,
                onMoveColumn = onMoveColumn,
                onCycleAlign = onCycleAlign,
            )
        }
    }
}

@Composable
internal fun TableControls(
    onAddRow: (() -> Unit)?,
    onRemoveRow: (() -> Unit)?,
    onMoveRow: ((Int) -> Unit)?,
    onAddColumn: (() -> Unit)?,
    onRemoveColumn: (() -> Unit)?,
    onMoveColumn: ((Int) -> Unit)?,
    onCycleAlign: ((Int) -> Unit)?,
) {
    val strings = LocalJotStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onAddRow != null) TableEditButton(strings.tableAddRow, onAddRow)
        if (onRemoveRow != null) TableEditButton(strings.tableRemoveRow, onRemoveRow)
        if (onMoveRow != null) {
            TableEditButton(strings.tableMoveRowUp) { onMoveRow(-1) }
            TableEditButton(strings.tableMoveRowDown) { onMoveRow(1) }
        }
        if (onAddColumn != null) TableEditButton(strings.tableAddColumn, onAddColumn)
        if (onRemoveColumn != null) TableEditButton(strings.tableRemoveColumn, onRemoveColumn)
        if (onMoveColumn != null) {
            TableEditButton(strings.tableMoveColumnLeft) { onMoveColumn(-1) }
            TableEditButton(strings.tableMoveColumnRight) { onMoveColumn(1) }
        }
        if (onCycleAlign != null) TableEditButton(strings.tableAlign) { onCycleAlign(0) }
    }
}

@Composable
private fun TableEditButton(label: String, onClick: () -> Unit) {
    val currentOnClick = rememberUpdatedState(onClick)
    val shape = RoundedCornerShape(MdTokens.cornerRadius)
    // Alvo de 40dp em volta do mesmo chip; pointerInput preserva o foco (Armadilha 5).
    Box(
        Modifier
            .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = label
                onClick(action = {
                    currentOnClick.value()
                    true
                })
            }
            .pointerInput(Unit) { detectTapGestures(onTap = { currentOnClick.value() }) },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = AnnotatedString(label),
            modifier = Modifier
                .background(MdTokens.fenceBackground, shape)
                .border(1.dp, MdTokens.codeBorder, shape)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            style = bodyStyle.copy(
                fontSize = MdTokens.base * 0.8f,
                color = MdTokens.muted,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

/** Recebe a posição, no markdown cru do bloco, do último toque em texto renderizado. */
internal val LocalSourceTap = staticCompositionLocalOf<((Int) -> Unit)?> { null }

/**
 * [BasicText] que informa em [LocalSourceTap] onde o toque caiu no fonte. Só observa o
 * toque, sem consumir: links, `clickable` do bloco e rolagem seguem como antes.
 * [from] = início, em [source], do trecho que [text] renderiza.
 */
@Composable
internal fun SourceText(
    text: AnnotatedString,
    source: String,
    modifier: Modifier = Modifier,
    style: TextStyle = bodyStyle,
    from: Int = 0,
    softWrap: Boolean = true,
) {
    val onTap = rememberUpdatedState(LocalSourceTap.current)
    val args = rememberUpdatedState(Triple(text.text, source, from))
    val layout = remember { arrayOfNulls<TextLayoutResult>(1) }
    BasicText(
        text = text,
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val report = onTap.value ?: return@awaitEachGesture
                val result = layout[0] ?: return@awaitEachGesture
                val (rendered, src, start) = args.value
                val base = start.coerceIn(0, src.length)
                val offset = result.getOffsetForPosition(down.position)
                report(base + renderedToSourceOffset(rendered, src.substring(base), offset))
            }
        },
        style = style,
        softWrap = softWrap,
        onTextLayout = { layout[0] = it },
    )
}

@Composable
private fun TableCell(
    text: String,
    align: TextAlign,
    header: Boolean = false,
    striped: Boolean = false,
    firstColumn: Boolean = false,
    refs: DocRefs = DocRefs.EMPTY,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
) {
    val borderColor = MdTokens.tableBorder
    val rowBackground = if (header || striped) MdTokens.fenceBackground else Color.Transparent
    val rendered = rememberInlineText(
        source = text,
        refs = refs,
        searchQuery = searchQuery,
        searchCaseSensitive = searchCaseSensitive,
        searchWholeWord = searchWholeWord,
        searchRegex = searchRegex,
        activeSearchRange = null,
    )
    // Grade do tema github do Typora: `th, td { border: 1px solid #dfe2e5; padding: 6px 13px }`,
    // `thead, tr:nth-child(2n) { background: #f8f8f8 }`. Cada célula pinta direita/baixo;
    // a 1ª coluna pinta a esquerda e o cabeçalho o topo, para não dobrar a linha.
    BasicText(
        rendered,
        Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .drawBehind {
                val w = 1.dp.toPx()
                drawRect(borderColor, Offset(size.width - w, 0f), Size(w, size.height))
                drawRect(borderColor, Offset(0f, size.height - w), Size(size.width, w))
                if (firstColumn) drawRect(borderColor, Offset.Zero, Size(w, size.height))
                if (header) drawRect(borderColor, Offset.Zero, Size(size.width, w))
            }
            .padding(horizontal = 13.dp, vertical = 6.dp),
        style = bodyStyle.copy(
            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
            textAlign = align,
        ),
    )
}

private fun markerLabel(row: ListRow): String = when {
    row.checked == true -> "☑"
    row.checked == false -> "☐"
    row.marker.firstOrNull()?.isDigit() == true -> row.marker
    row.depth == 0 -> "•"
    else -> "◦"
}

@Composable
private fun CodeBlock(
    source: String,
    fenced: Boolean,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
    onCopyCode: ((String) -> Unit)? = null,
) {
    val fence = remember(source, fenced) {
        if (fenced) fenceOf(source) else Fence(null, dedentIndentedCode(source))
    }
    val highlighted = remember(
        source,
        fence.code,
        fence.language,
        fenced,
        MdTokens.themePreset,
        searchQuery,
        searchCaseSensitive,
        searchWholeWord,
        searchRegex,
        activeSearchRange,
    ) {
        val base = highlightCode(fence.code, fence.language)
        if (searchQuery.isEmpty()) {
            base
        } else {
            val activeOcc = if (activeSearchRange == null) {
                null
            } else if (fenced) {
                val codeStart = source.indexOf('\n').let { if (it < 0) 0 else it + 1 }
                val codeEnd = codeStart + fence.code.length
                val codeMatches = findSearchMatchRanges(
                    source,
                    searchQuery,
                    searchCaseSensitive,
                    searchWholeWord,
                    searchRegex,
                ).filter { it.first >= codeStart && it.last < codeEnd }
                codeMatches.indexOfFirst { it == activeSearchRange || activeSearchRange.first in it }
                    .takeIf { it >= 0 }
            } else {
                activeOccurrenceIndex(
                    source,
                    activeSearchRange,
                    searchQuery,
                    searchCaseSensitive,
                    searchWholeWord,
                    searchRegex,
                )
            }
            applySearchHighlight(
                base,
                searchQuery,
                searchCaseSensitive,
                searchWholeWord,
                searchRegex,
                activeOcc,
            )
        }
    }
    val copyLabel = LocalJotStrings.current.copyCode
    val currentCopy = rememberUpdatedState(onCopyCode)
    val currentCode = rememberUpdatedState(fence.code)
    val shape = RoundedCornerShape(MdTokens.cornerRadius)
    Box(
        modifier
            .fillMaxWidth()
            .background(MdTokens.fenceBackground, shape)
            .border(1.dp, MdTokens.codeBorder, shape)
            .padding(MdTokens.codePadding),
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (!fence.language.isNullOrBlank() || onCopyCode != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        fence.language.orEmpty(),
                        style = bodyStyle.copy(color = MdTokens.muted, fontSize = MdTokens.base * 0.8f),
                    )
                    if (onCopyCode != null) {
                        // pointerInput(Unit) preserva foco do editor (Armadilha 5).
                        Box(
                            modifier = Modifier
                                .background(MdTokens.metaBackground, RoundedCornerShape(4.dp))
                                .border(1.dp, MdTokens.codeBorder, RoundedCornerShape(4.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures(onTap = { currentCopy.value?.invoke(currentCode.value) })
                                }
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            BasicText(
                                AnnotatedString(copyLabel),
                                style = bodyStyle.copy(color = MdTokens.muted, fontSize = MdTokens.base * 0.75f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            SourceText(
                highlighted,
                source,
                from = if (fenced) source.indexOf('\n') + 1 else 0,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                style = bodyStyle.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = MdTokens.base * 0.9f,
                    lineHeight = MdTokens.base * 0.9f * 1.45f,
                ),
                softWrap = false,
            )
        }
    }
}

@Composable
private fun rememberHighlightedPlainText(
    rawSource: String,
    displayText: String,
    searchQuery: String,
    searchCaseSensitive: Boolean,
    searchWholeWord: Boolean,
    searchRegex: Boolean,
    activeSearchRange: IntRange?,
): AnnotatedString = remember(
    rawSource,
    displayText,
    MdTokens.themePreset,
    searchQuery,
    searchCaseSensitive,
    searchWholeWord,
    searchRegex,
    activeSearchRange,
) {
    val base = AnnotatedString(displayText)
    if (searchQuery.isEmpty()) {
        base
    } else {
        val activeOcc = activeOccurrenceIndex(
            rawSource,
            activeSearchRange,
            searchQuery,
            searchCaseSensitive,
            searchWholeWord,
            searchRegex,
        )
        applySearchHighlight(
            base,
            searchQuery,
            searchCaseSensitive,
            searchWholeWord,
            searchRegex,
            activeOcc,
        )
    }
}

@Composable
private fun MathBlock(
    latex: String,
    rawSource: String,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
) {
    val rendered = remember(latex) { renderLatexToUnicode(latex) }
    val display = rememberHighlightedPlainText(
        rawSource = rawSource,
        displayText = rendered,
        searchQuery = searchQuery,
        searchCaseSensitive = searchCaseSensitive,
        searchWholeWord = searchWholeWord,
        searchRegex = searchRegex,
        activeSearchRange = activeSearchRange,
    )
    val shape = RoundedCornerShape(MdTokens.cornerRadius)
    Box(
        modifier
            .fillMaxWidth()
            .background(MdTokens.fenceBackground, shape)
            .border(1.dp, MdTokens.codeBorder, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = display,
            style = bodyStyle.copy(
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontSize = MdTokens.base * 1.1f,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

@Composable
private fun FootnoteDefBlock(
    source: String,
    refs: DocRefs,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
) {
    val parsed = remember(source) { parseFootnoteDefinition(source) }
    if (parsed == null) {
        ParagraphBlock(
            source = source,
            modifier = modifier,
            refs = refs,
            searchQuery = searchQuery,
            searchCaseSensitive = searchCaseSensitive,
            searchWholeWord = searchWholeWord,
            searchRegex = searchRegex,
            activeSearchRange = activeSearchRange,
        )
        return
    }
    val (id, content) = parsed
    val number = refs.footnoteNumber(id)
    val prefix = "[${number ?: id}]"
    val body = rememberInlineText(
        source = content,
        refs = refs,
        searchQuery = searchQuery,
        searchCaseSensitive = searchCaseSensitive,
        searchWholeWord = searchWholeWord,
        searchRegex = searchRegex,
        activeSearchRange = activeSearchRange,
    )
    Row(modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        BasicText(
            text = AnnotatedString(prefix),
            style = bodyStyle.copy(
                color = MdTokens.link,
                fontWeight = FontWeight.SemiBold,
                fontSize = MdTokens.base * 0.9f,
            ),
        )
        Spacer(Modifier.width(8.dp))
        BasicText(
            text = body,
            modifier = Modifier.weight(1f),
            style = bodyStyle.copy(fontSize = MdTokens.base * 0.92f),
        )
    }
}

@Composable
private fun LinkDefBlock(
    source: String,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
) {
    val display = rememberHighlightedPlainText(
        rawSource = source,
        displayText = source,
        searchQuery = searchQuery,
        searchCaseSensitive = searchCaseSensitive,
        searchWholeWord = searchWholeWord,
        searchRegex = searchRegex,
        activeSearchRange = activeSearchRange,
    )
    BasicText(
        text = display,
        modifier = modifier.fillMaxWidth(),
        style = bodyStyle.copy(
            color = MdTokens.muted,
            fontFamily = FontFamily.Monospace,
            fontSize = MdTokens.base * 0.85f,
            lineHeight = MdTokens.base * 0.85f * 1.45f,
        ),
    )
}

/**
 * Front matter como o Typora (`pre.md-meta-block` do tema github): YAML cru sem
 * os delimitadores `---`, monoespaçado, 85%, cinza, fundo #f7f7f7.
 */
@Composable
private fun MetaBlock(
    source: String,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    searchCaseSensitive: Boolean = false,
    searchWholeWord: Boolean = false,
    searchRegex: Boolean = false,
    activeSearchRange: IntRange? = null,
) {
    val fm = remember(source) { frontMatterOf(source) }
    val shape = RoundedCornerShape(MdTokens.cornerRadius)
    if (searchQuery.isEmpty() && fm != null && fm.fields.isNotEmpty()) {
        Column(
            modifier
                .fillMaxWidth()
                .background(MdTokens.metaBackground, shape)
                .border(1.dp, MdTokens.codeBorder, shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for ((k, v) in fm.fields) {
                if (k.equals("tags", ignoreCase = true) || k.equals("tag", ignoreCase = true)) continue
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BasicText(
                        AnnotatedString(k),
                        modifier = Modifier.widthIn(min = 72.dp),
                        style = bodyStyle.copy(
                            color = MdTokens.muted,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = MdTokens.base * 0.82f,
                        ),
                    )
                    BasicText(
                        AnnotatedString(v),
                        modifier = Modifier.weight(1f),
                        style = bodyStyle.copy(
                            color = MdTokens.text,
                            fontSize = MdTokens.base * 0.85f,
                        ),
                    )
                }
            }
            if (fm.tags.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (tag in fm.tags) {
                        Box(
                            Modifier
                                .background(MdTokens.activeItemBackground, RoundedCornerShape(4.dp))
                                .border(1.dp, MdTokens.codeBorder, RoundedCornerShape(4.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            BasicText(
                                AnnotatedString("#$tag"),
                                style = bodyStyle.copy(
                                    color = MdTokens.link,
                                    fontSize = MdTokens.base * 0.8f,
                                ),
                            )
                        }
                    }
                }
            }
        }
        return
    }
    val rawYaml = remember(source) { source.lines().drop(1).dropLast(1).joinToString("\n") }
    val yaml = rememberHighlightedPlainText(
        rawSource = source,
        displayText = rawYaml,
        searchQuery = searchQuery,
        searchCaseSensitive = searchCaseSensitive,
        searchWholeWord = searchWholeWord,
        searchRegex = searchRegex,
        activeSearchRange = activeSearchRange,
    )
    BasicText(
        yaml,
        modifier
            .fillMaxWidth()
            .background(MdTokens.metaBackground, shape)
            .padding(16.dp),
        style = bodyStyle.copy(
            color = MdTokens.muted,
            fontFamily = FontFamily.Monospace,
            fontSize = MdTokens.base * 0.85f,
            lineHeight = MdTokens.base * 0.85f * 1.45f,
        ),
    )
}

@Composable
private fun RuleBlock(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .height(MdTokens.ruleThickness)
            .background(MdTokens.ruleColor),
    )
}

/** Espaço antes do bloco. Heading respira mais, como no tema do Typora. */
fun gapBefore(type: BlockType) =
    if (type == BlockType.HEADING) MdTokens.headingGap else MdTokens.blockGap
