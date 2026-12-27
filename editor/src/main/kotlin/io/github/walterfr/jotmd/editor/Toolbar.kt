package io.github.walterfr.jotmd.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

/**
 * Barra de formatação inline e de bloco exibida quando há um bloco focado.
 * Inclui estilos inline, alternância de título/lista/tarefa/citação, link, tabela e undo/redo.
 */
@Composable
fun EditorToolbar(state: EditorState, modifier: Modifier = Modifier) {
    if (state.focusedId == null) return
    val strings = LocalJotStrings.current
    Row(
        modifier
            .fillMaxWidth()
            .background(MdTokens.fenceBackground)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ToolbarButton("B", strings.bold, TextStyle(fontWeight = FontWeight.Bold)) { state.wrapSelection("**") }
        ToolbarButton("I", strings.italic, TextStyle(fontStyle = FontStyle.Italic)) { state.wrapSelection("*") }
        ToolbarButton("S", strings.strikethrough, TextStyle(textDecoration = TextDecoration.LineThrough)) { state.wrapSelection("~~") }
        ToolbarButton(
            "==",
            strings.highlight,
            TextStyle(background = MdTokens.highlightBackground, color = MdTokens.highlightText),
        ) { state.wrapSelection("==") }
        ToolbarButton("<>", strings.inlineCode, TextStyle(fontFamily = FontFamily.Monospace)) { state.wrapSelection("`") }
        ToolbarButton("H", strings.headingLabel, TextStyle(fontWeight = FontWeight.Bold)) { state.cycleHeadingLevel() }
        ToolbarButton("•", strings.unorderedList, TextStyle()) { state.toggleLinePrefix("- ") }
        ToolbarButton("☐", strings.taskList, TextStyle()) { state.toggleLinePrefix("- [ ] ") }
        ToolbarButton(">", strings.quote, TextStyle(fontFamily = FontFamily.Monospace)) { state.toggleLinePrefix("> ") }
        ToolbarButton("Link", strings.hyperlink, TextStyle(textDecoration = TextDecoration.Underline)) { state.insertLink() }
        ToolbarButton("⊞", strings.table, TextStyle()) { state.insertTable() }
        ToolbarButton("↶", strings.undo, TextStyle()) { state.undo() }
        ToolbarButton("↷", strings.redo, TextStyle()) { state.redo() }
    }
}

/**
 * `pointerInput` + `detectTapGestures`, não `Modifier.clickable`: clickable
 * marca o alvo focável e o toque tira o foco do BasicTextField ANTES do
 * onClick disparar — `wrapSelection` chegaria com `focusedId` já nulo. Visto
 * no tablet: o botão não fazia nada, silenciosamente.
 *
 * `pointerInput(Unit)`, não `pointerInput(onClick)`: a lambda `onClick` é um
 * literal novo a cada recomposição, então chavear nela reinicia o detector de
 * gesto toda vez que o pai recompõe — um toque que caia bem no meio do
 * reinício se perde. `rememberUpdatedState` deixa o detector vivo uma vez só
 * (chave `Unit`) e sempre lê o `onClick` mais recente por dentro. Visto de
 * novo no tablet: undo/redo, testados logo após edições pesadas (mais
 * recomposição por perto), falhavam silenciosamente onde B/I/S/`<>`, testados
 * em estado parado, funcionavam.
 */
@Composable
private fun ToolbarButton(label: String, description: String, emphasis: TextStyle, onClick: () -> Unit) {
    val currentOnClick = rememberUpdatedState(onClick)
    val color = if (emphasis.color == Color.Unspecified) MdTokens.text else emphasis.color
    Box(
        Modifier
            .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
            // Só descreve para o leitor de tela; o toque continua no pointerInput (foco).
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                onClick(action = {
                    currentOnClick.value()
                    true
                })
            }
            .pointerInput(Unit) { detectTapGestures(onTap = { currentOnClick.value() }) },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = AnnotatedString(label),
            style = emphasis.copy(color = color, fontSize = MdTokens.base),
        )
    }
}
