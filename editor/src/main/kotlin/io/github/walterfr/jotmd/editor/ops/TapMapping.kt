package io.github.walterfr.jotmd.editor.ops

/**
 * Posição do toque no texto renderizado -> posição no markdown cru.
 *
 * O renderizado é o fonte sem marcadores, então um alinhamento guloso caractere a
 * caractere basta. Caractere sem correspondente (emoji, `$math$`) é pulado; se nada
 * casar, o cursor vai para o fim do fonte (comportamento antigo).
 *
 * ponytail: guloso sem AST; um caractere substituído pode casar longe (ex.: número de
 * nota de rodapé). Se incomodar, `inlineText` passa a emitir um mapa de offsets.
 */
fun renderedToSourceOffset(rendered: String, source: String, offset: Int): Int {
    val target = offset.coerceIn(0, rendered.length)
    var end = 0 // logo após o último caractere casado antes do toque
    for (i in 0 until target) {
        val at = findRendered(source, rendered[i], end)
        if (at >= 0) end = at + 1
    }
    if (target > 0) {
        if (end == 0) return source.length
        // Fim de palavra: fica colado no que foi tocado (dentro de `**x**`, `[a](url)`).
        val atWordEnd = !rendered[target - 1].isWhitespace() &&
            (target == rendered.length || rendered[target].isWhitespace())
        if (atWordEnd) return end
    }
    if (target == rendered.length) return end
    val next = findRendered(source, rendered[target], end)
    return when {
        next >= 0 -> next
        end > 0 -> end
        else -> source.length
    }
}

private val HTML_TAG = Regex("""</?[A-Za-z][^<>\n]*>""")

/** Próxima ocorrência de [c] a partir de [from], saltando o que nunca aparece na tela. */
private fun findRendered(source: String, c: Char, from: Int): Int {
    var i = from
    while (i < source.length) {
        if (source[i] == c) return i
        val skipTo = when {
            // Destino de link `](url)` e rótulo de referência `][ref]`.
            source.startsWith("](", i) -> closingOf(source, i + 1, '(', ')')
            source.startsWith("][", i) -> closingOf(source, i + 1, '[', ']')
            // `[[alvo|apelido]]`: só o apelido aparece.
            source.startsWith("[[", i) -> {
                val close = source.indexOf("]]", i + 2)
                val pipe = source.indexOf('|', i + 2)
                if (pipe in 0 until close) pipe else -1
            }
            source[i] == '<' -> HTML_TAG.matchAt(source, i)?.range?.last ?: -1
            else -> -1
        }
        i = if (skipTo >= 0) skipTo + 1 else i + 1
    }
    return -1
}

private fun closingOf(source: String, openAt: Int, open: Char, close: Char): Int {
    var depth = 0
    for (i in openAt until source.length) {
        if (source[i] == open) depth++
        if (source[i] == close && --depth == 0) return i
    }
    return -1
}
