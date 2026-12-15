package io.github.karasichek.cloudly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.karasichek.cloudly.data.Attachment
import io.github.karasichek.cloudly.data.CHAT_DIR
import io.github.karasichek.cloudly.ui.components.ComposerHost
import io.github.karasichek.cloudly.ui.components.rememberComposerState
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.OcTheme
import kotlinx.coroutines.launch

class AssistActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OcTheme {
                val c = Oc.c
                val state = rememberComposerState()
                val scope = rememberCoroutineScope()
                val ctx = androidx.compose.ui.platform.LocalContext.current
                LaunchedEffect(Unit) { io.github.karasichek.cloudly.data.Memory.sync() }
                // the screen the assistant was invoked from (VoiceInteractionSession screenshot):
                // it lands in the usual attachment strip above the input — tap to view it,
                // the cross removes it, and on send it goes with the message like any picture
                val shotUri = intent?.getStringExtra("screenshot_uri")
                LaunchedEffect(shotUri) {
                    if (!shotUri.isNullOrBlank()) {
                        state.attachments.add(0, Attachment(android.net.Uri.parse(shotUri), "image/png", "screen.png"))
                    }
                }
                Box(Modifier.fillMaxSize().background(Color.Transparent)) {
                    Box(
                        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { finish() }
                    )
                    Column(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .navigationBarsPadding().imePadding().padding(horizontal = 8.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(c.surface.copy(alpha = 0.96f))
                    ) {
                        ComposerHost(
                            state = state,
                            nav = null,
                            busy = false,
                            placeholder = "Ask cloudly…",
                            floating = true,
                            onSend = {
                                val text = state.text.trim()
                                val atts = state.attachments.toList()
                                state.clear()
                                scope.launch {
                                    runCatching {
                                        val dir = if (Graph.devices.isRemote) Graph.prefs.currentDir else CHAT_DIR
                                        if (!Graph.devices.isRemote) Graph.paths.host(dir).mkdirs()
                                        val s = Graph.chats.createSession(dir)
                                        Graph.chats.send(ctx, s.id, text, atts)
                                        Graph.chats.openRequest.value = s.id
                                        val i = android.content.Intent(ctx, MainActivity::class.java)
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                            .putExtra("session", s.id)
                                        ctx.startActivity(i)
                                    }.onFailure { Graph.chats.toasts.tryEmit(it.message ?: "Send failed") }
                                    finish()
                                }
                            },
                            onStop = {},
                        )
                    }
                }
            }
        }
    }
}
