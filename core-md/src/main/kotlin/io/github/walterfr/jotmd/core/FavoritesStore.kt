package io.github.walterfr.jotmd.core

/**
 * Alterna a presença de [key] em [favorites] preservando a ordem do [LinkedHashSet].
 * Chaves em branco são ignoradas e retornam [favorites] inalterado.
 */
fun toggleFavorite(favorites: Set<String>, key: String): Set<String> {
    if (key.isBlank()) return favorites
    val updated = LinkedHashSet(favorites)
    if (!updated.remove(key)) {
        updated.add(key)
    }
    return updated
}

/** Serializa [favorites] uma chave por linha, descartando entradas em branco. */
fun serializeFavorites(favorites: Set<String>): String =
    favorites.asSequence()
        .filter { it.isNotBlank() }
        .joinToString("\n")

/** Faz o parse de favoritos separados por `\n` ou `\r\n`, aplicando trim e preservando ordem. */
fun parseFavorites(raw: String?): Set<String> {
    if (raw.isNullOrBlank()) return linkedSetOf()
    return raw.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toCollection(LinkedHashSet())
}
