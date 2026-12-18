package io.github.karasichek.cloudly

import android.app.Application
import io.github.karasichek.cloudly.data.Persona
import io.github.karasichek.cloudly.data.Prefs
import io.github.karasichek.cloudly.data.ThemeShare
import io.github.karasichek.cloudly.ui.screens.showSignInOffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Settings that outlive the UI: shared themes and the cloud's persona. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BackendSettingsTest {
    private lateinit var prefs: Prefs

    @Before fun wire() {
        prefs = Prefs(RuntimeEnvironment.getApplication())
        Graph.prefs = prefs
    }

    @Test fun signInOfferHidesOnceAProviderIsAdded() {
        assertTrue(showSignInOffer("", 0))
        assertFalse(showSignInOffer("", 1))
        assertFalse(showSignInOffer("", 3))
        assertFalse(showSignInOffer("github", 0))
        assertFalse(showSignInOffer("key", 1))
    }

    @Test fun themeRoundTripKeepsAppearanceAndDropsEdition() {
        prefs.colorMode = "dark"
        prefs.amoled = true
        prefs.accentColor = "#4A7DFB"
        prefs.replyFont = "serif"
        prefs.lineSpacing = "loose"
        prefs.chatDensity = "roomy"
        val exported = ThemeShare.export()
        assertFalse(exported.contains("edition"))

        prefs.colorMode = "system"
        prefs.amoled = false
        prefs.accentColor = ""
        prefs.replyFont = ""
        prefs.lineSpacing = ""
        prefs.chatDensity = ""
        assertTrue(ThemeShare.import(exported))
        assertEquals("dark", prefs.colorMode)
        assertTrue(prefs.amoled)
        assertEquals("#4A7DFB", prefs.accentColor)
        assertEquals("serif", prefs.replyFont)
        assertEquals("loose", prefs.lineSpacing)
        assertEquals("roomy", prefs.chatDensity)
    }

    @Test fun oldThemeWithEditionStillImportsTheRest() {
        assertTrue(ThemeShare.import("""cloudly-theme:{"edition":"kimi","colorMode":"light","amoled":true}"""))
        assertEquals("light", prefs.colorMode)
        assertTrue(prefs.amoled)
    }

    @Test fun invalidThemeIsRejected() {
        assertFalse(ThemeShare.import("not a cloudly theme"))
    }

    @Test fun personaFollowsItsOwnSwitchOnly() {
        prefs.mascotPersona = false
        assertFalse(Persona.on)
        prefs.mascotPersona = true
        assertTrue(Persona.on)
    }
}
