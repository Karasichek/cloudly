package io.github.karasichek.cloudly.ui.theme

import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import io.github.karasichek.cloudly.R

/**
 * Interface look ("edition"). Claude, Terminal and Desktop are the original three; the rest are built
 * on the Claude frame and differ in palette, fonts, corner radius and how messages look.
 */
class Look(
    val id: String,
    val title: String,
    val sub: String,
    val dark: OcColors,
    val light: OcColors,
    /** Screen frame: claude | terminal | desktop. */
    val frame: String = "claude",
    /** One-line input, model in the top bar (ChatGPT, Kimi). */
    val compact: Boolean = false,
    /** User message: bubble | tail (like a messenger) | plain (label and text) | card | line (1px border). */
    val user: String = "bubble",
    /** Reply: plain | bubble | card. */
    val reply: String = "plain",
    /** Corner radius multiplier and cap (null means no cap). */
    val radius: Float = 1f,
    val radiusMax: Float? = null,
    /** Pill radius; null means a circle. */
    val pill: Float? = null,
    /** Color of the round send/voice button; null means the text color. */
    val sendColor: ((OcColors) -> Color)? = null,
)

private fun v(res: Int, w: Int) = Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

/** Red Hat Display Bold: the cloudly and almost wordmarks in the new design, Latin only (OFL). */
val MarkFamily = FontFamily(Font(R.font.red_hat_display_bold, FontWeight.Bold))
/** JetBrains Mono for code (OFL). */
val JetBrainsMono = FontFamily(v(R.font.jetbrains_mono, 400), v(R.font.jetbrains_mono, 500), v(R.font.jetbrains_mono, 600), v(R.font.jetbrains_mono, 700))

private fun pal(
    dark: Boolean, bg: Long, surface: Long, high: Long, text: Long, dim: Long, border: Long, accent: Long, link: Long,
    user: Long, code: Long, track: Long, danger: Long = if (dark) 0xFFE5645C else 0xFFC8433B,
) = OcColors(
    isDark = dark, bg = Color(bg), surface = Color(surface), surfaceHigh = Color(high), text = Color(text), textDim = Color(dim),
    border = Color(border), accent = Color(accent), link = Color(link), toggleOn = Color(link), progressTrack = Color(track), progressFill = Color(link),
    danger = Color(danger), ok = Color(if (dark) 0xFF5CB885 else 0xFF2E8B57), warn = Color(if (dark) 0xFFE0A030 else 0xFFB87A10),
    userBubble = Color(user), codeBg = Color(code), scrim = Color(if (dark) 0x99000000 else 0x66000000),
)

object Looks {
    // cloudly, the new design (almost): warm paper and near-black ink, flat sheets with 1px lines, no
    // accent color of its own. The pixel cloud mascot stays as it is; everything around it is plain.
    val cloud = Look(
        "cloud", "cloudly", "Paper and ink, flat, the little cloud",
        pal(true, 0xFF141413, 0xFF1D1C1A, 0xFF262522, 0xFFF0EEE6, 0xFFA3A199, 0xFF2D2C29, 0xFFF0EEE6, 0xFFD4D1C8, 0xFF262522, 0xFF1D1C1A, 0xFF2D2C29),
        pal(false, 0xFFF0EEE6, 0xFFFAF9F5, 0xFFE3DACC, 0xFF141413, 0xFF5E5D58, 0xFFD6D3C9, 0xFF141413, 0xFF3D3D3A, 0xFFE3DACC, 0xFFFAF9F5, 0xFFD6D3C9),
        compact = true,
    )

    // cloudly classic: the Kimi frame, a pixel cloud instead of the ball, a strip of pixel clouds on top.
    // The sky of a photo of dark clouds at night (cold blue-black) under neutral grey text, frames and
    // icons; the clouds' warm stone color is kept for the clouds alone. Same id as the new design: it's
    // the same look, picked with Graph.prefs.cloudStyle.
    val cloudClassic = Look(
        "cloud", "cloudly classic", "Night sky, pixel clouds, a little cloud mascot",
        pal(true, 0xFF04070C, 0xFF111317, 0xFF1B1C1F, 0xFFE6E8EB, 0xFF8B9199, 0xFF24272C, 0xFFC9CFD8, 0xFFC9CFD8, 0xFF1B1C20, 0xFF080B10, 0xFF1E2228),
        pal(false, 0xFFF7F8FA, 0xFFEEF0F3, 0xFFE4E7EB, 0xFF15171A, 0xFF5F656D, 0xFFDDE1E6, 0xFF3E4652, 0xFF3E4652, 0xFFE9ECF0, 0xFFEEF0F3, 0xFFDCE3EC),
        compact = true,
    )

    val all = listOf(cloud)
    fun of(id: String): Look = all.firstOrNull { it.id == id }?.let { if (it === cloud && classic) cloudClassic else it } ?: of("cloud")
    /** cloudly in its classic pixel design. */
    val classic: Boolean get() = io.github.karasichek.cloudly.Graph.isPrefsReady() && io.github.karasichek.cloudly.Graph.prefs.cloudStyle == "classic"
}

/** The strip above the sheet in Alternative Claude: darker than the page in dark mode, a shade under it in light. */
val OcColors.claudeTop: Color get() = if (isDark) Color(0xFF0B0B0B) else Color(0xFFF0EEE6)

/** Looks on the Kimi frame: round buttons, model pill on top, mascot on the home screen. */
val String.kimiLike: Boolean get() = this == "kimi" || this == "cloud"

/**
 * Background of a regular screen (settings, menu, lists): dim clouds for cloudly, the background color for the rest.
 * [variant] is the screen name: each has its own cloud layout.
 */
@androidx.compose.runtime.Composable
fun androidx.compose.ui.Modifier.screenBackdrop(variant: String): androidx.compose.ui.Modifier {
    val c = Oc.c
    if (Oc.look.id == "cloud" && Looks.classic) return with(io.github.karasichek.cloudly.ui.components.CloudBackdrop) { backdrop(c.bg, c.isDark, variant, topOnly = false) }
    return this.background(c.bg)
}

/**
 * Background for the look: pixel clouds in cloudly classic, the plain background color everywhere else.
 */
@androidx.compose.runtime.Composable
fun androidx.compose.ui.Modifier.lookBackdrop(home: Boolean = false): androidx.compose.ui.Modifier {
    val c = Oc.c
    // cloudly: on home and in chat the clouds are only at the top, the input area stays clean
    if (Oc.look.id == "cloud" && Looks.classic) return with(io.github.karasichek.cloudly.ui.components.CloudBackdrop) { backdrop(c.bg, c.isDark, if (home) "home" else "chat", topOnly = true) }
    return this.background(c.bg)
}

/** Draws [img] to fill the area, cut to its proportions (like ContentScale.Crop). */
fun androidx.compose.ui.graphics.drawscope.DrawScope.coverImage(img: androidx.compose.ui.graphics.ImageBitmap) {
    val k = maxOf(size.width / img.width, size.height / img.height)
    val sw = (size.width / k).toInt().coerceIn(1, img.width); val sh = (size.height / k).toInt().coerceIn(1, img.height)
    drawImage(
        img, androidx.compose.ui.unit.IntOffset((img.width - sw) / 2, (img.height - sh) / 2), androidx.compose.ui.unit.IntSize(sw, sh),
        dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
    )
}
