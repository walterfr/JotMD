package io.github.walterfr.jotmd.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemColors
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.walterfr.jotmd.core.LineEnding
import io.github.walterfr.jotmd.editor.JotStrings
import io.github.walterfr.jotmd.editor.LocalJotStrings
import io.github.walterfr.jotmd.editor.MdThemePreset
import io.github.walterfr.jotmd.editor.MdTokens
import java.nio.file.Path
import java.util.concurrent.TimeUnit

internal enum class CopyFormat { MARKDOWN, HTML, PLAIN_TEXT }

internal enum class SidebarTab { FILES, OUTLINE }

internal data class DesktopMenuState(
    val hasActiveTab: Boolean = false,
    val hasActiveFile: Boolean = false,
    val isActiveFavorite: Boolean = false,
    val sidebarOpen: Boolean = false,
    val recentFiles: List<Path> = emptyList(),
    val pandocInfo: PandocInfo? = null,
    val lineEnding: LineEnding = LineEnding.LF,
    val isSourceMode: Boolean = false,
    val isFocusMode: Boolean = false,
    val isTypewriterMode: Boolean = false,
    val isReadMode: Boolean = false,
    val isFullscreen: Boolean = false,
    val themePreset: MdThemePreset = MdThemePreset.GITHUB,
)

internal class DesktopMenuActions(
    val onPrepareMenu: () -> Unit = {},
    val onNewDoc: () -> Unit = {},
    val onNewWindow: () -> Unit = {},
    val onOpenFile: () -> Unit = {},
    val onOpenFolder: () -> Unit = {},
    val onOpenQuickly: () -> Unit = {},
    val onOpenRecent: (Path) -> Unit = {},
    val onDailyNote: () -> Unit = {},
    val onOpenTemplates: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onSaveAs: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onExportHtml: () -> Unit = {},
    val onExportPdf: () -> Unit = {},
    val onExportPandoc: (PandocFormat) -> Unit = {},
    val onPreferences: () -> Unit = {},
    val onCloseTab: () -> Unit = {},
    val onUndo: () -> Unit = {},
    val onRedo: () -> Unit = {},
    val onSmartPaste: () -> Unit = {},
    val onCopyAs: (CopyFormat) -> Unit = {},
    val onSelectLine: () -> Unit = {},
    val onSelectStyleScope: () -> Unit = {},
    val onSelectWord: () -> Unit = {},
    val onConvertLineEnding: (LineEnding) -> Unit = {},
    val onFind: () -> Unit = {},
    val onFindAndReplace: () -> Unit = {},
    val onHeadingLevel: (Int) -> Unit = {},
    val onStepHeading: (Boolean) -> Unit = {},
    val onInsertTable: () -> Unit = {},
    val onCodeFences: () -> Unit = {},
    val onMathBlock: () -> Unit = {},
    val onQuote: () -> Unit = {},
    val onOrderedList: () -> Unit = {},
    val onUnorderedList: () -> Unit = {},
    val onTaskList: () -> Unit = {},
    val onInsertParagraph: (Boolean) -> Unit = {},
    val onBold: () -> Unit = {},
    val onItalic: () -> Unit = {},
    val onUnderline: () -> Unit = {},
    val onInlineCode: () -> Unit = {},
    val onStrikethrough: () -> Unit = {},
    val onHighlight: () -> Unit = {},
    val onHyperlink: () -> Unit = {},
    val onImage: () -> Unit = {},
    val onClearFormat: () -> Unit = {},
    val onToggleSidebar: () -> Unit = {},
    val onShowOutline: () -> Unit = {},
    val onShowFileTree: () -> Unit = {},
    val onToggleSourceMode: () -> Unit = {},
    val onToggleFocusMode: () -> Unit = {},
    val onToggleTypewriterMode: () -> Unit = {},
    val onToggleReadMode: () -> Unit = {},
    val onToggleFavorite: () -> Unit = {},
    val onToggleFullscreen: () -> Unit = {},
    val onActualSize: () -> Unit = {},
    val onZoomIn: () -> Unit = {},
    val onZoomOut: () -> Unit = {},
    val onSelectTheme: (MdThemePreset) -> Unit = {},
    val onWordCount: () -> Unit = {},
    val onAbout: () -> Unit = {},
)

private enum class TopMenuId { FILE, EDIT, PARAGRAPH, FORMAT, VIEW, THEMES, HELP }

private data class MenuChromeColors(
    val barBg: Color,
    val hover: Color,
    val text: Color,
    val secondaryText: Color,
    val divider: Color,
    val popupSurface: Color,
)

private val DarkMenuChrome = MenuChromeColors(
    barBg = Color(0xFF1F1F1F),
    hover = Color(0xFF333333),
    text = Color(0xFFECECEC),
    secondaryText = Color(0xFF9A9A9A),
    divider = Color(0xFF3A3A3A),
    popupSurface = Color(0xFF2B2B2B),
)

private val LightMenuChrome = MenuChromeColors(
    barBg = Color(0xFFF3F3F3),
    hover = Color(0xFFE2E2E2),
    text = Color(0xFF1F1F1F),
    secondaryText = Color(0xFF6E6E6E),
    divider = Color(0xFFDFDFDF),
    popupSurface = Color(0xFFFAFAFA),
)

private val APPS_USE_LIGHT_THEME_REGEX = Regex(
    """^\s*AppsUseLightTheme\s+REG_DWORD\s+0x([0-9a-fA-F]+)\s*$""",
    RegexOption.IGNORE_CASE,
)

/**
 * Interpreta a saída de `reg query ...\Personalize /v AppsUseLightTheme`.
 * Retorna `false` para modo escuro (`0x0`), `true` para claro (`0x1`), ou `null`.
 */
internal fun parseWindowsAppsUseLightTheme(regOutput: String): Boolean? {
    for (line in regOutput.lineSequence()) {
        val match = APPS_USE_LIGHT_THEME_REGEX.matchEntire(line) ?: continue
        return when (match.groupValues[1].toLongOrNull(16)) {
            0L -> false
            1L -> true
            else -> null
        }
    }
    return null
}

/**
 * Consulta no Registro do Windows se os aplicativos estão em modo escuro.
 * Em outros SOs ou erro/timeout retorna `false`.
 */
internal fun detectSystemDarkMode(): Boolean = runCatching {
    if (!System.getProperty("os.name").orEmpty().contains("win", ignoreCase = true)) {
        return@runCatching false
    }
    val process = ProcessBuilder(
        "reg",
        "query",
        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
        "/v",
        "AppsUseLightTheme",
    ).redirectErrorStream(true).start()
    if (!process.waitFor(1000, TimeUnit.MILLISECONDS)) {
        process.destroyForcibly()
        return@runCatching false
    }
    val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    parseWindowsAppsUseLightTheme(output) == false
}.getOrDefault(false)

/**
 * Barra de menus Compose desktop (sensível ao tema claro/escuro) seguindo os 7 menus do Typora.
 * Atalhos permanecem centralizados em `Window.onPreviewKeyEvent` e `BlockEditor.handleKey`
 * para evitar disparo duplo e regressões em teclado ABNT2.
 */
@Composable
internal fun DesktopTopMenuBar(
    state: DesktopMenuState,
    actions: () -> DesktopMenuActions,
    systemDark: Boolean,
    s: JotStrings = LocalJotStrings.current,
) {
    val useDarkChrome = systemDark || state.themePreset.isDark
    val chrome = if (useDarkChrome) DarkMenuChrome else LightMenuChrome
    val existingRecents = remember(state.recentFiles) { existingRecentFiles(state.recentFiles) }

    var openMenu by remember { mutableStateOf<TopMenuId?>(null) }
    var recentExpanded by remember { mutableStateOf(false) }
    var exportExpanded by remember { mutableStateOf(false) }
    var lineEndingsExpanded by remember { mutableStateOf(false) }

    fun resetSubmenus() {
        recentExpanded = false
        exportExpanded = false
        lineEndingsExpanded = false
    }

    fun closeAllMenus() {
        resetSubmenus()
        openMenu = null
    }

    fun openOrToggleMenu(id: TopMenuId, fromHover: Boolean) {
        if (!fromHover && openMenu == id) {
            closeAllMenus()
            return
        }
        if (openMenu == null) actions().onPrepareMenu()
        resetSubmenus()
        openMenu = id
    }

    val colorScheme = if (useDarkChrome) {
        darkColorScheme(
            surface = chrome.popupSurface,
            onSurface = chrome.text,
            surfaceContainer = chrome.popupSurface,
            background = chrome.popupSurface,
            onBackground = chrome.text,
        )
    } else {
        lightColorScheme(
            surface = chrome.popupSurface,
            onSurface = chrome.text,
            surfaceContainer = chrome.popupSurface,
            background = chrome.popupSurface,
            onBackground = chrome.text,
        )
    }

    MaterialTheme(colorScheme = colorScheme) {
        val itemColors = MenuDefaults.itemColors(
            textColor = chrome.text,
            trailingIconColor = chrome.secondaryText,
            disabledTextColor = chrome.secondaryText,
            disabledTrailingIconColor = chrome.secondaryText,
        )
        val menuScope = remember(chrome, itemColors) {
            DesktopMenuScope(chrome, itemColors, ::closeAllMenus)
        }

        Column(modifier = Modifier.fillMaxWidth().background(chrome.barBg)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopMenuButton(
                    id = TopMenuId.FILE,
                    label = s.menuFile,
                    openMenu = openMenu,
                    chrome = chrome,
                    onTap = { openOrToggleMenu(TopMenuId.FILE, fromHover = false) },
                    onHoverSwitch = { openOrToggleMenu(TopMenuId.FILE, fromHover = true) },
                    onDismiss = ::closeAllMenus,
                ) {
                    with(menuScope) {
                        Action(s.newDoc, shortcut = "Ctrl+N") { actions().onNewDoc() }
                        Action(s.newWindow, shortcut = "Ctrl+Shift+N") { actions().onNewWindow() }
                        Divider()
                        Action(s.openFile, shortcut = "Ctrl+O") { actions().onOpenFile() }
                        Action(s.openFolder) { actions().onOpenFolder() }
                        Action(s.openQuickly, shortcut = "Ctrl+P") { actions().onOpenQuickly() }
                        Expandable(s.recentFiles, recentExpanded) { recentExpanded = !recentExpanded }
                        if (recentExpanded) {
                            if (existingRecents.isEmpty()) {
                                Action(s.noRecentFiles, enabled = false, indented = true) {}
                            } else {
                                for (path in existingRecents) {
                                    Action(
                                        label = path.fileName?.toString() ?: path.toString(),
                                        indented = true,
                                    ) { actions().onOpenRecent(path) }
                                }
                            }
                        }
                        Divider()
                        Action(s.dailyNote) { actions().onDailyNote() }
                        Action(s.templates) { actions().onOpenTemplates() }
                        Divider()
                        Action(s.save, shortcut = "Ctrl+S", enabled = state.hasActiveTab) { actions().onSave() }
                        Action(s.saveAs, shortcut = "Ctrl+Shift+S", enabled = state.hasActiveTab) { actions().onSaveAs() }
                        Divider()
                        Action(s.importAction) { actions().onImport() }
                        Expandable(s.exportAction, exportExpanded, enabled = state.hasActiveTab) {
                            exportExpanded = !exportExpanded
                        }
                        if (exportExpanded && state.hasActiveTab) {
                            Action(s.html, enabled = state.hasActiveTab, indented = true) {
                                actions().onExportHtml()
                            }
                            Action(s.pdf, enabled = state.hasActiveTab, indented = true) {
                                actions().onExportPdf()
                            }
                            if (state.pandocInfo != null) {
                                Divider()
                                for (format in PandocFormat.entries) {
                                    Action(
                                        label = "Pandoc: ${format.label}",
                                        enabled = state.hasActiveTab,
                                        indented = true,
                                    ) { actions().onExportPandoc(format) }
                                }
                            }
                        }
                        Divider()
                        Action(s.preferences, shortcut = "Ctrl+,") { actions().onPreferences() }
                        Divider()
                        Action(s.close, shortcut = "Ctrl+W", enabled = state.hasActiveTab) { actions().onCloseTab() }
                    }
                }

                TopMenuButton(
                    id = TopMenuId.EDIT,
                    label = s.menuEdit,
                    openMenu = openMenu,
                    chrome = chrome,
                    onTap = { openOrToggleMenu(TopMenuId.EDIT, fromHover = false) },
                    onHoverSwitch = { openOrToggleMenu(TopMenuId.EDIT, fromHover = true) },
                    onDismiss = ::closeAllMenus,
                ) {
                    with(menuScope) {
                        Action(s.undo, shortcut = "Ctrl+Z", enabled = state.hasActiveTab) { actions().onUndo() }
                        Action(s.redo, shortcut = "Ctrl+Y", enabled = state.hasActiveTab) { actions().onRedo() }
                        Divider()
                        Action(s.smartPaste, shortcut = "Ctrl+Shift+V", enabled = state.hasActiveTab) { actions().onSmartPaste() }
                        Action(s.copyAsMarkdown, shortcut = "Ctrl+Shift+C", enabled = state.hasActiveTab) {
                            actions().onCopyAs(CopyFormat.MARKDOWN)
                        }
                        Action(s.copyAsHtml, enabled = state.hasActiveTab) {
                            actions().onCopyAs(CopyFormat.HTML)
                        }
                        Action(s.copyAsPlainText, enabled = state.hasActiveTab) {
                            actions().onCopyAs(CopyFormat.PLAIN_TEXT)
                        }
                        Divider()
                        Action(s.selectLine, shortcut = "Ctrl+L", enabled = state.hasActiveTab) { actions().onSelectLine() }
                        Action(s.selectStyleScope, shortcut = "Ctrl+E", enabled = state.hasActiveTab) {
                            actions().onSelectStyleScope()
                        }
                        Action(s.selectWord, shortcut = "Ctrl+D", enabled = state.hasActiveTab) { actions().onSelectWord() }
                        Divider()
                        Expandable(s.lineEndings, lineEndingsExpanded, enabled = state.hasActiveTab) {
                            lineEndingsExpanded = !lineEndingsExpanded
                        }
                        if (lineEndingsExpanded && state.hasActiveTab) {
                            Checkbox(
                                label = s.lineEndingCrlf,
                                checked = state.lineEnding == LineEnding.CRLF,
                                enabled = state.hasActiveTab,
                                indented = true,
                            ) { actions().onConvertLineEnding(LineEnding.CRLF) }
                            Checkbox(
                                label = s.lineEndingLf,
                                checked = state.lineEnding == LineEnding.LF,
                                enabled = state.hasActiveTab,
                                indented = true,
                            ) { actions().onConvertLineEnding(LineEnding.LF) }
                        }
                        Divider()
                        Action(s.find, shortcut = "Ctrl+F", enabled = state.hasActiveTab) { actions().onFind() }
                        Action(s.findAndReplace, shortcut = "Ctrl+H", enabled = state.hasActiveTab) {
                            actions().onFindAndReplace()
                        }
                    }
                }

                TopMenuButton(
                    id = TopMenuId.PARAGRAPH,
                    label = s.menuParagraph,
                    openMenu = openMenu,
                    chrome = chrome,
                    onTap = { openOrToggleMenu(TopMenuId.PARAGRAPH, fromHover = false) },
                    onHoverSwitch = { openOrToggleMenu(TopMenuId.PARAGRAPH, fromHover = true) },
                    onDismiss = ::closeAllMenus,
                ) {
                    with(menuScope) {
                        for (level in 1..6) {
                            Action("${s.headingLabel} $level", shortcut = "Ctrl+$level", enabled = state.hasActiveTab) {
                                actions().onHeadingLevel(level)
                            }
                        }
                        Action(s.paragraphLabel, shortcut = "Ctrl+0", enabled = state.hasActiveTab) {
                            actions().onHeadingLevel(0)
                        }
                        Action(s.increaseHeading, shortcut = "Ctrl+=", enabled = state.hasActiveTab) {
                            actions().onStepHeading(true)
                        }
                        Action(s.decreaseHeading, shortcut = "Ctrl+-", enabled = state.hasActiveTab) {
                            actions().onStepHeading(false)
                        }
                        Divider()
                        Action(s.table, shortcut = "Ctrl+T", enabled = state.hasActiveTab) { actions().onInsertTable() }
                        Action(s.codeFences, shortcut = "Ctrl+Shift+K", enabled = state.hasActiveTab) { actions().onCodeFences() }
                        Action(s.mathBlock, shortcut = "Ctrl+Shift+M", enabled = state.hasActiveTab) { actions().onMathBlock() }
                        Action(s.quote, shortcut = "Ctrl+Shift+Q", enabled = state.hasActiveTab) { actions().onQuote() }
                        Divider()
                        Action(s.orderedList, shortcut = "Ctrl+Shift+[", enabled = state.hasActiveTab) { actions().onOrderedList() }
                        Action(s.unorderedList, shortcut = "Ctrl+Shift+]", enabled = state.hasActiveTab) {
                            actions().onUnorderedList()
                        }
                        Action(s.taskList, enabled = state.hasActiveTab) { actions().onTaskList() }
                        Divider()
                        Action(s.insertParagraphBefore, enabled = state.hasActiveTab) {
                            actions().onInsertParagraph(true)
                        }
                        Action(s.insertParagraphAfter, enabled = state.hasActiveTab) {
                            actions().onInsertParagraph(false)
                        }
                    }
                }

                TopMenuButton(
                    id = TopMenuId.FORMAT,
                    label = s.menuFormat,
                    openMenu = openMenu,
                    chrome = chrome,
                    onTap = { openOrToggleMenu(TopMenuId.FORMAT, fromHover = false) },
                    onHoverSwitch = { openOrToggleMenu(TopMenuId.FORMAT, fromHover = true) },
                    onDismiss = ::closeAllMenus,
                ) {
                    with(menuScope) {
                        Action(s.bold, shortcut = "Ctrl+B", enabled = state.hasActiveTab) { actions().onBold() }
                        Action(s.italic, shortcut = "Ctrl+I", enabled = state.hasActiveTab) { actions().onItalic() }
                        Action(s.underline, shortcut = "Ctrl+U", enabled = state.hasActiveTab) { actions().onUnderline() }
                        Action(s.inlineCode, shortcut = "Ctrl+Shift+`", enabled = state.hasActiveTab) { actions().onInlineCode() }
                        Action(s.strikethrough, shortcut = "Alt+Shift+5", enabled = state.hasActiveTab) {
                            actions().onStrikethrough()
                        }
                        Action(s.highlight, enabled = state.hasActiveTab) { actions().onHighlight() }
                        Divider()
                        Action(s.hyperlink, shortcut = "Ctrl+K", enabled = state.hasActiveTab) { actions().onHyperlink() }
                        Action(s.image, shortcut = "Ctrl+Shift+I", enabled = state.hasActiveTab) { actions().onImage() }
                        Divider()
                        Action(s.clearFormat, shortcut = "Ctrl+\\", enabled = state.hasActiveTab) { actions().onClearFormat() }
                    }
                }

                TopMenuButton(
                    id = TopMenuId.VIEW,
                    label = s.menuView,
                    openMenu = openMenu,
                    chrome = chrome,
                    onTap = { openOrToggleMenu(TopMenuId.VIEW, fromHover = false) },
                    onHoverSwitch = { openOrToggleMenu(TopMenuId.VIEW, fromHover = true) },
                    onDismiss = ::closeAllMenus,
                ) {
                    with(menuScope) {
                        Checkbox(s.toggleSidebar, state.sidebarOpen, shortcut = "Ctrl+Shift+L") { actions().onToggleSidebar() }
                        Action(s.outline, shortcut = "Ctrl+Shift+1") { actions().onShowOutline() }
                        Action(s.fileTree, shortcut = "Ctrl+Shift+3") { actions().onShowFileTree() }
                        Divider()
                        Checkbox(s.sourceCodeMode, state.isSourceMode, enabled = state.hasActiveTab, shortcut = "Ctrl+/") {
                            actions().onToggleSourceMode()
                        }
                        Checkbox(s.focusMode, state.isFocusMode, enabled = state.hasActiveTab, shortcut = "F8") {
                            actions().onToggleFocusMode()
                        }
                        Checkbox(
                            s.typewriterMode,
                            state.isTypewriterMode,
                            enabled = state.hasActiveTab,
                            shortcut = "F9",
                        ) { actions().onToggleTypewriterMode() }
                        Checkbox(s.readMode, state.isReadMode, enabled = state.hasActiveTab, shortcut = "Ctrl+Shift+E") {
                            actions().onToggleReadMode()
                        }
                        Divider()
                        if (state.hasActiveFile) {
                            Checkbox(s.favorite, state.isActiveFavorite) {
                                actions().onToggleFavorite()
                            }
                        }
                        Checkbox(s.fullscreen, state.isFullscreen, shortcut = "F11") { actions().onToggleFullscreen() }
                        Divider()
                        Action(s.actualSize, shortcut = "Ctrl+Shift+0") { actions().onActualSize() }
                        Action(s.zoomIn, shortcut = "Ctrl+Shift+=") { actions().onZoomIn() }
                        Action(s.zoomOut, shortcut = "Ctrl+Shift+-") { actions().onZoomOut() }
                    }
                }

                TopMenuButton(
                    id = TopMenuId.THEMES,
                    label = s.menuThemes,
                    openMenu = openMenu,
                    chrome = chrome,
                    onTap = { openOrToggleMenu(TopMenuId.THEMES, fromHover = false) },
                    onHoverSwitch = { openOrToggleMenu(TopMenuId.THEMES, fromHover = true) },
                    onDismiss = ::closeAllMenus,
                ) {
                    with(menuScope) {
                        for (preset in MdThemePreset.entries) {
                            Checkbox(preset.displayName, state.themePreset == preset) {
                                actions().onSelectTheme(preset)
                            }
                        }
                    }
                }

                TopMenuButton(
                    id = TopMenuId.HELP,
                    label = s.menuHelp,
                    openMenu = openMenu,
                    chrome = chrome,
                    onTap = { openOrToggleMenu(TopMenuId.HELP, fromHover = false) },
                    onHoverSwitch = { openOrToggleMenu(TopMenuId.HELP, fromHover = true) },
                    onDismiss = ::closeAllMenus,
                ) {
                    with(menuScope) {
                        Action(s.wordCount, enabled = state.hasActiveTab) { actions().onWordCount() }
                        Divider()
                        Action(s.about) { actions().onAbout() }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = chrome.divider)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TopMenuButton(
    id: TopMenuId,
    label: String,
    openMenu: TopMenuId?,
    chrome: MenuChromeColors,
    onTap: () -> Unit,
    onHoverSwitch: () -> Unit,
    onDismiss: () -> Unit,
    menuContent: @Composable ColumnScope.() -> Unit,
) {
    var hovered by remember { mutableStateOf(false) }
    val currentOpenMenu by rememberUpdatedState(openMenu)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnHoverSwitch by rememberUpdatedState(onHoverSwitch)
    val isSelected = openMenu == id

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (isSelected || hovered) chrome.hover else Color.Transparent)
            .onPointerEvent(PointerEventType.Enter) {
                hovered = true
                val active = currentOpenMenu
                if (active != null && active != id) {
                    currentOnHoverSwitch()
                }
            }
            .onPointerEvent(PointerEventType.Exit) {
                hovered = false
            }
            // Sem clickable para não roubar o foco do BasicTextField ativo (Armadilha 5).
            .pointerInput(Unit) {
                detectTapGestures { currentOnTap() }
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = chrome.text,
            fontSize = 12.sp,
            fontFamily = MdTokens.themeSansFontFamily,
            maxLines = 1,
        )
        DropdownMenu(
            expanded = isSelected,
            onDismissRequest = onDismiss,
            containerColor = chrome.popupSurface,
            content = menuContent,
        )
    }
}

private class DesktopMenuScope(
    private val chrome: MenuChromeColors,
    private val itemColors: MenuItemColors,
    private val onDismiss: () -> Unit,
) {
    @Composable
    fun Action(
        label: String,
        enabled: Boolean = true,
        indented: Boolean = false,
        shortcut: String? = null,
        onClick: () -> Unit,
    ) {
        DropdownMenuItem(
            text = { MenuItemLabel(label, indented) },
            onClick = {
                onDismiss()
                onClick()
            },
            modifier = Modifier.heightIn(min = 28.dp),
            trailingIcon = if (shortcut != null) {
                { MenuItemTrailing(shortcut, checked = false, enabled) }
            } else {
                null
            },
            enabled = enabled,
            colors = itemColors,
            contentPadding = MENU_ITEM_PADDING,
        )
    }

    @Composable
    fun Checkbox(
        label: String,
        checked: Boolean,
        enabled: Boolean = true,
        indented: Boolean = false,
        shortcut: String? = null,
        onClick: () -> Unit,
    ) {
        DropdownMenuItem(
            text = { MenuItemLabel(label, indented) },
            onClick = {
                onDismiss()
                onClick()
            },
            modifier = Modifier.heightIn(min = 28.dp),
            trailingIcon = if (checked || shortcut != null) {
                { MenuItemTrailing(shortcut, checked, enabled) }
            } else {
                null
            },
            enabled = enabled,
            colors = itemColors,
            contentPadding = MENU_ITEM_PADDING,
        )
    }

    @Composable
    fun Expandable(
        label: String,
        expanded: Boolean,
        enabled: Boolean = true,
        onToggle: () -> Unit,
    ) {
        DropdownMenuItem(
            text = { MenuItemLabel(label, indented = false) },
            onClick = onToggle,
            modifier = Modifier.heightIn(min = 28.dp),
            trailingIcon = {
                Text(
                    text = if (expanded) "▾" else "▸",
                    color = chrome.secondaryText,
                    fontSize = 11.sp,
                    fontFamily = MdTokens.themeSansFontFamily,
                )
            },
            enabled = enabled,
            colors = itemColors,
            contentPadding = MENU_ITEM_PADDING,
        )
    }

    @Composable
    fun Divider() {
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 2.dp),
            thickness = 1.dp,
            color = chrome.divider,
        )
    }

    /** Atalho em cor secundária e/ou o ✓ de item marcado, alinhados à direita. */
    @Composable
    private fun MenuItemTrailing(shortcut: String?, checked: Boolean, enabled: Boolean) {
        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (shortcut != null) {
                Text(
                    text = shortcut,
                    color = chrome.secondaryText,
                    fontSize = 11.sp,
                    fontFamily = MdTokens.themeSansFontFamily,
                    maxLines = 1,
                )
            }
            if (checked) {
                Text(
                    text = "✓",
                    modifier = Modifier.padding(start = 8.dp),
                    color = if (enabled) chrome.text else chrome.secondaryText,
                    fontSize = 12.sp,
                    fontFamily = MdTokens.themeSansFontFamily,
                )
            }
        }
    }

    @Composable
    private fun MenuItemLabel(label: String, indented: Boolean) {
        Text(
            text = label,
            modifier = if (indented) Modifier.padding(start = 12.dp) else Modifier,
            fontSize = 12.sp,
            fontFamily = MdTokens.themeSansFontFamily,
        )
    }
}

private val MENU_ITEM_PADDING = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
