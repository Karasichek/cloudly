package io.github.karasichek.sprout.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.karasichek.sprout.Graph
import io.github.karasichek.sprout.data.Prefs
import io.github.karasichek.sprout.ui.screens.EditionScreen
import io.github.karasichek.sprout.ui.screens.ThemesScreen
import io.github.karasichek.sprout.ui.theme.OcTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Robolectric checks for the two cloud designs: the screen renders, and the switch really changes the look. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h923dp-420dpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
class CloudDesignTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun wire(style: String): Prefs {
        val a = compose.activity.application
        Graph.app = a
        return Prefs(a).apply { colorMode = "dark"; cloudStyle = style }.also { Graph.prefs = it }
    }

    @Test fun editionScreenStartsOnClassicAndSwitchesToNew() {
        val prefs = wire("classic")
        compose.setContent { OcTheme { EditionScreen(Nav()) } }
        compose.waitForIdle()
        compose.onNodeWithText("Interface").assertIsDisplayed()
        compose.onNodeWithText("sprout classic").assertExists()

        compose.onNodeWithText("New").performClick()
        compose.waitForIdle()
        assertEquals("new", prefs.cloudStyle)
    }

    @Test fun editionScreenStartsOnNewAndSwitchesToClassic() {
        val prefs = wire("new")
        compose.setContent { OcTheme { EditionScreen(Nav()) } }
        compose.waitForIdle()
        compose.onNodeWithText("sprout").assertExists()

        compose.onNodeWithText("Classic").performClick()
        compose.waitForIdle()
        assertEquals("classic", prefs.cloudStyle)
    }

    @Test fun accentRowOpensThePicker() {
        wire("new")
        compose.setContent { OcTheme { ThemesScreen(Nav()) } }
        compose.waitForIdle()
        compose.onNodeWithText("Accent color").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Coral").assertExists()
    }
}
