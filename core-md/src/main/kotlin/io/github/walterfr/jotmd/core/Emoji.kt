package io.github.walterfr.jotmd.core

/** Emoji de um código `:nome:` (sem os dois-pontos), ou null. CONTRATO. */
fun emojiForShortcode(name: String): String? = null

/** Trechos `:nome:` conhecidos em [source]: faixa (inclui os `:`) → emoji. CONTRATO. */
fun emojiShortcodeSpansIn(source: String): List<Pair<IntRange, String>> = emptyList()
