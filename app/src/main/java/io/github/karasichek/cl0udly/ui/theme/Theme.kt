package io.github.karasichek.cl0udly.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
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
import io.github.karasichek.cl0udly.R
import androidx.compose.ui.unit.Density
import io.github.karasichek.cl0udly.Graph
import io.github.karasichek.cl0udly.data.I18n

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
)

// The palette is taken from screenshots of mobile Claude: warm near-black, graphite cards,
// coral accent and blue indicators.
val DarkColors = OcColors(
    isDark = true,
    bg = Color(0xFF141414), surface = Color(0xFF202020), surfaceHigh = Color(0xFF2B2B2A),
    text = Color(0xFFF5F4EF), textDim = Color(0xFF9B9A94), border = Color(0xFF3C3B38),
    accent = Color(0xFFD97757), link = Color(0xFF5EA0F2), toggleOn = Color(0xFF2B7BDC),
    progressTrack = Color(0xFF0B2547), progressFill = Color(0xFF2F7DE1),
    danger = Color(0xFFE5645C), ok = Color(0xFF5CB885), warn = Color(0xFFE0A030),
    userBubble = Color(0xFF282827), codeBg = Color(0xFF1A1A19), scrim = Color(0x99000000),
)

val LightColors = OcColors(
    isDark = false,
    bg = Color(0xFFFAF9F5), surface = Color(0xFFF0EEE6), surfaceHigh = Color(0xFFE6E3D8),
    text = Color(0xFF1F1E1D), textDim = Color(0xFF73726C), border = Color(0xFFD6D3C7),
    accent = Color(0xFFC6613F), link = Color(0xFF1F6FD6), toggleOn = Color(0xFF2B7BDC),
    progressTrack = Color(0xFFD6E4F7), progressFill = Color(0xFF2F7DE1),
    danger = Color(0xFFC8433B), ok = Color(0xFF2E8B57), warn = Color(0xFFB87A10),
    userBubble = Color(0xFFEAE7DC), codeBg = Color(0xFFEFEDE4), scrim = Color(0x66000000),
)

// OpenCode desktop: tokens taken from the app's stylesheets (dark #151515, text #ededed, accent #9dbefe, Inter).
val DesktopDark = OcColors(
    isDark = true,
    bg = Color(0xFF151515), surface = Color(0xFF1C1C1C), surfaceHigh = Color(0xFF262626),
    text = Color(0xFFEDEDED), textDim = Color(0xFF9B9B9B), border = Color(0xFF2C2C2C),
    accent = Color(0xFF9DBEFE), link = Color(0xFF9DBEFE), toggleOn = Color(0xFF5B8DEF),
    progressTrack = Color(0xFF091F52), progressFill = Color(0xFF9DBEFE),
    danger = Color(0xFFFC533A), ok = Color(0xFF35C02D), warn = Color(0xFFF5B238),
    userBubble = Color(0xFF222222), codeBg = Color(0xFF101010), scrim = Color(0x99000000),
)

val DesktopLight = OcColors(
    isDark = false,
    bg = Color(0xFFFCFCFC), surface = Color(0xFFF4F4F4), surfaceHigh = Color(0xFFEAEAEA),
    text = Color(0xFF171717), textDim = Color(0xFF6F6F6F), border = Color(0xFFDADADA),
    accent = Color(0xFF3D6FE8), link = Color(0xFF3D6FE8), toggleOn = Color(0xFF3D6FE8),
    progressTrack = Color(0xFFECF3FF), progressFill = Color(0xFF3D6FE8),
    danger = Color(0xFFD93A22), ok = Color(0xFF2A9D24), warn = Color(0xFFB87A10),
    userBubble = Color(0xFFF0F0F0), codeBg = Color(0xFFF4F4F4), scrim = Color(0x66000000),
)

// OpenCode in the terminal: near-black, peach accent and a blue bar on the left, like the TUI.
val TerminalDark = OcColors(
    isDark = true,
    bg = Color(0xFF0A0A0A), surface = Color(0xFF141414), surfaceHigh = Color(0xFF1E1E1E),
    text = Color(0xFFEEEEEE), textDim = Color(0xFF808080), border = Color(0xFF3C3C3C),
    accent = Color(0xFFFAB283), link = Color(0xFF5C9CF5), toggleOn = Color(0xFF5C9CF5),
    progressTrack = Color(0xFF14243E), progressFill = Color(0xFF5C9CF5),
    danger = Color(0xFFE06C75), ok = Color(0xFF7FD88F), warn = Color(0xFFF5A742),
    userBubble = Color(0xFF141414), codeBg = Color(0xFF0F0F0F), scrim = Color(0x99000000),
)

val TerminalLight = OcColors(
    isDark = false,
    bg = Color(0xFFFFFFFF), surface = Color(0xFFF3F3F3), surfaceHigh = Color(0xFFF8F8F8),
    text = Color(0xFF1A1A1A), textDim = Color(0xFF8A8A8A), border = Color(0xFFC8C8C8),
    accent = Color(0xFFD68C27), link = Color(0xFF3B7DD8), toggleOn = Color(0xFF3B7DD8),
    progressTrack = Color(0xFFDCE8F8), progressFill = Color(0xFF3B7DD8),
    danger = Color(0xFFD1383D), ok = Color(0xFF3D9A57), warn = Color(0xFFB87A10),
    userBubble = Color(0xFFF3F3F3), codeBg = Color(0xFFF3F3F3), scrim = Color(0x66000000),
)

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
    io.github.karasichek.cl0udly.runtime.Downloader.fetch("https://www.tinkov.info/downloads/Gilroy-FREE.zip", zip, null) { _, _ -> }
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

/** Serif for replies and headings in the Claude edition: Source Serif 4 (OFL), the closest to Claude's font. */
val SerifFamily = FontFamily(
    Font(R.font.source_serif_regular, FontWeight.Normal),
    Font(R.font.source_serif_semibold, FontWeight.Medium),
    Font(R.font.source_serif_semibold, FontWeight.SemiBold),
    Font(R.font.source_serif_semibold, FontWeight.Bold),
)
val SerifDisplay = FontFamily(Font(R.font.source_serif_display, FontWeight.Normal), Font(R.font.source_serif_semibold, FontWeight.SemiBold))

val LocalOc = staticCompositionLocalOf { DarkColors }

object Oc {
    val c: OcColors @Composable @ReadOnlyComposable get() = LocalOc.current

    /** Headings are serif, like Claude; in "System" the system font. */
    val edition: String @Composable @ReadOnlyComposable get() = Graph.prefs.edition
    val terminal: Boolean @Composable @ReadOnlyComposable get() = Graph.prefs.edition == "terminal"
    val desktop: Boolean @Composable @ReadOnlyComposable get() = Graph.prefs.edition == "desktop"

    /** The current look (palettes, fonts, message style). */
    val look: Look @Composable @ReadOnlyComposable get() = Looks.of(Graph.prefs.edition)
    /** cl0udly in the new design (paper and ink); false in cl0udly classic and in the other looks. */
    val almost: Boolean @Composable @ReadOnlyComposable get() = Graph.prefs.edition == "cloud" && Graph.prefs.cloudStyle != "classic"
    /** The Claude frame: every look except Terminal and Desktop. */
    val claudeLike: Boolean @Composable @ReadOnlyComposable get() = Looks.of(Graph.prefs.edition).frame == "claude"

    val heading: FontFamily
        @Composable @ReadOnlyComposable get() = cyrillic(when (Graph.prefs.edition) {
            "terminal" -> FontFamily.Monospace
            "desktop", "chatgpt", "kimi", "cloud" -> GoogleSansFlexHeavy
            else -> if (Graph.prefs.fontStyle == "default") SerifDisplay else FontFamily.Default
        })
    val body: FontFamily
        @Composable @ReadOnlyComposable get() = cyrillic(when (Graph.prefs.edition) {
            "terminal" -> FontFamily.Monospace
            "notebook" -> SerifFamily
            "messenger" -> FontFamily.Default
            else -> if (Graph.prefs.fontStyle == "default" || Graph.prefs.edition != "claude") GoogleSansFlex else FontFamily.Default
        })
    /** Reply font: the one picked in settings, else serif in Claude. */
    val reply: FontFamily
        @Composable @ReadOnlyComposable get() = when (Graph.prefs.replyFont) {
            "sans" -> cyrillic(GoogleSansFlex)
            "serif" -> SerifFamily
            "mono" -> JetBrainsMono
            else -> lookReply
        }
    /** Line spacing of replies from settings, as a factor. */
    val lineK: Float get() = when (Graph.prefs.lineSpacing) { "tight" -> 0.88f; "loose" -> 1.18f; else -> 1f }
    private val lookReply: FontFamily
        @Composable @ReadOnlyComposable get() = cyrillic(when (Graph.prefs.edition) {
            "claude" -> if (Graph.prefs.fontStyle == "default") SerifFamily else FontFamily.Default
            "notebook" -> SerifFamily
            else -> body
        })
    /** Small labels. */
    val label: FontFamily
        @Composable @ReadOnlyComposable get() = body
    val mono: FontFamily
        @Composable @ReadOnlyComposable get() = if (Graph.prefs.edition == "terminal" || Graph.prefs.codeFont == "mono") FontFamily.Monospace else Oc.body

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

    /** Corner radius: soft for Claude, restrained for desktop, square for terminal; new looks use their own multiplier. */
    @Composable @ReadOnlyComposable
    fun round(r: Dp): Shape = when (Graph.prefs.edition) {
        "terminal" -> RoundedCornerShape(0.dp)
        "desktop" -> RoundedCornerShape(snapRadius((r.value * 0.4f).coerceIn(6f, 14f)))
        else -> Looks.of(Graph.prefs.edition).let { l ->
            val x = (r.value * l.radius).let { v -> l.radiusMax?.let { v.coerceAtMost(it) } ?: v }
            // the capped looks (hairline, notebook) keep their own small radii; the rest snap to the scale
            RoundedCornerShape(if (l.radiusMax != null) x.dp else snapRadius(x))
        }
    }

    /** Pills and round buttons: rectangles in terminal, rounded rectangles in desktop. */
    val pill: Shape
        @Composable @ReadOnlyComposable get() = when (Graph.prefs.edition) {
            "terminal" -> RoundedCornerShape(0.dp)
            "desktop" -> RoundedCornerShape(12.dp)
            else -> Looks.of(Graph.prefs.edition).pill?.let { RoundedCornerShape(it.dp) } ?: CircleShape
        }
}

/** The accents offered in settings: (#RRGGBB, name); "" is the look's own. */
val ACCENTS = listOf("" to "Default", "#4A7DFB" to "Blue", "#8B7CF6" to "Violet", "#3FB98B" to "Green", "#E0A33A" to "Amber", "#E46AA0" to "Pink", "#D97757" to "Coral")

private fun parseHex(s: String): Color? = s.removePrefix("#").toLongOrNull(16)?.takeIf { s.length == 7 }?.let { Color(0xFF000000 or it) }

/** AMOLED (dark only) and the chosen accent laid over the look's palette. */
fun OcColors.tuned(amoled: Boolean, accentHex: String): OcColors {
    val black = amoled && isDark
    val a = parseHex(accentHex)?.let { if (isDark) it else androidx.compose.ui.graphics.lerp(it, Color.Black, 0.18f) }
    return OcColors(
        isDark = isDark,
        bg = if (black) Color.Black else bg,
        surface = if (black) Color(0xFF0E0E10) else surface,
        surfaceHigh = if (black) Color(0xFF18181B) else surfaceHigh,
        text = text, textDim = textDim,
        border = if (black) Color(0xFF26262A) else border,
        accent = a ?: accent, link = a ?: link, toggleOn = a ?: toggleOn,
        progressTrack = progressTrack, progressFill = a ?: progressFill,
        danger = danger, ok = ok, warn = warn,
        userBubble = if (black) Color(0xFF16161A) else userBubble,
        codeBg = if (black) Color(0xFF0A0A0C) else codeBg,
        scrim = scrim,
    )
}

@Composable
fun OcTheme(content: @Composable () -> Unit) {
    val mode = Graph.prefs.colorMode
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val look = Looks.of(Graph.prefs.edition)
    val colors = (if (dark) look.dark else look.light).tuned(Graph.prefs.amoled, Graph.prefs.accentColor)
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
    val scheme = if (dark) darkColorScheme(
        background = colors.bg, surface = colors.surface, onSurface = colors.text, onBackground = colors.text,
        primary = colors.link, surfaceContainer = colors.bg, surfaceContainerHigh = colors.surface,
    ) else lightColorScheme(
        background = colors.bg, surface = colors.surface, onSurface = colors.text, onBackground = colors.text,
        primary = colors.link, surfaceContainer = colors.bg, surfaceContainerHigh = colors.surface,
    )
    CompositionLocalProvider(
        LocalOc provides colors,
        LocalDensity provides Density(base * ui, d.fontScale * scale * d.density / stable),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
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
