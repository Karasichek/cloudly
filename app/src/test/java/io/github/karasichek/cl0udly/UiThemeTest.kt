package io.github.karasichek.cl0udly

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import io.github.karasichek.cl0udly.data.I18n
import io.github.karasichek.cl0udly.ui.theme.GoogleSansFlex
import io.github.karasichek.cl0udly.ui.theme.JetBrainsMono
import io.github.karasichek.cl0udly.ui.theme.Looks
import io.github.karasichek.cl0udly.ui.theme.Oc
import io.github.karasichek.cl0udly.ui.theme.OcMotion
import io.github.karasichek.cl0udly.ui.theme.Onest
import io.github.karasichek.cl0udly.ui.theme.SerifFamily
import io.github.karasichek.cl0udly.ui.theme.claudeTop
import io.github.karasichek.cl0udly.ui.theme.cyrillic
import io.github.karasichek.cl0udly.ui.theme.kimiLike
import io.github.karasichek.cl0udly.ui.theme.tuned
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Layer 4: the design tokens — radius scale, palettes, looks and motion. */
class UiThemeTest {
    @Test fun cornersSnapToTheExpressiveScale() {
        assertEquals(0f, Oc.snapRadius(0f).value)
        assertEquals(0f, Oc.snapRadius(0.5f).value)
        assertEquals(4f, Oc.snapRadius(3f).value)
        assertEquals(8f, Oc.snapRadius(7f).value)
        assertEquals(12f, Oc.snapRadius(11f).value)
        assertEquals(16f, Oc.snapRadius(20f).value)
        assertEquals(28f, Oc.snapRadius(30f).value)
    }

    @Test fun amoledIsDarkOnly() {
        val dark = Looks.cloud.dark.tuned(amoled = true, accentHex = "#4A7DFB")
        assertEquals(Color.Black, dark.bg)
        assertEquals(Color(0xFF4A7DFB), dark.accent)
        assertEquals(Looks.cloud.dark.text, dark.text)

        val light = Looks.cloud.light.tuned(amoled = true, accentHex = "#4A7DFB")
        assertNotEquals(Color.Black, light.bg)
        assertNotEquals(Color(0xFF4A7DFB), light.accent)
    }

    @Test fun badAccentKeepsTheLooksOwn() {
        val original = Looks.cloud.dark
        val bad = original.tuned(amoled = false, accentHex = "not-a-color")
        assertEquals(original.accent, bad.accent)
        assertEquals(original.link, bad.link)
        assertEquals(original.danger, bad.danger)
    }

    @Test fun lookIdsAndGroupings() {
        assertEquals("cloud", Looks.of("no-such-look").id)
        assertEquals("cloud", Looks.of("kimi").id)
        assertTrue("cloud".kimiLike)
        assertTrue("kimi".kimiLike)
        assertFalse("claude".kimiLike)
        assertTrue(Looks.cloud.dark.claudeTop != Looks.cloud.light.claudeTop)
    }

    @Test fun spatialSpringsOvershootAndEffectsDoNot() {
        val spatial = OcMotion.spatial<Float>()
        val fast = OcMotion.fast<Float>()
        val effects = OcMotion.effects<Float>()
        assertEquals(0.9f, spatial.dampingRatio, 0.0001f)
        assertEquals(700f, spatial.stiffness, 0.0001f)
        assertEquals(0.9f, fast.dampingRatio, 0.0001f)
        assertEquals(1400f, fast.stiffness, 0.0001f)
        assertEquals(1f, effects.dampingRatio, 0.0001f)
        assertEquals(1600f, effects.stiffness, 0.0001f)
    }

    @Test fun russianUsesOnestForSansFamiliesOnly() {
        val lang = I18n.lang
        try {
            I18n.lang = "en"
            assertEquals(GoogleSansFlex, cyrillic(GoogleSansFlex))
            assertEquals(FontFamily.Default, cyrillic(FontFamily.Default))
            I18n.lang = "ru"
            assertEquals(Onest, cyrillic(GoogleSansFlex))
            assertEquals(Onest, cyrillic(FontFamily.Default))
            assertEquals(SerifFamily, cyrillic(SerifFamily))
            assertEquals(JetBrainsMono, cyrillic(JetBrainsMono))
            assertEquals(FontFamily.Monospace, cyrillic(FontFamily.Monospace))
            assertEquals(Onest, cyrillic(Onest))
        } finally { I18n.lang = lang }
    }
}
