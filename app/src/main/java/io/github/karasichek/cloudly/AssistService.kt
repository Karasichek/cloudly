package io.github.karasichek.cloudly

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

// Registered in the manifest as a VoiceInteractionService: only then Android offers
// cloudly in Settings > Default apps > Digital assistant app. Showing a session
// opens the existing AssistActivity composer; when the user allowed screenshots
// ("Use screenshot" in the assistant settings), the session first receives the
// screen the assistant was invoked from and hands it to the activity as an attachment.
class CloudlyVoiceInteractionService : VoiceInteractionService()

class CloudlySessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession =
        Session(this)
}

private class Session(private val appCtx: Context) : VoiceInteractionSession(appCtx) {
    private var opened = false
    private var shotUri: String? = null

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        if (showFlags and SHOW_WITH_SCREENSHOT == 0) {
            open()
        } else {
            // the screenshot arrives via onHandleScreenshot; open right away if it never comes
            Handler(Looper.getMainLooper()).postDelayed({ open() }, 1200)
        }
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        // a content:// uri, not file://: the image viewer reads file:// as a guest-Linux path
        shotUri = screenshot?.let { bmp ->
            runCatching {
                val dir = File(appCtx.cacheDir, "assist").apply { mkdirs() }
                val f = File(dir, "screen.png")
                FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (f.exists() && f.length() > 0) FileProvider.getUriForFile(appCtx, appCtx.packageName + ".files", f).toString() else null
            }.getOrNull()
        }
        open()
    }

    private fun open() {
        if (opened) return
        opened = true
        runCatching {
            appCtx.startActivity(
                Intent(appCtx, AssistActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("screenshot_uri", shotUri)
            )
        }
        hide()
    }
}
