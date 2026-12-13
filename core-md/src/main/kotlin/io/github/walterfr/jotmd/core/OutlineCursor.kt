package io.github.walterfr.jotmd.core

/**
 * "Highlight Current Header" do Typora: índice em [outline] do título que contém o bloco
 * [blockIndex] (o último título com blockIndex ≤ [blockIndex]), ou -1. CONTRATO.
 */
fun currentOutlineEntry(outline: List<OutlineEntry>, blockIndex: Int): Int = -1

/**
 * "Collapsible Outline": entradas visíveis quando os títulos de [collapsed] (índices em
 * [outline]) estão recolhidos — os filhos (nível maior, até o próximo de nível ≤) somem.
 * Devolve os índices em [outline] que continuam visíveis. CONTRATO.
 */
fun visibleOutlineEntries(outline: List<OutlineEntry>, collapsed: Set<Int>): List<Int> = outline.indices.toList()

/** Se a entrada [index] tem filhos (para mostrar o botão de recolher). CONTRATO. */
fun outlineHasChildren(outline: List<OutlineEntry>, index: Int): Boolean = false
