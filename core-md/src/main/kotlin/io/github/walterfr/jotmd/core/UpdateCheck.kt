package io.github.walterfr.jotmd.core

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Atualização OTA a partir dos GitHub Releases de `walterfr/JotMD`.
 *
 * Só as builds distribuídas pelo GitHub/itch/winget usam isto: o APK do F-Droid é
 * construído sem a parte Android (build type `github`) e sem permissão de rede.
 */
object UpdateCheck {
    const val LATEST_API = "https://api.github.com/repos/walterfr/JotMD/releases/latest"
    const val DOWNLOAD_PREFIX = "https://github.com/walterfr/JotMD/releases/download/"
    const val SUMS_FILE = "SHA256SUMS.txt"
    private const val MAX_JSON = 1 shl 20
    private const val MAX_ASSET = 256L shl 20

    data class Release(val version: String, val pageUrl: String, val assets: Map<String, String>)

    /** Lê `tag_name` e os `browser_download_url` da resposta JSON; descarta URLs fora do repo. */
    fun parseRelease(json: String): Release? {
        val tag = Regex(""""tag_name"\s*:\s*"v?([0-9]+(?:\.[0-9]+){1,3})"""").find(json)?.groupValues?.get(1)
            ?: return null
        val assets = Regex(""""browser_download_url"\s*:\s*"([^"]+)"""").findAll(json)
            .map { it.groupValues[1] }
            .filter { it.startsWith(DOWNLOAD_PREFIX) && !it.contains("..") }
            .associateBy { it.substringAfterLast('/') }
        return Release(tag, "https://github.com/walterfr/JotMD/releases/tag/v$tag", assets)
    }

    /** `true` se [candidate] (x.y.z) for maior que [current]; sufixos não numéricos são ignorados. */
    fun isNewer(current: String, candidate: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(current)
        val b = parts(candidate)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return y > x
        }
        return false
    }

    /** Hash de [fileName] numa linha `sha256  nome` do `SHA256SUMS.txt`. */
    fun sha256For(sums: String, fileName: String): String? = sums.lineSequence()
        .map { it.trim().split(Regex("\\s+"), limit = 2) }
        .firstOrNull { it.size == 2 && it[1].removePrefix("*") == fileName && it[0].matches(Regex("[0-9a-fA-F]{64}")) }
        ?.get(0)?.lowercase()

    /** Consulta o último release; `null` em erro de rede ou resposta inválida. */
    fun fetchLatest(): Release? = runCatching { parseRelease(String(get(LATEST_API, MAX_JSON.toLong()), Charsets.UTF_8)) }
        .getOrNull()

    /**
     * Baixa [assetName] do [release] para [dest] e confere o SHA-256 publicado no mesmo
     * release. Arquivo inválido é apagado e gera [IOException].
     */
    fun download(release: Release, assetName: String, dest: File): File {
        val url = release.assets[assetName] ?: throw IOException("asset ausente: $assetName")
        val sumsUrl = release.assets[SUMS_FILE] ?: throw IOException("$SUMS_FILE ausente")
        val expected = sha256For(String(get(sumsUrl, MAX_JSON.toLong()), Charsets.UTF_8), assetName)
            ?: throw IOException("hash ausente: $assetName")
        dest.parentFile?.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256")
        open(url).inputStream.use { input ->
            dest.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > MAX_ASSET) throw IOException("download grande demais")
                    digest.update(buf, 0, n)
                    out.write(buf, 0, n)
                }
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (actual != expected) {
            dest.delete()
            throw IOException("SHA-256 não confere")
        }
        return dest
    }

    private fun open(url: String): HttpURLConnection {
        require(url.startsWith("https://")) { "só https" }
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "JotMD-updater")
        if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
        return conn
    }

    private fun get(url: String, max: Long): ByteArray = open(url).inputStream.use { input ->
        val bytes = input.readNBytesCompat(max + 1)
        if (bytes.size > max) throw IOException("resposta grande demais")
        bytes
    }

    // `readNBytes` só existe a partir da API 33 no Android.
    private fun java.io.InputStream.readNBytesCompat(limit: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (out.size() < limit) {
            val n = read(buf, 0, minOf(buf.size.toLong(), limit - out.size()).toInt())
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
