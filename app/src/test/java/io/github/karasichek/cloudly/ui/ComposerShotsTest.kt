package io.github.karasichek.cloudly.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import io.github.karasichek.cloudly.ui.components.ComposerHost
import io.github.karasichek.cloudly.ui.components.ComposerState
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.OcTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The cloudly input on a 1080px wide phone at 2.625 px per dp (a Pixel 9a), idle and open with a draft, to lay
 * next to the Claude app's screenshots pixel by pixel. Pictures go to app/build/shots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h923dp-420dpi")
class ComposerShotsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun wire() = wireShots(compose.activity) {
        colorMode = "dark"; modelId = "Sonnet 5.5"; providerId = "anthropic"; variant = "medium"; uiScale = "110"
    }

    private fun shot(name: String, text: String) {
        wire()
        val state = ComposerState().apply { input = androidx.compose.ui.text.input.TextFieldValue(text) }
        compose.setContent {
            OcTheme {
                Column(Modifier.fillMaxWidth().background(Oc.c.bg)) {
                    Spacer(Modifier.height(20.dp))
                    ComposerHost(state, Nav(), busy = false, onSend = {}, onStop = {}, placeholder = "Ask Claude", onVoice = {})
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
        compose.waitForIdle()
        saveShot(compose, File("build/shots"), name)
    }

    @Test fun idle() = shot("composer-idle", "")

    /** The install screen mid-way: the first stage done, the second running. */
    @Test fun setup() {
        wire()
        compose.setContent { OcTheme { io.github.karasichek.cloudly.ui.screens.SetupScreen(io.github.karasichek.cloudly.runtime.RuntimeState.Installing("Unpacking Ubuntu", 0.42f)) } }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(1500)
        saveShot(compose, File("build/shots"), "setup")
    }

    /** The opening, a frame every 16ms (60 Hz), as the Claude app's was taken apart from a screen recording. */
    @Test fun frames() {
        wire()
        val state = ComposerState()
        compose.setContent {
            OcTheme {
                Column(Modifier.fillMaxWidth().background(Oc.c.bg)) {
                    Spacer(Modifier.height(20.dp))
                    ComposerHost(state, Nav(), busy = false, onSend = {}, onStop = {}, placeholder = "Ask Claude", onVoice = {})
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        state.input = androidx.compose.ui.text.input.TextFieldValue("Hello")
        val dir = File("build/shots")
        for (i in 0..12) {
            compose.mainClock.advanceTimeByFrame()
            saveShot(compose, dir, "frame-%02d".format(i))
        }
    }

    @Test fun open() = shot("composer-open", "Hello")
}
