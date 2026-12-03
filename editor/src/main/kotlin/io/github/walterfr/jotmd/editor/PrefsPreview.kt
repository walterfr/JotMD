package io.github.walterfr.jotmd.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.dp
import io.github.walterfr.jotmd.core.parse

/**
 * Prévia nas Preferências: texto de exemplo renderizado com o tema, a fonte e o tamanho
 * atuais de [MdTokens] (as Preferências aplicam ao vivo).
 *
 * Só leitura: sem toggles nem controles de tabela, e o link não navega.
 */
@Composable
fun PrefsPreview(modifier: Modifier = Modifier) {
    val sample = LocalJotStrings.current.previewSample
    val doc = remember(sample) { parse(sample) }
    val shape = RoundedCornerShape(MdTokens.cornerRadius)
    CompositionLocalProvider(LocalUriHandler provides NoOpUriHandler) {
        Column(
            modifier
                .fillMaxWidth()
                .background(MdTokens.background, shape)
                .border(1.dp, MdTokens.codeBorder, shape)
                .padding(16.dp),
        ) {
            doc.blocks.forEachIndexed { index, block ->
                BlockRenderer(
                    block = block,
                    modifier = Modifier.padding(top = if (index == 0) 0.dp else gapBefore(block.type)),
                )
            }
        }
    }
}

private object NoOpUriHandler : UriHandler {
    override fun openUri(uri: String) = Unit
}
