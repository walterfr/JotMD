package io.github.walterfr.jotmd.editor.ops

/**
 * Nível de título como o Typora (`Stylize.changeHeadingLevel` / `changeBlock`;
 * ver DESIGN.md, "Rodada de 2026-12-02"). Recebe o markdown cru de UM bloco
 * PARAGRAPH ou HEADING (ATX `## x`, ATX com fechamento `## x ##`, setext
 * `x\n===` / `x\n---`) e devolve o texto novo do bloco. O cursor fica sobre o
 * mesmo caractere do texto do título, preso aos limites do texto.
 *
 * - título → parágrafo: remove `#`s (inclusive os de fechamento) ou a linha
 *   de sublinhado do setext.
 * - setext continua setext nos níveis 1–2 (`=`↔`-`, mesmo comprimento); nos
 *   níveis 3–6 vira ATX numa linha só.
 * - parágrafo de várias linhas: só a linha do cursor vira título; o texto antes
 *   e depois vira parágrafo próprio, separado por linha em branco.
 */
data class HeadingChange(val text: String, val cursor: Int)

private val ATX = Regex("""^( {0,3})(#{1,6})([ \t]+|$)""")
private val ATX_CLOSE = Regex("""[ \t]+#+[ \t]*$""")
private val SETEXT = Regex("""^ {0,3}(=+|-+)[ \t]*$""")
private val HASHES = Regex("#+")
private val UNDERLINE = Regex("[=-]+")

/**
 * `Ctrl+=` (`increase = true`) / `Ctrl+-` (`increase = false`).
 * Parágrafo: aumentar vira H6, diminuir não faz nada. H1 não sobe; H6 descendo
 * vira parágrafo. Null = nada a fazer.
 */
fun changeHeadingLevel(source: String, cursor: Int, increase: Boolean): HeadingChange? {
    val level = headingLevelOf(source)
    val target = when {
        level == 0 -> if (increase) 6 else return null
        increase -> if (level == 1) return null else level - 1
        else -> if (level == 6) 0 else level + 1
    }
    return convert(source, cursor, target)
}

/**
 * `Ctrl+1..6` (`level` 1..6) / `Ctrl+0` (`level` 0 = parágrafo). Pedir o nível
 * que o título já tem alterna para parágrafo. Null = nada a fazer (parágrafo
 * pedindo parágrafo, ou `level` fora de 0..6).
 */
fun setHeadingLevel(source: String, cursor: Int, level: Int): HeadingChange? {
    if (level !in 0..6) return null
    val current = headingLevelOf(source)
    val target = when {
        level != current -> level
        current == 0 -> return null
        else -> 0
    }
    return convert(source, cursor, target)
}

/** 0 = parágrafo. ATX só em bloco de uma linha; setext pela última linha. */
private fun headingLevelOf(source: String): Int {
    val nl = source.lastIndexOf('\n')
    if (nl < 0) return ATX.find(source)?.groupValues?.get(2)?.length ?: 0
    val underline = SETEXT.find(source.substring(nl + 1)) ?: return 0
    return if (underline.groupValues[1][0] == '=') 1 else 2
}

private fun convert(source: String, cursor: Int, target: Int): HeadingChange {
    val c = cursor.coerceIn(0, source.length)
    val nl = source.lastIndexOf('\n')
    val atx = if (nl < 0) ATX.find(source) else null
    val underline = if (nl >= 0) SETEXT.find(source.substring(nl + 1)) else null
    return when {
        atx != null -> {
            val start = atx.range.last + 1
            val close = ATX_CLOSE.find(source, start)
            val content = source.substring(start, close?.range?.first ?: source.length)
            if (target == 0) {
                placed(content, 0, content, start, c)
            } else {
                val (indent, _, gap) = atx.destructured
                val hashes = "#".repeat(target)
                val prefix = indent + hashes + gap
                val closing = close?.value?.replace(HASHES, hashes).orEmpty()
                placed(prefix + content + closing, prefix.length, content, start, c)
            }
        }
        underline != null -> {
            val content = source.substring(0, nl)
            when (target) {
                0 -> placed(content, 0, content, 0, c)
                1, 2 -> {
                    val mark = if (target == 1) "=" else "-"
                    val line = underline.value.replace(UNDERLINE) { mark.repeat(it.value.length) }
                    placed(content + "\n" + line, 0, content, 0, c)
                }
                else -> {
                    // ponytail: texto setext de várias linhas vira uma linha só
                    // trocando `\n` por espaço (mesmo comprimento, cursor intacto);
                    // indentação de continuação fica como está.
                    val prefix = "#".repeat(target) + " "
                    placed(prefix + content.replace('\n', ' '), prefix.length, content, 0, c)
                }
            }
        }
        else -> {
            // Parágrafo: só a linha do cursor vira título.
            val lineStart = source.lastIndexOf('\n', c - 1) + 1
            val lineEnd = source.indexOf('\n', c).let { if (it < 0) source.length else it }
            val line = source.substring(lineStart, lineEnd)
            // ponytail: descarta toda a indentação da linha (ATX aceitaria até 3
            // espaços); preservar só se algum arquivo real precisar.
            val content = line.trimStart()
            val before = if (lineStart > 0) source.substring(0, lineStart - 1) + "\n\n" else ""
            val after = if (lineEnd < source.length) "\n\n" + source.substring(lineEnd + 1) else ""
            val prefix = before + "#".repeat(target) + " "
            placed(prefix + content + after, prefix.length, content, lineEnd - content.length, c)
        }
    }
}

/** Cursor no mesmo caractere de [content], que começava em [oldStart] e agora em [newStart]. */
private fun placed(text: String, newStart: Int, content: String, oldStart: Int, cursor: Int) =
    HeadingChange(text, newStart + (cursor - oldStart).coerceIn(0, content.length))
