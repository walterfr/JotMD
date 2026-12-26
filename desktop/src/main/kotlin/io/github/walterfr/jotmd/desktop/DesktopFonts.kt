package io.github.walterfr.jotmd.desktop

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import io.github.walterfr.jotmd.editor.MdTokens
import java.io.File

private data class FontVariant(
    val name: String,
    val weight: FontWeight,
    val style: FontStyle,
)

private val OPEN_SANS_VARIANTS = listOf(
    FontVariant("fonts/OpenSans-Regular.ttf", FontWeight.Normal, FontStyle.Normal),
    FontVariant("fonts/OpenSans-Italic.ttf", FontWeight.Normal, FontStyle.Italic),
    FontVariant("fonts/OpenSans-Bold.ttf", FontWeight.Bold, FontStyle.Normal),
    FontVariant("fonts/OpenSans-BoldItalic.ttf", FontWeight.Bold, FontStyle.Italic),
)

private val SEGOE_UI_VARIANTS = listOf(
    FontVariant("""C:\Windows\Fonts\segoeui.ttf""", FontWeight.Normal, FontStyle.Normal),
    FontVariant("""C:\Windows\Fonts\segoeuii.ttf""", FontWeight.Normal, FontStyle.Italic),
    FontVariant("""C:\Windows\Fonts\segoeuib.ttf""", FontWeight.Bold, FontStyle.Normal),
    FontVariant("""C:\Windows\Fonts\segoeuiz.ttf""", FontWeight.Bold, FontStyle.Italic),
)

private val GEORGIA_VARIANTS = listOf(
    FontVariant("""C:\Windows\Fonts\georgia.ttf""", FontWeight.Normal, FontStyle.Normal),
    FontVariant("""C:\Windows\Fonts\georgiai.ttf""", FontWeight.Normal, FontStyle.Italic),
    FontVariant("""C:\Windows\Fonts\georgiab.ttf""", FontWeight.Bold, FontStyle.Normal),
    FontVariant("""C:\Windows\Fonts\georgiaz.ttf""", FontWeight.Bold, FontStyle.Italic),
)

private fun loadResourceFontFamily(variants: List<FontVariant>): FontFamily? = runCatching {
    val loader = Thread.currentThread().contextClassLoader ?: return@runCatching null
    if (variants.any { loader.getResource(it.name) == null }) return@runCatching null
    val fonts: List<Font> = variants.map { v ->
        Font(resource = v.name, weight = v.weight, style = v.style)
    }
    FontFamily(fonts)
}.getOrNull()

private fun loadFileFontFamily(variants: List<FontVariant>): FontFamily? = runCatching {
    val files = variants.map { File(it.name) }
    if (files.any { !it.isFile }) return@runCatching null
    val fonts: List<Font> = variants.zip(files).map { (v, file) ->
        Font(file = file, weight = v.weight, style = v.style)
    }
    FontFamily(fonts)
}.getOrNull()

/**
 * Configura as fontes padrão dos temas no desktop: Open Sans empacotado (com fallback para
 * Segoe UI / `FontFamily.SansSerif`) para temas sem serifa e Georgia (`FontFamily.Serif`)
 * para temas serifados (`Newsprint`/`Pixyll`).
 */
internal fun installDesktopThemeFonts() {
    MdTokens.themeSansFontFamily =
        loadResourceFontFamily(OPEN_SANS_VARIANTS)
            ?: loadFileFontFamily(SEGOE_UI_VARIANTS)
            ?: FontFamily.SansSerif

    MdTokens.themeSerifFontFamily =
        loadFileFontFamily(GEORGIA_VARIANTS)
            ?: FontFamily.Serif
}
