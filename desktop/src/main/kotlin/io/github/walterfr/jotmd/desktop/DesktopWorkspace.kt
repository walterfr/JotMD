package io.github.walterfr.jotmd.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.walterfr.jotmd.core.DraftRepository
import io.github.walterfr.jotmd.core.DraftSnapshot
import io.github.walterfr.jotmd.core.dailyNoteFilename
import io.github.walterfr.jotmd.core.dailyNoteInitialContent
import io.github.walterfr.jotmd.core.decodeTextPreservingEncoding
import io.github.walterfr.jotmd.core.docIndex
import io.github.walterfr.jotmd.core.encodeTextPreservingCharset
import io.github.walterfr.jotmd.core.ensureFinalNewline
import io.github.walterfr.jotmd.core.importDocumentBytes
import io.github.walterfr.jotmd.core.parseFavorites
import io.github.walterfr.jotmd.core.serializeFavorites
import io.github.walterfr.jotmd.core.suggestedMarkdownTitle
import io.github.walterfr.jotmd.core.tagsOf
import io.github.walterfr.jotmd.core.writeTextAtomic
import io.github.walterfr.jotmd.editor.EditorPrefs
import io.github.walterfr.jotmd.editor.EditorState
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.image.BufferedImage
import java.awt.image.RenderedImage
import java.io.IOException
import java.io.StringWriter
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.ClosedWatchServiceException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.FileSystems
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.StandardWatchEventKinds
import java.nio.file.WatchKey
import java.nio.file.WatchService
import java.nio.file.attribute.BasicFileAttributes
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.imageio.ImageIO
import javax.swing.ImageIcon

/** Aba aberta no workspace desktop. */
class DesktopTab(
    val id: Long,
    file: Path?,
    title: String,
    val editorState: EditorState,
    lastSaved: String? = null,
    saveFailed: Boolean = false,
    draftId: String? = null,
    var charset: Charset = StandardCharsets.UTF_8,
) {
    var file: Path? by mutableStateOf(file)
    var title: String by mutableStateOf(title)
    var lastSaved: String? by mutableStateOf(lastSaved)
    var saveFailed: Boolean by mutableStateOf(saveFailed)
    var draftId: String? by mutableStateOf(draftId)

    /** Carimbo do arquivo na última leitura/gravação; detecta alteração externa. */
    var diskStamp: DiskStamp? = null

    /** O arquivo mudou por fora e há edições pendentes: nada é gravado até o usuário decidir. */
    var externalConflict: Boolean by mutableStateOf(false)

    val isDirty: Boolean
        get() = file != null && editorState.text() != lastSaved
}

/** mtime + tamanho de um arquivo. */
data class DiskStamp(val modifiedMillis: Long, val size: Long)

/** `null` quando o arquivo não existe ou não pode ser lido. */
fun diskStampOf(path: Path): DiskStamp? = runCatching {
    val attrs = Files.readAttributes(path, BasicFileAttributes::class.java)
    DiskStamp(attrs.lastModifiedTime().toMillis(), attrs.size())
}.getOrNull()

private fun writeBytesAtomic(path: Path, bytes: ByteArray) {
    val parent = path.toAbsolutePath().parent
    if (parent != null) Files.createDirectories(parent)

    val dir = parent ?: Path.of(".")
    val baseName = path.fileName?.toString() ?: "file"
    val tid = Thread.currentThread().id
    val tmp = dir.resolve(".$baseName.tmp.$tid.${System.nanoTime()}")

    try {
        Files.write(tmp, bytes)
        try {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        runCatching { Files.deleteIfExists(tmp) }
    }
}

private fun writeTabContentAtomic(path: Path, content: String, charset: Charset): Charset {
    if (charset == StandardCharsets.UTF_8) {
        writeTextAtomic(path, content)
        return StandardCharsets.UTF_8
    }
    val encoded = encodeTextPreservingCharset(content, charset)
    writeBytesAtomic(path, encoded.bytes)
    return encoded.charset
}

/**
 * `true` se o arquivo de [tab] tem conteúdo que o app não conhece. O arquivo só é lido quando o
 * carimbo muda; se o conteúdo for o mesmo (ex.: só o mtime mudou), apenas atualiza o carimbo.
 */
private fun changedOnDisk(tab: DesktopTab, path: Path, finalNewline: Boolean): Boolean {
    val known = tab.diskStamp ?: return false
    // Não é mais um arquivo comum (ex.: virou pasta): deixa a gravação falhar como erro de E/S.
    if (!Files.isRegularFile(path)) return false
    val stamp = diskStampOf(path) ?: return false
    if (stamp == known) return false
    val disk = runCatching { decodeTextPreservingEncoding(Files.readAllBytes(path)).text }.getOrNull() ?: return true
    val ours = listOfNotNull(tab.lastSaved, tab.editorState.text())
    if (ours.any { disk == it || (finalNewline && disk == ensureFinalNewline(it)) }) {
        tab.diskStamp = stamp
        return false
    }
    return true
}

/** Descarta o buffer de [tab] e relê o arquivo. */
fun reloadFromDisk(tab: DesktopTab): Boolean {
    val path = tab.file ?: return false
    val stamp = diskStampOf(path)
    val decoded = runCatching { decodeTextPreservingEncoding(Files.readAllBytes(path)) }.getOrNull() ?: return false
    tab.editorState.load(decoded.text)
    tab.lastSaved = decoded.text
    tab.charset = decoded.charset
    tab.diskStamp = stamp
    tab.externalConflict = false
    tab.saveFailed = false
    return true
}

/**
 * Confere alteração externa: aba sem edições pendentes é recarregada (devolve `true`);
 * com edições pendentes, fica em [DesktopTab.externalConflict].
 */
fun checkExternalChange(tab: DesktopTab, finalNewline: Boolean = false): Boolean {
    val path = tab.file ?: return false
    if (!changedOnDisk(tab, path, finalNewline)) {
        tab.externalConflict = false
        return false
    }
    if (tab.editorState.text() == tab.lastSaved) return reloadFromDisk(tab)
    tab.externalConflict = true
    return false
}

/**
 * Grava o texto atual de [tab] em UTF-8 de forma atômica somente se diferir de [DesktopTab.lastSaved].
 * Devolve `true` quando escreveu em disco; marca [DesktopTab.saveFailed] em erro de E/S.
 * Se o arquivo mudou por fora, não grava e marca [DesktopTab.externalConflict]; [overwrite] grava assim mesmo.
 * Com [finalNewline] ("Inserir nova linha no final ao salvar"), o disco recebe [ensureFinalNewline];
 * [DesktopTab.lastSaved] guarda o texto do editor para não regravar a cada autosave.
 */
fun saveTabIfChanged(tab: DesktopTab, finalNewline: Boolean = false, overwrite: Boolean = false): Boolean {
    val path = tab.file ?: run {
        tab.saveFailed = false
        return false
    }
    val current = tab.editorState.text()
    if (current == tab.lastSaved && !overwrite) {
        tab.saveFailed = false
        return false
    }
    if (!overwrite && changedOnDisk(tab, path, finalNewline)) {
        tab.externalConflict = true
        return false
    }
    return try {
        val toWrite = if (finalNewline) ensureFinalNewline(current) else current
        tab.charset = writeTabContentAtomic(path, toWrite, tab.charset)
        tab.lastSaved = current
        tab.diskStamp = diskStampOf(path)
        tab.externalConflict = false
        tab.saveFailed = false
        true
    } catch (_: Exception) {
        tab.saveFailed = true
        false
    }
}

/** Gerencia abas abertas sem duplicar o mesmo arquivo e preservando cada [EditorState]. */
class DesktopTabManager {
    var tabs: List<DesktopTab> by mutableStateOf(emptyList())
        private set
    var activeTabId: Long? by mutableStateOf(null)
        private set

    /** Preferência desktop "Inserir nova linha no final ao salvar", aplicada em toda gravação. */
    var insertFinalNewline: Boolean = false

    val activeTab: DesktopTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    private var nextId = 1L

    fun openInitial(title: String, content: String, draftId: String? = null): DesktopTab {
        val tab = DesktopTab(
            id = nextId++,
            file = null,
            title = title,
            editorState = EditorState(content),
            lastSaved = null,
            draftId = draftId,
        )
        tabs = tabs + tab
        activeTabId = tab.id
        return tab
    }

    fun openDraft(draft: DraftSnapshot): DesktopTab {
        tabs.firstOrNull { it.draftId == draft.id }?.let { existing ->
            activeTabId = existing.id
            return existing
        }
        val tab = DesktopTab(
            id = nextId++,
            file = null,
            title = draft.title.ifBlank { "Sem Título" },
            editorState = EditorState(draft.content),
            lastSaved = null,
            draftId = draft.id,
        )
        tabs = tabs + tab
        activeTabId = tab.id
        return tab
    }

    fun openOrFocus(path: Path): DesktopTab? {
        val normalized = path.toAbsolutePath().normalize()
        tabs.firstOrNull { it.file?.toAbsolutePath()?.normalize() == normalized }?.let { existing ->
            activeTabId = existing.id
            return existing
        }
        // Carimbo antes da leitura: mudança durante a leitura ainda é detectada.
        val stamp = diskStampOf(normalized)
        val decoded = try {
            decodeTextPreservingEncoding(Files.readAllBytes(normalized))
        } catch (_: Exception) {
            return null
        }
        val tab = DesktopTab(
            id = nextId++,
            file = normalized,
            title = normalized.fileName?.toString() ?: normalized.toString(),
            editorState = EditorState(decoded.text),
            lastSaved = decoded.text,
            charset = decoded.charset,
        )
        tab.diskStamp = stamp
        tabs = tabs + tab
        activeTabId = tab.id
        return tab
    }

    fun newEmptyTab(title: String = "Sem Título"): DesktopTab {
        val tab = DesktopTab(
            id = nextId++,
            file = null,
            title = title,
            editorState = EditorState(""),
            lastSaved = null,
        )
        tabs = tabs + tab
        activeTabId = tab.id
        return tab
    }

    fun select(id: Long): DesktopTab? {
        val tab = tabs.firstOrNull { it.id == id } ?: return null
        activeTabId = tab.id
        return tab
    }

    /**
     * Faz flush da aba antes de fechar; se a gravação falhar, cancela o fechamento e devolve `false`.
     * Ao fechar a última aba, abre uma nova aba vazia para manter o editor utilizável.
     */
    fun close(id: Long, defaultEmptyTitle: String = "Sem Título"): Boolean {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return false
        val tab = tabs[index]
        if (tab.file != null) {
            saveTabIfChanged(tab, insertFinalNewline)
            if (tab.saveFailed || tab.externalConflict) return false
        }
        val remaining = tabs.filterNot { it.id == id }
        if (remaining.isEmpty()) {
            tabs = emptyList()
            activeTabId = null
            newEmptyTab(defaultEmptyTitle)
            return true
        }
        tabs = remaining
        if (activeTabId == id) {
            activeTabId = remaining[minOf(index, remaining.lastIndex)].id
        }
        return true
    }

    fun saveTabAs(tab: DesktopTab, targetPath: Path): Boolean {
        val normalized = targetPath.toAbsolutePath().normalize()
        val current = tab.editorState.text()
        return try {
            val toWrite = if (insertFinalNewline) ensureFinalNewline(current) else current
            tab.charset = writeTabContentAtomic(normalized, toWrite, tab.charset)
            tab.file = normalized
            tab.title = normalized.fileName?.toString() ?: normalized.toString()
            tab.lastSaved = current
            tab.diskStamp = diskStampOf(normalized)
            tab.externalConflict = false
            tab.saveFailed = false
            true
        } catch (_: Exception) {
            tab.saveFailed = true
            false
        }
    }

    fun saveAll(): Boolean {
        for (tab in tabs) {
            if (tab.file != null) saveTabIfChanged(tab, insertFinalNewline)
        }
        return tabs.none { it.saveFailed || it.externalConflict }
    }

    /**
     * Atualiza caminho e título de abas que apontam para [oldPath] ou estão sob
     * [oldPath] (no caso de pasta renomeada), normalizando caminhos.
     */
    fun updateRenamedPath(oldPath: Path, newPath: Path) {
        val normOld = oldPath.toAbsolutePath().normalize()
        val normNew = newPath.toAbsolutePath().normalize()
        for (tab in tabs) {
            val tabFile = tab.file?.toAbsolutePath()?.normalize() ?: continue
            val updated = when {
                tabFile == normOld -> normNew
                tabFile.startsWith(normOld) -> normNew.resolve(normOld.relativize(tabFile)).normalize()
                else -> null
            } ?: continue
            tab.file = updated
            tab.title = updated.fileName?.toString() ?: updated.toString()
        }
    }

    /**
     * Fecha abas cujo arquivo seja [removedPath] ou esteja dentro dessa pasta,
     * sem gravar de volta o arquivo removido; abre `"Sem Título"` se todas fecharem.
     */
    fun closeRemovedPath(removedPath: Path, defaultEmptyTitle: String = "Sem Título") {
        val normRemoved = removedPath.toAbsolutePath().normalize()
        val remaining = tabs.filterNot { tab ->
            val tabFile = tab.file?.toAbsolutePath()?.normalize() ?: return@filterNot false
            tabFile == normRemoved || tabFile.startsWith(normRemoved)
        }
        if (remaining.size == tabs.size) return
        if (remaining.isEmpty()) {
            tabs = emptyList()
            activeTabId = null
            newEmptyTab(defaultEmptyTitle)
            return
        }
        val prevActiveIndex = tabs.indexOfFirst { it.id == activeTabId }
        tabs = remaining
        if (remaining.none { it.id == activeTabId }) {
            val nextIndex = if (prevActiveIndex >= 0) prevActiveIndex.coerceAtMost(remaining.lastIndex) else 0
            activeTabId = remaining[nextIndex].id
        }
    }
}

/** Entrada achatada da árvore de documentos da pasta raiz no desktop. */
data class DesktopDocEntry(
    val name: String,
    val path: Path,
    val isDir: Boolean,
    val depth: Int,
    val relativePath: String = name,
)

/** Só `.md`/`.markdown`; sem diferenciar maiúsculas (`README.MD` é markdown). */
fun isMarkdownName(name: String): Boolean {
    val lower = name.lowercase()
    return lower.endsWith(".md") || lower.endsWith(".markdown")
}

private class DirNode(val path: Path, val relativePath: String) {
    val dirs = LinkedHashMap<String, DirNode>()
    val files = ArrayList<Pair<String, Path>>()
}

/**
 * Lista pastas e arquivos `.md`/`.markdown` em [root], ordenados com pastas primeiro
 * e depois arquivos em ordem alfabética sem caixa. Ignora entradas ocultas começando com `.`
 * (ex.: `.git`). Quando [includeEmptyDirs] é `false` (padrão), omite pastas sem markdown.
 */
fun listDesktopTree(root: Path, includeEmptyDirs: Boolean = false): List<DesktopDocEntry> {
    if (!Files.isDirectory(root)) return emptyList()
    val normRoot = root.toAbsolutePath().normalize()
    val mdFiles = ArrayList<Path>()
    val allDirs = ArrayList<Path>()

    Files.walkFileTree(
        normRoot,
        object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (dir != normRoot && dir.fileName.toString().startsWith(".")) {
                    return FileVisitResult.SKIP_SUBTREE
                }
                if (includeEmptyDirs && dir != normRoot) {
                    allDirs.add(dir)
                }
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                val name = file.fileName.toString()
                if (!name.startsWith(".") && isMarkdownName(name)) {
                    mdFiles.add(file)
                }
                return FileVisitResult.CONTINUE
            }

            override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult =
                FileVisitResult.CONTINUE
        },
    )

    val rootNode = DirNode(normRoot, "")
    if (includeEmptyDirs) {
        for (dir in allDirs) {
            val rel = normRoot.relativize(dir)
            var node = rootNode
            for (i in 0 until rel.nameCount) {
                val seg = rel.getName(i).toString()
                val childRel = if (node.relativePath.isEmpty()) seg else "${node.relativePath}/$seg"
                node = node.dirs.getOrPut(seg) { DirNode(node.path.resolve(seg), childRel) }
            }
        }
    }
    for (file in mdFiles) {
        val rel = normRoot.relativize(file)
        var node = rootNode
        for (i in 0 until rel.nameCount - 1) {
            val seg = rel.getName(i).toString()
            val childRel = if (node.relativePath.isEmpty()) seg else "${node.relativePath}/$seg"
            node = node.dirs.getOrPut(seg) { DirNode(node.path.resolve(seg), childRel) }
        }
        node.files += rel.fileName.toString() to file
    }

    val out = ArrayList<DesktopDocEntry>()
    fun emit(dir: DirNode, depth: Int) {
        for ((name, child) in dir.dirs.entries.sortedBy { it.key.lowercase() }) {
            out += DesktopDocEntry(
                name = name,
                path = child.path,
                isDir = true,
                depth = depth,
                relativePath = child.relativePath,
            )
            emit(child, depth + 1)
        }
        for ((name, filePath) in dir.files.sortedBy { it.first.lowercase() }) {
            val relPath = if (dir.relativePath.isEmpty()) name else "${dir.relativePath}/$name"
            out += DesktopDocEntry(
                name = name,
                path = filePath,
                isDir = false,
                depth = depth,
                relativePath = relPath,
            )
        }
    }
    emit(rootNode, 0)
    return out
}

/**
 * Resolve `[[target]]` nos arquivos listados: tenta o caminho relativo quando houver `/`,
 * depois casa pelo último segmento com ou sem extensão, sem diferenciar maiúsculas.
 */
fun resolveDesktopWikilink(target: String, entries: List<DesktopDocEntry>): DesktopDocEntry? {
    val normalized = target.trim().replace('\\', '/')
    if (normalized.isEmpty()) return null
    if ('/' in normalized) {
        entries.firstOrNull { entry ->
            !entry.isDir && (
                entry.relativePath.equals(normalized, ignoreCase = true) ||
                    entry.relativePath.substringBeforeLast('.').equals(normalized, ignoreCase = true)
                )
        }?.let { return it }
    }
    val wanted = normalized.substringAfterLast('/').trim()
    if (wanted.isEmpty()) return null
    return entries
        .filter { entry ->
            !entry.isDir && (
                entry.name.equals(wanted, ignoreCase = true) ||
                    entry.name.substringBeforeLast('.').equals(wanted, ignoreCase = true)
                )
        }
        .minByOrNull { it.depth }
}

/** Resultado da busca em arquivos locais ou buffers abertos, com trecho achatado e intervalos para negrito. */
data class DesktopSearchHit(
    val path: Path,
    val name: String,
    val relativePath: String,
    val snippet: String,
    val marks: List<IntRange>,
    val tabId: Long? = null,
)

private val COMBINING_MARKS = Regex("\\p{M}+")
private const val MAX_SEARCH_FILE_BYTES = 2L * 1024L * 1024L

internal fun foldAccents(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .lowercase()

private data class FoldedText(val folded: String, val origIndices: IntArray)

private fun foldWithIndexMap(text: String): FoldedText {
    val sb = StringBuilder(text.length)
    var map = IntArray(text.length + 16)
    var count = 0
    for (i in text.indices) {
        val ch = text[i]
        if (Character.getType(ch) == Character.NON_SPACING_MARK.toInt() ||
            Character.getType(ch) == Character.COMBINING_SPACING_MARK.toInt() ||
            Character.getType(ch) == Character.ENCLOSING_MARK.toInt()
        ) {
            continue
        }
        val norm = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .lowercase()
        for (j in norm.indices) {
            sb.append(norm[j])
            if (count >= map.size) map = map.copyOf(map.size * 2)
            map[count++] = i
        }
    }
    return FoldedText(sb.toString(), map.copyOf(count))
}

private fun originalRange(text: String, map: IntArray, foldedStart: Int, foldedLen: Int): IntRange {
    val origStart = map[foldedStart]
    val lastOrig = map[(foldedStart + foldedLen - 1).coerceAtMost(map.lastIndex)]
    var origEnd = lastOrig + 1
    while (origEnd < text.length && Character.getType(text[origEnd]) in intArrayOf(
            Character.NON_SPACING_MARK.toInt(),
            Character.COMBINING_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt(),
        )
    ) {
        origEnd++
    }
    return origStart until origEnd
}

private fun parseSearchTerms(query: String): List<Term> {
    val rawTerms = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (rawTerms.isEmpty()) return emptyList()
    return rawTerms.map { term ->
        if (term.startsWith("#") && term.length > 1) {
            Term.Tag(foldAccents(term.removePrefix("#")))
        } else {
            Term.Word(foldAccents(term))
        }
    }.filter { it.value.isNotEmpty() }
}

private fun buildSearchHit(
    path: Path,
    name: String,
    relativePath: String,
    content: String,
    terms: List<Term>,
    tabId: Long? = null,
): DesktopSearchHit? {
    val foldedName = foldAccents(name)
    val foldedRel = foldAccents(relativePath)
    val foldedBody = foldWithIndexMap(content)
    val docTags by lazy { tagsOf(docIndex(content)).map(::foldAccents) }

    val matchesAll = terms.all { term ->
        when (term) {
            is Term.Tag ->
                docTags.any { it.startsWith(term.value) } ||
                    foldedBody.folded.contains("#${term.value}")
            is Term.Word ->
                foldedName.contains(term.value) ||
                    foldedRel.contains(term.value) ||
                    foldedBody.folded.contains(term.value)
        }
    }
    if (!matchesAll) return null

    val highlightTerms = terms.map { term ->
        when (term) {
            is Term.Tag -> if (foldedBody.folded.contains("#${term.value}")) "#${term.value}" else term.value
            is Term.Word -> term.value
        }
    }

    val (snippet, marks) = buildSnippet(content, foldedBody, highlightTerms)
    return DesktopSearchHit(
        path = path,
        name = name,
        relativePath = relativePath,
        snippet = snippet,
        marks = marks,
        tabId = tabId,
    )
}

/**
 * Busca case-insensitive e sem acentos (via `Normalizer.Form.NFD`) nos nomes, tags
 * (corpo e front matter) e conteúdos dos `.md`/`.markdown` sob [root].
 */
fun searchDesktopFiles(root: Path, query: String, limit: Int = 50): List<DesktopSearchHit> {
    if (limit <= 0 || !Files.isDirectory(root)) return emptyList()
    val terms = parseSearchTerms(query)
    if (terms.isEmpty()) return emptyList()

    val entries = listDesktopTree(root).filter { !it.isDir }
    val hits = ArrayList<DesktopSearchHit>()

    for (entry in entries) {
        if (hits.size >= limit) break
        val size = runCatching { Files.size(entry.path) }.getOrNull() ?: continue
        if (size > MAX_SEARCH_FILE_BYTES) continue
        val content = runCatching { decodeTextPreservingEncoding(Files.readAllBytes(entry.path)).text }.getOrNull() ?: continue
        buildSearchHit(entry.path, entry.name, entry.relativePath, content, terms)?.let(hits::add)
    }
    return hits
}

/**
 * Busca em abas abertas (usando o buffer em memória, mesmo com edições não salvas) e
 * nos demais arquivos `.md`/`.markdown` de [rootDir], sem duplicar caminhos já abertos.
 */
fun searchDesktopWorkspace(
    rootDir: Path?,
    openTabs: List<DesktopTab>,
    query: String,
    maxHits: Int = 60,
): List<DesktopSearchHit> {
    if (maxHits <= 0) return emptyList()
    val terms = parseSearchTerms(query)
    if (terms.isEmpty()) return emptyList()

    val normRoot = rootDir?.toAbsolutePath()?.normalize()?.takeIf { Files.isDirectory(it) }
    val hits = ArrayList<DesktopSearchHit>()
    val openFilePaths = HashSet<Path>()

    for (tab in openTabs) {
        if (hits.size >= maxHits) break
        val normFile = tab.file?.toAbsolutePath()?.normalize()
        if (normFile != null) {
            if (!openFilePaths.add(normFile)) continue
            val name = normFile.fileName?.toString() ?: tab.title
            val rel = if (normRoot != null && normFile.startsWith(normRoot)) {
                normRoot.relativize(normFile).toString().replace('\\', '/')
            } else {
                tab.title
            }
            buildSearchHit(normFile, name, rel, tab.editorState.text(), terms)?.let(hits::add)
        } else {
            val syntheticPath = Path.of("__jotmd_tab_${tab.id}__.md")
            buildSearchHit(
                path = syntheticPath,
                name = tab.title,
                relativePath = tab.title,
                content = tab.editorState.text(),
                terms = terms,
                tabId = tab.id,
            )?.let(hits::add)
        }
    }

    if (normRoot != null) {
        val entries = listDesktopTree(normRoot).filter { !it.isDir }
        for (entry in entries) {
            if (hits.size >= maxHits) break
            val normEntry = entry.path.toAbsolutePath().normalize()
            if (normEntry in openFilePaths) continue
            val size = runCatching { Files.size(entry.path) }.getOrNull() ?: continue
            if (size > MAX_SEARCH_FILE_BYTES) continue
            val content = runCatching { decodeTextPreservingEncoding(Files.readAllBytes(entry.path)).text }.getOrNull() ?: continue
            buildSearchHit(entry.path, entry.name, entry.relativePath, content, terms)?.let(hits::add)
        }
    }
    return hits
}

private sealed interface Term {
    val value: String
    data class Word(override val value: String) : Term
    data class Tag(override val value: String) : Term
}

private fun buildSnippet(
    content: String,
    foldedBody: FoldedText,
    highlightTerms: List<String>,
): Pair<String, List<IntRange>> {
    if (content.isBlank()) return "" to emptyList()

    var firstMatch: IntRange? = null
    for (term in highlightTerms) {
        val idx = foldedBody.folded.indexOf(term)
        if (idx >= 0) {
            val range = originalRange(content, foldedBody.origIndices, idx, term.length)
            if (firstMatch == null || range.first < firstMatch.first) firstMatch = range
        }
    }

    val winStart = if (firstMatch != null) (firstMatch.first - 45).coerceAtLeast(0) else 0
    val winEnd = if (firstMatch != null) (firstMatch.last + 1 + 75).coerceAtMost(content.length) else minOf(120, content.length)
    val prefix = if (winStart > 0) "…" else ""
    val suffix = if (winEnd < content.length) "…" else ""
    val slice = content.substring(winStart, winEnd)

    val foldedSlice = foldWithIndexMap(slice)
    val sliceRanges = ArrayList<IntRange>()
    for (term in highlightTerms) {
        var from = 0
        while (true) {
            val idx = foldedSlice.folded.indexOf(term, from)
            if (idx < 0) break
            sliceRanges += originalRange(slice, foldedSlice.origIndices, idx, term.length)
            from = idx + term.length.coerceAtLeast(1)
        }
    }

    // Achata quebras de linha e espaços múltiplos mantendo o mapa exato de offsets para os destaques.
    val flat = StringBuilder(slice.length)
    val origToFlat = IntArray(slice.length + 1)
    for (i in slice.indices) {
        origToFlat[i] = flat.length
        if (slice[i].isWhitespace()) {
            if (flat.isNotEmpty() && flat.last() != ' ') flat.append(' ')
        } else {
            flat.append(slice[i])
        }
    }
    origToFlat[slice.length] = flat.length

    val trimmedFlat = flat.toString().trim()
    val leadingSpaces = flat.length - flat.toString().trimStart().length
    val finalText = prefix + trimmedFlat + suffix
    val shift = prefix.length - leadingSpaces

    val marks = sliceRanges
        .mapNotNull { r ->
            val start = (origToFlat[r.first] + shift).coerceIn(prefix.length, prefix.length + trimmedFlat.length)
            val end = (origToFlat[r.last + 1] + shift).coerceIn(start, prefix.length + trimmedFlat.length)
            if (end > start) start until end else null
        }
        .sortedBy { it.first }
        .distinct()

    return finalText to marks
}

/** Item exibido no modal Quick Open (`Ctrl+P`). */
data class QuickOpenItem(
    val title: String,
    val subtitle: String,
    val path: Path?,
    val tabId: Long?,
)

private data class QuickOpenCandidate(
    val item: QuickOpenItem,
    val searchTitle: String,
    val searchPath: String,
)

/**
 * Combina arquivos da árvore e abas abertas sem duplicar o mesmo caminho
 * normalizado, filtra com dobra de acentos e ordena priorizando match no
 * título/nome seguido de ordem alfabética.
 */
fun filterQuickOpen(
    query: String,
    entries: List<DesktopDocEntry>,
    openTabs: List<DesktopTab>,
    limit: Int = 30,
    draftLabel: String = "Rascunho",
): List<QuickOpenItem> {
    if (limit <= 0) return emptyList()

    val tabByPath = HashMap<Path, DesktopTab>()
    for (tab in openTabs) {
        val norm = tab.file?.toAbsolutePath()?.normalize() ?: continue
        tabByPath.putIfAbsent(norm, tab)
    }

    val candidates = ArrayList<QuickOpenCandidate>()
    val seenPaths = HashSet<Path>()

    for (entry in entries) {
        if (entry.isDir) continue
        val norm = entry.path.toAbsolutePath().normalize()
        if (!seenPaths.add(norm)) continue
        val tab = tabByPath[norm]
        candidates += QuickOpenCandidate(
            item = QuickOpenItem(
                title = entry.name,
                subtitle = entry.relativePath,
                path = norm,
                tabId = tab?.id,
            ),
            searchTitle = foldAccents(entry.name),
            searchPath = foldAccents(entry.relativePath.replace('\\', '/')),
        )
    }

    for (tab in openTabs) {
        val norm = tab.file?.toAbsolutePath()?.normalize()
        if (norm == null) {
            candidates += QuickOpenCandidate(
                item = QuickOpenItem(
                    title = tab.title,
                    subtitle = draftLabel,
                    path = null,
                    tabId = tab.id,
                ),
                searchTitle = foldAccents(tab.title),
                searchPath = "",
            )
        } else if (seenPaths.add(norm)) {
            candidates += QuickOpenCandidate(
                item = QuickOpenItem(
                    title = tab.title,
                    subtitle = norm.toString(),
                    path = norm,
                    tabId = tab.id,
                ),
                searchTitle = foldAccents(tab.title),
                searchPath = foldAccents(norm.toString().replace('\\', '/')),
            )
        }
    }

    val foldedQuery = foldAccents(query.trim().replace('\\', '/'))
    if (foldedQuery.isEmpty()) {
        return candidates
            .map { it.item }
            .sortedWith(compareBy({ it.title.lowercase() }, { it.subtitle.lowercase() }))
            .take(limit)
    }

    return candidates
        .mapNotNull { c ->
            val titleHit = c.searchTitle.contains(foldedQuery)
            val pathHit = c.searchPath.contains(foldedQuery)
            if (titleHit || pathHit) c to titleHit else null
        }
        .sortedWith(
            compareBy<Pair<QuickOpenCandidate, Boolean>>(
                { !it.second },
                { it.first.item.title.lowercase() },
                { it.first.item.subtitle.lowercase() },
            ),
        )
        .take(limit)
        .map { it.first.item }
}

/**
 * Observa a pasta raiz e subpastas não ocultas via [WatchService], disparando
 * [onChanged] apenas quando há alteração em `.md`/`.markdown`, criação ou
 * exclusão de pasta não oculta, ou `OVERFLOW`.
 */
class DirectoryTreeWatcher(
    root: Path,
    private val onChanged: () -> Unit,
) : AutoCloseable {
    private val normRoot = root.toAbsolutePath().normalize()
    private val watchService: WatchService = FileSystems.getDefault().newWatchService()
    private val keys = ConcurrentHashMap<WatchKey, Path>()
    private val watchedDirs = ConcurrentHashMap.newKeySet<Path>()
    private val closed = AtomicBoolean(false)
    private val worker: Thread

    init {
        if (Files.isDirectory(normRoot)) {
            registerTree(normRoot)
        }
        worker = Thread(::watchLoop, "jotmd-tree-watcher").apply {
            isDaemon = true
            start()
        }
    }

    private fun registerTree(start: Path) {
        runCatching {
            Files.walkFileTree(
                start,
                object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                        if (dir != normRoot && dir.fileName?.toString()?.startsWith(".") == true) {
                            return FileVisitResult.SKIP_SUBTREE
                        }
                        val normDir = dir.toAbsolutePath().normalize()
                        if (!keys.values.contains(normDir)) {
                            val key = normDir.register(
                                watchService,
                                StandardWatchEventKinds.ENTRY_CREATE,
                                StandardWatchEventKinds.ENTRY_DELETE,
                                StandardWatchEventKinds.ENTRY_MODIFY,
                            )
                            keys[key] = normDir
                            watchedDirs.add(normDir)
                        }
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult =
                        FileVisitResult.CONTINUE
                },
            )
        }
    }

    private fun watchLoop() {
        while (!closed.get() && !Thread.currentThread().isInterrupted) {
            val key = try {
                watchService.take()
            } catch (_: InterruptedException) {
                break
            } catch (_: ClosedWatchServiceException) {
                break
            }
            val dir = keys[key]
            var shouldNotify = false
            for (event in key.pollEvents()) {
                val kind = event.kind()
                if (kind == StandardWatchEventKinds.OVERFLOW) {
                    shouldNotify = true
                    continue
                }
                val rel = event.context() as? Path ?: continue
                val name = rel.fileName?.toString() ?: continue
                if (name.startsWith(".")) continue

                val child = dir?.resolve(rel)?.toAbsolutePath()?.normalize()
                when {
                    isMarkdownName(name) -> shouldNotify = true
                    kind == StandardWatchEventKinds.ENTRY_CREATE && child != null && Files.isDirectory(child) -> {
                        registerTree(child)
                        shouldNotify = true
                    }
                    kind == StandardWatchEventKinds.ENTRY_DELETE && child != null && watchedDirs.remove(child) -> {
                        shouldNotify = true
                    }
                }
            }
            if (!key.reset()) {
                keys.remove(key)
            }
            if (shouldNotify && !closed.get()) {
                runCatching { onChanged() }
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        for (key in keys.keys) {
            runCatching { key.cancel() }
        }
        keys.clear()
        watchedDirs.clear()
        runCatching { watchService.close() }
        worker.interrupt()
        if (Thread.currentThread() !== worker) {
            runCatching { worker.join(1000) }
        }
    }
}

private val INVALID_ENTRY_CHARS = Regex("""[<>:"|?*\u0000-\u001F]""")
private val IMAGE_TIMESTAMP_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")
private val HTML_STRING_FLAVOR: DataFlavor? = runCatching {
    DataFlavor("text/html;class=java.lang.String")
}.getOrNull()

/**
 * Higieniza o nome de uma nota ou pasta para uso seguro dentro de um diretório pai,
 * bloqueando separadores (`/`/`\`), referências relativas (`.`/`..`) e nomes ocultos.
 * Retorna string vazia quando inválido.
 */
fun sanitizeDesktopEntryName(rawName: String, ensureMarkdownExtension: Boolean): String {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) return ""
    if ('/' in trimmed || '\\' in trimmed || '\u0000' in trimmed) return ""
    if (trimmed == "." || trimmed == ".." || trimmed.startsWith(".")) return ""

    val cleaned = INVALID_ENTRY_CHARS.replace(trimmed, "").trim().trimEnd('.', ' ')
    if (cleaned.isEmpty() || cleaned == "." || cleaned == ".." || cleaned.startsWith(".")) return ""

    if (!ensureMarkdownExtension) return cleaned
    if (isMarkdownName(cleaned)) {
        val stem = cleaned.substringBeforeLast('.').trim()
        return if (stem.isEmpty()) "" else cleaned
    }
    return "$cleaned.md"
}

private fun resolveSafeChild(
    parentDir: Path,
    rawName: String,
    ensureMarkdownExtension: Boolean,
): Path? {
    val normParent = parentDir.toAbsolutePath().normalize()
    if (!Files.isDirectory(normParent)) return null
    val cleanName = sanitizeDesktopEntryName(rawName, ensureMarkdownExtension)
    if (cleanName.isEmpty()) return null
    val target = normParent.resolve(cleanName).normalize()
    return if (target.parent == normParent) target else null
}

/**
 * Cria um arquivo Markdown vazio em [parentDir] sem sobrescrever se já existir.
 * Devolve `null` para nomes inválidos, traversal ou colisão.
 */
fun createDesktopMarkdownFile(parentDir: Path, rawName: String): Path? {
    val target = resolveSafeChild(parentDir, rawName, ensureMarkdownExtension = true) ?: return null
    return try {
        Files.createFile(target)
    } catch (_: FileAlreadyExistsException) {
        null
    } catch (_: Exception) {
        null
    }
}

/**
 * Cria uma subpasta em [parentDir] sem sobrescrever ou escapar do diretório pai.
 */
fun createDesktopFolder(parentDir: Path, rawName: String): Path? {
    val target = resolveSafeChild(parentDir, rawName, ensureMarkdownExtension = false) ?: return null
    if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) return null
    return try {
        Files.createDirectory(target)
    } catch (_: FileAlreadyExistsException) {
        null
    } catch (_: Exception) {
        null
    }
}

/**
 * Renomeia [target] dentro do próprio diretório pai, garantindo extensão Markdown
 * para arquivos e evitando sobrescrita ou traversal por `/`/`\`.
 */
fun renameDesktopEntry(target: Path, rawNewName: String): Path? {
    val normTarget = target.toAbsolutePath().normalize()
    val parent = normTarget.parent ?: return null
    if (Files.notExists(normTarget, LinkOption.NOFOLLOW_LINKS)) return null
    val isDir = Files.isDirectory(normTarget, LinkOption.NOFOLLOW_LINKS)
    val cleanName = sanitizeDesktopEntryName(rawNewName, ensureMarkdownExtension = !isDir)
    if (cleanName.isEmpty()) return null
    if (normTarget.fileName?.toString() == cleanName) return null
    val dest = parent.resolve(cleanName).normalize()
    if (dest.parent != parent) return null
    if (dest != normTarget && Files.exists(dest, LinkOption.NOFOLLOW_LINKS)) return null
    return try {
        Files.move(normTarget, dest)
    } catch (_: Exception) {
        null
    }
}

/** Exclui [target] (arquivo ou pasta recursivamente via [Files.walkFileTree]) se existir. */
fun deleteDesktopEntry(target: Path): Boolean {
    val normTarget = target.toAbsolutePath().normalize()
    if (normTarget.parent == null || Files.notExists(normTarget, LinkOption.NOFOLLOW_LINKS)) return false
    return try {
        Files.walkFileTree(
            normTarget,
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    Files.deleteIfExists(file)
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                    if (exc != null) throw exc
                    Files.deleteIfExists(dir)
                    return FileVisitResult.CONTINUE
                }
            },
        )
        true
    } catch (_: Exception) {
        false
    }
}

/**
 * Grava [image] como PNG em `<base>/typora-user-images/image-<timestamp>.png`,
 * usando `activeFile?.parent ?: rootDir`, e devolve URI `file:///...` compatível
 * com [io.github.walterfr.jotmd.editor.resolveLocalImageFile].
 */
fun saveClipboardImagePng(
    image: RenderedImage,
    activeFile: Path?,
    rootDir: Path?,
    timestamp: String = IMAGE_TIMESTAMP_FORMAT.format(LocalDateTime.now()),
): String? {
    val baseDir = activeFile?.toAbsolutePath()?.normalize()?.parent
        ?: rootDir?.toAbsolutePath()?.normalize()
        ?: return null
    val imagesDir = baseDir.resolve("typora-user-images")
    val safeTs = timestamp.replace(Regex("[^A-Za-z0-9_-]"), "").ifEmpty { "0" }
    return try {
        Files.createDirectories(imagesDir)
        var outFile = imagesDir.resolve("image-$safeTs.png")
        var suffix = 1
        while (Files.exists(outFile)) {
            outFile = imagesDir.resolve("image-$safeTs-$suffix.png")
            suffix++
        }
        val wrote = ImageIO.write(image, "png", outFile.toFile())
        if (!wrote) return null
        outFile.toUri().toString()
    } catch (_: Exception) {
        null
    }
}

internal fun toRenderedImage(image: Image): RenderedImage? {
    if (image is RenderedImage) return image
    var width = image.getWidth(null)
    var height = image.getHeight(null)
    if (width <= 0 || height <= 0) {
        val icon = ImageIcon(image)
        width = icon.iconWidth
        height = icon.iconHeight
    }
    if (width <= 0 || height <= 0) return null
    val buffered = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    val g = buffered.createGraphics()
    try {
        g.drawImage(image, 0, 0, null)
    } finally {
        g.dispose()
    }
    return buffered
}

/** Conteúdo extraído da área de transferência em ordem de prioridade para colagem rica. */
sealed interface ClipboardPayload {
    data class Image(val image: RenderedImage) : ClipboardPayload
    data class Html(val html: String) : ClipboardPayload
    data class Text(val text: String) : ClipboardPayload
    data object Empty : ClipboardPayload
}

/**
 * Lê [clipboard] priorizando imagem, depois HTML (`text/html`), depois texto puro.
 */
fun readClipboardPayload(
    clipboard: Clipboard = Toolkit.getDefaultToolkit().systemClipboard,
): ClipboardPayload {
    val contents = runCatching { clipboard.getContents(null) }.getOrNull() ?: return ClipboardPayload.Empty

    if (contents.isDataFlavorSupported(DataFlavor.imageFlavor)) {
        val raw = runCatching { contents.getTransferData(DataFlavor.imageFlavor) }.getOrNull()
        val rendered = when (raw) {
            is RenderedImage -> raw
            is Image -> toRenderedImage(raw)
            else -> null
        }
        if (rendered != null) return ClipboardPayload.Image(rendered)
    }

    val html = readHtmlFromTransferable(contents)
    if (!html.isNullOrBlank()) return ClipboardPayload.Html(html)

    if (contents.isDataFlavorSupported(DataFlavor.stringFlavor)) {
        val text = runCatching { contents.getTransferData(DataFlavor.stringFlavor) as? String }.getOrNull()
        if (!text.isNullOrEmpty()) return ClipboardPayload.Text(text)
    }

    return ClipboardPayload.Empty
}

private fun readHtmlFromTransferable(contents: Transferable): String? {
    val preferred = buildList {
        add(DataFlavor.fragmentHtmlFlavor)
        add(DataFlavor.selectionHtmlFlavor)
        HTML_STRING_FLAVOR?.let(::add)
        add(DataFlavor.allHtmlFlavor)
        for (flavor in contents.transferDataFlavors) {
            if (flavor.isMimeTypeEqual("text/html") && flavor.representationClass == String::class.java) {
                add(flavor)
            }
        }
    }.distinct()
    for (flavor in preferred) {
        if (!contents.isDataFlavorSupported(flavor)) continue
        val html = runCatching { contents.getTransferData(flavor) as? String }.getOrNull()
        if (!html.isNullOrBlank()) return html
    }
    return null
}

/** HTML com fallback de texto: apps ricos colam formatado, editores de texto recebem [plain]. */
private class HtmlSelection(private val html: String, private val plain: String) : Transferable {
    private val flavors = arrayOf(
        DataFlavor.allHtmlFlavor,
        DataFlavor.fragmentHtmlFlavor,
        DataFlavor.selectionHtmlFlavor,
        DataFlavor.stringFlavor,
    )

    override fun getTransferDataFlavors(): Array<DataFlavor> = flavors.clone()

    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavors.any { it == flavor }

    override fun getTransferData(flavor: DataFlavor): Any = when {
        flavor == DataFlavor.stringFlavor -> plain
        isDataFlavorSupported(flavor) -> html
        else -> throw UnsupportedFlavorException(flavor)
    }
}

/**
 * "Copiar como": põe [text] na área de transferência; com [html], oferece também `text/html`
 * (e [text] como texto puro). Devolve `false` se o sistema recusar a área de transferência.
 */
fun copyToClipboard(
    text: String,
    html: String? = null,
    clipboard: Clipboard = Toolkit.getDefaultToolkit().systemClipboard,
): Boolean = runCatching {
    clipboard.setContents(if (html != null) HtmlSelection(html, text) else StringSelection(text), null)
}.isSuccess

/** Limite de "Arquivos recentes", como no Typora. */
const val MAX_RECENT_FILES = 10

/** Coloca [path] no topo dos recentes, sem duplicar e limitado a [limit]. */
fun pushRecentFile(recent: List<Path>, path: Path, limit: Int = MAX_RECENT_FILES): List<Path> {
    val norm = path.toAbsolutePath().normalize()
    return (listOf(norm) + recent.map { it.toAbsolutePath().normalize() }.filter { it != norm })
        .distinct()
        .take(limit)
}

/** Recentes que ainda existem em disco, na mesma ordem. */
fun existingRecentFiles(recent: List<Path>): List<Path> = recent.filter { Files.isRegularFile(it) }

private const val MAX_IMPORT_FILE_BYTES = 16L * 1024L * 1024L
private const val KEY_LAST_ROOT_DIR = "lastRootDir"
private const val KEY_OPEN_FILES = "openFiles"
private const val KEY_OPEN_FILE_PREFIX = "openFile."
private const val KEY_RECENT_FILES = "recentFiles"
private const val KEY_FAVORITES = "favorites"
private const val KEY_SCROLL_POSITIONS = "scrollPositions"

// Chave só do desktop: fica fora de EditorPrefs (compartilhado com o Android).
private const val KEY_FINAL_NEWLINE = "desktop.insertFinalNewline"

/** Estado persistido da sessão desktop: preferências do editor, última pasta e abas com arquivo. */
data class DesktopSessionState(
    val prefs: EditorPrefs = EditorPrefs(),
    val lastRootDir: Path? = null,
    val openFiles: List<Path> = emptyList(),
    val recentFiles: List<Path> = emptyList(),
    val insertFinalNewline: Boolean = false,
    val favorites: Set<String> = emptySet(),
    val scrollPositions: String = "",
)

/**
 * Abre ou cria a nota diária `YYYY-MM-DD.md` em [rootDir] com conteúdo inicial padrão
 * se ainda não existir, garantindo que o caminho normalizado permaneça em [rootDir].
 */
fun openOrCreateDailyNote(rootDir: Path, date: LocalDate = LocalDate.now()): Path {
    val normRoot = rootDir.toAbsolutePath().normalize()
    require(Files.isDirectory(normRoot)) { "Workspace directory does not exist: $normRoot" }
    val target = normRoot.resolve(dailyNoteFilename(date)).normalize()
    require(target.parent == normRoot) { "Daily note path escaped workspace: $target" }
    require(!Files.isSymbolicLink(target)) { "Daily note target cannot be a symbolic link: $target" }
    if (Files.notExists(target, LinkOption.NOFOLLOW_LINKS)) {
        writeTextAtomic(target, dailyNoteInitialContent(date))
    }
    return target
}

/**
 * Lista arquivos Markdown dentro de `rootDir/Templates`, normalizados e verificados
 * estritamente dentro de [rootDir]. Nunca lança exceção quando a pasta está ausente.
 */
fun listDesktopTemplates(rootDir: Path): List<Path> = runCatching {
    val normRoot = rootDir.toAbsolutePath().normalize()
    if (!Files.isDirectory(normRoot)) return@runCatching emptyList()
    val templatesDir = normRoot.resolve("Templates").normalize()
    if (!templatesDir.startsWith(normRoot) || templatesDir == normRoot) return@runCatching emptyList()
    if (!Files.isDirectory(templatesDir, LinkOption.NOFOLLOW_LINKS)) return@runCatching emptyList()
    val out = ArrayList<Path>()
    Files.walkFileTree(
        templatesDir,
        object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (dir != templatesDir && dir.fileName?.toString()?.startsWith(".") == true) {
                    return FileVisitResult.SKIP_SUBTREE
                }
                val normDir = dir.toAbsolutePath().normalize()
                if (!normDir.startsWith(templatesDir) || !normDir.startsWith(normRoot)) {
                    return FileVisitResult.SKIP_SUBTREE
                }
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (attrs.isSymbolicLink) return FileVisitResult.CONTINUE
                val normFile = file.toAbsolutePath().normalize()
                val name = normFile.fileName?.toString().orEmpty()
                if (!name.startsWith(".") &&
                    isMarkdownName(name) &&
                    normFile.startsWith(templatesDir) &&
                    normFile.startsWith(normRoot)
                ) {
                    val realFile = runCatching { normFile.toRealPath() }.getOrNull() ?: return FileVisitResult.CONTINUE
                    val realRoot = runCatching { normRoot.toRealPath() }.getOrNull() ?: return FileVisitResult.CONTINUE
                    if (realFile.startsWith(realRoot)) {
                        out.add(normFile)
                    }
                }
                return FileVisitResult.CONTINUE
            }

            override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult =
                FileVisitResult.CONTINUE
        },
    )
    out.sortedBy { it.fileName.toString().lowercase() }
}.getOrElse { emptyList() }

/** Diretório de configuração padrão do JotMD no sistema operacional (`%APPDATA%\JotMD` no Windows). */
fun defaultJotMdConfigDir(): Path {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    if (os.contains("win")) {
        val appData = System.getenv("APPDATA")?.trim()?.takeIf { it.isNotEmpty() }
        if (appData != null) {
            return Path.of(appData, "JotMD")
        }
    }
    val home = System.getProperty("user.home").orEmpty().ifBlank { "." }
    return Path.of(home, ".config", "jotmd")
}

/**
 * Armazena preferências, pasta raiz e arquivos abertos em `preferences.properties`
 * com gravação atômica, além de rascunhos em `drafts/`.
 */
class DesktopConfigStore(private val baseDir: Path = defaultJotMdConfigDir()) {
    val drafts: DraftRepository = DraftRepository(baseDir.resolve("drafts"))
    private val prefsFile: Path = baseDir.resolve("preferences.properties")

    fun load(): DesktopSessionState {
        if (!Files.isRegularFile(prefsFile)) return DesktopSessionState()
        return try {
            val props = Properties()
            Files.newBufferedReader(prefsFile, StandardCharsets.UTF_8).use { props.load(it) }
            val map = props.stringPropertyNames().associateWith { props.getProperty(it).orEmpty() }
            val prefs = EditorPrefs.fromMap(map)
            val lastRootDir = map[KEY_LAST_ROOT_DIR]
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { raw -> runCatching { Path.of(raw).toAbsolutePath().normalize() }.getOrNull() }
                ?.takeIf { Files.isDirectory(it) }

            val rawOpenFiles = ArrayList<String>()
            map[KEY_OPEN_FILES]
                ?.split('\n')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.let { rawOpenFiles.addAll(it) }
            map.entries
                .filter { it.key.startsWith(KEY_OPEN_FILE_PREFIX) }
                .sortedBy { it.key.removePrefix(KEY_OPEN_FILE_PREFIX).toIntOrNull() ?: Int.MAX_VALUE }
                .mapNotNull { it.value.trim().takeIf { v -> v.isNotEmpty() } }
                .let { rawOpenFiles.addAll(it) }

            val openFiles = rawOpenFiles
                .mapNotNull { raw -> runCatching { Path.of(raw).toAbsolutePath().normalize() }.getOrNull() }
                .filter { Files.isRegularFile(it) }
                .distinct()

            val recentFiles = map[KEY_RECENT_FILES]
                ?.split('\n')
                ?.mapNotNull { raw -> raw.trim().takeIf { it.isNotEmpty() } }
                ?.mapNotNull { raw -> runCatching { Path.of(raw).toAbsolutePath().normalize() }.getOrNull() }
                ?.let(::existingRecentFiles)
                ?.distinct()
                ?.take(MAX_RECENT_FILES)
                .orEmpty()

            DesktopSessionState(
                prefs = prefs,
                lastRootDir = lastRootDir,
                openFiles = openFiles,
                recentFiles = recentFiles,
                insertFinalNewline = map[KEY_FINAL_NEWLINE]?.trim() == "true",
                favorites = parseFavorites(map[KEY_FAVORITES]),
                scrollPositions = map[KEY_SCROLL_POSITIONS].orEmpty(),
            )
        } catch (_: Exception) {
            DesktopSessionState()
        }
    }

    fun save(state: DesktopSessionState) {
        val props = Properties()
        for ((k, v) in state.prefs.normalized().toMap()) {
            props.setProperty(k, v)
        }
        state.lastRootDir
            ?.toAbsolutePath()
            ?.normalize()
            ?.takeIf { Files.isDirectory(it) }
            ?.let { props.setProperty(KEY_LAST_ROOT_DIR, it.toString()) }

        val validOpenFiles = state.openFiles
            .map { it.toAbsolutePath().normalize() }
            .filter { Files.isRegularFile(it) }
            .distinct()
        if (validOpenFiles.isNotEmpty()) {
            props.setProperty(KEY_OPEN_FILES, validOpenFiles.joinToString("\n") { it.toString() })
        }
        val recent = existingRecentFiles(state.recentFiles).take(MAX_RECENT_FILES)
        if (recent.isNotEmpty()) {
            props.setProperty(KEY_RECENT_FILES, recent.joinToString("\n") { it.toString() })
        }
        props.setProperty(KEY_FINAL_NEWLINE, state.insertFinalNewline.toString())
        val serializedFavorites = serializeFavorites(state.favorites)
        if (serializedFavorites.isNotEmpty()) {
            props.setProperty(KEY_FAVORITES, serializedFavorites)
        }
        if (state.scrollPositions.isNotBlank()) {
            props.setProperty(KEY_SCROLL_POSITIONS, state.scrollPositions)
        }

        val writer = StringWriter()
        props.store(writer, "JotMD Desktop Preferences")
        writeTextAtomic(prefsFile, writer.toString())
    }
}

/**
 * Importa arquivo local (`.html`/`.htm`/`.xhtml`/`.docx`/`.epub` ou texto/Markdown) até 16 MB
 * para Markdown, devolvendo `títuloSugerido.md to markdown` ou `null`.
 */
fun importDesktopFile(path: Path): Pair<String, String>? {
    val norm = runCatching { path.toAbsolutePath().normalize() }.getOrNull() ?: return null
    if (!Files.isRegularFile(norm) || !Files.isReadable(norm)) return null
    return try {
        val size = Files.size(norm)
        if (size > MAX_IMPORT_FILE_BYTES) return null
        val bytes = Files.readAllBytes(norm)
        if (bytes.size.toLong() > MAX_IMPORT_FILE_BYTES) return null
        val fileName = norm.fileName?.toString() ?: return null
        val md = importDocumentBytes(fileName, bytes) ?: return null
        suggestedMarkdownTitle(fileName) to md
    } catch (_: Exception) {
        null
    }
}

/**
 * Resolve argumentos de linha de comando / Explorer para caminhos normalizados existentes
 * (arquivos regulares ou diretórios), preservando ordem e sem duplicatas.
 */
fun resolveStartupPaths(args: Array<String>): List<Path> =
    args.asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { raw -> runCatching { Path.of(raw).toAbsolutePath().normalize() }.getOrNull() }
        .filter { Files.isRegularFile(it) || Files.isDirectory(it) }
        .distinct()
        .toList()
