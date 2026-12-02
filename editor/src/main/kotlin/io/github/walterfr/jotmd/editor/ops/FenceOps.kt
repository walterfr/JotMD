package io.github.walterfr.jotmd.editor.ops

/** Novo texto do bloco focado e cursor nele (dentro do conteúdo da cerca). */
data class FenceInsert(val text: String, val cursor: Int)

/**
 * Ctrl+Shift+K (open = "```", close = "```") / Ctrl+Shift+M (open = "$$", close = "$$").
 * [splittable] = bloco é PARAGRAPH ou HEADING.
 *
 * Reproduz o `Stylize.insertBlock` do Typora:
 * - bloco divisível → parte o bloco na seleção: o trecho antes vira um bloco,
 *   a seleção vira o conteúdo da cerca e o trecho depois vira outro bloco.
 *   Metades vazias somem. Cursor no fim do conteúdo selecionado.
 * - bloco não divisível (lista, citação, tabela...) → cerca vazia logo depois
 *   do bloco; a seleção é ignorada. Cursor na linha vazia da cerca.
 *
 * O chamador reparseia o texto devolvido em blocos.
 */
fun insertFencedBlock(source: String, selStart: Int, selEnd: Int, splittable: Boolean, open: String, close: String): FenceInsert {
    if (!splittable) {
        val prefix = source + "\n\n" + open + "\n"
        return FenceInsert(prefix + "\n" + close, prefix.length)
    }
    val start = minOf(selStart, selEnd).coerceIn(0, source.length)
    val end = maxOf(selStart, selEnd).coerceIn(0, source.length)
    val before = source.substring(0, start).trimEnd('\r', '\n')
    val selected = source.substring(start, end)
    val after = source.substring(end).trimStart('\r', '\n')

    val head = if (before.isBlank()) "" else before + "\n\n"
    val fence = open + "\n" + selected + "\n" + close
    val tail = if (after.isBlank()) "" else "\n\n" + after
    return FenceInsert(head + fence + tail, head.length + open.length + 1 + selected.length)
}

/**
 * Se [source] já é uma cerca (``` ou ~~~, com ou sem linguagem, fechada) ou um
 * bloco `$$...$$`, devolve só o conteúdo (vira parágrafo); senão null.
 *
 * Cerca de fechamento: mesmo caractere e comprimento ≥ ao da abertura
 * (CommonMark). Até 3 espaços de recuo são tolerados.
 */
fun unwrapFencedBlock(source: String): String? {
    val lines = source.split('\n')
    val first = stripIndent(lines.first()) ?: return null
    val last = if (lines.size >= 2) stripIndent(lines.last())?.trimEnd() ?: return null else null
    val inner = { lines.subList(1, lines.size - 1).joinToString("\n") }

    if (first.startsWith("$$")) {
        if (last == null) {
            val one = first.trimEnd()
            return if (one.length >= 4 && one.endsWith("$$")) one.substring(2, one.length - 2).trim() else null
        }
        return if (first.trimEnd() == "$$" && last == "$$") inner() else null
    }

    val ch = first.firstOrNull()?.takeIf { it == '`' || it == '~' } ?: return null
    val len = first.takeWhile { it == ch }.length
    if (len < 3 || last == null) return null
    if (last.length < len || last.any { it != ch }) return null
    return inner()
}

/** Remove até 3 espaços de recuo; null se houver 4 ou mais (bloco indentado). */
private fun stripIndent(line: String): String? {
    val spaces = line.takeWhile { it == ' ' }.length
    return if (spaces > 3) null else line.substring(spaces)
}
