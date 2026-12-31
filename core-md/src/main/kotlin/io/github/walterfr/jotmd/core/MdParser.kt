package io.github.walterfr.jotmd.core

import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser

private val flavour = GFMFlavourDescriptor()

/**
 * Particiona [text] nos blocos de topo do documento.
 *
 * A partição é total e sem sobreposição: todo caractere da entrada cai em
 * [DocState.leading] ou no `source`/`trailing` de exatamente um bloco. Por isso
 * `serialize(parse(t)) == t` vale **por construção**, para qualquer entrada.
 * O teste de roundtrip guarda essa propriedade, não a produz.
 *
 * Note que a fatia vem do texto original, não de uma reimpressão do AST — o AST
 * só é consultado para saber onde cada bloco começa e de que tipo ele é.
 */
fun parse(text: String, ids: BlockIdSource = BlockIdSource(), frontMatter: Boolean = true): DocState {
    // Front matter só existe no início do ARQUIVO (permitindo BOM UTF-8 opcional).
    // Quem parseia um trecho do meio (reparse, split, merge) passa false, senão um `---` no meio viraria metadado.
    val bomOffset = if (frontMatter && text.startsWith('\uFEFF')) 1 else 0
    val fm = if (frontMatter) frontMatterOf(if (bomOffset == 0) text else text.substring(1)) else null
    if (fm != null) {
        val head = Block(ids.next(), BlockType.FRONT_MATTER, fm.raw, "")
        val rest = parse(text.substring(bomOffset + fm.end), ids, frontMatter = false)
        return DocState(
            leading = text.substring(0, bomOffset),
            blocks = listOf(head.copy(trailing = rest.leading)) + rest.blocks,
        )
    }
    if (bomOffset == 1) {
        // BOM antes de conteúdo comum: fica em `leading`, senão `\uFEFF# título` viraria parágrafo.
        val rest = parse(text.substring(1), ids, frontMatter = false)
        return rest.copy(leading = "\uFEFF" + rest.leading)
    }
    if (text.isEmpty()) return DocState(leading = "", blocks = emptyList())

    if ("\r\n" !in text) {
        val root = MarkdownParser(flavour).buildMarkdownTreeFromString(text)
        val nodes = root.children.filterNot { it.isFiller }
        if (nodes.isEmpty()) return DocState(leading = text, blocks = emptyList())
        return mapBlocks(text, text, nodes, ids) { it }
    }

    val (lfText, lfToOrig) = normalizeCrlfWithMap(text)
    val root = MarkdownParser(flavour).buildMarkdownTreeFromString(lfText)
    val nodes = root.children.filterNot { it.isFiller }
    if (nodes.isEmpty()) return DocState(leading = text, blocks = emptyList())
    return mapBlocks(text, lfText, nodes, ids) { lfToOrig[it] }
}

private inline fun mapBlocks(
    text: String,
    parsedText: String,
    nodes: List<ASTNode>,
    ids: BlockIdSource,
    mapOffset: (Int) -> Int,
): DocState {
    val len = parsedText.length
    val blocks = nodes.mapIndexed { i, node ->
        val start = node.startOffset.coerceIn(0, len)
        val limit = (nodes.getOrNull(i + 1)?.startOffset ?: len).coerceIn(start, len)
        val end = node.endOffset.coerceIn(start, limit)
        val origStart = mapOffset(start)
        val origEnd = mapOffset(end)
        val origLimit = mapOffset(limit)
        Block(
            id = ids.next(),
            type = node.type.toBlockType(),
            source = text.substring(origStart, origEnd),
            trailing = text.substring(origEnd, origLimit),
        )
    }
    val firstStart = mapOffset(nodes.first().startOffset.coerceIn(0, len))
    return DocState(leading = text.substring(0, firstStart), blocks = blocks)
}

private fun normalizeCrlfWithMap(text: String): Pair<String, IntArray> {
    val sb = StringBuilder(text.length)
    val map = IntArray(text.length + 1)
    var outIdx = 0
    var i = 0
    while (i < text.length) {
        map[outIdx++] = i
        val ch = text[i]
        if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') {
            sb.append('\n')
            i += 2
        } else {
            sb.append(ch)
            i++
        }
    }
    map[outIdx] = text.length
    return sb.toString() to map.copyOf(outIdx + 1)
}

/**
 * AST de um trecho isolado, com offsets locais a ele.
 *
 * Use com `block.source`: o AST do documento inteiro tem offsets globais, e
 * misturar os dois é a origem clássica de bug de renderização por bloco.
 */
fun astOf(source: String): ASTNode =
    MarkdownParser(flavour).buildMarkdownTreeFromString(source)

/** Separadores entre blocos: viram `trailing` do bloco anterior, nunca um bloco. */
private val ASTNode.isFiller: Boolean
    get() = type == MarkdownTokenTypes.EOL || type == MarkdownTokenTypes.WHITE_SPACE

private fun IElementType.toBlockType(): BlockType = when (this) {
    MarkdownElementTypes.ATX_1,
    MarkdownElementTypes.ATX_2,
    MarkdownElementTypes.ATX_3,
    MarkdownElementTypes.ATX_4,
    MarkdownElementTypes.ATX_5,
    MarkdownElementTypes.ATX_6,
    MarkdownElementTypes.SETEXT_1,
    MarkdownElementTypes.SETEXT_2 -> BlockType.HEADING

    MarkdownElementTypes.PARAGRAPH -> BlockType.PARAGRAPH
    MarkdownElementTypes.BLOCK_QUOTE -> BlockType.BLOCKQUOTE
    MarkdownElementTypes.UNORDERED_LIST -> BlockType.UNORDERED_LIST
    MarkdownElementTypes.ORDERED_LIST -> BlockType.ORDERED_LIST
    MarkdownElementTypes.CODE_FENCE -> BlockType.CODE_FENCE
    MarkdownElementTypes.CODE_BLOCK -> BlockType.CODE_INDENTED
    MarkdownElementTypes.HTML_BLOCK -> BlockType.HTML
    MarkdownElementTypes.LINK_DEFINITION -> BlockType.LINK_DEFINITION
    GFMElementTypes.TABLE -> BlockType.TABLE
    MarkdownTokenTypes.HORIZONTAL_RULE -> BlockType.HORIZONTAL_RULE
    else -> BlockType.OTHER
}
