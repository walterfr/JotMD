package io.github.walterfr.jotmd.core

/**
 * "Highlight Current Header" do Typora: índice em [outline] do título que contém o bloco
 * [blockIndex] (o último título com blockIndex ≤ [blockIndex]), ou -1.
 */
fun currentOutlineEntry(outline: List<OutlineEntry>, blockIndex: Int): Int =
    if (blockIndex < 0) -1 else outline.indexOfLast { it.blockIndex <= blockIndex }

/**
 * "Collapsible Outline": entradas visíveis quando os títulos de [collapsed] (índices em
 * [outline]) estão recolhidos — os filhos (nível maior, até o próximo de nível ≤) somem.
 * Devolve os índices em [outline] que continuam visíveis.
 */
fun visibleOutlineEntries(outline: List<OutlineEntry>, collapsed: Set<Int>): List<Int> {
    val visible = ArrayList<Int>()
    // Nível do título recolhido mais externo ainda aberto; null = nada escondendo.
    var hideAbove: Int? = null
    for ((i, entry) in outline.withIndex()) {
        if (hideAbove != null && entry.level > hideAbove) continue
        hideAbove = null
        visible += i
        if (i in collapsed) hideAbove = entry.level
    }
    return visible
}

/** Se a entrada [index] tem filhos (para mostrar o botão de recolher). */
fun outlineHasChildren(outline: List<OutlineEntry>, index: Int): Boolean =
    index in outline.indices && index + 1 < outline.size && outline[index + 1].level > outline[index].level
