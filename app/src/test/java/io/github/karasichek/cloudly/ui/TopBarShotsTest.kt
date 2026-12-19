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
import io.github.karasichek.cloudly.ui.components.ComposerState
import io.github.karasichek.cloudly.ui.screens.ComposerChips
import io.github.karasichek.cloudly.ui.screens.HomeTopBar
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
 * The home screen's top bar with a long model name, and the folder and branch over the input, at a narrow
 * phone width (360 dp) and an ordinary one (411 dp). Pictures go to app/build/shots. Graph gets only the
 * pieces the bar reads; nothing is started.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class)
class TopBarShotsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun wire() = wireShots(compose.activity) {
        colorMode = "dark"; modelId = "DeepSeek V3.2 Exp Thinking Free"; providerId = "opencode"
    }

    private fun shot(name: String) {
        wire()
        compose.setContent {
            OcTheme {
                Column(Modifier.fillMaxWidth().background(Oc.c.bg)) {
                    HomeTopBar(ComposerState(), Nav(), ghost = false, onMenu = {}) {}
                    Spacer(Modifier.height(24.dp))
                    ComposerChips("/home/work", git = false) {}
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
        compose.waitForIdle()
        saveShot(compose, File("build/shots"), name)
    }

    @Test @Config(qualifiers = "w360dp-h780dp-xxhdpi")
    fun narrow() = shot("topbar-360dp")

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun normal() = shot("topbar-411dp")
}
