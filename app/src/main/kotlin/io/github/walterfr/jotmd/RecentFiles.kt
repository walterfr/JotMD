package io.github.walterfr.jotmd

import android.content.SharedPreferences

/** Arquivo aberto recentemente por SAF (menu "Arquivos recentes" do Typora). */
data class RecentFile(val uri: String, val name: String)

const val RECENT_FILES_MAX = 10
private const val PREF_RECENT_FILES = "recent_files"

/** Põe [entry] no topo, sem duplicar o URI, limitado a [max]. */
fun pushRecentFile(list: List<RecentFile>, entry: RecentFile, max: Int = RECENT_FILES_MAX): List<RecentFile> =
    (listOf(entry) + list.filter { it.uri != entry.uri }).take(max)

/** Tira [uri] da lista (ex.: arquivo apagado ou sem permissão). */
fun removeRecentFile(list: List<RecentFile>, uri: String): List<RecentFile> = list.filter { it.uri != uri }

// Uma linha por arquivo, "uri\tnome". URI SAF não tem tab nem quebra; o nome é saneado.
fun encodeRecentFiles(list: List<RecentFile>): String =
    list.joinToString("\n") { "${it.uri}\t${it.name.replace('\t', ' ').replace('\n', ' ')}" }

fun decodeRecentFiles(raw: String?): List<RecentFile> {
    if (raw.isNullOrBlank()) return emptyList()
    val decoded = raw.lineSequence().mapNotNull { line ->
        val uri = line.substringBefore('\t').trim()
        if (uri.isEmpty()) null else RecentFile(uri, line.substringAfter('\t', uri).ifBlank { uri })
    }
    return decoded.fold(emptyList<RecentFile>()) { acc, f -> if (acc.any { it.uri == f.uri }) acc else acc + f }
        .take(RECENT_FILES_MAX)
}

fun loadRecentFiles(prefs: SharedPreferences): List<RecentFile> =
    decodeRecentFiles(runCatching { prefs.getString(PREF_RECENT_FILES, null) }.getOrNull())

fun saveRecentFiles(prefs: SharedPreferences, list: List<RecentFile>) {
    prefs.edit().putString(PREF_RECENT_FILES, encodeRecentFiles(list)).apply()
}
