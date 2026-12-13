package io.github.walterfr.jotmd.core

/** Final de linha do arquivo (menu Typora "Line Endings"). */
enum class LineEnding(val label: String, val sequence: String) {
    LF("LF", "\n"),
    CRLF("CRLF", "\r\n"),
}

/** Final de linha predominante em [text]; LF quando não há quebra. CONTRATO. */
fun detectLineEnding(text: String): LineEnding = if (text.contains("\r\n")) LineEnding.CRLF else LineEnding.LF

/** Converte todas as quebras de [text] para [to]. CONTRATO. */
fun convertLineEndings(text: String, to: LineEnding): String = text

/** "Insert Final New Line On Save": garante exatamente uma quebra no fim (no estilo de [text]). CONTRATO. */
fun ensureFinalNewline(text: String): String = text
