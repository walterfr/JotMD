package io.github.walterfr.jotmd

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import io.github.walterfr.jotmd.core.UpdateCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * OTA do APK do GitHub: baixa `jotmd-android-X.apk` do release, confere o SHA-256 e
 * entrega ao [PackageInstaller]. O Android ainda exige a mesma assinatura do app instalado.
 */
object AppUpdater {
    const val enabled = true
    private const val ACTION_STATUS = "io.github.walterfr.jotmd.UPDATE_STATUS"

    suspend fun install(context: Context, release: UpdateCheck.Release) {
        val app = context.applicationContext
        val pm = app.packageManager
        if (!pm.canRequestPackageInstalls()) {
            app.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            throw IOException("permita instalar apps desta fonte e tente de novo")
        }
        val name = "jotmd-android-${release.version}.apk"
        withContext(Dispatchers.IO) {
            val dir = File(app.cacheDir, "updates").apply { deleteRecursively() }
            val apk = UpdateCheck.download(release, name, File(dir, name))
            val installer = pm.packageInstaller
            val sessionId = installer.createSession(
                PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL),
            )
            installer.openSession(sessionId).use { session ->
                session.openWrite(name, 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                runCatching { app.unregisterReceiver(StatusReceiver) }
                ContextCompat.registerReceiver(app, StatusReceiver, IntentFilter(ACTION_STATUS), ContextCompat.RECEIVER_NOT_EXPORTED)
                val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                val pending = PendingIntent.getBroadcast(
                    app,
                    sessionId,
                    Intent(ACTION_STATUS).setPackage(app.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or mutable,
                )
                session.commit(pending.intentSender)
            }
        }
    }

    /** O sistema pede confirmação do usuário; abre a tela de instalação dele. */
    private object StatusReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else {
                runCatching { context.unregisterReceiver(this) }
            }
        }
    }
}
