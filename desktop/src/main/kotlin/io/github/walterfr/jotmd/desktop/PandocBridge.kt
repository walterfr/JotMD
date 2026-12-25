package io.github.walterfr.jotmd.desktop

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/** Formatos de saída suportados na integração opcional com o Pandoc. */
enum class PandocFormat(
    val id: String,
    val pandocTo: String,
    val extension: String,
    val label: String,
) {
    DOCX("docx", "docx", "docx", "Word (.docx)"),
    EPUB("epub", "epub", "epub", "EPUB (.epub)"),
    RTF("rtf", "rtf", "rtf", "RTF (.rtf)"),
    LATEX("latex", "latex", "tex", "LaTeX (.tex)"),
    ODT("odt", "odt", "odt", "OpenDocument (.odt)"),
}

/** Metadados do executável Pandoc detectado no sistema. */
data class PandocInfo(
    val executable: String,
    val version: String,
)

/** Resultado da execução direta de um processo externo. */
data class ProcessResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
)

typealias PandocRunner = (args: List<String>, workingDir: Path?, timeoutSeconds: Long) -> ProcessResult

private val PANDOC_VERSION_REGEX = Regex("""pandoc\s+([0-9][^\s]*)""")
private const val DETECT_TIMEOUT_SECONDS = 5L
private const val EXPORT_TIMEOUT_SECONDS = 30L
private const val MAX_CAPTURED_CHARS = 1024 * 1024

private fun readCappedUtf8(stream: java.io.InputStream): String {
    stream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
        val sb = StringBuilder()
        val buf = CharArray(8192)
        while (true) {
            val n = reader.read(buf)
            if (n < 0) break
            val room = MAX_CAPTURED_CHARS - sb.length
            if (room > 0) sb.append(buf, 0, minOf(n, room))
        }
        return sb.toString()
    }
}

/**
 * Executa [args] diretamente via [ProcessBuilder] sem shell intermediário,
 * drenando stdout e stderr em threads separadas para evitar deadlock.
 */
fun defaultPandocRunner(
    args: List<String>,
    workingDir: Path?,
    timeoutSeconds: Long,
): ProcessResult {
    val builder = ProcessBuilder(args)
    if (workingDir != null && Files.isDirectory(workingDir)) {
        builder.directory(workingDir.toFile())
    }
    val process = builder.start()
    var stdout = ""
    var stderr = ""
    val outThread = Thread {
        stdout = readCappedUtf8(process.inputStream)
    }.apply {
        isDaemon = true
        start()
    }
    val errThread = Thread {
        stderr = readCappedUtf8(process.errorStream)
    }.apply {
        isDaemon = true
        start()
    }

    val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
    if (!finished) {
        process.destroyForcibly()
        outThread.join(1_000)
        errThread.join(1_000)
        return ProcessResult(-1, "", "Timeout")
    }
    outThread.join()
    errThread.join()
    return ProcessResult(process.exitValue(), stdout, stderr)
}

/** Detecta se o Pandoc está disponível e extrai sua versão; retorna null se ausente ou com erro. */
fun detectPandoc(
    executable: String = "pandoc",
    runner: PandocRunner = ::defaultPandocRunner,
): PandocInfo? {
    val result = try {
        runner(listOf(executable, "--version"), null, DETECT_TIMEOUT_SECONDS)
    } catch (_: Exception) {
        return null
    }
    if (result.exitCode != 0) return null
    val firstLine = result.stdout.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    val version = PANDOC_VERSION_REGEX.find(result.stdout)?.groupValues?.get(1) ?: firstLine
    return PandocInfo(executable = executable, version = version)
}

/**
 * Exporta [markdown] para [outputPath] no formato [format] usando o Pandoc em modo GFM.
 * Grava um arquivo temporário UTF-8 e garante sua remoção ao final.
 */
fun exportWithPandoc(
    markdown: String,
    outputPath: Path,
    format: PandocFormat,
    executable: String = "pandoc",
    workingDir: Path? = null,
    runner: PandocRunner = ::defaultPandocRunner,
): Result<Path> = runCatching {
    val tempFile = Files.createTempFile("jotmd-pandoc-", ".md")
    try {
        Files.writeString(tempFile, markdown, StandardCharsets.UTF_8)
        outputPath.parent?.let(Files::createDirectories)
        val args = listOf(
            executable,
            "--from=gfm",
            "--to=${format.pandocTo}",
            "--output=${outputPath.toAbsolutePath()}",
            tempFile.toAbsolutePath().toString(),
        )
        val result = runner(args, workingDir, EXPORT_TIMEOUT_SECONDS)
        if (result.exitCode != 0) {
            throw IllegalStateException(
                result.stderr.ifBlank { result.stdout.ifBlank { "pandoc exit ${result.exitCode}" } },
            )
        }
        outputPath
    } finally {
        Files.deleteIfExists(tempFile)
    }
}
