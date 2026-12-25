package io.github.walterfr.jotmd.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.walterfr.jotmd.core.docRefsOf
import io.github.walterfr.jotmd.core.outlineOf
import io.github.walterfr.jotmd.core.readingProgress
import io.github.walterfr.jotmd.editor.ops.detectTrigger
import io.github.walterfr.jotmd.editor.ops.suggestionsFor

/**
 * Documento editável: [LazyColumn] de [BlockEditor] mais a [EditorToolbar].
 *
 * `key = block.id.v` preserva scroll e foco entre recomposições — sem isso o
 * LazyColumn recria itens a cada mudança de estado (Armadilha 3 do AI_CONTEXT).
 */
@Composable
fun EditorScreen(
    state: EditorState,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    autoFocusIfEmpty: Boolean = true,
    onCopyCode: ((String) -> Unit)? = null,
    autocompleteNotes: List<String> = emptyList(),
    autocompleteTags: List<String> = emptyList(),
) {
    val outline = remember(state.doc) { outlineOf(state.doc) }
    val refs = remember(state.doc) { docRefsOf(state.doc) }
    var viewportHeightPx by remember { mutableStateOf(0) }
    var lightboxImage by remember { mutableStateOf<ImageRef?>(null) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val onTapEmptyCanvas by rememberUpdatedState {
        if (!state.isReadMode) {
            state.focusOrCreateBlock()
            keyboardController?.show()
        }
    }
    val progress by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            readingProgress(
                firstVisibleIndex = listState.firstVisibleItemIndex,
                visibleCount = info.visibleItemsInfo.size,
                totalItems = info.totalItemsCount,
            )
        }
    }
    val activeTrigger = if (!state.isReadMode && state.focusedId != null && !state.isSourceMode) {
        remember(state.focusedId, state.editValue.text, state.editValue.selection.start) {
            detectTrigger(state.editValue.text, state.editValue.selection.start)
        }
    } else {
        null
    }
    val autocompleteItems = remember(activeTrigger, autocompleteNotes, autocompleteTags) {
        if (activeTrigger == null) {
            emptyList()
        } else {
            suggestionsFor(activeTrigger, autocompleteNotes, autocompleteTags, limit = 6)
        }
    }

    LaunchedEffect(state, state.doc.blocks.isEmpty(), autoFocusIfEmpty) {
        if (autoFocusIfEmpty && state.doc.blocks.isEmpty()) {
            state.focusOrCreateBlock()
        }
    }

    LaunchedEffect(state.isTypewriterMode, state.focusedId, state.editValue.selection, viewportHeightPx) {
        if (!state.isTypewriterMode || viewportHeightPx <= 0) return@LaunchedEffect
        val fid = state.focusedId ?: return@LaunchedEffect
        val focusedIndex = state.doc.blocks.indexOfFirst { it.id == fid }
        if (focusedIndex >= 0) {
            listState.animateScrollToItem(focusedIndex, scrollOffset = -(viewportHeightPx / 3))
        }
    }

    LaunchedEffect(state.scrollRequestNonce) {
        if (state.scrollRequestNonce == 0) return@LaunchedEffect
        val targetIndex = state.scrollRequestBlockIndex ?: return@LaunchedEffect
        if (targetIndex in state.doc.blocks.indices) {
            val offset = if (state.isTypewriterMode && viewportHeightPx > 0) -(viewportHeightPx / 3) else 0
            listState.animateScrollToItem(targetIndex, scrollOffset = offset)
        }
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (state.doc.blocks.size > 1) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(MdTokens.headingRule.copy(alpha = 0.45f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(MdTokens.link.copy(alpha = 0.7f)),
                    )
                }
            }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MdTokens.background)
                    .onSizeChanged { viewportHeightPx = it.height }
                    .pointerInput(Unit) { detectTapGestures { onTapEmptyCanvas() } },
                state = listState,
                contentPadding = MdTokens.documentPadding,
            ) {
                itemsIndexed(
                    state.doc.blocks,
                    key = { _, block -> block.id.v },
                    contentType = { _, block -> block.type },
                ) { index, block ->
                    val maxWidth = if (state.isSourceMode) MdTokens.sourceMaxColumnWidth else MdTokens.maxColumnWidth
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (index == 0) 0.dp else gapBefore(block.type)),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        BlockEditor(
                            block = block,
                            state = state,
                            modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth(),
                            outline = outline,
                            refs = refs,
                            onCopyCode = onCopyCode,
                            onOpenImageLightbox = { lightboxImage = it },
                        )
                    }
                }
            }
            if (activeTrigger != null && autocompleteItems.isNotEmpty()) {
                AutocompletePopup(
                    items = autocompleteItems,
                    onSelect = { item -> state.applyAutocomplete(activeTrigger, item) },
                )
            }
            if (!state.isReadMode) EditorToolbar(state)
        }
        lightboxImage?.let { img ->
            val currentDismiss = rememberUpdatedState { lightboxImage = null }
            val lightboxFocus = remember(img) { FocusRequester() }
            LaunchedEffect(img) {
                runCatching { lightboxFocus.requestFocus() }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.86f))
                    .focusRequester(lightboxFocus)
                    .focusable()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                            currentDismiss.value()
                            true
                        } else {
                            false
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures { currentDismiss.value() } }
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.pointerInput(Unit) { detectTapGestures {} }) {
                    ImagePreview(img, Modifier.widthIn(max = 1000.dp).fillMaxWidth())
                }
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .background(MdTokens.metaBackground.copy(alpha = 0.92f), RoundedCornerShape(6.dp))
                        .border(1.dp, MdTokens.codeBorder, RoundedCornerShape(6.dp))
                        .pointerInput(Unit) { detectTapGestures { currentDismiss.value() } }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    BasicText(
                        AnnotatedString("×"),
                        style = bodyStyle.copy(color = MdTokens.text),
                    )
                }
            }
        }
    }
}
