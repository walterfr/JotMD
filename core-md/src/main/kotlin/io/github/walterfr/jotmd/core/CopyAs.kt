package io.github.walterfr.jotmd.core

/**
 * "Copiar como" do Typora: converte um trecho Markdown para a área de transferência.
 * CONTRATO (subagente implementa): só o corpo, sem `<html>`/CSS.
 */
fun markdownToHtmlFragment(markdown: String): String = markdown

/** "Copiar como texto puro": o texto visível, sem marcadores Markdown. CONTRATO. */
fun markdownToPlainText(markdown: String): String = markdown
