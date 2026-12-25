package io.github.walterfr.jotmd.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.walterfr.jotmd.editor.ops.AutocompleteItem

private val ChipShape = RoundedCornerShape(6.dp)

/**
 * Faixa horizontal rolável com sugestões de autocompletar (`/`, `[[`, `#`, `:emoji:`).
 * Usa `pointerInput(Unit)` + `detectTapGestures` (Armadilha 5) para não roubar o foco
 * do `BasicTextField` ativo ao tocar em um chip.
 */
@Composable
fun AutocompletePopup(
    items: List<AutocompleteItem>,
    onSelect: (AutocompleteItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MdTokens.metaBackground)
            .border(1.dp, MdTokens.codeBorder)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (item in items) {
            AutocompleteChip(item = item) { onSelect(item) }
        }
    }
}

@Composable
private fun AutocompleteChip(
    item: AutocompleteItem,
    onSelect: () -> Unit,
) {
    val currentOnSelect = rememberUpdatedState(onSelect)
    Row(
        modifier = Modifier
            .clip(ChipShape)
            .background(MdTokens.background, ChipShape)
            .border(1.dp, MdTokens.codeBorder, ChipShape)
            .pointerInput(Unit) { detectTapGestures(onTap = { currentOnSelect.value() }) }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = AnnotatedString(item.label),
            style = TextStyle(
                color = MdTokens.text,
                fontSize = MdTokens.base * 0.875f,
                fontWeight = FontWeight.Medium,
            ),
        )
        if (item.detail.isNotBlank()) {
            BasicText(
                text = AnnotatedString(item.detail),
                style = TextStyle(
                    color = MdTokens.muted,
                    fontSize = MdTokens.base * 0.8125f,
                ),
            )
        }
    }
}
