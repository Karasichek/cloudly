package io.github.karasichek.cloudly.data

import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Whether cloudly is the phone's default digital assistant, and opening the system screen that chooses it. */
object DefaultAssistant {
    /** Package of a flattened component ("pkg/pkg.Class"); "" when there is none. */
    fun pkgOf(flattened: String?): String = flattened.orEmpty().substringBefore('/')

    fun isDefault(ctx: Context): Boolean {
        val pkg = ctx.packageName
        val cr = ctx.contentResolver
        fun secure(key: String) = runCatching { Settings.Secure.getString(cr, key) }.getOrNull()
        return pkgOf(secure("assistant")) == pkg ||
            pkgOf(secure("voice_interaction_service")) == pkg
    }

    /** Opens Android's assistant picker (voice-input settings, else the default-apps list, else Settings). */
    fun openSettings(ctx: Context): Boolean {
        val actions = listOf(
            Settings.ACTION_VOICE_INPUT_SETTINGS,
            "android.settings.MANAGE_DEFAULT_APPS_SETTINGS",
            Settings.ACTION_SETTINGS,
        )
        for (action in actions) {
            val i = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolves = runCatching { ctx.packageManager.resolveActivity(i, 0) }.getOrNull() != null
            if (resolves && runCatching { ctx.startActivity(i) }.isSuccess) return true
        }
        return false
    }
}
