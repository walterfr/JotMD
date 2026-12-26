package io.github.walterfr.jotmd

import android.content.Context
import io.github.walterfr.jotmd.core.UpdateCheck

/** Builds debug/release (F-Droid): sem atualização OTA nem permissão de rede. */
object AppUpdater {
    const val enabled = false

    suspend fun install(context: Context, release: UpdateCheck.Release): Unit = Unit
}
