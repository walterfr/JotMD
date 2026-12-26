package io.github.walterfr.jotmd.desktop

import io.github.walterfr.jotmd.core.UpdateCheck
import java.io.File

/** OTA do Windows: baixa o `.msi` do release, confere o SHA-256 e abre o `msiexec`. */
internal object DesktopUpdater {
    /** Versão gravada pelo launcher do jpackage; `null` rodando pelo Gradle (sem OTA). */
    val currentVersion: String? = System.getProperty("jpackage.app-version")?.takeIf { it.isNotBlank() }

    /**
     * Instalado pelo MSI/EXE (Program Files ou `%LOCALAPPDATA%\Programs`): atualiza no lugar.
     * O `.zip` portátil só ganha o link para a página do release.
     */
    val installedViaMsi: Boolean = run {
        val appPath = System.getProperty("jpackage.app-path") ?: return@run false
        listOfNotNull(
            System.getenv("ProgramFiles"),
            System.getenv("ProgramW6432"),
            System.getenv("LOCALAPPDATA")?.let { "$it\\Programs" },
        ).any { appPath.startsWith(it, ignoreCase = true) }
    }

    /** Bloqueante (chamar em IO). Baixa, valida e inicia o instalador; o chamador fecha a janela. */
    fun downloadAndLaunch(release: UpdateCheck.Release) {
        val name = "jotmd-windows-${release.version}.msi"
        val dir = File(System.getProperty("java.io.tmpdir"), "jotmd-update").apply { deleteRecursively() }
        val msi = UpdateCheck.download(release, name, File(dir, name))
        // Sem shell: o caminho vai como argumento único.
        ProcessBuilder("msiexec", "/i", msi.absolutePath).start()
    }
}
