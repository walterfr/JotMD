package io.github.walterfr.jotmd.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.walterfr.jotmd.core.BlockId
import io.github.walterfr.jotmd.core.LineEnding
import io.github.walterfr.jotmd.core.OutlineEntry
import io.github.walterfr.jotmd.core.ScrollPositionStore
import io.github.walterfr.jotmd.core.SelectionStats
import io.github.walterfr.jotmd.core.contentFingerprint
import io.github.walterfr.jotmd.core.convertLineEndings
import io.github.walterfr.jotmd.core.currentOutlineEntry
import io.github.walterfr.jotmd.core.detectLineEnding
import io.github.walterfr.jotmd.core.decodeTextPreservingEncoding
import io.github.walterfr.jotmd.core.docIndex
import io.github.walterfr.jotmd.core.docRefsOf
import io.github.walterfr.jotmd.core.docStatsOf
import io.github.walterfr.jotmd.core.expandTemplate
import io.github.walterfr.jotmd.core.exportToHtml
import io.github.walterfr.jotmd.core.exportToPdfWithReport
import io.github.walterfr.jotmd.core.findInDocument
import io.github.walterfr.jotmd.core.isValidSearchRegex
import io.github.walterfr.jotmd.core.markdownToHtmlFragment
import io.github.walterfr.jotmd.core.markdownToPlainText
import io.github.walterfr.jotmd.core.outlineHasChildren
import io.github.walterfr.jotmd.core.outlineOf
import io.github.walterfr.jotmd.core.visibleOutlineEntries
import io.github.walterfr.jotmd.core.selectionStatsOf
import io.github.walterfr.jotmd.core.tagsOf
import io.github.walterfr.jotmd.core.toggleFavorite
import io.github.walterfr.jotmd.core.writeTextAtomic
import io.github.walterfr.jotmd.editor.AppLanguage
import io.github.walterfr.jotmd.editor.BodyFont
import io.github.walterfr.jotmd.editor.DarkMdPalette
import io.github.walterfr.jotmd.editor.EditorPrefs
import io.github.walterfr.jotmd.editor.EditorScreen
import io.github.walterfr.jotmd.editor.EditorState
import io.github.walterfr.jotmd.editor.FOOTNOTE_URI
import io.github.walterfr.jotmd.editor.JotAboutInfo
import io.github.walterfr.jotmd.editor.JotStrings
import io.github.walterfr.jotmd.editor.LightMdPalette
import io.github.walterfr.jotmd.editor.LocalJotStrings
import io.github.walterfr.jotmd.editor.MdPalette
import io.github.walterfr.jotmd.editor.MdThemePreset
import io.github.walterfr.jotmd.editor.MdTokens
import io.github.walterfr.jotmd.editor.NewsprintMdPalette
import io.github.walterfr.jotmd.editor.PixyllMdPalette
import io.github.walterfr.jotmd.editor.PrefsPreview
import io.github.walterfr.jotmd.editor.ReadModeIcon
import io.github.walterfr.jotmd.editor.TAG_URI
import io.github.walterfr.jotmd.editor.WIKI_URI
import io.github.walterfr.jotmd.editor.WhiteyMdPalette
import io.github.walterfr.jotmd.editor.stringsFor
import io.github.walterfr.jotmd.core.UpdateCheck
import io.github.walterfr.jotmd.editor.UpdateDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.FilenameFilter
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.UIManager
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.math.roundToInt
import org.jetbrains.skia.Image as SkiaImage

private const val AUTOSAVE_DELAY_MS = 1000L

private sealed interface TreeDialogState {
    data class NewNote(val parentDir: Path) : TreeDialogState
    data class NewFolder(val parentDir: Path) : TreeDialogState
    data class Rename(val entry: DesktopDocEntry) : TreeDialogState
    data class Delete(val entry: DesktopDocEntry) : TreeDialogState
}

private fun isMarkdownOrTextArg(path: Path): Boolean {
    val ext = path.fileName?.toString()?.substringAfterLast('.', "")?.lowercase().orEmpty()
    return ext in setOf("md", "markdown", "mmd", "txt")
}

private fun isImportableDocArg(path: Path): Boolean {
    val ext = path.fileName?.toString()?.substringAfterLast('.', "")?.lowercase().orEmpty()
    return ext in setOf("html", "htm", "xhtml", "docx", "epub")
}

/**
 * `Ctrl+Shift+N` abre outra janela no mesmo processo: cada uma tem abas, pasta e sessão
 * próprias; preferências, recentes e "nova linha no final" são compartilhados. Fechar a
 * última janela encerra o app.
 */
fun main(args: Array<String>) = application {
    remember {
        installDesktopThemeFonts()
        true
    }
    val configStore = remember { DesktopConfigStore() }
    val initialSession = remember { configStore.load() }
    var prefsState by remember { mutableStateOf(initialSession.prefs) }
    remember(prefsState) {
        MdTokens.applyPreferences(prefsState)
        true
    }
    var recentFiles by remember { mutableStateOf(initialSession.recentFiles) }
    var insertFinalNewline by remember { mutableStateOf(initialSession.insertFinalNewline) }
    var favorites by remember { mutableStateOf(initialSession.favorites) }
    val scrollStore = remember { ScrollPositionStore.parse(initialSession.scrollPositions) }
    var scrollVersion by remember { mutableStateOf(0) }
    // A janela 0 recebe a linha de comando e a sessão restaurada; as novas abrem vazias.
    val windowIds = remember { mutableStateListOf(0) }
    var nextWindowId by remember { mutableStateOf(1) }

    for (windowId in windowIds) {
        key(windowId) {
            JotWindow(
                args = if (windowId == 0) args else emptyArray(),
                restoreSession = windowId == 0,
                configStore = configStore,
                initialSession = initialSession,
                prefsState = prefsState,
                onPrefsStateChange = { prefsState = it },
                recentFiles = recentFiles,
                onFileOpened = { recentFiles = pushRecentFile(recentFiles, it) },
                insertFinalNewline = insertFinalNewline,
                onInsertFinalNewlineChange = { insertFinalNewline = it },
                favorites = favorites,
                onToggleFavorite = { key -> favorites = toggleFavorite(favorites, key) },
                onFavoritesChange = { favorites = it },
                scrollStore = scrollStore,
                scrollVersion = scrollVersion,
                onScrollChanged = { scrollVersion++ },
                onNewWindow = { windowIds += nextWindowId++ },
                onClose = {
                    windowIds -= windowId
                    if (windowIds.isEmpty()) exitApplication()
                },
            )
        }
    }
}

@Composable
private fun JotWindow(
    args: Array<String>,
    restoreSession: Boolean,
    configStore: DesktopConfigStore,
    initialSession: DesktopSessionState,
    prefsState: EditorPrefs,
    onPrefsStateChange: (EditorPrefs) -> Unit,
    recentFiles: List<Path>,
    onFileOpened: (Path) -> Unit,
    insertFinalNewline: Boolean,
    onInsertFinalNewlineChange: (Boolean) -> Unit,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onFavoritesChange: (Set<String>) -> Unit,
    scrollStore: ScrollPositionStore,
    scrollVersion: Int,
    onScrollChanged: () -> Unit,
    onNewWindow: () -> Unit,
    onClose: () -> Unit,
) {
    val startupState = remember {
        val mgr = DesktopTabManager()
        var initialRootDir: Path? = null
        val startupPaths = resolveStartupPaths(args)

        // Sessão primeiro, argumentos depois: o arquivo pedido fica ativo sem descartar as abas.
        if (restoreSession) {
            if (initialSession.prefs.restoreSession) {
                initialRootDir = initialSession.lastRootDir?.takeIf { Files.isDirectory(it) }
                for (p in initialSession.openFiles) {
                    if (Files.isRegularFile(p)) {
                        mgr.openOrFocus(p)
                    }
                }
            }
            // Rascunhos (notas sem arquivo) voltam sempre: são o único lugar onde o texto existe.
            for (draft in configStore.drafts.loadDrafts()) {
                mgr.openDraft(draft)
            }
        }
        var argRootDir: Path? = null
        for (p in startupPaths) {
            when {
                Files.isDirectory(p) -> if (argRootDir == null) argRootDir = p
                isMarkdownOrTextArg(p) -> mgr.openOrFocus(p)
                isImportableDocArg(p) -> {
                    importDesktopFile(p)?.let { (title, md) ->
                        val draftId = "import-${System.currentTimeMillis()}-${mgr.tabs.size}"
                        mgr.openInitial(title, md, draftId = draftId)
                    }
                }
            }
        }
        initialRootDir = argRootDir ?: initialRootDir

        if (mgr.tabs.isEmpty()) {
            mgr.newEmptyTab(title = stringsFor(prefsState.language).untitled)
        }
        mgr.tabs.forEach { it.editorState.applyPreferences(prefsState) }
        mgr to initialRootDir
    }

    val tabManager = startupState.first
    tabManager.insertFinalNewline = insertFinalNewline
    var rootDir by remember { mutableStateOf(startupState.second) }
    LaunchedEffect(Unit) {
        tabManager.tabs.mapNotNull { it.file }.forEach(onFileOpened)
    }

    val scope = rememberCoroutineScope()
    var shortcutAction by remember { mutableStateOf<(DesktopShortcut) -> Boolean>({ false }) }
    val windowState = rememberWindowState(width = 1120.dp, height = 760.dp)
    var sidebarOpen by remember { mutableStateOf(false) }
    var sidebarTab by remember { mutableStateOf(SidebarTab.FILES) }
    var pandocInfo by remember { mutableStateOf<PandocInfo?>(null) }
    var systemDark by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        pandocInfo = withContext(Dispatchers.IO) { detectPandoc() }
    }
    LaunchedEffect(Unit) {
        systemDark = withContext(Dispatchers.IO) { detectSystemDarkMode() }
    }

    val strings = remember(prefsState.language) { stringsFor(prefsState.language) }
    val isDark = prefsState.themePreset.isDark
    val active = tabManager.activeTab
    val dirtyMark = if (active?.isDirty == true) "*" else ""

    fun persistTabDraft(tab: DesktopTab) {
        if (tab.file != null) return
        val content = tab.editorState.text()
        if (content.isBlank()) {
            tab.draftId?.let { id ->
                configStore.drafts.deleteDraft(id)
                tab.draftId = null
            }
            return
        }
        val id = tab.draftId ?: "draft-${System.currentTimeMillis()}-${tab.id}".also { tab.draftId = it }
        configStore.drafts.saveDraft(id, tab.title, content)
    }

    val listStates = remember { mutableMapOf<Long, LazyListState>() }

    fun saveTabScrollPosition(tab: DesktopTab?) {
        val path = tab?.file?.toAbsolutePath()?.normalize()?.toString() ?: return
        val listState = listStates[tab.id] ?: return
        val text = tab.editorState.text()
        scrollStore.save(
            key = path,
            blockIndex = listState.firstVisibleItemIndex,
            scrollOffsetPx = listState.firstVisibleItemScrollOffset,
            contentHash = contentFingerprint(text),
        )
        onScrollChanged()
    }

    // ponytail: com várias janelas, a última a gravar define pasta e abas restauradas; sessão por janela se pedirem.
    fun captureSessionSnapshot(): DesktopSessionState = DesktopSessionState(
        prefs = prefsState,
        lastRootDir = rootDir,
        openFiles = tabManager.tabs.mapNotNull { it.file },
        recentFiles = recentFiles,
        insertFinalNewline = insertFinalNewline,
        favorites = favorites,
        scrollPositions = scrollStore.serialize(),
    )

    fun persistSessionSnapshot() {
        configStore.save(captureSessionSnapshot())
    }

    LaunchedEffect(prefsState, tabManager.tabs) {
        tabManager.tabs.forEach { it.editorState.applyPreferences(prefsState) }
    }

    var sessionInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(prefsState, rootDir, recentFiles, insertFinalNewline, favorites, scrollVersion) {
        if (!sessionInitialized) {
            sessionInitialized = true
            return@LaunchedEffect
        }
        val snapshot = captureSessionSnapshot()
        withContext(Dispatchers.IO) { configStore.save(snapshot) }
    }

    val isFullscreen = windowState.placement == WindowPlacement.Fullscreen
    val toggleFullscreen: () -> Unit = {
        windowState.placement = if (windowState.placement == WindowPlacement.Fullscreen) {
            WindowPlacement.Floating
        } else {
            WindowPlacement.Fullscreen
        }
    }
    val activeFavKey = active?.file?.toAbsolutePath()?.normalize()?.toString()
    val activeLineEnding = remember(active?.id, active?.editorState?.doc) {
        active?.let { detectLineEnding(it.editorState.text()) } ?: LineEnding.LF
    }
    val menuState = DesktopMenuState(
        hasActiveTab = active != null,
        hasActiveFile = activeFavKey != null,
        isActiveFavorite = activeFavKey != null && activeFavKey in favorites,
        sidebarOpen = sidebarOpen,
        recentFiles = recentFiles,
        pandocInfo = pandocInfo,
        lineEnding = activeLineEnding,
        isSourceMode = active?.editorState?.isSourceMode == true,
        isFocusMode = active?.editorState?.isFocusMode == true,
        isTypewriterMode = active?.editorState?.isTypewriterMode == true,
        isReadMode = active?.editorState?.isReadMode == true,
        isFullscreen = isFullscreen,
        themePreset = prefsState.themePreset,
    )

    var closeBlocked by remember { mutableStateOf(false) }

    fun closeWindow(force: Boolean = false) {
        saveTabScrollPosition(tabManager.activeTab)
        val saved = tabManager.saveAll()
        val drafted = runCatching {
            for (tab in tabManager.tabs) {
                persistTabDraft(tab)
            }
            configStore.drafts.pruneOldDrafts()
        }.isSuccess
        if (!force && !(saved && drafted)) {
            closeBlocked = true
            return
        }
        persistSessionSnapshot()
        onClose()
    }

    // OTA: só no app empacotado (jpackage). Checa ao abrir a 1ª janela e pelo Sobre.
    var updateShown by remember { mutableStateOf(false) }
    var updateRelease by remember { mutableStateOf<UpdateCheck.Release?>(null) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    val checkForUpdate: (Boolean) -> Unit = { manual ->
        val current = DesktopUpdater.currentVersion
        if (current != null) {
            scope.launch {
                val latest = withContext(Dispatchers.IO) { UpdateCheck.fetchLatest() }
                updateRelease = latest?.takeIf { UpdateCheck.isNewer(current, it.version) }
                updateError = if (manual && latest == null) "api.github.com" else null
                if (updateRelease != null || manual) updateShown = true
            }
        }
    }
    LaunchedEffect(Unit) {
        if (restoreSession && prefsState.checkUpdates) checkForUpdate(false)
    }

    Window(
        onCloseRequest = { closeWindow() },
        title = "JotMD — $dirtyMark${active?.title ?: strings.untitled}",
        icon = remember { loadWindowIcon() },
        state = windowState,
        onPreviewKeyEvent = { event ->
            val shortcut = if (event.type == KeyEventType.KeyDown) {
                desktopShortcutFor(event.key, event.isCtrlPressed, event.isShiftPressed, event.isAltPressed)
            } else {
                null
            }
            when (shortcut) {
                null -> false
                DesktopShortcut.FULLSCREEN -> {
                    toggleFullscreen()
                    true
                }
                DesktopShortcut.NEW_WINDOW -> {
                    onNewWindow()
                    true
                }
                else -> if (closeBlocked && shortcut == DesktopShortcut.ESCAPE) {
                    closeBlocked = false
                    true
                } else {
                    shortcutAction(shortcut)
                }
            }
        },
    ) {
        CompositionLocalProvider(LocalJotStrings provides strings) {
            MaterialTheme(colorScheme = if (isDark) darkColorScheme() else lightColorScheme()) {
                DesktopShell(
                    ownerWindow = window,
                    tabManager = tabManager,
                    configStore = configStore,
                    prefs = prefsState,
                    onPrefsChange = { updated ->
                        val normalized = updated.normalized()
                        onPrefsStateChange(normalized)
                        MdTokens.applyPreferences(normalized)
                        tabManager.tabs.forEach { it.editorState.applyPreferences(normalized) }
                    },
                    rootDir = rootDir,
                    onRootDirChange = { rootDir = it },
                    sidebarOpen = sidebarOpen,
                    onSidebarOpenChange = { sidebarOpen = it },
                    sidebarTab = sidebarTab,
                    onSidebarTabChange = { sidebarTab = it },
                    menuState = menuState,
                    systemDark = systemDark,
                    pandocInfo = pandocInfo,
                    onToggleFullscreen = toggleFullscreen,
                    onPersistDraft = ::persistTabDraft,
                    onPersistSession = ::persistSessionSnapshot,
                    onRegisterShortcut = { shortcutAction = it },
                    onLaunch = { block -> scope.launch { block() } },
                    recentFiles = recentFiles,
                    onFileOpened = onFileOpened,
                    insertFinalNewline = insertFinalNewline,
                    onInsertFinalNewlineChange = onInsertFinalNewlineChange,
                    favorites = favorites,
                    onToggleFavorite = onToggleFavorite,
                    onFavoritesChange = onFavoritesChange,
                    scrollStore = scrollStore,
                    listStates = listStates,
                    onSaveScrollPosition = ::saveTabScrollPosition,
                    onNewWindow = onNewWindow,
                    onCheckUpdates = if (DesktopUpdater.currentVersion != null) {
                        { checkForUpdate(true) }
                    } else {
                        null
                    },
                )
                if (closeBlocked) {
                    ConfirmModal(
                        title = "JotMD",
                        message = strings.saveFailedOnClose,
                        actions = listOf(strings.closeAnyway to { closeWindow(force = true) }),
                        onDismiss = { closeBlocked = false },
                    )
                }
                if (updateShown) {
                    UpdateDialog(
                        newVersion = updateRelease?.version,
                        busy = updateBusy,
                        error = updateError,
                        onInstall = if (DesktopUpdater.installedViaMsi) {
                            {
                                updateRelease?.let { release ->
                                    updateBusy = true
                                    updateError = null
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            runCatching { DesktopUpdater.downloadAndLaunch(release) }
                                        }
                                        updateBusy = false
                                        result.onSuccess { updateShown = false; closeWindow() }
                                            .onFailure { updateError = it.message ?: it.javaClass.simpleName }
                                    }
                                }
                            }
                        } else {
                            null
                        },
                        onReleaseNotes = { updateRelease?.let { openExternalUri(it.pageUrl) } },
                        onDismiss = { updateShown = false },
                    )
                }
            }
        }
    }
}

/** Ações de janela do desktop (menus Arquivo/Editar/Exibir do Typora, DESIGN.md §7). */
internal enum class DesktopShortcut {
    NEW_TAB, OPEN, SAVE, SAVE_AS, CLOSE_TAB, REOPEN_CLOSED_TAB, NEXT_TAB, PREV_TAB,
    FIND, REPLACE, QUICK_OPEN, PREFERENCES, NEW_WINDOW, TOGGLE_SOURCE, INSERT_TABLE, RICH_PASTE,
    TOGGLE_SIDEBAR, SIDEBAR_OUTLINE, SIDEBAR_FILES, FOCUS_MODE, TYPEWRITER_MODE, FULLSCREEN,
    ZOOM_IN, ZOOM_OUT, ZOOM_RESET, ESCAPE, READ_MODE,
}

/**
 * Tecla + modificadores → ação de janela; `null` deixa o evento seguir para o editor
 * (que trata `Ctrl+B/I/0..6/=/-` etc.). `Ctrl+S/F/P//` aceitam qualquer modificador extra,
 * como antes, exceto as combinações com `Shift` mapeadas aqui.
 */
internal fun desktopShortcutFor(key: Key, ctrl: Boolean, shift: Boolean, alt: Boolean): DesktopShortcut? {
    if (key == Key.Escape) return DesktopShortcut.ESCAPE
    if (!ctrl) {
        if (shift || alt) return null
        return when (key) {
            Key.F8 -> DesktopShortcut.FOCUS_MODE
            Key.F9 -> DesktopShortcut.TYPEWRITER_MODE
            Key.F11 -> DesktopShortcut.FULLSCREEN
            else -> null
        }
    }
    if (key == Key.Tab && !alt) return if (shift) DesktopShortcut.PREV_TAB else DesktopShortcut.NEXT_TAB
    if (shift && !alt) {
        when (key) {
            Key.S -> return DesktopShortcut.SAVE_AS
            Key.T -> return DesktopShortcut.REOPEN_CLOSED_TAB
            Key.V -> return DesktopShortcut.RICH_PASTE
            Key.L -> return DesktopShortcut.TOGGLE_SIDEBAR
            Key.One -> return DesktopShortcut.SIDEBAR_OUTLINE
            Key.Three -> return DesktopShortcut.SIDEBAR_FILES
            Key.Equals, Key.Plus, Key.NumPadAdd -> return DesktopShortcut.ZOOM_IN
            Key.Minus, Key.NumPadSubtract -> return DesktopShortcut.ZOOM_OUT
            Key.Zero -> return DesktopShortcut.ZOOM_RESET
            Key.E -> return DesktopShortcut.READ_MODE
            Key.N -> return DesktopShortcut.NEW_WINDOW
        }
    }
    return when (key) {
        Key.S -> DesktopShortcut.SAVE
        Key.F -> DesktopShortcut.FIND
        Key.P -> DesktopShortcut.QUICK_OPEN
        Key.Slash -> DesktopShortcut.TOGGLE_SOURCE
        else -> if (shift || alt) {
            null
        } else {
            when (key) {
                Key.N -> DesktopShortcut.NEW_TAB
                Key.O -> DesktopShortcut.OPEN
                Key.W -> DesktopShortcut.CLOSE_TAB
                // Mesma barra de busca, com o foco no campo Substituir.
                Key.H -> DesktopShortcut.REPLACE
                Key.Comma -> DesktopShortcut.PREFERENCES
                Key.T -> DesktopShortcut.INSERT_TABLE
                else -> null
            }
        }
    }
}

@Composable
private fun DesktopShell(
    ownerWindow: Frame,
    tabManager: DesktopTabManager,
    configStore: DesktopConfigStore,
    prefs: EditorPrefs,
    onPrefsChange: (EditorPrefs) -> Unit,
    rootDir: Path?,
    onRootDirChange: (Path?) -> Unit,
    sidebarOpen: Boolean,
    onSidebarOpenChange: (Boolean) -> Unit,
    sidebarTab: SidebarTab,
    onSidebarTabChange: (SidebarTab) -> Unit,
    menuState: DesktopMenuState,
    systemDark: Boolean,
    pandocInfo: PandocInfo?,
    onToggleFullscreen: () -> Unit,
    onPersistDraft: (DesktopTab) -> Unit,
    onPersistSession: () -> Unit,
    onRegisterShortcut: ((DesktopShortcut) -> Boolean) -> Unit,
    onLaunch: (suspend () -> Unit) -> Unit,
    recentFiles: List<Path>,
    onFileOpened: (Path) -> Unit,
    insertFinalNewline: Boolean,
    onInsertFinalNewlineChange: (Boolean) -> Unit,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onFavoritesChange: (Set<String>) -> Unit,
    scrollStore: ScrollPositionStore,
    listStates: MutableMap<Long, LazyListState>,
    onSaveScrollPosition: (DesktopTab?) -> Unit,
    onNewWindow: () -> Unit,
    onCheckUpdates: (() -> Unit)?,
) {
    val s = LocalJotStrings.current
    val isDark = prefs.themePreset.isDark
    var entries by remember { mutableStateOf<List<DesktopDocEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<DesktopSearchHit>>(emptyList()) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeIsError by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableStateOf(0) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var caseSensitive by remember { mutableStateOf(false) }
    var wholeWord by remember { mutableStateOf(false) }
    var findRegex by remember { mutableStateOf(false) }
    var matchCursor by remember { mutableStateOf(0) }
    var showQuickOpen by remember { mutableStateOf(false) }
    var quickOpenQuery by remember { mutableStateOf("") }
    var showTemplatesModal by remember { mutableStateOf(false) }
    var templatesList by remember { mutableStateOf<List<Path>>(emptyList()) }
    var showWordCountModal by remember { mutableStateOf(false) }
    var showPreferencesModal by remember { mutableStateOf(false) }
    var showAboutModal by remember { mutableStateOf(false) }
    var treeDialog by remember { mutableStateOf<TreeDialogState?>(null) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var dialogBusy by remember { mutableStateOf(false) }
    var findFocusNonce by remember { mutableStateOf(0) }
    var findFocusReplace by remember { mutableStateOf(false) }
    var favoritePaths by remember { mutableStateOf<List<Path>>(emptyList()) }
    val restoredScrollTabs = remember { mutableSetOf<Long>() }
    // Títulos recolhidos no "Índices", por aba (índices em outlineOf).
    val collapsedOutline = remember { mutableStateMapOf<Long, Set<Int>>() }
    val closedFiles = remember { ArrayDeque<Path>() }
    var menuCopySource by remember { mutableStateOf("") }
    var menuAnchorBlock by remember { mutableStateOf<BlockId?>(null) }
    var menuAnchorSelection by remember { mutableStateOf<TextRange?>(null) }
    var pendingCloseId by remember { mutableStateOf<Long?>(null) }
    var showNeedFolder by remember { mutableStateOf(false) }

    val activeTab = tabManager.activeTab
    var lastActiveTab by remember { mutableStateOf<DesktopTab?>(null) }

    LaunchedEffect(favorites, refreshNonce) {
        favoritePaths = withContext(Dispatchers.IO) {
            favorites.mapNotNull { raw ->
                runCatching { Path.of(raw).toAbsolutePath().normalize() }
                    .getOrNull()
                    ?.takeIf { Files.isRegularFile(it) }
            }.distinct()
        }
    }

    LaunchedEffect(activeTab?.id) {
        val prev = lastActiveTab
        if (prev != null && prev.id != activeTab?.id) {
            onSaveScrollPosition(prev)
        }
        lastActiveTab = activeTab
        if (activeTab != null && checkExternalChange(activeTab, tabManager.insertFinalNewline)) {
            notice = s.externalReloaded
            noticeIsError = false
        }
    }
    val invalidRegex = findRegex && findQuery.isNotEmpty() && !isValidSearchRegex(findQuery)
    val docMatches = remember(
        activeTab?.id,
        activeTab?.editorState?.doc,
        findQuery,
        caseSensitive,
        wholeWord,
        findRegex,
        invalidRegex,
    ) {
        val doc = activeTab?.editorState?.doc ?: return@remember emptyList()
        if (invalidRegex) return@remember emptyList()
        findInDocument(
            doc,
            findQuery,
            caseSensitive = caseSensitive,
            wholeWord = wholeWord,
            regex = findRegex,
        )
    }

    LaunchedEffect(docMatches) {
        if (docMatches.isEmpty() || matchCursor >= docMatches.size) {
            matchCursor = 0
        }
    }

    LaunchedEffect(
        showFindBar,
        activeTab?.id,
        findQuery,
        caseSensitive,
        wholeWord,
        findRegex,
        matchCursor,
        docMatches,
    ) {
        val tab = activeTab ?: return@LaunchedEffect
        if (!showFindBar || findQuery.isEmpty() || invalidRegex) {
            tab.editorState.clearSearchHighlight()
        } else {
            tab.editorState.setSearchHighlight(
                findQuery,
                caseSensitive,
                wholeWord,
                findRegex,
                docMatches.getOrNull(matchCursor),
            )
        }
    }

    DisposableEffect(activeTab?.id) {
        val tab = activeTab
        onDispose {
            tab?.editorState?.clearSearchHighlight()
        }
    }

    fun showNotice(message: String?, isError: Boolean = false) {
        notice = message
        noticeIsError = message != null && isError
    }

    fun openFile(path: Path) {
        val opened = tabManager.openOrFocus(path)
        if (opened == null) {
            showNotice("${s.open}: ${path.fileName}", isError = true)
        } else {
            opened.editorState.applyPreferences(prefs)
            onFileOpened(path)
            showNotice(null)
            onLaunch { withContext(Dispatchers.IO) { onPersistSession() } }
        }
    }

    /** `true` só se o usuário escolheu um arquivo e a gravação deu certo. */
    suspend fun saveTabWithDialog(tab: DesktopTab): Boolean {
        val chosen = pickMarkdownFile(ownerWindow, FileDialog.SAVE, rootDir, s, tab.title)
            ?: return false
        val oldDraftId = tab.draftId
        val ok = withContext(Dispatchers.IO) {
            val saved = tabManager.saveTabAs(tab, chosen)
            if (saved && oldDraftId != null) {
                configStore.drafts.deleteDraft(oldDraftId)
                tab.draftId = null
            }
            saved
        }
        if (ok) {
            refreshNonce++
            onFileOpened(chosen)
            showNotice(null)
            withContext(Dispatchers.IO) { onPersistSession() }
        } else {
            showNotice(s.saveError, isError = true)
        }
        return ok
    }

    fun saveTabNow(tab: DesktopTab, overwrite: Boolean = false) {
        onLaunch {
            val wrote = withContext(Dispatchers.IO) {
                saveTabIfChanged(tab, tabManager.insertFinalNewline, overwrite)
            }
            if (wrote) refreshNonce++
            when {
                tab.saveFailed -> showNotice(s.saveError, isError = true)
                tab.externalConflict -> showNotice(s.externalChangeMessage, isError = true)
                else -> showNotice(null)
            }
        }
    }

    fun triggerSave(saveAs: Boolean = false) {
        val tab = tabManager.activeTab ?: return
        if (tab.file != null && !saveAs) {
            saveTabNow(tab)
        } else {
            onLaunch { saveTabWithDialog(tab) }
        }
    }

    fun syncWithDisk() {
        var reloaded = false
        for (tab in tabManager.tabs) {
            if (checkExternalChange(tab, tabManager.insertFinalNewline)) reloaded = true
        }
        if (reloaded) showNotice(s.externalReloaded)
    }

    val latestSync = rememberUpdatedState<() -> Unit> { syncWithDisk() }
    DisposableEffect(ownerWindow) {
        val listener = object : WindowAdapter() {
            override fun windowGainedFocus(e: WindowEvent?) = latestSync.value()
        }
        ownerWindow.addWindowFocusListener(listener)
        onDispose { ownerWindow.removeWindowFocusListener(listener) }
    }

    fun jumpToMatch(targetIndex: Int, focusEditor: Boolean = true) {
        val tab = tabManager.activeTab ?: return
        if (docMatches.isEmpty()) return
        val wrapped = ((targetIndex % docMatches.size) + docMatches.size) % docMatches.size
        matchCursor = wrapped
        val match = docMatches[wrapped]
        // Via Enter o editor não é focado: o próximo Enter continua no campo, não no texto.
        if (focusEditor) tab.editorState.focusMatch(match.blockIndex, match.rangeInBlock)
        onLaunch { listStates[tab.id]?.animateScrollToItem(match.blockIndex) }
    }

    fun prepareMenu() {
        val editor = tabManager.activeTab?.editorState
        menuCopySource = editor?.let { it.markdownForCopy().ifEmpty { it.text() } }.orEmpty()
        menuAnchorBlock = editor?.focusedId
        menuAnchorSelection = editor?.takeIf { it.focusedId != null }?.editValue?.selection
    }

    fun applyToEditor(tab: DesktopTab, action: (EditorState) -> Boolean): Boolean {
        val editor = tab.editorState
        if (editor.focusedId == null) {
            val anchor = menuAnchorBlock?.let { id -> editor.doc.blocks.firstOrNull { it.id == id } }
            if (anchor != null) {
                editor.focus(anchor)
                menuAnchorSelection?.let { sel ->
                    val max = editor.editValue.text.length
                    editor.edit(
                        editor.editValue.copy(
                            selection = TextRange(sel.start.coerceIn(0, max), sel.end.coerceIn(0, max)),
                        ),
                        anchor.id,
                    )
                }
            }
        }
        if (action(editor)) return true
        if (editor.focusedId == null && editor.doc.blocks.isNotEmpty()) {
            editor.focus(editor.doc.blocks.last())
            return action(editor)
        }
        return false
    }

    fun runEditorMenuAction(action: (EditorState) -> Boolean) {
        tabManager.activeTab?.let { applyToEditor(it, action) }
    }

    fun triggerInsertTable() {
        val tab = tabManager.activeTab ?: return
        if (applyToEditor(tab) { it.insertTable() }) {
            showNotice(null)
        } else {
            showNotice(s.tapBlockForTable, isError = true)
        }
    }

    fun triggerRichPaste() {
        val tab = tabManager.activeTab ?: return
        when (val payload = readClipboardPayload()) {
            is ClipboardPayload.Image -> {
                if (tab.file == null && rootDir == null) {
                    showNotice(s.openFolderHint, isError = true)
                    return
                }
                onLaunch {
                    val dest = withContext(Dispatchers.IO) {
                        saveClipboardImagePng(payload.image, tab.file, rootDir)
                    }
                    if (dest == null) {
                        showNotice(s.saveError, isError = true)
                        return@onLaunch
                    }
                    if (applyToEditor(tab) { it.insertImageMarkdown("image", dest) }) {
                        showNotice(null)
                    } else {
                        showNotice(s.tapBlockToPaste, isError = true)
                    }
                }
            }
            is ClipboardPayload.Html -> {
                if (applyToEditor(tab) { it.pasteHtmlAtCursor(payload.html) }) {
                    showNotice(null)
                } else {
                    showNotice(s.tapBlockToPaste, isError = true)
                }
            }
            is ClipboardPayload.Text -> {
                if (applyToEditor(tab) { it.pasteMarkdownAtCursor(payload.text) }) {
                    showNotice(null)
                } else {
                    showNotice(s.tapBlockToPaste, isError = true)
                }
            }
            ClipboardPayload.Empty -> {
                showNotice(s.clipboardEmpty, isError = true)
            }
        }
    }

    fun copyAs(format: CopyFormat) {
        if (tabManager.activeTab == null) return
        val md = menuCopySource.ifEmpty {
            tabManager.activeTab?.editorState?.let { it.markdownForCopy().ifEmpty { it.text() } }.orEmpty()
        }
        menuCopySource = ""
        val ok = when (format) {
            CopyFormat.MARKDOWN -> copyToClipboard(md)
            CopyFormat.HTML -> markdownToHtmlFragment(md).let { copyToClipboard(it, html = it) }
            CopyFormat.PLAIN_TEXT -> copyToClipboard(markdownToPlainText(md))
        }
        showNotice(if (ok) s.copied else s.exportError, isError = !ok)
    }

    fun insertParagraph(before: Boolean) {
        val tab = tabManager.activeTab ?: return
        if (applyToEditor(tab) { it.insertParagraph(before) }) showNotice(null)
    }

    // Converte o arquivo inteiro para o outro final de linha; ponytail: recarrega o texto e zera o undo.
    fun convertActiveLineEnding(target: LineEnding) {
        val editor = tabManager.activeTab?.editorState ?: return
        val text = editor.text()
        if (detectLineEnding(text) == target) return
        editor.load(convertLineEndings(text, target))
    }

    fun toggleLineEnding() {
        val editor = tabManager.activeTab?.editorState ?: return
        val target = if (detectLineEnding(editor.text()) == LineEnding.CRLF) LineEnding.LF else LineEnding.CRLF
        convertActiveLineEnding(target)
    }

    fun triggerOpenFolder() {
        onLaunch {
            val chosen = pickDirectory(ownerWindow, rootDir, s.chooseFolder) ?: return@onLaunch
            onRootDirChange(chosen)
            query = ""
            onSidebarTabChange(SidebarTab.FILES)
            onSidebarOpenChange(true)
            showNotice(null)
        }
    }

    fun triggerImport() {
        onLaunch {
            val chosen = pickImportFile(ownerWindow, rootDir, s.importAction) ?: return@onLaunch
            val imported = withContext(Dispatchers.IO) { importDesktopFile(chosen) }
            if (imported == null) {
                showNotice(s.importError, isError = true)
            } else {
                val (title, md) = imported
                val draftId = "import-${System.currentTimeMillis()}-${tabManager.tabs.size}"
                val newTab = tabManager.openInitial(title, md, draftId = draftId)
                newTab.editorState.applyPreferences(prefs)
                withContext(Dispatchers.IO) { onPersistDraft(newTab) }
                showNotice("${s.importedNotice}: $title")
            }
        }
    }

    fun triggerExportHtml() {
        val tab = tabManager.activeTab ?: return
        onLaunch {
            val chosen = pickExportSaveFile(
                owner = ownerWindow,
                dialogTitle = "${s.html} — ${s.saveAs}",
                initialDir = rootDir,
                defaultTitle = tab.title,
                extensions = listOf(".html", ".htm"),
            ) ?: return@onLaunch
            val html = exportToHtml(tab.editorState.text(), tab.title, isDark)
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    writeTextAtomic(chosen, html)
                }
            }.isSuccess
            showNotice(
                if (ok) "${s.htmlExported}: ${chosen.fileName}" else s.exportError,
                isError = !ok,
            )
        }
    }

    fun triggerExportPdf() {
        val tab = tabManager.activeTab ?: return
        onLaunch {
            val chosen = pickExportSaveFile(
                owner = ownerWindow,
                dialogTitle = "${s.pdf} — ${s.saveAs}",
                initialDir = rootDir,
                defaultTitle = tab.title,
                extensions = listOf(".pdf"),
            ) ?: return@onLaunch
            val result = exportToPdfWithReport(
                markdown = tab.editorState.text(),
                title = tab.title,
                outlineHeading = s.outline,
                pageFooter = s::pdfPageFooter,
            )
            val ok = runCatching {
                withContext(Dispatchers.IO) { Files.write(chosen, result.bytes) }
            }.isSuccess
            val okNotice = if (result.unsupportedCharCount > 0) {
                s.pdfUnsupportedCharsWarning
            } else {
                "${s.pdfExported}: ${chosen.fileName}"
            }
            showNotice(
                if (ok) okNotice else s.exportError,
                isError = !ok,
            )
        }
    }

    fun triggerOpen() {
        onLaunch {
            val chosen = pickMarkdownFile(ownerWindow, FileDialog.LOAD, rootDir, s)
                ?: return@onLaunch
            openFile(chosen)
        }
    }

    fun triggerNewTab() {
        val newTab = tabManager.newEmptyTab(s.untitled)
        newTab.editorState.applyPreferences(prefs)
        showNotice(null)
    }

    fun triggerDailyNote() {
        val dir = rootDir ?: run {
            showNeedFolder = true
            return
        }
        onLaunch {
            val dailyPath = withContext(Dispatchers.IO) {
                runCatching { openOrCreateDailyNote(dir) }.getOrNull()
            }
            if (dailyPath != null) {
                refreshNonce++
                openFile(dailyPath)
            } else {
                showNotice(s.saveError, isError = true)
            }
        }
    }

    fun triggerOpenTemplates() {
        val dir = rootDir ?: run {
            showNeedFolder = true
            return
        }
        onLaunch {
            templatesList = withContext(Dispatchers.IO) { listDesktopTemplates(dir) }
            showTemplatesModal = true
        }
    }

    fun createNoteFromTemplate(templatePath: Path, rawTitle: String) {
        onLaunch {
            val content = withContext(Dispatchers.IO) {
                runCatching { decodeTextPreservingEncoding(Files.readAllBytes(templatePath)).text }.getOrNull()
            }
            if (content == null) {
                showNotice(s.saveError, isError = true)
                return@onLaunch
            }
            val stem = templatePath.fileName?.toString()?.substringBeforeLast('.').orEmpty()
            val title = rawTitle.trim().ifEmpty { stem.ifEmpty { s.untitled } }
            val expanded = expandTemplate(content, title = title)
            val newTab = tabManager.openInitial(title = title, content = expanded)
            newTab.editorState.applyPreferences(prefs)
            withContext(Dispatchers.IO) { onPersistDraft(newTab) }
            showTemplatesModal = false
            showNotice(null)
        }
    }

    fun triggerPandocExport(format: PandocFormat) {
        val info = pandocInfo ?: return
        val tab = tabManager.activeTab ?: return
        onLaunch {
            val chosen = pickExportSaveFile(
                owner = ownerWindow,
                dialogTitle = "${format.label} — ${s.saveAs}",
                initialDir = tab.file?.parent ?: rootDir,
                defaultTitle = tab.title,
                extensions = listOf(".${format.extension}"),
            ) ?: return@onLaunch
            val markdown = tab.editorState.text()
            val workingDir = tab.file?.parent ?: rootDir
            val result = withContext(Dispatchers.IO) {
                exportWithPandoc(
                    markdown = markdown,
                    outputPath = chosen,
                    format = format,
                    executable = info.executable,
                    workingDir = workingDir,
                )
            }
            result.fold(
                onSuccess = { out -> showNotice("${s.exportPandoc}: ${out.fileName}") },
                onFailure = { err ->
                    val detail = err.message?.lineSequence()?.firstOrNull()?.take(80).orEmpty()
                    showNotice(
                        if (detail.isNotBlank()) "${s.exportError}: $detail" else s.exportError,
                        isError = true,
                    )
                },
            )
        }
    }

    fun discardAndCloseTab(id: Long) {
        val closing = tabManager.tabs.firstOrNull { it.id == id }
        val closingDraftId = closing?.draftId
        val closingFile = closing?.file
        onSaveScrollPosition(closing)
        val closed = tabManager.close(id, defaultEmptyTitle = s.untitled)
        if (closed) {
            listStates.remove(id)
            restoredScrollTabs.remove(id)
            collapsedOutline.remove(id)
            // ponytail: só abas com arquivo voltam no Ctrl+Shift+T; o rascunho é apagado ao fechar.
            closingFile?.let { closedFiles.addLast(it) }
            if (closingDraftId != null) {
                onLaunch {
                    withContext(Dispatchers.IO) {
                        configStore.drafts.deleteDraft(closingDraftId)
                    }
                }
            }
            onLaunch { withContext(Dispatchers.IO) { onPersistSession() } }
        } else if (closing?.externalConflict == true) {
            tabManager.select(id)
            showNotice(s.externalChangeMessage, isError = true)
        } else {
            showNotice(s.saveError, isError = true)
        }
    }

    fun closeTab(id: Long) {
        val tab = tabManager.tabs.firstOrNull { it.id == id } ?: return
        if (tab.file == null && tab.editorState.text().isNotBlank()) {
            tabManager.select(id)
            pendingCloseId = id
        } else {
            discardAndCloseTab(id)
        }
    }

    // Mesmo comportamento do botão de índices no rodapé: alterna a aba ou fecha a sidebar.
    fun toggleSidebarTab(target: SidebarTab) {
        if (sidebarOpen && sidebarTab == target) {
            onSidebarOpenChange(false)
        } else {
            onSidebarTabChange(target)
            onSidebarOpenChange(true)
        }
    }

    fun stepTab(delta: Int): Boolean {
        val tabs = tabManager.tabs
        if (tabs.size < 2) return false
        val index = tabs.indexOfFirst { it.id == tabManager.activeTab?.id }
        tabManager.select(tabs[((index + delta) % tabs.size + tabs.size) % tabs.size].id)
        return true
    }

    fun setFontSize(sp: Float) {
        onPrefsChange(prefs.copy(fontSizeSp = sp))
    }

    fun dismissTopmost(): Boolean =
        when {
            pendingCloseId != null -> {
                pendingCloseId = null
                true
            }
            showNeedFolder -> {
                showNeedFolder = false
                true
            }
            showAboutModal -> {
                showAboutModal = false
                true
            }
            showPreferencesModal -> {
                showPreferencesModal = false
                true
            }
            showWordCountModal -> {
                showWordCountModal = false
                true
            }
            treeDialog != null -> {
                if (!dialogBusy) {
                    treeDialog = null
                    dialogError = null
                }
                true
            }
            showTemplatesModal -> {
                showTemplatesModal = false
                true
            }
            showQuickOpen -> {
                showQuickOpen = false
                true
            }
            showFindBar -> {
                showFindBar = false
                true
            }
            else -> false
        }

    onRegisterShortcut { shortcut ->
        val editor = tabManager.activeTab?.editorState
        when (shortcut) {
            DesktopShortcut.NEW_TAB -> triggerNewTab()
            DesktopShortcut.OPEN -> triggerOpen()
            DesktopShortcut.SAVE -> triggerSave()
            DesktopShortcut.SAVE_AS -> triggerSave(saveAs = true)
            DesktopShortcut.CLOSE_TAB -> tabManager.activeTab?.let { closeTab(it.id) } ?: return@onRegisterShortcut false
            DesktopShortcut.REOPEN_CLOSED_TAB -> openFile(closedFiles.removeLastOrNull() ?: return@onRegisterShortcut false)
            DesktopShortcut.NEXT_TAB -> return@onRegisterShortcut stepTab(1)
            DesktopShortcut.PREV_TAB -> return@onRegisterShortcut stepTab(-1)
            DesktopShortcut.FIND, DesktopShortcut.REPLACE -> {
                showQuickOpen = false
                showFindBar = true
                findFocusReplace = shortcut == DesktopShortcut.REPLACE
                findFocusNonce++
            }
            DesktopShortcut.QUICK_OPEN -> {
                showQuickOpen = !showQuickOpen
                if (showQuickOpen) quickOpenQuery = ""
            }
            DesktopShortcut.PREFERENCES -> showPreferencesModal = true
            DesktopShortcut.TOGGLE_SOURCE -> editor?.toggleSourceMode() ?: return@onRegisterShortcut false
            DesktopShortcut.INSERT_TABLE -> triggerInsertTable()
            DesktopShortcut.RICH_PASTE -> triggerRichPaste()
            DesktopShortcut.TOGGLE_SIDEBAR -> onSidebarOpenChange(!sidebarOpen)
            DesktopShortcut.SIDEBAR_OUTLINE -> toggleSidebarTab(SidebarTab.OUTLINE)
            DesktopShortcut.SIDEBAR_FILES -> toggleSidebarTab(SidebarTab.FILES)
            DesktopShortcut.FOCUS_MODE -> editor?.toggleFocusMode() ?: return@onRegisterShortcut false
            DesktopShortcut.TYPEWRITER_MODE -> editor?.toggleTypewriterMode() ?: return@onRegisterShortcut false
            DesktopShortcut.READ_MODE -> editor?.toggleReadMode() ?: return@onRegisterShortcut false
            // Zoom = tamanho da fonte do editor; `normalized()` limita a 12..24 sp e persiste como no modal.
            DesktopShortcut.ZOOM_IN -> setFontSize(prefs.fontSizeSp + 1f)
            DesktopShortcut.ZOOM_OUT -> setFontSize(prefs.fontSizeSp - 1f)
            DesktopShortcut.ZOOM_RESET -> setFontSize(EditorPrefs().fontSizeSp)
            DesktopShortcut.ESCAPE -> return@onRegisterShortcut dismissTopmost()
            DesktopShortcut.FULLSCREEN, DesktopShortcut.NEW_WINDOW -> return@onRegisterShortcut false // tratados na janela
        }
        true
    }

    val latestMenuActions = rememberUpdatedState(
        DesktopMenuActions(
            onPrepareMenu = ::prepareMenu,
            onNewDoc = ::triggerNewTab,
            onNewWindow = onNewWindow,
            onOpenFile = ::triggerOpen,
            onOpenFolder = ::triggerOpenFolder,
            onOpenQuickly = {
                showQuickOpen = true
                quickOpenQuery = ""
            },
            onOpenRecent = ::openFile,
            onDailyNote = ::triggerDailyNote,
            onOpenTemplates = ::triggerOpenTemplates,
            onSave = { triggerSave() },
            onSaveAs = { triggerSave(saveAs = true) },
            onImport = ::triggerImport,
            onExportHtml = ::triggerExportHtml,
            onExportPdf = ::triggerExportPdf,
            onExportPandoc = ::triggerPandocExport,
            onPreferences = { showPreferencesModal = true },
            onCloseTab = { tabManager.activeTab?.let { closeTab(it.id) } },
            onUndo = { tabManager.activeTab?.editorState?.undo() },
            onRedo = { tabManager.activeTab?.editorState?.redo() },
            onSmartPaste = ::triggerRichPaste,
            onCopyAs = ::copyAs,
            onSelectLine = { runEditorMenuAction { it.selectLine() } },
            onSelectStyleScope = { runEditorMenuAction { it.selectStyleScope() } },
            onSelectWord = { runEditorMenuAction { it.selectWord() } },
            onConvertLineEnding = ::convertActiveLineEnding,
            onFind = {
                showQuickOpen = false
                showFindBar = true
                findFocusReplace = false
                findFocusNonce++
            },
            onFindAndReplace = {
                showQuickOpen = false
                showFindBar = true
                findFocusReplace = true
                findFocusNonce++
            },
            onHeadingLevel = { level -> runEditorMenuAction { it.applyHeadingLevel(level) } },
            onStepHeading = { increase -> runEditorMenuAction { it.stepHeadingLevel(increase) } },
            onInsertTable = ::triggerInsertTable,
            onCodeFences = { runEditorMenuAction { it.toggleFencedBlock("```") } },
            onMathBlock = { runEditorMenuAction { it.toggleFencedBlock("$$") } },
            onQuote = { runEditorMenuAction { it.toggleLinePrefix("> ") } },
            onOrderedList = { runEditorMenuAction { it.toggleLinePrefix("1. ") } },
            onUnorderedList = { runEditorMenuAction { it.toggleLinePrefix("- ") } },
            onTaskList = { runEditorMenuAction { it.toggleLinePrefix("- [ ] ") } },
            onInsertParagraph = ::insertParagraph,
            onBold = { runEditorMenuAction { it.wrapSelection("**"); true } },
            onItalic = { runEditorMenuAction { it.wrapSelection("*"); true } },
            onUnderline = { runEditorMenuAction { it.wrapSelection("<u>", "</u>"); true } },
            onInlineCode = { runEditorMenuAction { it.wrapSelection("`"); true } },
            onStrikethrough = { runEditorMenuAction { it.wrapSelection("~~"); true } },
            onHighlight = { runEditorMenuAction { it.wrapSelection("=="); true } },
            onHyperlink = { runEditorMenuAction { it.insertLink() } },
            onImage = { runEditorMenuAction { it.wrapSelection("![", "]()"); true } },
            onClearFormat = { runEditorMenuAction { it.clearFormat() } },
            onToggleSidebar = { onSidebarOpenChange(!sidebarOpen) },
            onShowOutline = { toggleSidebarTab(SidebarTab.OUTLINE) },
            onShowFileTree = { toggleSidebarTab(SidebarTab.FILES) },
            onToggleSourceMode = { tabManager.activeTab?.editorState?.toggleSourceMode() },
            onToggleFocusMode = { tabManager.activeTab?.editorState?.toggleFocusMode() },
            onToggleTypewriterMode = { tabManager.activeTab?.editorState?.toggleTypewriterMode() },
            onToggleReadMode = { tabManager.activeTab?.editorState?.toggleReadMode() },
            onToggleFavorite = {
                tabManager.activeTab?.file?.toAbsolutePath()?.normalize()?.toString()?.let(onToggleFavorite)
            },
            onToggleFullscreen = onToggleFullscreen,
            onActualSize = { setFontSize(EditorPrefs().fontSizeSp) },
            onZoomIn = { setFontSize(prefs.fontSizeSp + 1f) },
            onZoomOut = { setFontSize(prefs.fontSizeSp - 1f) },
            onSelectTheme = { preset -> onPrefsChange(prefs.copy(themePreset = preset)) },
            onWordCount = { if (tabManager.activeTab != null) showWordCountModal = true },
            onAbout = { showAboutModal = true },
        ),
    )

    DisposableEffect(rootDir) {
        val dir = rootDir ?: return@DisposableEffect onDispose {}
        val watcher = runCatching {
            DirectoryTreeWatcher(dir) {
                SwingUtilities.invokeLater { refreshNonce++ }
            }
        }.getOrNull()
        onDispose { watcher?.close() }
    }

    // Autosave de 1s após a última edição na aba ativa (arquivo ou rascunho).
    LaunchedEffect(activeTab?.id, activeTab?.editorState?.doc) {
        val tab = activeTab ?: return@LaunchedEffect
        delay(AUTOSAVE_DELAY_MS)
        if (tab.file != null) {
            val wrote = withContext(Dispatchers.IO) { saveTabIfChanged(tab, tabManager.insertFinalNewline) }
            if (wrote) refreshNonce++
        } else {
            withContext(Dispatchers.IO) { onPersistDraft(tab) }
        }
    }

    // Lista a pasta raiz ao trocar de diretório, abrir o painel ou salvar alterações.
    LaunchedEffect(rootDir, sidebarOpen, refreshNonce) {
        val dir = rootDir
        if (dir == null) {
            entries = emptyList()
            return@LaunchedEffect
        }
        entries = withContext(Dispatchers.IO) { listDesktopTree(dir, includeEmptyDirs = true) }
    }

    // Atualiza resultados de busca (buffers não salvos + disco) sem bloquear a thread de UI.
    val tabSearchSignature = tabManager.tabs.map { it.id to it.editorState.doc }
    LaunchedEffect(rootDir, query, refreshNonce, tabSearchSignature) {
        if (query.isBlank()) {
            hits = emptyList()
            return@LaunchedEffect
        }
        delay(150)
        val openTabsSnapshot = tabManager.tabs.toList()
        hits = withContext(Dispatchers.IO) {
            searchDesktopWorkspace(rootDir, openTabsSnapshot, query)
        }
    }

    val onLink: (String) -> Unit = { uri ->
        when {
            uri.startsWith(WIKI_URI) -> {
                val target = uri.removePrefix(WIKI_URI)
                val match = resolveDesktopWikilink(target, entries)
                when {
                    target.isEmpty() -> Unit
                    rootDir == null || match == null -> showNotice(s.noteMissing(target), isError = true)
                    else -> openFile(match.path)
                }
            }
            uri.startsWith(TAG_URI) -> {
                query = "#" + uri.removePrefix(TAG_URI)
                onSidebarTabChange(SidebarTab.FILES)
                onSidebarOpenChange(true)
            }
            uri.startsWith(FOOTNOTE_URI) -> {
                val id = uri.removePrefix(FOOTNOTE_URI)
                val tab = activeTab
                val def = tab?.let { docRefsOf(it.editorState.doc).resolveFootnote(id) }
                if (tab == null || def == null) {
                    showNotice("${s.footnoteNotFound}: $id", isError = true)
                } else {
                    tab.editorState.focusBlockIndex(def.blockIndex)
                    onLaunch { listStates[tab.id]?.animateScrollToItem(def.blockIndex) }
                }
            }
            else -> openExternalUri(uri)
        }
    }
    val onLinkRef = rememberUpdatedState(onLink)
    val uriHandler = remember {
        object : UriHandler {
            override fun openUri(uri: String) = onLinkRef.value(uri)
        }
    }

    Box(Modifier.fillMaxSize().background(MdTokens.background)) {
        Column(Modifier.fillMaxSize()) {
            DesktopTopMenuBar(
                state = menuState,
                actions = { latestMenuActions.value },
                systemDark = systemDark,
                s = s,
            )
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (sidebarOpen) {
                SidebarPanel(
                    sidebarTab = sidebarTab,
                    onSelectTab = onSidebarTabChange,
                    rootDir = rootDir,
                    entries = entries,
                    favorites = favorites,
                    favoritePaths = favoritePaths,
                    onToggleFavorite = onToggleFavorite,
                    query = query,
                    onQueryChange = { query = it },
                    hits = hits,
                    activeTab = activeTab,
                    onPickFolder = ::triggerOpenFolder,
                    onOpenPath = ::openFile,
                    onSelectOpenTab = { tabId -> tabManager.select(tabId) },
                    onCreateNoteIn = { parentDir ->
                        dialogError = null
                        treeDialog = TreeDialogState.NewNote(parentDir)
                    },
                    onCreateFolderInRoot = {
                        val dir = rootDir ?: return@SidebarPanel
                        dialogError = null
                        treeDialog = TreeDialogState.NewFolder(dir)
                    },
                    onDailyNote = ::triggerDailyNote,
                    onOpenTemplates = ::triggerOpenTemplates,
                    onRenameEntry = { entry ->
                        dialogError = null
                        treeDialog = TreeDialogState.Rename(entry)
                    },
                    onDeleteEntry = { entry ->
                        dialogError = null
                        treeDialog = TreeDialogState.Delete(entry)
                    },
                    onSelectOutlineEntry = { entry ->
                        activeTab?.let { tab ->
                            tab.editorState.focusBlockIndex(entry.blockIndex)
                            onLaunch { listStates[tab.id]?.animateScrollToItem(entry.blockIndex) }
                        }
                    },
                    outlineListState = activeTab?.let { listStates[it.id] },
                    collapsedOutline = activeTab?.let { collapsedOutline[it.id] }.orEmpty(),
                    onToggleOutlineCollapse = { index ->
                        activeTab?.let { tab ->
                            val current = collapsedOutline[tab.id].orEmpty()
                            collapsedOutline[tab.id] = if (index in current) current - index else current + index
                        }
                    },
                )
                Box(Modifier.fillMaxHeight().width(1.dp).background(MdTokens.tableBorder))
            }

            Column(Modifier.weight(1f).fillMaxHeight()) {
                if (showFindBar && activeTab != null) {
                    DesktopNoteFindBar(
                        findQuery = findQuery,
                        replaceQuery = replaceQuery,
                        caseSensitive = caseSensitive,
                        wholeWord = wholeWord,
                        regex = findRegex,
                        regexError = invalidRegex,
                        matchIndex = matchCursor,
                        matchCount = docMatches.size,
                        onFindChange = {
                            findQuery = it
                            matchCursor = 0
                        },
                        onReplaceChange = { replaceQuery = it },
                        onToggleCaseSensitive = {
                            caseSensitive = !caseSensitive
                            matchCursor = 0
                        },
                        onToggleWholeWord = {
                            wholeWord = !wholeWord
                            matchCursor = 0
                        },
                        onToggleRegex = {
                            findRegex = !findRegex
                            matchCursor = 0
                        },
                        onPrev = { jumpToMatch(matchCursor - 1) },
                        onNext = { jumpToMatch(matchCursor + 1) },
                        onEnter = { backwards ->
                            jumpToMatch(matchCursor + if (backwards) -1 else 1, focusEditor = false)
                        },
                        onReplaceCurrent = {
                            val match = docMatches.getOrNull(matchCursor)
                            if (match != null && activeTab.editorState.replaceMatch(match, replaceQuery)) {
                                showNotice(s.replacedCount(1), isError = false)
                            }
                        },
                        focusNonce = findFocusNonce,
                        focusReplace = findFocusReplace,
                        onReplaceAll = {
                            if (invalidRegex) {
                                showNotice(s.invalidRegex, isError = true)
                            } else {
                                val replaced = activeTab.editorState.replaceAll(
                                    query = findQuery,
                                    replacement = replaceQuery,
                                    caseSensitive = caseSensitive,
                                    wholeWord = wholeWord,
                                    regex = findRegex,
                                )
                                showNotice(s.replacedCount(replaced), isError = false)
                            }
                        },
                        onClose = { showFindBar = false },
                    )
                    HorizontalDivider(color = MdTokens.tableBorder)
                }

                val inConflict = activeTab?.externalConflict == true
                LaunchedEffect(inConflict) {
                    // O banner substitui o "recarregado" antigo do rodapé.
                    if (inConflict && notice == s.externalReloaded) showNotice(null)
                }
                if (inConflict && activeTab != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(MdTokens.fenceBackground)
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = s.externalChangeMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            if (reloadFromDisk(activeTab)) showNotice(null) else showNotice(s.saveError, isError = true)
                        }) { Text(s.reload) }
                        TextButton(onClick = { saveTabNow(activeTab, overwrite = true) }) { Text(s.overwrite) }
                    }
                    HorizontalDivider(color = MdTokens.tableBorder)
                }

                if (tabManager.tabs.size > 1) {
                    TabStrip(
                        tabs = tabManager.tabs,
                        activeTabId = activeTab?.id,
                        onSelect = { tabManager.select(it) },
                        onClose = ::closeTab,
                    )
                    HorizontalDivider(color = MdTokens.tableBorder)
                }

                val autocompleteNotes = remember(entries, tabManager.tabs.map { it.id to it.title }) {
                    (entries.asSequence()
                        .filter { !it.isDir }
                        .map { it.name.substringBeforeLast('.') } +
                        tabManager.tabs.asSequence()
                            .map { tab ->
                                val t = tab.title
                                if (isMarkdownName(t)) t.substringBeforeLast('.') else t
                            })
                        .filter { it.isNotBlank() }
                        .distinct()
                        .toList()
                }
                val autocompleteTags = remember(tabSearchSignature) {
                    tabManager.tabs.asSequence()
                        .flatMap { tab -> tagsOf(docIndex(tab.editorState.text())).asSequence() }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .sorted()
                        .toList()
                }
                if (activeTab != null) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                            key(activeTab.id) {
                                val listState = remember(activeTab.id) {
                                    listStates.getOrPut(activeTab.id) { LazyListState() }
                                }
                                LaunchedEffect(activeTab.id, activeTab.file) {
                                    val path = activeTab.file?.toAbsolutePath()?.normalize()?.toString()
                                        ?: return@LaunchedEffect
                                    if (!restoredScrollTabs.add(activeTab.id)) return@LaunchedEffect
                                    val hash = contentFingerprint(activeTab.editorState.text())
                                    val saved = scrollStore.restore(path, hash) ?: return@LaunchedEffect
                                    if (saved.blockIndex in activeTab.editorState.doc.blocks.indices) {
                                        listState.scrollToItem(saved.blockIndex, saved.scrollOffsetPx)
                                    }
                                }
                                EditorScreen(
                                    state = activeTab.editorState,
                                    modifier = Modifier.fillMaxSize(),
                                    listState = listState,
                                    onCopyCode = { code -> if (copyToClipboard(code)) showNotice(s.copied) },
                                    autocompleteNotes = autocompleteNotes,
                                    autocompleteTags = autocompleteTags,
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                HorizontalDivider(color = MdTokens.tableBorder)
                DesktopFooterBar(
                    sidebarOpen = sidebarOpen,
                    outlineOpen = sidebarOpen && sidebarTab == SidebarTab.OUTLINE,
                    activeTab = activeTab,
                    notice = notice,
                    noticeIsError = noticeIsError,
                    onToggleSidebar = { onSidebarOpenChange(!sidebarOpen) },
                    onToggleOutline = { toggleSidebarTab(SidebarTab.OUTLINE) },
                    onToggleSource = { activeTab?.editorState?.toggleSourceMode() },
                    onToggleFocus = { activeTab?.editorState?.toggleFocusMode() },
                    onToggleTypewriter = { activeTab?.editorState?.toggleTypewriterMode() },
                    onToggleRead = { activeTab?.editorState?.toggleReadMode() },
                    onToggleLineEnding = ::toggleLineEnding,
                    onShowWordCount = {
                        if (activeTab != null) showWordCountModal = true
                    },
                )
            }
            }
        }
        if (showQuickOpen) {
            QuickOpenModal(
                query = quickOpenQuery,
                onQueryChange = { quickOpenQuery = it },
                entries = entries,
                openTabs = tabManager.tabs,
                onSelect = { item ->
                    when {
                        item.path != null -> openFile(item.path)
                        item.tabId != null -> {
                            tabManager.select(item.tabId)
                            showNotice(null)
                        }
                    }
                    showQuickOpen = false
                },
                onDismiss = { showQuickOpen = false },
                onPickFolder = if (rootDir == null) {
                    {
                        showQuickOpen = false
                        triggerOpenFolder()
                    }
                } else {
                    null
                },
            )
        }
        pendingCloseId?.let { id ->
            val tab = tabManager.tabs.firstOrNull { it.id == id } ?: return@let
            ConfirmModal(
                title = s.unsavedNoteTitle,
                message = s.unsavedNoteMessage,
                actions = listOf(
                    s.discard to {
                        pendingCloseId = null
                        discardAndCloseTab(id)
                    },
                    s.save to {
                        pendingCloseId = null
                        onLaunch { if (saveTabWithDialog(tab)) discardAndCloseTab(id) }
                    },
                ),
                onDismiss = { pendingCloseId = null },
            )
        }
        if (showNeedFolder) {
            ConfirmModal(
                title = s.openFolder,
                message = s.needFolderHint,
                actions = listOf(
                    s.chooseFolder to {
                        showNeedFolder = false
                        triggerOpenFolder()
                    },
                ),
                onDismiss = { showNeedFolder = false },
            )
        }
        if (showTemplatesModal) {
            TemplatesModal(
                templates = templatesList,
                onSelect = { templatePath, title -> createNoteFromTemplate(templatePath, title) },
                onDismiss = { showTemplatesModal = false },
            )
        }
        if (showWordCountModal && activeTab != null) {
            val stats = remember(activeTab.id, activeTab.editorState.doc) {
                docStatsOf(activeTab.editorState.doc)
            }
            val selectionStats = remember(
                activeTab.id,
                activeTab.editorState.editValue.selection,
                activeTab.editorState.editValue.text,
            ) {
                activeTab.editorState.selectedText().takeIf { it.isNotEmpty() }?.let(::selectionStatsOf)
            }
            WordCountModal(
                stats = stats,
                selectionStats = selectionStats,
                onDismiss = { showWordCountModal = false },
            )
        }
        if (showPreferencesModal) {
            PreferencesModal(
                prefs = prefs,
                onPrefsChange = onPrefsChange,
                insertFinalNewline = insertFinalNewline,
                onInsertFinalNewlineChange = onInsertFinalNewlineChange,
                onDismiss = { showPreferencesModal = false },
            )
        }
        if (showAboutModal) {
            AboutModal(
                onDismiss = { showAboutModal = false },
                onCheckUpdates = onCheckUpdates?.let { check -> { showAboutModal = false; check() } },
            )
        }
        treeDialog?.let { dialog ->
            TreeCrudModal(
                dialog = dialog,
                errorMessage = dialogError,
                busy = dialogBusy,
                onDismiss = {
                    if (!dialogBusy) {
                        treeDialog = null
                        dialogError = null
                    }
                },
                onConfirm = { inputName ->
                    if (dialogBusy) return@TreeCrudModal
                    dialogBusy = true
                    dialogError = null
                    onLaunch {
                        try {
                            when (dialog) {
                                is TreeDialogState.NewNote -> {
                                    val created = withContext(Dispatchers.IO) {
                                        createDesktopMarkdownFile(dialog.parentDir, inputName)
                                    }
                                    if (created != null) {
                                        refreshNonce++
                                        treeDialog = null
                                        openFile(created)
                                    } else {
                                        dialogError = s.saveError
                                    }
                                }
                                is TreeDialogState.NewFolder -> {
                                    val created = withContext(Dispatchers.IO) {
                                        createDesktopFolder(dialog.parentDir, inputName)
                                    }
                                    if (created != null) {
                                        refreshNonce++
                                        treeDialog = null
                                        showNotice("${s.newFolder}: ${created.fileName}")
                                    } else {
                                        dialogError = s.saveError
                                    }
                                }
                                is TreeDialogState.Rename -> {
                                    val renamed = withContext(Dispatchers.IO) {
                                        renameDesktopEntry(dialog.entry.path, inputName)
                                    }
                                    if (renamed != null) {
                                        val normOld = dialog.entry.path.toAbsolutePath().normalize()
                                        val normNew = renamed.toAbsolutePath().normalize()
                                        val updatedFavs = favorites.map { raw ->
                                            val favPath = runCatching { Path.of(raw).toAbsolutePath().normalize() }.getOrNull()
                                            when {
                                                favPath == null -> raw
                                                favPath == normOld -> normNew.toString()
                                                favPath.startsWith(normOld) ->
                                                    normNew.resolve(normOld.relativize(favPath)).normalize().toString()
                                                else -> raw
                                            }
                                        }.toCollection(LinkedHashSet())
                                        if (updatedFavs != favorites) onFavoritesChange(updatedFavs)
                                        tabManager.updateRenamedPath(dialog.entry.path, renamed)
                                        refreshNonce++
                                        treeDialog = null
                                        showNotice(null)
                                        withContext(Dispatchers.IO) { onPersistSession() }
                                    } else {
                                        dialogError = s.renameFailed(dialog.entry.name)
                                    }
                                }
                                is TreeDialogState.Delete -> {
                                    val deleted = withContext(Dispatchers.IO) {
                                        deleteDesktopEntry(dialog.entry.path)
                                    }
                                    if (deleted) {
                                        val normRemoved = dialog.entry.path.toAbsolutePath().normalize()
                                        val updatedFavs = favorites.filterNotTo(LinkedHashSet()) { raw ->
                                            val favPath = runCatching { Path.of(raw).toAbsolutePath().normalize() }.getOrNull()
                                            favPath != null && (favPath == normRemoved || favPath.startsWith(normRemoved))
                                        }
                                        if (updatedFavs != favorites) onFavoritesChange(updatedFavs)
                                        tabManager.closeRemovedPath(dialog.entry.path, defaultEmptyTitle = s.untitled)
                                        val remainingIds = tabManager.tabs.map { it.id }.toSet()
                                        listStates.keys.retainAll(remainingIds)
                                        restoredScrollTabs.retainAll(remainingIds)
                                        refreshNonce++
                                        treeDialog = null
                                        showNotice("${s.delete}: ${dialog.entry.name}")
                                        withContext(Dispatchers.IO) { onPersistSession() }
                                    } else {
                                        dialogError = s.saveError
                                    }
                                }
                            }
                        } finally {
                            dialogBusy = false
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun SidebarPanel(
    sidebarTab: SidebarTab,
    onSelectTab: (SidebarTab) -> Unit,
    rootDir: Path?,
    entries: List<DesktopDocEntry>,
    favorites: Set<String>,
    favoritePaths: List<Path>,
    onToggleFavorite: (String) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    hits: List<DesktopSearchHit>,
    activeTab: DesktopTab?,
    onPickFolder: () -> Unit,
    onOpenPath: (Path) -> Unit,
    onSelectOpenTab: (Long) -> Unit,
    onCreateNoteIn: (Path) -> Unit,
    onCreateFolderInRoot: () -> Unit,
    onDailyNote: () -> Unit,
    onOpenTemplates: () -> Unit,
    onRenameEntry: (DesktopDocEntry) -> Unit,
    onDeleteEntry: (DesktopDocEntry) -> Unit,
    onSelectOutlineEntry: (OutlineEntry) -> Unit,
    outlineListState: LazyListState?,
    collapsedOutline: Set<Int>,
    onToggleOutlineCollapse: (Int) -> Unit,
) {
    val s = LocalJotStrings.current
    Column(
        Modifier
            .width(270.dp)
            .fillMaxHeight()
            .background(MdTokens.sidebarBackground),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SidebarTabChip(
                label = s.files,
                selected = sidebarTab == SidebarTab.FILES,
                onClick = { onSelectTab(SidebarTab.FILES) },
                modifier = Modifier.weight(1f),
            )
            SidebarTabChip(
                label = s.outline,
                selected = sidebarTab == SidebarTab.OUTLINE,
                onClick = { onSelectTab(SidebarTab.OUTLINE) },
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(color = MdTokens.tableBorder.copy(alpha = 0.6f))

        if (sidebarTab == SidebarTab.FILES) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = rootDir?.fileName?.toString() ?: s.folder,
                    style = MaterialTheme.typography.titleSmall,
                    color = MdTokens.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                TextButton(onClick = onPickFolder) {
                    Text(if (rootDir == null) s.chooseFolder else s.changeFolder)
                }
            }

            if (rootDir != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SidebarActionChip(
                        label = s.addNote,
                        onClick = { onCreateNoteIn(rootDir) },
                        modifier = Modifier.weight(1f),
                    )
                    SidebarActionChip(
                        label = s.addFolder,
                        onClick = onCreateFolderInRoot,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SidebarActionChip(
                        label = s.dailyNote,
                        onClick = onDailyNote,
                        modifier = Modifier.weight(1f),
                    )
                    SidebarActionChip(
                        label = s.templates,
                        onClick = onOpenTemplates,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (rootDir != null || query.isNotBlank()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(s.find) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            HorizontalDivider(color = MdTokens.tableBorder)

            val activeNorm = activeTab?.file?.toAbsolutePath()?.normalize()
            if (query.isNotBlank()) {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(hits, key = { hit -> hit.tabId?.let { "tab:$it" } ?: hit.path.toString() }) { hit ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (hit.tabId != null) onSelectOpenTab(hit.tabId) else onOpenPath(hit.path)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = hit.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MdTokens.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (hit.snippet.isNotEmpty()) {
                                Text(
                                    text = buildAnnotatedString {
                                        append(hit.snippet)
                                        for (m in hit.marks) {
                                            addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.first, m.last + 1)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MdTokens.muted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (hits.isEmpty()) {
                    Text(
                        text = s.nothingFound,
                        style = MaterialTheme.typography.bodySmall,
                        color = MdTokens.muted,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else if (rootDir == null && favoritePaths.isEmpty()) {
                Text(
                    text = s.openFolderHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MdTokens.muted,
                    modifier = Modifier.padding(14.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    if (favoritePaths.isNotEmpty()) {
                        item(key = "__favorites_header__") {
                            Text(
                                text = s.favorites,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MdTokens.muted,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        items(favoritePaths, key = { "fav:${it.toAbsolutePath().normalize()}" }) { favPath ->
                            val normFav = favPath.toAbsolutePath().normalize()
                            val favKey = normFav.toString()
                            val isOpenFile = activeNorm == normFav
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .background(if (isOpenFile) MdTokens.activeItemBackground else Color.Transparent)
                                    .clickable { onOpenPath(normFav) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .width(3.dp)
                                        .fillMaxHeight()
                                        .background(if (isOpenFile) MdTokens.activeItemBorder else Color.Transparent),
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 9.dp, top = 4.dp, end = 6.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = normFav.fileName?.toString() ?: favKey,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MdTokens.text,
                                        fontWeight = if (isOpenFile) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(vertical = 3.dp),
                                    )
                                    TreeEntryAction(label = "★", onClick = { onToggleFavorite(favKey) })
                                }
                            }
                        }
                        item(key = "__favorites_divider__") {
                            HorizontalDivider(color = MdTokens.tableBorder)
                        }
                    }

                    if (rootDir == null) {
                        item(key = "__open_folder_hint__") {
                            Text(
                                text = s.openFolderHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MdTokens.muted,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    } else if (entries.isEmpty()) {
                        item(key = "__no_files__") {
                            Text(
                                text = s.noFiles,
                                style = MaterialTheme.typography.bodySmall,
                                color = MdTokens.muted,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    } else {
                        items(entries, key = { it.path.toString() }) { entry ->
                            val normEntry = entry.path.toAbsolutePath().normalize()
                            val favKey = normEntry.toString()
                            val isOpenFile = !entry.isDir && activeNorm == normEntry
                            val isFavorite = !entry.isDir && favKey in favorites
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .background(if (isOpenFile) MdTokens.activeItemBackground else Color.Transparent)
                                    .clickable(enabled = !entry.isDir) { onOpenPath(entry.path) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .width(3.dp)
                                        .fillMaxHeight()
                                        .background(if (isOpenFile) MdTokens.activeItemBorder else Color.Transparent),
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(
                                            start = (9 + minOf(entry.depth, 6) * 12).dp,
                                            top = 4.dp,
                                            end = 6.dp,
                                            bottom = 4.dp,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (entry.isDir) "${entry.name}/" else entry.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (entry.isDir) MdTokens.muted else MdTokens.text,
                                        fontWeight = when {
                                            isOpenFile -> FontWeight.SemiBold
                                            entry.isDir -> FontWeight.Medium
                                            else -> FontWeight.Normal
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(vertical = 3.dp),
                                    )
                                    if (entry.isDir) {
                                        TreeEntryAction(label = "+", onClick = { onCreateNoteIn(entry.path) })
                                    } else {
                                        TreeEntryAction(
                                            label = if (isFavorite) "★" else "☆",
                                            onClick = { onToggleFavorite(favKey) },
                                        )
                                    }
                                    TreeEntryAction(label = "✎", onClick = { onRenameEntry(entry) })
                                    TreeEntryAction(label = "×", onClick = { onDeleteEntry(entry) })
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val outline = remember(activeTab?.id, activeTab?.editorState?.doc) {
                activeTab?.let { outlineOf(it.editorState.doc) }.orEmpty()
            }
            if (outline.isEmpty()) {
                Text(
                    text = s.noHeadings,
                    style = MaterialTheme.typography.bodySmall,
                    color = MdTokens.muted,
                    modifier = Modifier.padding(14.dp),
                )
            } else {
                // "Highlight Current Header": bloco focado; sem foco, o primeiro visível na rolagem.
                val editor = activeTab?.editorState
                val focusedIndex = editor?.doc?.blocks?.indexOfFirst { it.id == editor.focusedId } ?: -1
                val blockIndex = if (focusedIndex >= 0) focusedIndex else outlineListState?.firstVisibleItemIndex ?: 0
                val currentIndex = currentOutlineEntry(outline, blockIndex)
                val visible = remember(outline, collapsedOutline) { visibleOutlineEntries(outline, collapsedOutline) }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    items(visible, key = { "${outline[it].blockId.v}:${outline[it].blockIndex}" }) { index ->
                        val entry = outline[index]
                        val isCurrent = index == currentIndex
                        val hasChildren = outlineHasChildren(outline, index)
                        val indent = (14 + (entry.level - 1).coerceAtLeast(0) * 12).dp
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isCurrent) MdTokens.text.copy(alpha = 0.05f) else Color.Transparent)
                                .clickable { onSelectOutlineEntry(entry) }
                                .padding(
                                    start = if (hasChildren) (indent - 10.dp).coerceAtLeast(4.dp) else indent,
                                    top = 4.dp,
                                    end = 12.dp,
                                    bottom = 4.dp,
                                ),
                            verticalAlignment = Alignment.Top,
                        ) {
                            if (hasChildren) {
                                TreeEntryAction(
                                    label = if (index in collapsedOutline) "▸" else "▾",
                                    onClick = { onToggleOutlineCollapse(index) },
                                )
                            }
                            Text(
                                text = entry.title,
                                style = TextStyle(
                                    fontFamily = MdTokens.bodyFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isCurrent) MdTokens.text else MdTokens.text.copy(alpha = 0.85f),
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarActionChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = MdTokens.background,
        border = BorderStroke(1.dp, MdTokens.tableBorder),
    ) {
        Box(
            modifier = Modifier.padding(vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MdTokens.text,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TreeEntryAction(
    label: String,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MdTokens.muted,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 2.dp),
    )
}

@Composable
private fun SidebarTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontFamily = MdTokens.bodyFontFamily,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MdTokens.text else MdTokens.muted,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(2.dp)
                .background(if (selected) MdTokens.text else Color.Transparent),
        )
    }
}

@Composable
private fun DesktopNoteFindBar(
    findQuery: String,
    replaceQuery: String,
    caseSensitive: Boolean,
    wholeWord: Boolean,
    regex: Boolean,
    regexError: Boolean,
    matchIndex: Int,
    matchCount: Int,
    onFindChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onToggleCaseSensitive: () -> Unit,
    onToggleWholeWord: () -> Unit,
    onToggleRegex: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onEnter: (backwards: Boolean) -> Unit,
    onReplaceCurrent: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
    focusNonce: Int,
    focusReplace: Boolean,
) {
    val s = LocalJotStrings.current
    val findFocus = remember { FocusRequester() }
    val replaceFocus = remember { FocusRequester() }
    // Ctrl+F foca a busca; Ctrl+H, o campo Substituir.
    LaunchedEffect(focusNonce) {
        if (focusNonce > 0) runCatching { (if (focusReplace) replaceFocus else findFocus).requestFocus() }
    }
    val counter = if (matchCount == 0) "0/0" else "${matchIndex.coerceIn(0, matchCount - 1) + 1}/$matchCount"
    Column(
        Modifier
            .fillMaxWidth()
            .background(MdTokens.fenceBackground)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = findQuery,
                onValueChange = onFindChange,
                placeholder = { Text(s.findInNote) },
                isError = regexError,
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(findFocus)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            (event.key == Key.Enter || event.key == Key.NumPadEnter)
                        ) {
                            onEnter(event.isShiftPressed)
                            true
                        } else {
                            false
                        }
                    },
            )
            WithTooltip(s.matchCase) {
                DesktopFindOptionChip(label = "Aa", active = caseSensitive, onClick = onToggleCaseSensitive)
            }
            WithTooltip(s.wholeWord) {
                DesktopFindOptionChip(label = "[ab]", active = wholeWord, onClick = onToggleWholeWord)
            }
            WithTooltip(s.useRegex) {
                DesktopFindOptionChip(label = ".*", active = regex, onClick = onToggleRegex)
            }
            if (regexError) {
                Text(s.invalidRegex, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            } else {
                Text(counter, style = MaterialTheme.typography.bodySmall, color = MdTokens.muted)
            }
            WithTooltip(s.findPrevious) {
                TextButton(onClick = onPrev, enabled = matchCount > 0) { Text("↑") }
            }
            WithTooltip(s.findNext) {
                TextButton(onClick = onNext, enabled = matchCount > 0) { Text("↓") }
            }
            TextButton(onClick = onClose, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("×") }
        }
        if (focusReplace) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = replaceQuery,
                    onValueChange = onReplaceChange,
                    placeholder = { Text(s.replaceWith) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).focusRequester(replaceFocus),
                )
                TextButton(onClick = onReplaceCurrent, enabled = matchCount > 0) { Text(s.replace) }
                TextButton(onClick = onReplaceAll, enabled = findQuery.isNotEmpty() && !regexError) { Text(s.replaceAll) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WithTooltip(text: String, content: @Composable () -> Unit) {
    TooltipArea(
        tooltip = {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MdTokens.fenceBackground,
                border = BorderStroke(1.dp, MdTokens.tableBorder),
                shadowElevation = 4.dp,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MdTokens.text,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        },
        content = content,
    )
}

/** Diálogo de confirmação no estilo dos demais; "Cancelar" e o clique fora chamam [onDismiss]. */
@Composable
private fun ConfirmModal(
    title: String,
    message: String,
    actions: List<Pair<String, () -> Unit>>,
    onDismiss: () -> Unit,
) {
    val s = LocalJotStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .width(420.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(8.dp),
            color = MdTokens.fenceBackground,
            border = BorderStroke(1.dp, MdTokens.tableBorder),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MdTokens.text)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MdTokens.text)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(s.cancel) }
                    for ((label, onClick) in actions) {
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = onClick) { Text(label) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TreeCrudModal(
    dialog: TreeDialogState,
    errorMessage: String?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val s = LocalJotStrings.current
    val initialText = when (dialog) {
        is TreeDialogState.Rename -> dialog.entry.name
        else -> ""
    }
    var inputText by remember(dialog) { mutableStateOf(initialText) }
    val focusRequester = remember { FocusRequester() }
    val isDelete = dialog is TreeDialogState.Delete

    LaunchedEffect(dialog) {
        if (!isDelete) focusRequester.requestFocus()
    }

    val title = when (dialog) {
        is TreeDialogState.NewNote -> s.newNote
        is TreeDialogState.NewFolder -> s.newFolder
        is TreeDialogState.Rename -> if (dialog.entry.isDir) s.renameFolder else s.renameNote
        is TreeDialogState.Delete -> s.deleteTitle(dialog.entry.name)
    }
    val placeholder = when (dialog) {
        is TreeDialogState.NewNote -> "${s.newNote} (.md)"
        is TreeDialogState.NewFolder -> s.newFolder
        is TreeDialogState.Rename -> s.rename
        is TreeDialogState.Delete -> ""
    }
    val confirmLabel = when (dialog) {
        is TreeDialogState.NewNote, is TreeDialogState.NewFolder -> s.create
        is TreeDialogState.Rename -> s.rename
        is TreeDialogState.Delete -> s.delete
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .width(380.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                },
            shape = RoundedCornerShape(8.dp),
            color = MdTokens.fenceBackground,
            border = BorderStroke(1.dp, MdTokens.tableBorder),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MdTokens.text,
                )
                if (dialog is TreeDialogState.NewNote) {
                    Text(
                        text = "${s.folder}: ${dialog.parentDir.fileName ?: dialog.parentDir}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MdTokens.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (dialog is TreeDialogState.Delete) {
                    Text(
                        text = if (dialog.entry.isDir) s.deleteFolderConfirm else s.deleteFileConfirm,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MdTokens.text,
                    )
                } else {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(placeholder) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onPreviewKeyEvent { event ->
                                when {
                                    event.type == KeyEventType.KeyDown &&
                                        (event.key == Key.Enter || event.key == Key.NumPadEnter) -> {
                                        onConfirm(inputText)
                                        true
                                    }
                                    event.type == KeyEventType.KeyDown && event.key == Key.Escape -> {
                                        onDismiss()
                                        true
                                    }
                                    else -> false
                                }
                            },
                    )
                }
                if (!errorMessage.isNullOrEmpty()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss, enabled = !busy) {
                        Text(s.cancel)
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { onConfirm(inputText) }, enabled = !busy) {
                        Text(
                            text = confirmLabel,
                            color = if (isDelete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopFindOptionChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(4.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (active) MdTokens.background else Color.Transparent,
        border = if (active) BorderStroke(1.dp, MdTokens.link) else BorderStroke(1.dp, MdTokens.tableBorder),
    ) {
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 34.dp, minHeight = 36.dp).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = if (active) MdTokens.link else MdTokens.muted,
            )
        }
    }
}

@Composable
private fun DesktopFooterBar(
    sidebarOpen: Boolean,
    outlineOpen: Boolean,
    activeTab: DesktopTab?,
    notice: String?,
    noticeIsError: Boolean,
    onToggleSidebar: () -> Unit,
    onToggleOutline: () -> Unit,
    onToggleSource: () -> Unit,
    onToggleFocus: () -> Unit,
    onToggleTypewriter: () -> Unit,
    onToggleRead: () -> Unit,
    onToggleLineEnding: () -> Unit,
    onShowWordCount: () -> Unit,
) {
    val s = LocalJotStrings.current
    val onToggleLineEndingState = rememberUpdatedState(onToggleLineEnding)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .background(MdTokens.metaBackground)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FooterToggleButton(
            label = "◧",
            active = sidebarOpen,
            onClick = onToggleSidebar,
        )
        FooterToggleButton(
            label = s.outline,
            active = outlineOpen,
            onClick = onToggleOutline,
        )
        FooterToggleButton(
            label = s.source,
            active = activeTab?.editorState?.isSourceMode == true,
            onClick = onToggleSource,
        )
        FooterToggleButton(
            label = s.focus,
            active = activeTab?.editorState?.isFocusMode == true,
            onClick = onToggleFocus,
        )
        FooterToggleButton(
            label = s.typewriter,
            active = activeTab?.editorState?.isTypewriterMode == true,
            onClick = onToggleTypewriter,
        )
        // Rótulo mostra o modo de destino: "Ler" editando, "Editar" lendo.
        val reading = activeTab?.editorState?.isReadMode == true
        FooterToggleButton(
            label = if (reading) s.editMode else s.readMode,
            active = reading,
            onClick = onToggleRead,
            leadingIcon = { tint ->
                ReadModeIcon(
                    isReadMode = reading,
                    tint = tint,
                    modifier = Modifier.size(15.dp),
                )
            },
        )
        Box(
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            notice?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (noticeIsError) MaterialTheme.colorScheme.error else MdTokens.link,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (activeTab != null) {
            val (statusText, statusColor) = when {
                activeTab.saveFailed -> s.saveError to MaterialTheme.colorScheme.error
                activeTab.file == null -> s.draft to MdTokens.muted
                activeTab.isDirty -> "•" to MdTokens.muted
                else -> "✓" to MdTokens.muted
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            // Final de linha do arquivo (LF/CRLF); clicar converte para o outro.
            val lineEnding = remember(activeTab.id, activeTab.editorState.doc) {
                detectLineEnding(activeTab.editorState.text())
            }
            Text(
                text = lineEnding.label,
                style = MaterialTheme.typography.labelSmall,
                color = MdTokens.muted,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .pointerInput(Unit) { detectTapGestures(onTap = { onToggleLineEndingState.value() }) }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            val stats = remember(activeTab.id, activeTab.editorState.doc) {
                docStatsOf(activeTab.editorState.doc)
            }
            Text(
                text = s.wordCountSummary(stats.words, stats.chars, stats.readingTimeMinutes),
                style = MaterialTheme.typography.labelSmall,
                color = MdTokens.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onShowWordCount)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

/** Popover/diálogo de contagem de palavras no estilo Typora (Minutos, Linhas, Palavras, Caracteres). */
@Composable
private fun WordCountModal(
    stats: io.github.walterfr.jotmd.core.DocStats,
    selectionStats: SelectionStats?,
    onDismiss: () -> Unit,
) {
    val s = LocalJotStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.20f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Surface(
            modifier = Modifier
                .padding(end = 16.dp, bottom = 38.dp)
                .width(260.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(8.dp),
            color = MdTokens.fenceBackground,
            border = BorderStroke(1.dp, MdTokens.tableBorder),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = s.wordCount,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MdTokens.text,
                )
                HorizontalDivider(color = MdTokens.tableBorder)
                WordCountRow(label = s.minutes, value = stats.readingTimeMinutes.toString())
                WordCountRow(label = s.lines, value = stats.lines.toString())
                WordCountRow(label = s.words, value = stats.words.toString())
                WordCountRow(label = s.characters, value = stats.chars.toString())
                if (selectionStats != null) {
                    HorizontalDivider(color = MdTokens.tableBorder)
                    Text(
                        text = s.inSelection,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MdTokens.text,
                    )
                    WordCountRow(label = s.words, value = selectionStats.words.toString())
                    WordCountRow(label = s.characters, value = selectionStats.chars.toString())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(s.close) }
                }
            }
        }
    }
}

@Composable
private fun WordCountRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MdTokens.muted)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MdTokens.text,
        )
    }
}

private fun paletteForPreset(preset: MdThemePreset): MdPalette = when (preset) {
    MdThemePreset.GITHUB -> LightMdPalette
    MdThemePreset.NEWSPRINT -> NewsprintMdPalette
    MdThemePreset.PIXYLL -> PixyllMdPalette
    MdThemePreset.WHITEY -> WhiteyMdPalette
    MdThemePreset.NIGHT -> DarkMdPalette
}

/** Modal Sobre com links de apoio, payload Pix e assinatura local. */
@Composable
private fun AboutModal(onDismiss: () -> Unit, onCheckUpdates: (() -> Unit)?) {
    val s = LocalJotStrings.current
    var pixCopied by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .width(460.dp)
                .heightIn(max = 580.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(8.dp),
            color = MdTokens.fenceBackground,
            border = BorderStroke(1.dp, MdTokens.tableBorder),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "JotMD",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MdTokens.text,
                        )
                        Text(
                            text = JotAboutInfo.MADE_IN_FORTALEZA,
                            style = MaterialTheme.typography.bodySmall,
                            color = MdTokens.muted,
                        )
                    }
                    TextButton(onClick = onDismiss) { Text(s.close) }
                }
                HorizontalDivider(color = MdTokens.tableBorder)
                Text(
                    text = s.aboutDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MdTokens.text,
                )
                if (onCheckUpdates != null) {
                    TextButton(onClick = onCheckUpdates) { Text(s.checkForUpdates) }
                }
                HorizontalDivider(color = MdTokens.tableBorder)
                Text(
                    text = s.supportProject,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MdTokens.link,
                )
                Text(
                    text = s.supportPrompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MdTokens.text,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for ((label, url) in listOf(
                        "GitHub Sponsors" to JotAboutInfo.GITHUB_SPONSORS_URL,
                        "Ko-fi" to JotAboutInfo.KOFI_URL,
                        "Buy Me a Coffee" to JotAboutInfo.BUY_ME_A_COFFEE_URL,
                        s.sourceCode to JotAboutInfo.REPO_URL,
                    )) {
                        TextButton(onClick = { openExternalUri(url) }) { Text(label) }
                    }
                }
                HorizontalDivider(color = MdTokens.tableBorder)
                Text(
                    text = s.pixLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MdTokens.text,
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MdTokens.background,
                    border = BorderStroke(1.dp, MdTokens.tableBorder),
                ) {
                    Text(
                        text = JotAboutInfo.PIX_PAYLOAD,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        ),
                        color = MdTokens.muted,
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = JotAboutInfo.LICENSE_LABEL,
                        style = MaterialTheme.typography.bodySmall,
                        color = MdTokens.muted,
                    )
                    TextButton(
                        onClick = {
                            runCatching {
                                Toolkit.getDefaultToolkit().systemClipboard
                                    .setContents(StringSelection(JotAboutInfo.PIX_PAYLOAD), null)
                            }
                            pixCopied = true
                        },
                    ) {
                        Text(if (pixCopied) s.pixCopied else s.copyPix)
                    }
                }
            }
        }
    }
}

/** Modal de Preferências (Aparência, Editor e Geral) inspirado no Typora. */
@Composable
private fun PreferencesModal(
    prefs: EditorPrefs,
    onPrefsChange: (EditorPrefs) -> Unit,
    insertFinalNewline: Boolean,
    onInsertFinalNewlineChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalJotStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .width(500.dp)
                .heightIn(max = 620.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(8.dp),
            color = MdTokens.fenceBackground,
            border = BorderStroke(1.dp, MdTokens.tableBorder),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = s.preferences,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MdTokens.text,
                    )
                    TextButton(onClick = onDismiss) { Text(s.close) }
                }
                HorizontalDivider(color = MdTokens.tableBorder)

                // Seção 1: Aparência
                Text(
                    text = s.appearance,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MdTokens.link,
                )
                Text(text = s.theme, style = MaterialTheme.typography.bodySmall, color = MdTokens.muted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (preset in MdThemePreset.entries) {
                        val p = paletteForPreset(preset)
                        val selected = prefs.themePreset == preset
                        Surface(
                            onClick = { onPrefsChange(prefs.copy(themePreset = preset)) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(6.dp),
                            color = p.background,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MdTokens.activeItemBorder else MdTokens.tableBorder,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(p.link),
                                )
                                Text(
                                    text = preset.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = p.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Text(text = s.bodyFont, style = MaterialTheme.typography.bodySmall, color = MdTokens.muted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (font in BodyFont.entries) {
                        val selected = prefs.bodyFont == font
                        Surface(
                            onClick = { onPrefsChange(prefs.copy(bodyFont = font)) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(6.dp),
                            color = MdTokens.background,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MdTokens.activeItemBorder else MdTokens.tableBorder,
                            ),
                        ) {
                            Text(
                                text = when (font) {
                                    BodyFont.THEME -> s.fontTheme
                                    BodyFont.SANS -> s.fontSans
                                    BodyFont.SERIF -> s.fontSerif
                                    BodyFont.MONO -> s.fontMono
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = MdTokens.text,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(s.fontSize, style = MaterialTheme.typography.bodySmall, color = MdTokens.text)
                        Text(
                            "${prefs.fontSizeSp.roundToInt()} sp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MdTokens.muted,
                        )
                    }
                    // Mesma faixa de EditorPrefs.normalized() e do zoom (Ctrl+Shift+=/-): 12..24 sp.
                    Slider(
                        value = prefs.fontSizeSp.coerceIn(12f, 24f),
                        onValueChange = { onPrefsChange(prefs.copy(fontSizeSp = it.roundToInt().toFloat())) },
                        valueRange = 12f..24f,
                        steps = 11,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(s.columnWidth, style = MaterialTheme.typography.bodySmall, color = MdTokens.text)
                        Text(
                            "${prefs.maxColumnWidthDp} dp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MdTokens.muted,
                        )
                    }
                    Slider(
                        value = prefs.maxColumnWidthDp.toFloat().coerceIn(680f, 1100f),
                        onValueChange = {
                            val snapped = ((it / 20f).roundToInt() * 20).coerceIn(680, 1100)
                            onPrefsChange(prefs.copy(maxColumnWidthDp = snapped))
                        },
                        valueRange = 680f..1100f,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(s.lineHeight, style = MaterialTheme.typography.bodySmall, color = MdTokens.text)
                        Text(
                            String.format(Locale.US, "%.1f", prefs.lineHeightMultiplier.coerceIn(1.2f, 2.2f)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MdTokens.muted,
                        )
                    }
                    Slider(
                        value = prefs.lineHeightMultiplier.coerceIn(1.2f, 2.2f),
                        onValueChange = {
                            val snapped = ((it * 10f).roundToInt() / 10f).coerceIn(1.2f, 2.2f)
                            onPrefsChange(prefs.copy(lineHeightMultiplier = snapped))
                        },
                        valueRange = 1.2f..2.2f,
                        steps = 9,
                    )
                }

                // Prévia ao vivo: onPrefsChange aplica tema/fonte/tamanho/entrelinha em MdTokens.
                Text(text = s.preview, style = MaterialTheme.typography.bodySmall, color = MdTokens.muted)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    color = MdTokens.background,
                    border = BorderStroke(1.dp, MdTokens.tableBorder),
                ) {
                    PrefsPreview(Modifier.padding(12.dp))
                }

                HorizontalDivider(color = MdTokens.tableBorder)

                // Seção 2: Editor
                Text(
                    text = s.editor,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MdTokens.link,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.autoPair, style = MaterialTheme.typography.bodyMedium, color = MdTokens.text)
                    Switch(
                        checked = prefs.autoPairEnabled,
                        onCheckedChange = { onPrefsChange(prefs.copy(autoPairEnabled = it)) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.indentSize, style = MaterialTheme.typography.bodyMedium, color = MdTokens.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (size in listOf(2, 4)) {
                            DesktopFindOptionChip(
                                label = "$size ${s.spaces}",
                                active = prefs.indentSize == size,
                                onClick = { onPrefsChange(prefs.copy(indentSize = size)) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        s.insertFinalNewline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MdTokens.text,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = insertFinalNewline, onCheckedChange = onInsertFinalNewlineChange)
                }

                HorizontalDivider(color = MdTokens.tableBorder)

                // Seção 3: Geral
                Text(
                    text = s.general,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MdTokens.link,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.language, style = MaterialTheme.typography.bodyMedium, color = MdTokens.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val langOptions = listOf(
                            AppLanguage.SYSTEM to s.system,
                            AppLanguage.PT_BR to "PT-BR",
                            AppLanguage.EN to "EN",
                        )
                        for ((lang, label) in langOptions) {
                            DesktopFindOptionChip(
                                label = label,
                                active = prefs.language == lang,
                                onClick = { onPrefsChange(prefs.copy(language = lang)) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.restoreSession, style = MaterialTheme.typography.bodyMedium, color = MdTokens.text)
                    Switch(
                        checked = prefs.restoreSession,
                        onCheckedChange = { onPrefsChange(prefs.copy(restoreSession = it)) },
                    )
                }
                if (DesktopUpdater.currentVersion != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(s.checkUpdatesOnStart, style = MaterialTheme.typography.bodyMedium, color = MdTokens.text)
                        Switch(
                            checked = prefs.checkUpdates,
                            onCheckedChange = { onPrefsChange(prefs.copy(checkUpdates = it)) },
                        )
                    }
                }
            }
        }
    }
}

/** Botão compacto de rodapé sem roubar foco do `BasicTextField` ativo (Armadilha 5). */
@Composable
private fun FooterToggleButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    leadingIcon: (@Composable (Color) -> Unit)? = null,
) {
    val currentOnClick = rememberUpdatedState(onClick)
    val shape = RoundedCornerShape(4.dp)
    val bg = if (active) MdTokens.background else Color.Transparent
    val fg = if (active) MdTokens.link else MdTokens.muted
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .then(if (active) Modifier.border(1.dp, MdTokens.tableBorder, shape) else Modifier)
            .pointerInput(Unit) { detectTapGestures(onTap = { currentOnClick.value() }) }
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (leadingIcon != null) leadingIcon(fg)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun QuickOpenModal(
    query: String,
    onQueryChange: (String) -> Unit,
    entries: List<DesktopDocEntry>,
    openTabs: List<DesktopTab>,
    onSelect: (QuickOpenItem) -> Unit,
    onDismiss: () -> Unit,
    onPickFolder: (() -> Unit)?,
) {
    val s = LocalJotStrings.current
    val focusRequester = remember { FocusRequester() }
    val items = remember(query, entries, openTabs, s.draft) {
        filterQuickOpen(query = query, entries = entries, openTabs = openTabs, draftLabel = s.draft)
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            modifier = Modifier
                .padding(top = 48.dp)
                .width(420.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(8.dp),
            color = MdTokens.fenceBackground,
            border = BorderStroke(1.dp, MdTokens.tableBorder),
            shadowElevation = 12.dp,
        ) {
            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(s.quickOpenPlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            when {
                                event.type == KeyEventType.KeyDown &&
                                    (event.key == Key.Enter || event.key == Key.NumPadEnter) -> {
                                    items.firstOrNull()?.let(onSelect)
                                    true
                                }
                                event.type == KeyEventType.KeyDown && event.key == Key.Escape -> {
                                    onDismiss()
                                    true
                                }
                                else -> false
                            }
                        },
                )
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MdTokens.tableBorder)
                if (onPickFolder != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = s.needFolderHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MdTokens.muted,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onPickFolder) { Text(s.openFolder) }
                    }
                    HorizontalDivider(color = MdTokens.tableBorder)
                }
                if (items.isEmpty()) {
                    Text(
                        text = s.quickOpenNothingFound,
                        style = MaterialTheme.typography.bodySmall,
                        color = MdTokens.muted,
                        modifier = Modifier.padding(12.dp),
                    )
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        items(items, key = { "${it.tabId ?: -1}:${it.path ?: it.title}" }) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(item) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MdTokens.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (item.subtitle.isNotEmpty() && item.subtitle != item.title) {
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MdTokens.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplatesModal(
    templates: List<Path>,
    onSelect: (Path, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalJotStrings.current
    var noteTitle by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .width(420.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(8.dp),
            color = MdTokens.fenceBackground,
            border = BorderStroke(1.dp, MdTokens.tableBorder),
            shadowElevation = 12.dp,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = s.templates,
                        style = MaterialTheme.typography.titleMedium,
                        color = MdTokens.text,
                    )
                    TextButton(onClick = onDismiss) { Text(s.close) }
                }
                OutlinedTextField(
                    value = noteTitle,
                    onValueChange = { noteTitle = it },
                    placeholder = { Text(s.newNote) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            when {
                                event.type == KeyEventType.KeyDown &&
                                    (event.key == Key.Enter || event.key == Key.NumPadEnter) -> {
                                    templates.firstOrNull()?.let { onSelect(it, noteTitle) }
                                    true
                                }
                                event.type == KeyEventType.KeyDown && event.key == Key.Escape -> {
                                    onDismiss()
                                    true
                                }
                                else -> false
                            }
                        },
                )
                HorizontalDivider(color = MdTokens.tableBorder)
                if (templates.isEmpty()) {
                    Text(
                        text = s.noTemplates,
                        style = MaterialTheme.typography.bodySmall,
                        color = MdTokens.muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        items(templates, key = { it.toString() }) { tpl ->
                            val fileName = tpl.fileName?.toString() ?: tpl.toString()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(tpl, noteTitle) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = fileName.substringBeforeLast('.'),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MdTokens.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = fileName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MdTokens.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabStrip(
    tabs: List<DesktopTab>,
    activeTabId: Long?,
    onSelect: (Long) -> Unit,
    onClose: (Long) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MdTokens.metaBackground)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (tab in tabs) {
            val isActive = tab.id == activeTabId
            val bg = if (isActive) MdTokens.background else Color.Transparent
            val label = if (tab.isDirty) "*${tab.title}" else tab.title

            Surface(
                color = bg,
                shape = RoundedCornerShape(4.dp),
                tonalElevation = if (isActive) 1.dp else 0.dp,
            ) {
                Row(
                    Modifier
                        .clickable { onSelect(tab.id) }
                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isActive) MdTokens.text else MdTokens.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "×",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MdTokens.muted,
                        modifier = Modifier
                            .clickable { onClose(tab.id) }
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

private fun openExternalUri(uri: String) {
    val allowed = uri.startsWith("https://", ignoreCase = true) ||
        uri.startsWith("http://", ignoreCase = true) ||
        uri.startsWith("mailto:", ignoreCase = true)
    if (!allowed) return
    runCatching {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(URI(uri))
        }
    }
}

private suspend fun pickDirectory(owner: Frame, initial: Path?, dialogTitleText: String): Path? =
    suspendCoroutine { cont ->
        SwingUtilities.invokeLater {
            runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
            val chooser = JFileChooser(initial?.toFile()).apply {
                dialogTitle = dialogTitleText
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                isAcceptAllFileFilterUsed = false
            }
            val result = chooser.showOpenDialog(owner)
            val selected = if (result == JFileChooser.APPROVE_OPTION) chooser.selectedFile?.toPath() else null
            cont.resume(selected)
        }
    }

private suspend fun pickImportFile(
    owner: Frame,
    initialDir: Path?,
    dialogTitleText: String,
): Path? = suspendCoroutine { cont ->
    SwingUtilities.invokeLater {
        runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
        val chooser = JFileChooser(initialDir?.toFile()).apply {
            dialogTitle = dialogTitleText
            fileSelectionMode = JFileChooser.FILES_ONLY
            fileFilter = FileNameExtensionFilter(
                "HTML, DOCX, EPUB (*.html, *.htm, *.docx, *.epub)",
                "html",
                "htm",
                "xhtml",
                "docx",
                "epub",
            )
            isAcceptAllFileFilterUsed = true
        }
        val result = chooser.showOpenDialog(owner)
        val selected = if (result == JFileChooser.APPROVE_OPTION) chooser.selectedFile?.toPath() else null
        cont.resume(selected)
    }
}

private suspend fun pickMarkdownFile(
    owner: Frame,
    mode: Int,
    initialDir: Path?,
    strings: JotStrings,
    defaultName: String? = null,
): Path? = suspendCoroutine { cont ->
    SwingUtilities.invokeLater {
        val dialog = FileDialog(
            owner,
            if (mode == FileDialog.SAVE) strings.saveAs else strings.openFile,
            mode,
        ).apply {
            directory = initialDir?.toString()
            if (mode == FileDialog.SAVE && !defaultName.isNullOrBlank()) {
                file = if (isMarkdownName(defaultName)) defaultName else "$defaultName.md"
            } else if (mode == FileDialog.LOAD) {
                file = "*.md;*.markdown"
            }
            filenameFilter = FilenameFilter { _, name -> isMarkdownName(name) }
            isVisible = true
        }
        val dir = dialog.directory
        val file = dialog.file
        val chosen = if (dir != null && file != null) {
            val raw = Path.of(dir, file)
            if (mode == FileDialog.SAVE && !isMarkdownName(raw.fileName.toString())) {
                raw.resolveSibling("${raw.fileName}.md")
            } else {
                raw
            }
        } else {
            null
        }
        cont.resume(chosen)
    }
}

private suspend fun pickExportSaveFile(
    owner: Frame,
    dialogTitle: String,
    initialDir: Path?,
    defaultTitle: String,
    extensions: List<String>,
): Path? = suspendCoroutine { cont ->
    val primaryExt = extensions.first()
    SwingUtilities.invokeLater {
        val base = defaultTitle.substringBeforeLast('.').ifBlank { "documento" }
        val dialog = FileDialog(owner, dialogTitle, FileDialog.SAVE).apply {
            directory = initialDir?.toString()
            file = "$base$primaryExt"
            filenameFilter = FilenameFilter { _, name ->
                extensions.any { name.endsWith(it, ignoreCase = true) }
            }
            isVisible = true
        }
        val dir = dialog.directory
        val file = dialog.file
        val chosen = if (dir != null && file != null) {
            val raw = Path.of(dir, file)
            val name = raw.fileName.toString()
            if (extensions.any { name.endsWith(it, ignoreCase = true) }) {
                raw
            } else {
                raw.resolveSibling("$name$primaryExt")
            }
        } else {
            null
        }
        cont.resume(chosen)
    }
}

private fun loadWindowIcon(): Painter? = runCatching {
    val bytes = DesktopTabManager::class.java.classLoader
        ?.getResourceAsStream("jotmd-icon.png")
        ?.use { it.readBytes() }
        ?: return null
    BitmapPainter(SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap())
}.getOrNull()
