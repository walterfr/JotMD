package io.github.walterfr.jotmd.core

import java.util.Base64
import java.util.Collections

private const val FNV1A_32_OFFSET_BASIS: Int = 0x811C9DC5.toInt()
private const val FNV1A_32_PRIME: Int = 0x01000193

/** Posição de leitura persistida para uma nota, vinculada ao hash do conteúdo. */
data class ScrollPosition(
    val blockIndex: Int,
    val scrollOffsetPx: Int,
    val contentHash: Int,
)

/**
 * Hash FNV-1a de 32 bits determinístico sobre caracteres UTF-16 de [text],
 * estável entre reinícios da JVM para detectar alterações de conteúdo.
 */
fun contentFingerprint(text: String): Int {
    var hash = FNV1A_32_OFFSET_BASIS
    for (i in text.indices) {
        val code = text[i].code
        hash = (hash xor (code and 0xFF)) * FNV1A_32_PRIME
        hash = (hash xor ((code ushr 8) and 0xFF)) * FNV1A_32_PRIME
    }
    return hash
}

/**
 * Repositório em memória de posições de leitura com política LRU limitada a [maxEntries]
 * e serialização segura por linha com chave codificada em Base64 URL-safe.
 */
class ScrollPositionStore(private val maxEntries: Int = 100) {
    private val capacity = maxEntries.coerceAtLeast(0)
    private val positions = LinkedHashMap<String, ScrollPosition>()

    /** Registra ou atualiza a posição de leitura de [key], movendo-a para o topo de recência. */
    fun save(key: String, blockIndex: Int, scrollOffsetPx: Int, contentHash: Int) {
        if (key.isBlank() || capacity == 0) return
        val normalized = ScrollPosition(
            blockIndex = blockIndex.coerceAtLeast(0),
            scrollOffsetPx = scrollOffsetPx.coerceAtLeast(0),
            contentHash = contentHash,
        )
        positions.remove(key)
        positions[key] = normalized
        evictOldest()
    }

    /**
     * Recupera a posição salva para [key] somente se [currentContentHash] coincidir.
     * Atualiza a recência LRU em caso de acerto.
     */
    fun restore(key: String, currentContentHash: Int): ScrollPosition? {
        if (key.isBlank()) return null
        val found = positions[key] ?: return null
        if (found.contentHash != currentContentHash) return null
        positions.remove(key)
        positions[key] = found
        return found
    }

    /** Retorna cópia imutável das entradas preservando a ordem LRU (mais antiga primeiro). */
    fun entries(): Map<String, ScrollPosition> =
        Collections.unmodifiableMap(LinkedHashMap(positions))

    /** Serializa as posições no formato `<base64Key>\t<blockIndex>\t<scrollOffsetPx>\t<contentHash>`. */
    fun serialize(): String {
        if (positions.isEmpty()) return ""
        val encoder = Base64.getUrlEncoder().withoutPadding()
        return positions.entries.joinToString("\n") { (key, pos) ->
            val encodedKey = encoder.encodeToString(key.toByteArray(Charsets.UTF_8))
            "$encodedKey\t${pos.blockIndex}\t${pos.scrollOffsetPx}\t${pos.contentHash}"
        }
    }

    private fun evictOldest() {
        val iterator = positions.entries.iterator()
        while (positions.size > capacity && iterator.hasNext()) {
            iterator.next()
            iterator.remove()
        }
    }

    companion object {
        /** Reconstrói um [ScrollPositionStore] ignorando silenciosamente linhas inválidas. */
        fun parse(raw: String?, maxEntries: Int = 100): ScrollPositionStore {
            val store = ScrollPositionStore(maxEntries)
            if (raw.isNullOrBlank()) return store
            val decoder = Base64.getUrlDecoder()
            for (line in raw.lineSequence()) {
                if (line.isBlank()) continue
                val parts = line.split('\t')
                if (parts.size != 4) continue
                val key = try {
                    String(decoder.decode(parts[0]), Charsets.UTF_8)
                } catch (_: IllegalArgumentException) {
                    continue
                }
                if (key.isBlank()) continue
                val blockIndex = parts[1].toIntOrNull() ?: continue
                val scrollOffsetPx = parts[2].toIntOrNull() ?: continue
                val contentHash = parts[3].toIntOrNull() ?: continue
                store.save(key, blockIndex, scrollOffsetPx, contentHash)
            }
            return store
        }
    }
}

/**
 * Calcula o progresso de leitura em `[0f, 1f]` com base no último item visível.
 * Retorna `0f` para lista vazia e `1f` quando todos os itens couberem na tela ou o fim foi atingido.
 */
fun readingProgress(firstVisibleIndex: Int, visibleCount: Int, totalItems: Int): Float {
    if (totalItems <= 0) return 0f
    val first = firstVisibleIndex.coerceAtLeast(0)
    val visible = visibleCount.coerceAtLeast(0)
    if (totalItems <= visible || first + visible >= totalItems) return 1f
    return ((first + visible).toFloat() / totalItems.toFloat()).coerceIn(0f, 1f)
}
