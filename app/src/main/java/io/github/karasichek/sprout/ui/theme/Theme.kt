package io.github.karasichek.sprout.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.karasichek.sprout.R
import androidx.compose.ui.unit.Density
import io.github.karasichek.sprout.Graph
import io.github.karasichek.sprout.data.I18n

@Immutable
class OcColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val text: Color,
    val textDim: Color,
    val border: Color,
    val accent: Color,
    val link: Color,
    val toggleOn: Color,
    val progressTrack: Color,
    val progressFill: Color,
    val danger: Color,
    val ok: Color,
    val warn: Color,
    val userBubble: Color,
    val codeBg: Color,
    val scrim: Color,
) {
    /** Fill of the message box and the controls that share its tonal surface. */
    val boxBar: Color get() = lerp(surfaceHigh, accent, if (isDark) 0.18f else 0.24f)
}

/**
 * Google Sans Flex (OFL), the Material 3 Expressive typeface: one variable file, the weight
 * picked from the `wght` axis so regular/medium/semibold/bold all come from the same source.
 */
private fun gsf(w: Int) = Font(
    R.font.google_sans_flex, FontWeight(w),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(w),
        FontVariation.Setting("ROND", 100f),
    ),
)
val GoogleSansFlex = FontFamily(gsf(400), gsf(500), gsf(600), gsf(700))

/** Headings and wordmarks: Google Sans Flex at WGHT 800 / ROND 100, with Gilroy (if the user accepted its EULA) and Onest as glyph fallbacks. */
val GoogleSansFlexHeavy: FontFamily by lazy { heavyFamily() }

/** Where the Gilroy free font is kept once the user accepts its EULA and it is downloaded. */
fun gilroyFile(): java.io.File = java.io.File(Graph.app.filesDir, "fonts/gilroy.otf")

/**
 * A single native typeface with a fallback chain (API 29+): Google Sans Flex 800 → Gilroy → Onest.
 * Compose's FontFamily matches one font by weight and never falls back per glyph, so the chain is built
 * on the platform side. Below 29 the plain variable font is used.
 */
private fun heavyFamily(): FontFamily = runCatching {
    if (android.os.Build.VERSION.SDK_INT < 29) return@runCatching FontFamily(gsf(800))
    val ctx = Graph.app
    val base = nativeFont(ctx, R.font.google_sans_flex, "'wght' 800, 'ROND' 100") ?: return@runCatching FontFamily(gsf(800))
    val chain = android.graphics.Typeface.CustomFallbackBuilder(android.graphics.fonts.FontFamily.Builder(base).build())
    val gilroy = gilroyFile()
    if (Graph.prefs.gilroyEula && gilroy.isFile) {
        android.graphics.fonts.Font.Builder(gilroy).build().let { chain.addCustomFallback(android.graphics.fonts.FontFamily.Builder(it).build()) }
    }
    nativeFont(ctx, R.font.onest, null)?.let { chain.addCustomFallback(android.graphics.fonts.FontFamily.Builder(it).build()) }
    androidx.compose.ui.text.font.FontFamily(chain.build())
}.getOrElse { FontFamily(gsf(800)) }

/**
 * Downloads the official Gilroy free archive and keeps ExtraBold for the fallback chain. Only called
 * after the user accepted the Radomir Tinkov free-font EULA; the font is licensed to that user, not
 * redistributed with the app.
 */
suspend fun installGilroy() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val ctx = Graph.app
    val zip = java.io.File(ctx.cacheDir, "Gilroy-FREE.zip")
    io.github.karasichek.sprout.runtime.Downloader.fetch("https://www.tinkov.info/downloads/Gilroy-FREE.zip", zip, null) { _, _ -> }
    val dest = gilroyFile()
    dest.parentFile?.mkdirs()
    var found = false
    java.util.zip.ZipInputStream(zip.inputStream().buffered()).use { zin ->
        var e = zin.nextEntry
        while (e != null && !found) {
            if (e.name.substringAfterLast('/') == "Gilroy-ExtraBold.otf") {
                dest.outputStream().use { zin.copyTo(it) }
                found = true
            }
            e = zin.nextEntry
        }
    }
    zip.delete()
    if (!found) { dest.delete(); error("The archive did not contain Gilroy-ExtraBold.otf") }
}

private fun nativeFont(ctx: android.content.Context, res: Int, variation: String?): android.graphics.fonts.Font? = runCatching {
    // shortcut: cached by resource id, not by font version; clear the app cache after changing a bundled font
    val f = java.io.File(ctx.cacheDir, "font-$res.ttf")
    if (!f.exists()) ctx.resources.openRawResource(res).use { input -> f.outputStream().use { input.copyTo(it) } }
    android.graphics.fonts.Font.Builder(f).apply { variation?.let { setFontVariationSettings(it) } }.build()
}.getOrNull()

private fun onest(w: Int) = Font(
    R.font.onest, FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)
val Onest = FontFamily(onest(400), onest(500), onest(600), onest(700))

internal fun cyrillic(base: FontFamily): FontFamily =
    if (I18n.ru && (base === GoogleSansFlex || base === FontFamily.Default)) Onest else base

/** Serif reply option: Source Serif 4 (OFL). */
val SerifFamily = FontFamily(
    Font(R.font.source_serif_regular, FontWeight.Normal),
    Font(R.font.source_serif_semibold, FontWeight.Medium),
    Font(R.font.source_serif_semibold, FontWeight.SemiBold),
    Font(R.font.source_serif_semibold, FontWeight.Bold),
)
val LocalOc = staticCompositionLocalOf { Looks.cloud.dark }

object Oc {
    val c: OcColors @Composable @ReadOnlyComposable get() = LocalOc.current

    /** sprout in the new design (paper and ink); false in sprout classic. */
    val almost: Boolean @Composable @ReadOnlyComposable get() = !Looks.classic

    val heading: FontFamily
        @Composable @ReadOnlyComposable get() = cyrillic(GoogleSansFlexHeavy)
    val body: FontFamily
        @Composable @ReadOnlyComposable get() = cyrillic(GoogleSansFlex)
    /** Reply font: the one picked in settings. */
    val reply: FontFamily
        @Composable @ReadOnlyComposable get() = when (Graph.prefs.replyFont) {
            "serif" -> SerifFamily
            "mono" -> JetBrainsMono
            else -> cyrillic(GoogleSansFlex)
        }
    /** Line spacing of replies from settings, as a factor. */
    val lineK: Float get() = when (Graph.prefs.lineSpacing) { "tight" -> 0.88f; "loose" -> 1.18f; else -> 1f }
    /** Small labels. */
    val label: FontFamily
        @Composable @ReadOnlyComposable get() = body
    val mono: FontFamily
        @Composable @ReadOnlyComposable get() = if (Graph.prefs.codeFont == "mono") FontFamily.Monospace else Oc.body

    /** M3 Expressive shape scale: none 0, XS 4, S 8, M 12, L 16, L-increased 20, XL 28, XL-increased 32, XXL 48. */
    fun snapRadius(dp: Float): Dp = when {
        dp <= 2f -> 0.dp
        dp <= 6f -> 4.dp
        dp <= 10f -> 8.dp
        dp <= 14f -> 12.dp
        dp <= 18f -> 16.dp
        dp <= 24f -> 20.dp
        dp <= 30f -> 28.dp
        dp <= 40f -> 32.dp
        else -> 48.dp
    }

    /** Corner radius on the M3 Expressive scale. */
    @Composable @ReadOnlyComposable
    fun round(r: Dp): RoundedCornerShape = RoundedCornerShape(snapRadius(r.value))

    /** Pills and round buttons. */
    val pill: Shape
        @Composable @ReadOnlyComposable get() = CircleShape
}

/** The accents offered in settings: (#RRGGBB, name); "" is the look's own. */
val ACCENTS = listOf("" to "Default", "#4A7DFB" to "Blue", "#8B7CF6" to "Violet", "#3FB98B" to "Green", "#E0A33A" to "Amber", "#E46AA0" to "Pink", "#D97757" to "Coral")

private fun parseHex(s: String): Color? = s.removePrefix("#").toLongOrNull(16)?.takeIf { s.length == 7 }?.let { Color(0xFF000000 or it) }

/** AMOLED (dark only) and the chosen accent laid over the look's palette. */
fun OcColors.tuned(amoled: Boolean, accentHex: String): OcColors {
    val black = amoled && isDark
    val a = parseHex(accentHex)?.let { if (isDark) it else lerp(it, Color.Black, 0.18f) }
    val ink = a ?: accent
    return OcColors(
        isDark = isDark,
        bg = if (black) lerp(Color.Black, ink, 0.06f) else bg,
        surface = if (black) lerp(Color.Black, ink, 0.09f) else surface,
        surfaceHigh = if (black) lerp(Color.Black, ink, 0.13f) else surfaceHigh,
        text = text, textDim = textDim,
        border = if (black) lerp(Color(0xFF26262A), ink, 0.12f) else border,
        accent = a ?: accent, link = a ?: link, toggleOn = a ?: toggleOn,
        progressTrack = progressTrack, progressFill = a ?: progressFill,
        danger = danger, ok = ok, warn = warn,
        userBubble = if (black) lerp(Color.Black, ink, 0.13f) else surfaceHigh,
        codeBg = if (black) lerp(Color.Black, ink, 0.09f) else surface,
        scrim = scrim,
    )
}

/** A Material color scheme seeded from a look palette, for when dynamic color is off or unavailable. */
fun lookScheme(c: OcColors): ColorScheme {
    val primary = c.accent
    val secondary = c.link
    val tertiary = c.ok
    val onPrimary = c.bg
    val onError = if (c.danger.luminance() > 0.55f) Color(0xFF1B1B1B) else Color.White
    return (if (c.isDark) darkColorScheme() else lightColorScheme()).copy(
        primary = primary, onPrimary = onPrimary, primaryContainer = lerp(c.surfaceHigh, primary, 0.28f),
        onPrimaryContainer = c.text, inversePrimary = primary,
        secondary = secondary, onSecondary = onPrimary, secondaryContainer = lerp(c.surfaceHigh, secondary, 0.22f),
        onSecondaryContainer = c.text,
        tertiary = tertiary, onTertiary = onPrimary, tertiaryContainer = lerp(c.surfaceHigh, tertiary, 0.22f),
        onTertiaryContainer = c.text,
        background = c.bg, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.surfaceHigh, onSurfaceVariant = c.textDim, surfaceTint = primary,
        inverseSurface = c.text, inverseOnSurface = c.bg,
        error = c.danger, onError = onError, errorContainer = lerp(c.surfaceHigh, c.danger, 0.25f),
        onErrorContainer = c.text,
        outline = c.border, outlineVariant = lerp(c.border, c.surface, 0.35f), scrim = c.scrim,
        surfaceBright = c.surfaceHigh, surfaceDim = c.bg,
        surfaceContainer = lerp(c.bg, c.surface, 0.5f), surfaceContainerHigh = c.surfaceHigh,
        surfaceContainerHighest = c.userBubble, surfaceContainerLow = c.surface,
        surfaceContainerLowest = c.bg,
    )
}

/** The user's own accent laid over a scheme (dynamic wallpaper or look palette). */
fun ColorScheme.withAccent(accentHex: String): ColorScheme {
    val a = parseHex(accentHex) ?: return this
    val ink = if (a.luminance() > 0.55f) Color(0xFF1C1B1F) else Color.White
    return copy(
        primary = a, onPrimary = ink,
        primaryContainer = lerp(a, surface, 0.55f), onPrimaryContainer = onSurface,
        secondary = a, onSecondary = ink, inversePrimary = a,
        surfaceTint = a,
    )
}

/**
 * Material colors with a touch of the theme's primary in every surface, so the page is never plain
 * black or white; AMOLED is a very deep tinted black rather than #000.
 */
fun tintedOcColors(scheme: ColorScheme, dark: Boolean, amoled: Boolean, fallback: OcColors): OcColors {
    val p = scheme.primary
    fun ink(base: Color, amount: Float) = if (amoled && dark) lerp(Color.Black, p, amount) else lerp(base, p, amount)
    val bg = ink(scheme.background, 0.07f)
    val surface = ink(scheme.surfaceContainerLow, 0.06f)
    val surfaceHigh = ink(scheme.surfaceContainerHigh, 0.08f)
    return OcColors(
        isDark = dark,
        bg = bg,
        surface = surface,
        surfaceHigh = surfaceHigh,
        text = scheme.onSurface, textDim = scheme.onSurfaceVariant,
        border = lerp(scheme.outlineVariant, p, 0.08f),
        accent = p, link = p, toggleOn = p,
        progressTrack = lerp(scheme.secondaryContainer, p, 0.05f), progressFill = p,
        danger = scheme.error, ok = scheme.tertiary, warn = fallback.warn,
        userBubble = surfaceHigh,
        codeBg = surface,
        scrim = scheme.scrim.copy(alpha = if (dark) 0.72f else 0.4f),
    )
}

@androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.S)
private fun dynamicScheme(context: android.content.Context, dark: Boolean): ColorScheme =
    if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

@Composable
fun OcTheme(content: @Composable () -> Unit) {
    val mode = Graph.prefs.colorMode
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val look = Looks.current
    val palette = if (dark) look.dark else look.light
    val context = LocalContext.current
    val seed = if (Graph.prefs.dynamicColor && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        dynamicScheme(context, dark)
    } else {
        lookScheme(palette)
    }
    val scheme = seed.withAccent(Graph.prefs.accentColor)
    val colors = tintedOcColors(scheme, dark, Graph.prefs.amoled, palette)
    // Claude's fonts are noticeably smaller than my originals: a base factor of 0.88 taken from phone screenshots.
    val scale = when (Graph.prefs.textSize) { "smaller" -> 0.72f; "small" -> 0.8f; "large" -> 1f; "larger" -> 1.12f; "largest" -> 1.25f; else -> 0.88f }
    val ui = (Graph.prefs.uiScale.toFloatOrNull() ?: 100f) / 100f
    val d = LocalDensity.current
    // laid out at the phone's own density, the one it came with, as the Claude app is: a bigger Display size in
    // Android's settings made everything here a tenth larger than Claude next to it. Text keeps its size on screen
    // (it was matched to Claude's already), so the font scale makes up for the smaller density. On a narrow phone
    // the whole layout, text too, is drawn as on an ordinary one, a little smaller (see [layoutDensity]).
    val stable = minOf(phoneBaseDensity(d.density), d.density)
    val base = layoutDensity(d.density, androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp)
    val shapes = Shapes(
        extraSmall = Oc.round(4.dp), small = Oc.round(8.dp), medium = Oc.round(12.dp),
        large = Oc.round(16.dp), extraLarge = Oc.round(28.dp),
        largeIncreased = Oc.round(20.dp), extraLargeIncreased = Oc.round(32.dp), extraExtraLarge = Oc.round(48.dp),
    )
    val motion = if (rememberMotionEnabled()) MotionScheme.expressive() else MotionScheme.standard()
    CompositionLocalProvider(
        LocalOc provides colors,
        LocalDensity provides Density(base * ui, d.fontScale * scale * d.density / stable),
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = motion,
            shapes = shapes,
            typography = Typography(fontFamily = cyrillic(GoogleSansFlex)),
            content = content,
        )
    }
}

/**
 * The density the phone shipped with, before Display size in Android's settings changed it. Falls back to the
 * current one where it isn't known (or looks wrong, as in tests).
 */
fun phoneBaseDensity(current: Float): Float {
    val stable = android.util.DisplayMetrics.DENSITY_DEVICE_STABLE / 160f
    return if (stable >= 1f && stable in current * 0.7f..current * 1.3f) stable else current
}

/**
 * The density the app lays out at: the phone's own ([phoneBaseDensity], or the current one if Display size was
 * made smaller), and on a phone narrower than an ordinary one (392dp) a little less, down to 85%, so a small
 * screen shows the same layout as an ordinary phone instead of one that looks oversized on it.
 */
fun layoutDensity(current: Float, screenWidthDp: Int): Float {
    val base = minOf(phoneBaseDensity(current), current)
    val wide = screenWidthDp * current / base
    return base * (wide / 392f).coerceIn(0.85f, 1f)
}
