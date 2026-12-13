package io.github.walterfr.jotmd.editor.ops

import io.github.walterfr.jotmd.core.astOf
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

/** Trecho de estilo inline: [outer] com os marcadores, [inner] só o conteúdo (fins exclusivos). */
data class StyleSpan(val outer: IntRange, val inner: IntRange)

/**
 * Trechos de estilo inline de [source]: `**`/`*`, `~~`, `` ` ``, texto de link,
 * `==…==` e `<u>…</u>`. Como no `ClearFormat.kt`, marcador só pela posição na
 * árvore (filho do elemento), nunca pelo tipo do token solto (Armadilha 1).
 */
fun styleSpansIn(source: String): List<StyleSpan> {
    val out = ArrayList<StyleSpan>()
    val code = ArrayList<IntRange>()

    fun byMarkers(node: ASTNode, marker: Any) {
        val kids = node.children
        val open = kids.takeWhile { it.type == marker }
        val close = kids.drop(open.size).takeLastWhile { it.type == marker }
        if (open.isEmpty() || close.isEmpty()) return
        out += StyleSpan(node.startOffset until node.endOffset, open.last().endOffset until close.first().startOffset)
    }

    fun walk(node: ASTNode) {
        when (node.type) {
            MarkdownElementTypes.IMAGE -> return
            MarkdownElementTypes.STRONG, MarkdownElementTypes.EMPH -> byMarkers(node, MarkdownTokenTypes.EMPH)
            GFMElementTypes.STRIKETHROUGH -> byMarkers(node, GFMTokenTypes.TILDE)
            MarkdownElementTypes.CODE_SPAN -> {
                byMarkers(node, MarkdownTokenTypes.BACKTICK)
                code += node.startOffset until node.endOffset
                return
            }
            MarkdownElementTypes.INLINE_LINK, MarkdownElementTypes.FULL_REFERENCE_LINK -> {
                val text = node.children.firstOrNull { it.type == MarkdownElementTypes.LINK_TEXT } ?: return
                out += StyleSpan(node.startOffset until node.endOffset, text.startOffset + 1 until text.endOffset - 1)
                code += text.endOffset until node.endOffset
                walk(text)
                return
            }
            MarkdownElementTypes.AUTOLINK, GFMTokenTypes.GFM_AUTOLINK -> {
                code += node.startOffset until node.endOffset
                return
            }
        }
        node.children.forEach(::walk)
    }
    walk(astOf(source))

    // Sintaxe estendida do Typora fora do AST GFM: por regex, fora de código/destino de link.
    for ((regex, open, close) in EXTENDED) {
        for (m in regex.findAll(source)) {
            if (code.any { it.first <= m.range.last && m.range.first <= it.last }) continue
            out += StyleSpan(m.range.first..m.range.last, m.range.first + open..m.range.last - close)
        }
    }
    return out
}

/**
 * `Ctrl+E` do Typora ("Select Styled Scope"): nova seleção `[start, end)` para a
 * seleção `[selStart, selEnd)` em [source]. Do trecho mais interno ao mais externo:
 * seleção dentro do trecho vira o conteúdo; seleção igual ao conteúdo cresce até os
 * marcadores; igual ao trecho inteiro passa ao trecho que o envolve. `null` = nenhum
 * trecho (o chamador seleciona a linha).
 */
fun styleScopeSelection(source: String, selStart: Int, selEnd: Int): IntRange? {
    val lo = minOf(selStart, selEnd)
    val hi = maxOf(selStart, selEnd)
    val sel = lo until hi
    for (span in styleSpansIn(source).sortedBy { it.outer.last - it.outer.first }) {
        if (lo < span.outer.first || hi > span.outer.last + 1) continue
        when (sel) {
            span.outer -> continue
            span.inner -> return span.outer
            else -> return span.inner
        }
    }
    return null
}

private val EXTENDED = listOf(
    Triple(Regex("""==[^=\s](?:[^=\r\n]*[^=\s])?=="""), 2, 2),
    Triple(Regex("""<u>[^\r\n]+?</u>""", RegexOption.IGNORE_CASE), 3, 4),
)
