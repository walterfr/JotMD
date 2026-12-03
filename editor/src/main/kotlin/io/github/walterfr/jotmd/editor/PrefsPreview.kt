package io.github.walterfr.jotmd.editor

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Prévia nas Preferências: texto de exemplo renderizado com o tema, a fonte e o tamanho
 * atuais de [MdTokens] (as Preferências aplicam ao vivo).
 */
@Composable
fun PrefsPreview(modifier: Modifier = Modifier) {
    BasicText(LocalJotStrings.current.preview, modifier, style = bodyStyle)
}
