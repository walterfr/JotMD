package io.github.walterfr.jotmd

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import io.github.walterfr.jotmd.core.DecodedText
import io.github.walterfr.jotmd.core.decodeTextPreservingEncoding
import io.github.walterfr.jotmd.core.encodeTextPreservingCharset
import io.github.walterfr.jotmd.core.ensureFinalNewline
import java.io.IOException
import java.nio.charset.Charset

/**
 * Nome de exibição do arquivo. `uri.lastPathSegment` num URI de DocumentsUI é um
 * ID opaco ("msf:1000008159"), não o nome — visto no tablet.
 */
fun displayName(resolver: ContentResolver, uri: Uri): String? =
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()

/** Data de modificação e tamanho informados pelo provedor; cada campo é nulo se ele não informa. */
data class FileStamp(val modified: Long?, val size: Long?)

fun fileStamp(resolver: ContentResolver, uri: Uri): FileStamp? =
    runCatching {
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE,
        )
        resolver.query(uri, columns, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            fun long(column: String): Long? {
                val i = cursor.getColumnIndex(column)
                return if (i < 0 || cursor.isNull(i)) null else cursor.getLong(i)
            }
            val modified = long(DocumentsContract.Document.COLUMN_LAST_MODIFIED)?.takeIf { it > 0 }
            val size = long(DocumentsContract.Document.COLUMN_SIZE)
            if (modified == null && size == null) null else FileStamp(modified, size)
        }
    }.getOrNull()

/**
 * O arquivo mudou fora do app? Só quando o provedor informa carimbos e eles divergem; aí o
 * conteúdo desempata (provedor que atualiza a data com atraso, ou "touch", não é conflito).
 * Se não der para ler, assume que mudou.
 * ponytail: mudança externa com mesma data e mesmo tamanho passa; comparar sempre o conteúdo se aparecer.
 */
internal fun isExternalChange(
    known: FileStamp?,
    current: FileStamp?,
    lastSaved: String,
    readDisk: () -> String?,
): Boolean {
    if (known == null || current == null || known == current) return false
    val disk = readDisk() ?: return true
    return disk != lastSaved && disk != ensureFinalNewline(lastSaved)
}

/** O arquivo foi alterado fora do app desde a última leitura/gravação: nada foi escrito. */
class ExternalChangeException : IOException("arquivo alterado fora do app")

/** Conteúdo lido do disco, charset detectado e o carimbo de antes da leitura. */
class DiskSnapshot(val text: String, val stamp: FileStamp?, val charset: Charset = Charsets.UTF_8)

/** Lê o conteúdo de [uri] preservando o charset detectado (`UTF-8` ou `windows-1252`). */
fun readDecodedText(resolver: ContentResolver, uri: Uri): DecodedText? =
    runCatching {
        resolver.openInputStream(uri)?.use { it.readBytes() }?.let(::decodeTextPreservingEncoding)
    }.getOrNull()

/**
 * Arquivo aberto por SAF e o último texto que sabemos estar nele.
 *
 * [saveIfChanged] só escreve quando o texto difere do último gravado — abrir um
 * arquivo e não mexer nunca reescreve nada, e o autosave não regrava a cada
 * pausa se nada mudou. Usa modo `"rwt"` (com fallback para `"wt"` em provedores
 * que não aceitam `"rwt"`), grava no [charset] preservado do arquivo e chama `flush()`.
 */
class FileSession(
    private val resolver: ContentResolver,
    val uri: Uri,
    private var lastSaved: String,
    // Consultar antes de ler o conteúdo, para não perder uma mudança no meio da leitura.
    private var stamp: FileStamp? = fileStamp(resolver, uri),
    private var charset: Charset = Charsets.UTF_8,
) {
    @get:Synchronized
    val currentCharset: Charset
        get() = charset

    private fun readText(): String? = readDecodedText(resolver, uri)?.text

    @Synchronized
    fun isSaved(text: String): Boolean = text == lastSaved

    @Synchronized
    fun readDisk(): DiskSnapshot? {
        val before = fileStamp(resolver, uri)
        return readDecodedText(resolver, uri)?.let { DiskSnapshot(it.text, before, it.charset) }
    }

    /** Conteúdo novo se o arquivo mudou fora do app (e dá para ler), senão nulo. */
    @Synchronized
    fun externalChange(): DiskSnapshot? {
        val current = fileStamp(resolver, uri)
        var disk: DecodedText? = null
        if (!isExternalChange(stamp, current, lastSaved) { readDecodedText(resolver, uri)?.also { disk = it }?.text }) {
            if (current != null) stamp = current
            return null
        }
        return disk?.let { DiskSnapshot(it.text, current, it.charset) }
    }

    /** Passa a considerar [disk] como o conteúdo gravado (aba recarregada). */
    @Synchronized
    fun accept(disk: DiskSnapshot) {
        lastSaved = disk.text
        stamp = disk.stamp
        charset = disk.charset
    }

    /**
     * Grava [text] se mudou. Devolve true se escreveu. Lança em falha de E/S e
     * [ExternalChangeException] se o arquivo mudou fora do app; [force] grava mesmo assim.
     */
    // Sincronizado: a troca de arquivo grava na main enquanto o autosave pode
    // estar gravando em IO a mesma sessão.
    @Synchronized
    fun saveIfChanged(text: String, force: Boolean = false): Boolean {
        // Compara o texto do editor (sem a quebra final): abrir sem mexer continua sem regravar.
        if (!force && text == lastSaved) return false
        if (!force && isExternalChange(stamp, fileStamp(resolver, uri), lastSaved, ::readText)) {
            throw ExternalChangeException()
        }
        val bytes = if (insertFinalNewline) ensureFinalNewline(text) else text
        val encoded = encodeTextPreservingCharset(bytes, charset)
        val out = runCatching { resolver.openOutputStream(uri, "rwt") }.getOrNull()
            ?: resolver.openOutputStream(uri, "wt")
            ?: error("sem stream de escrita: $uri")
        out.use { stream ->
            stream.write(encoded.bytes)
            stream.flush()
        }
        charset = encoded.charset
        lastSaved = text
        stamp = fileStamp(resolver, uri)
        return true
    }

    companion object {
        /**
         * Preferência "Inserir nova linha no final ao salvar" (SharedPreferences do app).
         * ponytail: global do processo, todas as sessões gravam por aqui; vira parâmetro se surgir preferência por arquivo.
         */
        @Volatile
        var insertFinalNewline: Boolean = false
    }
}
