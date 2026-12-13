package io.github.walterfr.jotmd.core

import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

/**
 * "Copiar como código HTML" do Typora: só o corpo renderizado, sem `<html>`/CSS.
 * Reusa o renderizador do [exportToHtml] e recorta o conteúdo de `#write`.
 */
fun markdownToHtmlFragment(markdown: String): String {
    val html = exportToHtml(markdown)
    val start = html.indexOf(WRITE_OPEN) + WRITE_OPEN.length
    val end = html.lastIndexOf(WRITE_CLOSE)
    return html.substring(start, end).removeSuffix("\n")
}

private const val WRITE_OPEN = "<div id=\"write\">\n"
private const val WRITE_CLOSE = "</div>\n</div>\n</body>"

/**
 * "Copiar como texto puro": o texto visível, sem marcadores Markdown.
 * Marcadores são decididos pela posição na árvore (armadilha 1): `*` só some
 * quando é delimitador de um nó EMPH/STRONG, nunca por ser token `EMPH`.
 */
fun markdownToPlainText(markdown: String): String =
    PlainTextWalker(markdown, docRefsOf(parse(markdown))).apply { walk(astOf(markdown)) }.result()
        .trimEnd('\n', '\r')

/** Tokens que o lexer só produz como marcador de bloco: seguros de descartar pelo tipo. */
private val BLOCK_MARKERS = setOf(
    MarkdownTokenTypes.ATX_HEADER,
    MarkdownTokenTypes.BLOCK_QUOTE,
    MarkdownTokenTypes.LIST_BULLET,
    MarkdownTokenTypes.LIST_NUMBER,
    GFMTokenTypes.CHECK_BOX,
)

private val HIGHLIGHT = Regex("""==([^=\n](?:[^\n]*?[^=\n])?)==""")
private val ESCAPE = Regex("""\\([!-/:-@\[-`{-~])""")
private val HTML_COMMENT = Regex("""<!--[\s\S]*?-->""")
private val HTML_TAG = Regex("""<[^>]*>""")

private class PlainTextWalker(private val src: String, private val refs: DocRefs) {
    private val out = StringBuilder()

    /** Texto comum ainda não processado (`==realce==` e escapes); código não passa por aqui. */
    private val pending = StringBuilder()

    /** Descarta o espaço logo após um marcador (`# `, `> `, `- `). */
    private var dropSpace = false

    fun result(): String {
        flush()
        return out.toString()
    }

    private fun flush() {
        out.append(pending.toString().replace(HIGHLIGHT, "$1").replace(ESCAPE, "$1"))
        pending.clear()
    }

    private fun text(node: ASTNode) = src.substring(node.startOffset, node.endOffset)

    private fun emitCode(code: String) {
        flush()
        out.append(code)
        dropSpace = false
    }

    private fun emit(s: String) {
        pending.append(s)
        dropSpace = false
    }

    /** Texto de um nó isolado (célula de tabela), com o mesmo tratamento. */
    private fun plainOf(node: ASTNode): String =
        PlainTextWalker(src, refs).apply { walk(node) }.result()

    private fun walkRange(children: List<ASTNode>, from: Int, to: Int) {
        for (i in from until to) walk(children[i])
    }

    fun walk(node: ASTNode) {
        val kids = node.children
        when (node.type) {
            MarkdownElementTypes.EMPH -> walkRange(kids, 1, kids.size - 1)
            MarkdownElementTypes.STRONG, GFMElementTypes.STRIKETHROUGH -> walkRange(kids, 2, kids.size - 2)
            MarkdownElementTypes.CODE_SPAN -> {
                val inner = src.substring(kids.first().endOffset, kids.last().startOffset)
                val trimmed =
                    if (inner.length >= 2 && inner.startsWith(' ') && inner.endsWith(' ') && inner.isNotBlank()) {
                        inner.substring(1, inner.length - 1)
                    } else inner
                emitCode(trimmed)
            }
            MarkdownElementTypes.CODE_FENCE -> {
                val content = kids.filter { it.type == MarkdownTokenTypes.CODE_FENCE_CONTENT }
                emitCode(
                    if (content.isEmpty()) "" else src.substring(content.first().startOffset, content.last().endOffset),
                )
            }
            MarkdownElementTypes.CODE_BLOCK -> emitCode(
                kids.joinToString("") {
                    if (it.type == MarkdownTokenTypes.CODE_LINE) text(it).removeIndent() else text(it)
                },
            )
            MarkdownElementTypes.INLINE_LINK,
            MarkdownElementTypes.FULL_REFERENCE_LINK,
            MarkdownElementTypes.SHORT_REFERENCE_LINK,
            -> {
                val refLabel = kids.firstOrNull { it.type == MarkdownElementTypes.LINK_LABEL }
                val label = kids.firstOrNull { it.type == MarkdownElementTypes.LINK_TEXT } ?: refLabel
                // Referência sem definição (`[d]`, `[^1]`) é texto literal, como no HtmlExport.
                val unresolved = node.type != MarkdownElementTypes.INLINE_LINK &&
                    refLabel != null && refs.resolveLink(text(refLabel).removeSurrounding("[", "]")) == null
                when {
                    unresolved || label == null -> kids.forEach(::walk)
                    else -> walkRange(label.children, 1, label.children.size - 1)
                }
            }
            MarkdownElementTypes.IMAGE ->
                kids.filter { it.type != MarkdownTokenTypes.EXCLAMATION_MARK }.forEach(::walk)
            MarkdownElementTypes.AUTOLINK -> emit(text(node).removePrefix("<").removeSuffix(">"))
            MarkdownElementTypes.LINK_DEFINITION -> Unit
            MarkdownElementTypes.HTML_BLOCK ->
                emit(text(node).replace(HTML_COMMENT, "").replace(HTML_TAG, ""))
            MarkdownTokenTypes.HTML_TAG -> Unit
            MarkdownElementTypes.SETEXT_1, MarkdownElementTypes.SETEXT_2 ->
                kids.filter { it.type == MarkdownTokenTypes.SETEXT_CONTENT }.forEach(::walk)
            GFMElementTypes.TABLE -> emit(
                kids.filter { it.type == GFMElementTypes.HEADER || it.type == GFMElementTypes.ROW }
                    .joinToString("\n") { row ->
                        row.children.filter { it.type == GFMTokenTypes.CELL }
                            .joinToString("\t") { plainOf(it).trim() }
                    },
            )
            in BLOCK_MARKERS -> dropSpace = true
            else -> when {
                kids.isNotEmpty() -> kids.forEach(::walk)
                node.type == MarkdownTokenTypes.WHITE_SPACE && dropSpace -> Unit
                else -> emit(text(node))
            }
        }
    }
}

/** Remove a indentação de bloco de código (até 4 espaços ou um tab). */
private fun String.removeIndent(): String = when {
    startsWith("\t") -> substring(1)
    else -> substring(takeWhile { it == ' ' }.length.coerceAtMost(4))
}
