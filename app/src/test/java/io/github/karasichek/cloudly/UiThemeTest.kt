package io.github.karasichek.cloudly

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import io.github.karasichek.cloudly.data.I18n
import io.github.karasichek.cloudly.ui.theme.GoogleSansFlex
import io.github.karasichek.cloudly.ui.theme.JetBrainsMono
import io.github.karasichek.cloudly.ui.theme.Looks
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.OcMotion
import io.github.karasichek.cloudly.ui.theme.Onest
import io.github.karasichek.cloudly.ui.theme.SerifFamily
import io.github.karasichek.cloudly.ui.theme.cyrillic
import io.github.karasichek.cloudly.ui.theme.lookScheme
import io.github.karasichek.cloudly.ui.theme.tintedOcColors
import io.github.karasichek.cloudly.ui.theme.tuned
import io.github.karasichek.cloudly.ui.theme.withAccent
import org.junit.Assert.assertEquals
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
        assertEquals(20f, Oc.snapRadius(20f).value)
        assertEquals(28f, Oc.snapRadius(30f).value)
    }

    @Test fun amoledIsDarkOnly() {
        val dark = Looks.cloud.dark.tuned(amoled = true, accentHex = "#4A7DFB")
        assertNotEquals(Color.Black, dark.bg)
        assertEquals(Color(0xFF4A7DFB), dark.accent)
        assertEquals(Looks.cloud.dark.text, dark.text)

        val light = Looks.cloud.light.tuned(amoled = true, accentHex = "#4A7DFB")
        assertNotEquals(Color.Black, light.bg)
        assertNotEquals(Color(0xFF4A7DFB), light.accent)
    }

    @Test fun materialSurfacesAreTintedNeverPureBlackOrWhite() {
        val dark = tintedOcColors(lookScheme(Looks.cloud.dark), dark = true, amoled = false, fallback = Looks.cloud.dark)
        assertNotEquals(Color.Black, dark.bg)
        assertNotEquals(Color.White, dark.bg)
        assertNotEquals(Looks.cloud.dark.bg, dark.bg)
        assertNotEquals(Color.Black, dark.surface)

        val amoled = tintedOcColors(lookScheme(Looks.cloud.dark), dark = true, amoled = true, fallback = Looks.cloud.dark)
        assertNotEquals(Color.Black, amoled.bg)
        assertNotEquals(Color.White, amoled.bg)
        assertNotEquals(Color.Black, amoled.surface)

        val light = tintedOcColors(lookScheme(Looks.cloud.light), dark = false, amoled = false, fallback = Looks.cloud.light)
        assertNotEquals(Color.White, light.bg)
        assertNotEquals(Color.Black, light.bg)
        assertNotEquals(Looks.cloud.light.bg, light.bg)
    }

    @Test fun accentOverridesTheScheme() {
        val base = lookScheme(Looks.cloud.dark)
        val tuned = base.withAccent("#4A7DFB")
        assertEquals(Color(0xFF4A7DFB), tuned.primary)
        assertEquals(Color(0xFF4A7DFB), tuned.secondary)
        assertEquals(base.primary, base.withAccent("not-a-color").primary)
    }

    @Test fun badAccentKeepsTheLooksOwn() {
        val original = Looks.cloud.dark
        val bad = original.tuned(amoled = false, accentHex = "not-a-color")
        assertEquals(original.accent, bad.accent)
        assertEquals(original.link, bad.link)
        assertEquals(original.danger, bad.danger)
    }

    @Test fun onlyTheTwoCloudDesignsRemain() {
        assertEquals("cloud", Looks.cloud.id)
        assertEquals("cloud", Looks.cloudClassic.id)
        assertNotEquals(Looks.cloud.dark.bg, Looks.cloud.light.bg)
        assertNotEquals(Looks.cloudClassic.dark.bg, Looks.cloud.dark.bg)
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
