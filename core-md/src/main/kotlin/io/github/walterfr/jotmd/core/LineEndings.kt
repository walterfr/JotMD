package io.github.walterfr.jotmd.core

/** Final de linha do arquivo (menu Typora "Line Endings"). */
enum class LineEnding(val label: String, val sequence: String) {
    LF("LF", "\n"),
    CRLF("CRLF", "\r\n"),
}

private val ANY_NEWLINE = Regex("\r\n|\r|\n")

/** Final de linha predominante em [text] (`\r\n` contra `\n` solto); empate ou nenhuma quebra = LF. */
fun detectLineEnding(text: String): LineEnding {
    val crlf = Regex("\r\n").findAll(text).count()
    val lf = text.count { it == '\n' } - crlf
    return if (crlf > lf) LineEnding.CRLF else LineEnding.LF
}

/** Converte toda quebra (`\r\n`, `\r` solto e `\n`) de [text] para [to]. BOM e resto intactos. */
fun convertLineEndings(text: String, to: LineEnding): String = text.replace(ANY_NEWLINE, to.sequence)

/**
 * "Insert Final New Line On Save": acrescenta uma quebra (no estilo de [text]) só
 * quando falta. Texto vazio ou que já termina em quebra fica como está — o Typora não apara.
 */
fun ensureFinalNewline(text: String): String =
    if (text.isEmpty() || text.endsWith('\n') || text.endsWith('\r')) text
    else text + detectLineEnding(text).sequence
