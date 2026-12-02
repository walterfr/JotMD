package io.github.walterfr.jotmd.editor.ops

import io.github.walterfr.jotmd.core.astOf
import io.github.walterfr.jotmd.core.footnoteRefSpansIn
import io.github.walterfr.jotmd.core.inlineMathSpansIn
import io.github.walterfr.jotmd.core.tagSpansIn
import io.github.walterfr.jotmd.core.wikilinksIn
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

/**
 * Remove a formatação inline do bloco inteiro (Ctrl+\ do Typora). Devolve o próprio [source] se nada mudar.
 *
 * Mesma regra do `InlineText.kt`: um token só é marcador pela posição na
 * árvore, nunca pelo tipo (`2*3=6` e `a (b) c` sobrevivem). Cada elemento
 * conhecido marca os próprios delimitadores para apagar; marcadores de bloco
 * (`#`, `- `, `> `, `- [ ] `, `|`, sublinhado setext) nunca são filhos desses
 * elementos, então ficam intactos.
 *
 * ponytail: diferente do Typora (DESIGN.md §7), preserva imagens `![]()`, math
 * `$…$`, comentários `<!-- -->`, notas `[^id]`, wikilinks e tags; cerca, bloco
 * indentado e bloco HTML voltam inalterados. Para igualar, remover desses
 * trechos protegidos os marcadores correspondentes.
 */
fun clearInlineFormat(source: String): String {
    val root = astOf(source)
    val top = root.children.firstOrNull {
        it.type != MarkdownTokenTypes.EOL && it.type != MarkdownTokenTypes.WHITE_SPACE
    } ?: return source
    if (top.type in VERBATIM_BLOCKS) return source

    val codeRanges = ArrayList<IntRange>()
    collect(root, codeRanges) { it.type in CODE_LIKE }
    val protected = ArrayList<IntRange>()
    collect(root, protected) { it.type == MarkdownElementTypes.IMAGE }
    protected += HTML_COMMENT.findAll(source).map { it.range }
    protected += wikilinksIn(source).map { it.offset..source.indexOf("]]", it.offset) + 1 }
    protected += tagSpansIn(source).map { it.first }
    val math = inlineMathSpansIn(source, codeRanges + protected).map { it.first }
    protected += math
    protected += footnoteRefSpansIn(source, codeRanges + protected).map { it.first }

    val drop = BooleanArray(source.length)
    fun mark(ranges: List<IntRange>) {
        if (ranges.any { r -> protected.any { it.overlaps(r) } }) return
        ranges.forEach { r -> r.forEach { drop[it] = true } }
    }

    fun walk(node: ASTNode) {
        if (node.type == MarkdownElementTypes.IMAGE) return
        when (node.type) {
            MarkdownElementTypes.STRONG, MarkdownElementTypes.EMPH ->
                mark(node.children.filter { it.type == MarkdownTokenTypes.EMPH }.map { it.range })

            GFMElementTypes.STRIKETHROUGH ->
                mark(node.children.filter { it.type == GFMTokenTypes.TILDE }.map { it.range })

            MarkdownElementTypes.CODE_SPAN -> {
                mark(codeSpanMarkers(node, source))
                return
            }

            MarkdownElementTypes.INLINE_LINK, MarkdownElementTypes.FULL_REFERENCE_LINK -> {
                val text = node.children.firstOrNull { it.type == MarkdownElementTypes.LINK_TEXT } ?: return
                mark(listOf(text.startOffset..text.startOffset, text.endOffset - 1 until node.endOffset))
                walk(text)
                return
            }

            MarkdownElementTypes.AUTOLINK -> {
                mark(listOf(node.startOffset..node.startOffset, node.endOffset - 1 until node.endOffset))
                return
            }
        }
        node.children.forEach(::walk)
    }
    walk(root)

    // Sintaxe estendida do Typora: não existe no AST GFM, então vai por regex,
    // fora de código, autolink, destino de link e trechos protegidos.
    val skip = codeRanges + protected
    for ((regex, open, close) in EXTENDED) {
        for (m in regex.findAll(source)) {
            if (skip.any { it.overlaps(m.range) }) continue
            val first = m.range.first
            val last = m.range.last
            mark(listOf(first until first + open, last - close + 1..last))
        }
    }

    if (drop.none { it }) return source
    return buildString { source.forEachIndexed { i, c -> if (!drop[i]) append(c) } }
}

private val VERBATIM_BLOCKS = setOf(
    MarkdownElementTypes.CODE_FENCE,
    MarkdownElementTypes.CODE_BLOCK,
    MarkdownElementTypes.HTML_BLOCK,
)

private val CODE_LIKE = setOf(
    MarkdownElementTypes.CODE_SPAN,
    MarkdownElementTypes.LINK_DESTINATION,
    MarkdownElementTypes.LINK_TITLE,
    MarkdownElementTypes.AUTOLINK,
    GFMTokenTypes.GFM_AUTOLINK,
)

private val HTML_COMMENT = Regex("""<!--[\s\S]*?-->""")

/** Regex, tamanho do marcador de abertura e de fechamento. */
private val EXTENDED = listOf(
    Triple(Regex("""==[^=\s](?:[^=\r\n]*[^=\s])?=="""), 2, 2),
    Triple(Regex("""\^[^^\s]+\^"""), 1, 1),
    Triple(Regex("""(?<!~)~[^~\s]+~(?!~)"""), 1, 1),
    Triple(Regex("""<u>[^\r\n]+?</u>""", RegexOption.IGNORE_CASE), 3, 4),
)

private val ASTNode.range: IntRange get() = startOffset until endOffset

private fun IntRange.overlaps(o: IntRange) = !isEmpty() && !o.isEmpty() && first <= o.last && o.first <= last

private fun collect(node: ASTNode, out: MutableList<IntRange>, pred: (ASTNode) -> Boolean) {
    if (pred(node)) {
        if (node.endOffset > node.startOffset) out += node.range
        return
    }
    node.children.forEach { collect(it, out, pred) }
}

/**
 * Crases de abertura/fechamento e, como no CommonMark, um espaço de
 * preenchimento de cada lado quando ambos existem (`` `` `a` `` `` → `` `a` ``).
 */
private fun codeSpanMarkers(node: ASTNode, src: String): List<IntRange> {
    val open = node.children.firstOrNull()?.takeIf { it.type == MarkdownTokenTypes.BACKTICK } ?: return emptyList()
    val close = node.children.lastOrNull()?.takeIf { it.type == MarkdownTokenTypes.BACKTICK && it !== open }
        ?: return emptyList()
    val inner = src.substring(open.endOffset, close.startOffset)
    val pad = inner.length >= 2 && inner.first() == ' ' && inner.last() == ' ' && inner.isNotBlank()
    return if (pad) {
        listOf(open.startOffset..open.endOffset, close.startOffset - 1 until close.endOffset)
    } else {
        listOf(open.range, close.range)
    }
}
