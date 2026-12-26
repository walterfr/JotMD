package io.github.walterfr.jotmd.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Diálogo de atualização OTA (Android e Desktop). [newVersion] `null` = já na última versão.
 * [onInstall] `null` esconde o botão (ex.: Windows portátil, que só abre a página).
 */
@Composable
fun UpdateDialog(
    newVersion: String?,
    busy: Boolean,
    error: String?,
    onInstall: (() -> Unit)?,
    onReleaseNotes: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalJotStrings.current
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (newVersion != null) "${s.updateAvailable}: v$newVersion" else s.checkForUpdates) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    newVersion == null && error == null -> Text(s.upToDate)
                    busy -> {
                        Text(s.updateDownloading)
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                if (error != null) {
                    Text("${s.updateFailed}: $error", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (newVersion != null && onInstall != null) {
                TextButton(onClick = onInstall, enabled = !busy) { Text(s.updateInstall) }
            }
        },
        dismissButton = {
            if (newVersion != null) {
                TextButton(onClick = onReleaseNotes, enabled = !busy) { Text(s.releaseNotes) }
            }
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(if (newVersion != null) s.updateLater else s.close)
            }
        },
    )
}
