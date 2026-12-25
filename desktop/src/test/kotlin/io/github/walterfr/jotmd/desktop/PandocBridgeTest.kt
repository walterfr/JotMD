package io.github.walterfr.jotmd.desktop

import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PandocBridgeTest {

    @Test
    fun `detectPandoc extrai versao do stdout quando codigo de saida e zero`() {
        var capturedArgs: List<String>? = null
        var capturedDir: Path? = Path.of("nao-nulo")
        var capturedTimeout = -1L

        val info = detectPandoc(executable = "custom-pandoc") { args, workingDir, timeout ->
            capturedArgs = args
            capturedDir = workingDir
            capturedTimeout = timeout
            ProcessResult(
                exitCode = 0,
                stdout = "pandoc 3.1.11\nFeatures: +server +lua\n",
                stderr = "",
            )
        }

        assertNotNull(info)
        assertEquals("custom-pandoc", info.executable)
        assertEquals("3.1.11", info.version)
        assertEquals(listOf("custom-pandoc", "--version"), capturedArgs)
        assertNull(capturedDir)
        assertEquals(5L, capturedTimeout)
    }

    @Test
    fun `detectPandoc usa primeira linha aparada se padrao de versao nao casar`() {
        val info = detectPandoc { _, _, _ ->
            ProcessResult(exitCode = 0, stdout = "  3.2-dev  \nCopyright\n", stderr = "")
        }

        assertNotNull(info)
        assertEquals("3.2-dev", info.version)
    }

    @Test
    fun `detectPandoc retorna null quando binario esta ausente`() {
        val info = detectPandoc { _, _, _ ->
            throw IOException("Cannot run program \"pandoc\": error=2")
        }

        assertNull(info)
    }

    @Test
    fun `detectPandoc retorna null quando codigo de saida nao e zero`() {
        val info = detectPandoc { _, _, _ ->
            ProcessResult(exitCode = 1, stdout = "", stderr = "erro")
        }

        assertNull(info)
    }

    @Test
    fun `exportWithPandoc passa argv exato, grava UTF-8 intacto e limpa temporario no sucesso`(@TempDir dir: Path) {
        val markdown = "# Título com Ação\n\nTexto em português: çãõé — 🚀\n"
        val outputPath = dir.resolve("saida.docx")
        val workDir = dir.resolve("projeto").also { Files.createDirectories(it) }

        var capturedArgs: List<String> = emptyList()
        var capturedWorkDir: Path? = null
        var capturedTimeout = -1L
        var capturedTempFile: Path? = null
        var capturedTempContent: String? = null

        val result = exportWithPandoc(
            markdown = markdown,
            outputPath = outputPath,
            format = PandocFormat.DOCX,
            executable = "pandoc",
            workingDir = workDir,
        ) { args, wd, timeout ->
            capturedArgs = args
            capturedWorkDir = wd
            capturedTimeout = timeout
            val tempPath = Path.of(args.last())
            capturedTempFile = tempPath
            assertTrue(Files.exists(tempPath), "Arquivo temporário deve existir durante a execução")
            capturedTempContent = Files.readString(tempPath, StandardCharsets.UTF_8)
            ProcessResult(exitCode = 0, stdout = "", stderr = "")
        }

        assertTrue(result.isSuccess)
        assertEquals(outputPath, result.getOrNull())
        assertEquals(workDir, capturedWorkDir)
        assertEquals(30L, capturedTimeout)
        val tempFile = assertNotNull(capturedTempFile)
        assertEquals(
            listOf(
                "pandoc",
                "--from=gfm",
                "--to=docx",
                "--output=${outputPath.toAbsolutePath()}",
                tempFile.toAbsolutePath().toString(),
            ),
            capturedArgs,
        )
        assertEquals(markdown, capturedTempContent)
        assertFalse(Files.exists(tempFile), "Arquivo temporário deve ser removido após sucesso")
    }

    @Test
    fun `exportWithPandoc limpa temporario e propaga erro quando pandoc falha`(@TempDir dir: Path) {
        val outputPath = dir.resolve("livro.epub")
        var tempFile: Path? = null

        val result = exportWithPandoc(
            markdown = "# Capítulo",
            outputPath = outputPath,
            format = PandocFormat.EPUB,
        ) { args, _, _ ->
            tempFile = Path.of(args.last())
            assertTrue(Files.exists(tempFile!!))
            ProcessResult(exitCode = 2, stdout = "", stderr = "pandoc: falha de conversão")
        }

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertEquals("pandoc: falha de conversão", error.message)
        assertFalse(Files.exists(assertNotNull(tempFile)), "Arquivo temporário deve ser removido após falha")
    }

    @Test
    fun `exportWithPandoc limpa temporario e captura IOException quando binario falha ao iniciar`(@TempDir dir: Path) {
        val outputPath = dir.resolve("nota.odt")
        var tempFile: Path? = null

        val result = exportWithPandoc(
            markdown = "conteúdo",
            outputPath = outputPath,
            format = PandocFormat.ODT,
        ) { args, _, _ ->
            tempFile = Path.of(args.last())
            throw IOException("CreateProcess error=2")
        }

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IOException)
        assertFalse(Files.exists(assertNotNull(tempFile)))
    }

    @Test
    fun `exportWithPandoc suporta espacos e caracteres especiais em outputPath sem shell`(@TempDir dir: Path) {
        val outputPath = dir.resolve("pasta com espaços & (teste)/nota 'final' [v2].tex")
        var capturedArgs: List<String> = emptyList()

        val result = exportWithPandoc(
            markdown = "# LaTeX",
            outputPath = outputPath,
            format = PandocFormat.LATEX,
        ) { args, _, _ ->
            capturedArgs = args
            ProcessResult(exitCode = 0, stdout = "", stderr = "")
        }

        assertTrue(result.isSuccess)
        assertTrue(Files.isDirectory(outputPath.parent), "Diretório pai deve ser criado automaticamente")
        assertEquals("--to=latex", capturedArgs[2])
        assertEquals("--output=${outputPath.toAbsolutePath()}", capturedArgs[3])
    }
}
