package io.github.walterfr.jotmd

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.walterfr.jotmd.editor.EditorState

/**
 * Uma aba aberta no editor. Cada aba carrega seu próprio [EditorState] (bloco
 * focado, undo/redo) e opcionalmente uma [FileSession] (nula em documentos só
 * de leitura como o asset inicial ou abas em branco "Sem Título").
 *
 * Imutável de propósito: alterações em [session], [title] ou [saveFailed]
 * substituem a entrada na [SnapshotStateList] do [TabManager], garantindo
 * recomposição automática no Compose sem depender de estados mutáveis soltos.
 */
data class EditorTab(
    val id: Long,
    val key: String?,
    val title: String,
    val editorState: EditorState,
    val session: FileSession? = null,
    val saveFailed: Boolean = false,
    val draftId: String? = null,
    /** O arquivo mudou fora do app e há edições aqui: nada é gravado até o usuário decidir. */
    val externalConflict: Boolean = false,
)

/**
 * Gerenciador de abas abertas. Sem dependências de `android.*` (além da
 * referência opaca a [FileSession] nula nos testes) para rodar em JVM puro.
 */
class TabManager(
    initialTitle: String = "Sem Título",
    initialText: String = "",
    initialKey: String? = null,
) {
    private var nextId = 1L

    private val _tabs = mutableStateListOf(
        EditorTab(
            id = nextId++,
            key = initialKey,
            title = initialTitle,
            editorState = EditorState(initialText),
        ),
    )

    val tabs: List<EditorTab> get() = _tabs

    var activeTabId: Long by mutableStateOf(_tabs.first().id)
        private set

    val activeTab: EditorTab
        get() = _tabs.first { it.id == activeTabId }

    fun isUntouchedBlankTab(tab: EditorTab): Boolean =
        tab.key == null && tab.session == null && tab.draftId == null && tab.editorState.text().isEmpty()

    /**
     * Foca a aba existente com [key] (preservando [EditorState], edição e undo)
     * ou abre uma nova aba no fim e a torna ativa. Quando [replaceInitialBlank]
     * é verdadeiro e há apenas uma aba inicial vazia intacta, substitui-a em vez
     * de manter uma aba em branco sobrando.
     */
    fun openOrFocus(
        key: String?,
        title: String,
        text: String,
        session: FileSession? = null,
        draftId: String? = null,
        replaceInitialBlank: Boolean = false,
    ): EditorTab {
        if (key != null) {
            val idx = _tabs.indexOfFirst { it.key == key }
            if (idx >= 0) {
                val existing = _tabs[idx]
                val updated = if (existing.session == null && session != null) {
                    existing.copy(session = session)
                } else {
                    existing
                }
                if (updated !== existing) {
                    _tabs[idx] = updated
                }
                activeTabId = updated.id
                return updated
            }
        }
        val created = EditorTab(
            id = nextId++,
            key = key,
            title = title,
            editorState = EditorState(text),
            session = session,
            draftId = draftId,
        )
        if (replaceInitialBlank &&
            _tabs.size == 1 &&
            isUntouchedBlankTab(_tabs[0]) &&
            (key != null || draftId != null || text.isNotEmpty())
        ) {
            _tabs[0] = created
        } else {
            _tabs.add(created)
        }
        activeTabId = created.id
        return created
    }

    fun newEmptyTab(
        title: String = "Sem Título",
        text: String = "",
        draftId: String? = null,
    ): EditorTab =
        openOrFocus(key = null, title = title, text = text, session = null, draftId = draftId)

    // Chaves (URIs) das abas fechadas, a mais recente no fim; alimenta Ctrl+Shift+T.
    private val closedKeys = ArrayDeque<String>()

    /** Retira a chave da última aba fechada que não esteja aberta de novo. */
    fun popLastClosedKey(): String? {
        while (closedKeys.isNotEmpty()) {
            val key = closedKeys.removeLast()
            if (_tabs.none { it.key == key }) return key
        }
        return null
    }

    /** Ativa a aba vizinha (com volta ao início/fim); [step] = 1 avança, -1 recua. */
    fun selectRelative(step: Int) {
        val idx = _tabs.indexOfFirst { it.id == activeTabId }
        activeTabId = _tabs[Math.floorMod(idx + step, _tabs.size)].id
    }

    fun select(id: Long) {
        if (_tabs.any { it.id == id }) {
            activeTabId = id
        }
    }

    fun updateSaveState(id: Long, saveFailed: Boolean) {
        val idx = _tabs.indexOfFirst { it.id == id }
        if (idx < 0) return
        val current = _tabs[idx]
        if (current.saveFailed != saveFailed) {
            _tabs[idx] = current.copy(saveFailed = saveFailed)
        }
    }

    fun updateConflict(id: Long, conflict: Boolean) {
        val idx = _tabs.indexOfFirst { it.id == id }
        if (idx < 0) return
        val current = _tabs[idx]
        if (current.externalConflict != conflict) {
            _tabs[idx] = current.copy(externalConflict = conflict)
        }
    }

    fun updateDraftId(id: Long, draftId: String?) {
        val idx = _tabs.indexOfFirst { it.id == id }
        if (idx < 0) return
        val current = _tabs[idx]
        if (current.draftId != draftId) {
            _tabs[idx] = current.copy(draftId = draftId)
        }
    }

    fun replaceSession(id: Long, session: FileSession?, title: String? = null) {
        val idx = _tabs.indexOfFirst { it.id == id }
        if (idx < 0) return
        val current = _tabs[idx]
        _tabs[idx] = current.copy(
            session = session,
            title = title ?: current.title,
            externalConflict = false,
        )
    }

    /**
     * Vincula uma aba existente a um arquivo salvo, atualizando [key], [title]
     * e [session], limpando [EditorTab.saveFailed] e [EditorTab.draftId],
     * preservando [EditorTab.editorState] (e histórico undo/redo) e ativando a aba.
     * Retorna `null` quando [id] não existe.
     */
    fun bindFile(id: Long, key: String, title: String, session: FileSession? = null): EditorTab? {
        val idx = _tabs.indexOfFirst { it.id == id }
        if (idx < 0) return null
        val updated = _tabs[idx].copy(
            key = key,
            title = title,
            session = session,
            saveFailed = false,
            draftId = null,
            externalConflict = false,
        )
        _tabs[idx] = updated
        activeTabId = updated.id
        return updated
    }

    /**
     * Fecha a aba [id] após consultar [onBeforeClose]. Se [onBeforeClose]
     * retornar `false`, marca `saveFailed = true` na aba e mantém ela aberta
     * para não perder edições não gravadas. Ao fechar a última aba restante,
     * abre uma aba vazia com [emptyTitle].
     */
    fun close(
        id: Long,
        emptyTitle: String = "Sem Título",
        onBeforeClose: (EditorTab) -> Boolean = { true },
    ): Boolean {
        val idx = _tabs.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val tab = _tabs[idx]
        if (!onBeforeClose(tab)) {
            updateSaveState(id, saveFailed = true)
            return false
        }
        val wasActive = tab.id == activeTabId
        tab.key?.let { closedKeys.addLast(it) }
        _tabs.removeAt(idx)
        if (_tabs.isEmpty()) {
            newEmptyTab(title = emptyTitle)
        } else if (wasActive) {
            activeTabId = _tabs[idx.coerceAtMost(_tabs.lastIndex)].id
        }
        return true
    }
}
