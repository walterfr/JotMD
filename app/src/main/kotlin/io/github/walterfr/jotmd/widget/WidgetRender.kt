package io.github.walterfr.jotmd.widget

import io.github.walterfr.jotmd.core.BlockIdSource
import io.github.walterfr.jotmd.core.BlockType
import io.github.walterfr.jotmd.core.parse
import io.github.walterfr.jotmd.core.serialize
import io.github.walterfr.jotmd.editor.listRows
import io.github.walterfr.jotmd.editor.ops.toggleTask

/** Linha simplificada de uma nota para exibição no widget da tela inicial. */
data class WidgetLine(
    val text: String,
    val isHeading: Boolean = false,
    val isTask: Boolean = false,
    val checked: Boolean = false,
    val blockIndex: Int = -1,
    val itemIndex: Int = -1,
)

/**
 * Extrai até [maxLines] linhas legíveis de [markdown] para o widget, ignorando
 * front matter e linhas horizontais e preservando índices de bloco/item das tarefas.
 */
fun widgetLinesOf(markdown: String, maxLines: Int = 25): List<WidgetLine> {
    if (maxLines <= 0) return emptyList()
    val doc = parse(markdown, BlockIdSource())
    val out = ArrayList<WidgetLine>()

    for ((bIdx, block) in doc.blocks.withIndex()) {
        if (out.size >= maxLines) break
        when (block.type) {
            BlockType.FRONT_MATTER,
            BlockType.HORIZONTAL_RULE -> Unit

            BlockType.HEADING -> {
                val firstLine = block.source.lineSequence().firstOrNull().orEmpty()
                val text = firstLine.trimStart('#').trim()
                if (text.isNotEmpty()) {
                    out += WidgetLine(text = text, isHeading = true)
                }
            }

            BlockType.UNORDERED_LIST,
            BlockType.ORDERED_LIST -> {
                for ((iIdx, row) in listRows(block.source).withIndex()) {
                    if (out.size >= maxLines) break
                    val itemText = row.content.text.trim()
                    if (row.checked != null) {
                        out += WidgetLine(
                            text = itemText,
                            isTask = true,
                            checked = row.checked == true,
                            blockIndex = bIdx,
                            itemIndex = iIdx,
                        )
                    } else {
                        val indent = "  ".repeat(row.depth)
                        out += WidgetLine(text = "$indent• $itemText")
                    }
                }
            }

            else -> {
                for (line in block.source.lineSequence()) {
                    if (out.size >= maxLines) break
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty()) {
                        out += WidgetLine(text = trimmed)
                    }
                }
            }
        }
    }
    return out
}

/**
 * Alterna `[ ]` <-> `[x]` na tarefa [itemIndex] do bloco [blockIndex] preservando
 * byte a byte o restante do documento. Devolve `null` se o alvo for inválido ou não for tarefa.
 */
fun toggleWidgetTask(markdown: String, blockIndex: Int, itemIndex: Int): String? {
    val doc = parse(markdown, BlockIdSource())
    val block = doc.blocks.getOrNull(blockIndex) ?: return null
    val updated = toggleTask(block.source, itemIndex)
    if (updated == block.source) return null
    val updatedBlocks = doc.blocks.toMutableList()
    updatedBlocks[blockIndex] = block.copy(source = updated)
    return serialize(doc.copy(blocks = updatedBlocks))
}
