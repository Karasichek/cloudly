package io.github.karasichek.cloudly.ui.components

import io.github.karasichek.cloudly.ui.theme.Mo

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.OcMotion

@Composable
fun Txt(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 16.sp,
    color: Color = Oc.c.text,
    weight: FontWeight? = null,
    family: FontFamily? = null,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    /** Material 3 Expressive: larger text sits tighter, emphasized labels a touch wider. */
    spacing: TextUnit = TextUnit.Unspecified,
    /** User or agent text: shown as it is, never translated. */
    raw: Boolean = false,
) {
    Text(
        if (raw) text else io.github.karasichek.cloudly.data.I18n.t(text), modifier = modifier, color = color, fontSize = size, fontWeight = weight,
        fontFamily = family ?: Oc.body, maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        textAlign = align, lineHeight = lineHeight, letterSpacing = spacing,
    )
}

/** Serif heading. */
@Composable
fun Heading(text: String, modifier: Modifier = Modifier, size: TextUnit = 26.sp, color: Color = Oc.c.text, align: TextAlign? = null) =
    Txt(text, modifier, size, color, FontWeight.Normal, Oc.heading, align = align, lineHeight = size * 1.22f)

@Composable
fun Ico(v: ImageVector, modifier: Modifier = Modifier, tint: Color = Oc.c.text, size: Dp = 24.dp, contentDescription: String? = null) {
    androidx.compose.foundation.Image(
        imageVector = if (Winter.icons) io.github.karasichek.cloudly.ui.theme.IcWinter.of(v) else v, contentDescription = contentDescription, modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(tint),
    )
}

@Composable
fun rememberHaptic(): () -> Unit {
    val h = LocalHapticFeedback.current
    return { if (Graph.prefs.haptics) h.performHapticFeedback(HapticFeedbackType.LongPress) }
}

@Composable
fun IconBtn(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Oc.c.text,
    size: Dp = 44.dp,
    iconSize: Dp = 24.dp,
    bg: Color? = null,
    contentDescription: String? = io.github.karasichek.cloudly.ui.theme.iconLabel(icon),
) {
    // top bar buttons are outlined circles
    if (LocalInTopBar.current) return CloudCircleBtn(icon, onClick, tint = if (tint == Oc.c.textDim) Oc.c.text else tint, contentDescription = contentDescription)
    IconButton(
        onClick = onClick,
        modifier = modifier.size(size).semantics { if (contentDescription != null) this.contentDescription = contentDescription },
        shape = Oc.pill,
        colors = IconButtonDefaults.iconButtonColors(containerColor = bg ?: Color.Transparent, contentColor = tint),
    ) { TopBarIcon(icon, tint, iconSize) }
}

/** Menu, back and close in the bar turn in when a screen opens, instead of just swapping. */
@Composable
internal fun TopBarIcon(icon: ImageVector, tint: Color, size: Dp) {
    val turning = LocalInTopBar.current && icon.name in setOf("menu", "back", "close")
    if (!turning || !io.github.karasichek.cloudly.ui.theme.rememberMotionEnabled()) return Ico(icon, tint = tint, size = size)
    val a = remember(icon) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(icon) { a.animateTo(1f, tween(Mo.MEDIUM, easing = Mo.Out)) }
    Ico(icon, Modifier.graphicsLayer { rotationZ = (1f - a.value) * (if (icon.name == "menu") 90f else -90f); alpha = 0.3f + 0.7f * a.value }, tint = tint, size = size)
}

@Composable
fun TopBar(
    title: String? = null,
    left: @Composable (() -> Unit)? = null,
    right: @Composable RowScope.() -> Unit = {},
    serif: Boolean = false,
) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = 8.dp)) {
        if (title != null) Txt(title, Modifier.align(Alignment.Center).padding(horizontal = 64.dp), size = 20.sp, weight = FontWeight.SemiBold, maxLines = 1)
        // a row, not two layers: the left part (the menu and the model pill) gets the width the right part leaves,
        // so a long model name ends with "…" instead of sliding under the buttons
        androidx.compose.runtime.CompositionLocalProvider(LocalInTopBar provides true) { Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(end = 8.dp), contentAlignment = Alignment.CenterStart) { left?.invoke() }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = right)
        } }
    }
}

@Composable
fun Pill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true, icon: ImageVector? = null, enabled: Boolean = true) {
    val c = Oc.c
    val bg = if (filled) c.text else Color.Transparent
    val fg = if (filled) c.bg else c.text
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(shape = Oc.pill, pressedShape = Oc.round(12.dp)),
        modifier = modifier.height(48.dp),
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = bg, contentColor = fg,
            disabledContainerColor = bg, disabledContentColor = fg.copy(alpha = 0.5f),
        ),
        elevation = null,
        border = if (filled) null else BorderStroke(1.dp, c.border),
        contentPadding = PaddingValues(horizontal = 24.dp),
    ) {
        if (icon != null) { Ico(icon, tint = fg, size = 22.dp); Spacer(Modifier.width(10.dp)) }
        Txt(text, size = 16.sp, color = fg.copy(alpha = if (enabled) 1f else 0.5f), weight = FontWeight.Medium)
    }
}

@Composable
fun SmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = false, danger: Boolean = false) {
    val c = Oc.c
    val fg = if (filled && danger) androidx.compose.ui.graphics.Color.White else if (filled) c.bg else if (danger) c.danger else c.text
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(shape = Oc.pill, pressedShape = Oc.round(12.dp)),
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (filled) (if (danger) c.danger else c.text) else Color.Transparent,
            contentColor = fg,
        ),
        elevation = null,
        border = if (filled) null else BorderStroke(1.dp, if (danger) c.danger.copy(alpha = .5f) else c.border),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    ) { Txt(text, size = 14.sp, color = fg, weight = FontWeight.Medium, maxLines = 1) }
}

@Composable
fun OcSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Oc.c
    val almost = Oc.almost
    // Material 3 Expressive switch: morphing handle and track; cloudly keeps its ink-on-paper checked look
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = if (almost) c.bg else c.surface,
            checkedTrackColor = if (almost) c.text else c.toggleOn,
            checkedBorderColor = if (almost) c.text else c.toggleOn,
            checkedIconColor = if (almost) c.bg else c.surface,
            uncheckedThumbColor = c.textDim,
            uncheckedTrackColor = c.surfaceHigh,
            uncheckedBorderColor = c.border,
            uncheckedIconColor = c.textDim,
        ),
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val c = Oc.c
    val m = modifier.padding(start = 20.dp, top = 22.dp, bottom = 10.dp)
    if (Oc.almost) Txt(text, modifier.padding(start = 24.dp, top = 28.dp, bottom = 10.dp), size = 15.sp, color = c.textDim, weight = FontWeight.Medium)
    else Txt(text, m, size = 15.sp, color = c.textDim)
}

/** A group of rows in one "tile": a 2 dp gap between rows, rounded edges. */
@Composable
fun SettingsGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = Oc.c
    val almost = Oc.almost
    // gaps between rows are painted with the group background: that gives 1px lines without separate dividers
    val shape = if (almost) RoundedCornerShape(20.dp) else Oc.round(20.dp)
    val body = if (almost) c.border else c.bg
    val gap = if (almost) 1.dp else 2.dp
    Surface(
        modifier = modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = shape,
        color = body,
        border = if (almost) BorderStroke(1.dp, c.border) else null,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(gap), content = content)
    }
}

@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    chevron: Boolean = false,
    titleColor: Color = Oc.c.text,
    circleIcon: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
    leading: @Composable (() -> Unit)? = null,
) {
    val c = Oc.c
    val almost = Oc.almost
    val pad = if (almost) Modifier.heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp) else Modifier.padding(horizontal = 20.dp, vertical = 15.dp)
    val row: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.then(pad),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        if (leading != null) { leading(); Spacer(Modifier.width(16.dp)) }
        else if (icon != null) if (almost) {
            // cloudly: the icon in a ring with a 1px line, a big flat target like the side menu
            Box(Modifier.size(42.dp).clip(CircleShape).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) { Ico(icon, tint = titleColor, size = 21.dp) }
            Spacer(Modifier.width(16.dp))
        } else {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.surfaceHigh), contentAlignment = Alignment.Center) { Ico(icon, tint = titleColor, size = 21.dp) }
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Txt(title, size = 17.sp, color = titleColor, weight = if (almost) FontWeight.Medium else null)
            if (subtitle != null) Txt(subtitle, size = if (almost) 14.5.sp else 14.sp, color = c.textDim, modifier = Modifier.padding(top = 3.dp))
        }
        if (trailing != null) { Spacer(Modifier.width(12.dp)); trailing() }
        // in cloudly every row that opens something says so with a chevron
        if (chevron || (almost && onClick != null && trailing == null)) Ico(Ic.ChevronRight, tint = c.textDim, size = if (almost) 20.dp else 22.dp)
        }
    }
    if (onClick != null) Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), color = c.surface, content = row)
    else Surface(modifier = modifier.fillMaxWidth(), color = c.surface, content = row)
}

@Composable
fun Card(modifier: Modifier = Modifier, shape: Shape = Oc.round(20.dp), content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier, shape = shape, color = Oc.c.surface) { Column(content = content) }
}

@Composable
fun Logo(size: Dp = 56.dp, color: Color = Oc.c.accent) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val w = s * 0.095f
        val st = Stroke(width = w, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(s * .22f, s * .22f); lineTo(s * .58f, s * .5f); lineTo(s * .22f, s * .78f)
        }
        drawPath(p, color, style = st)
        drawLine(color, Offset(s * .62f, s * .8f), Offset(s * .84f, s * .8f), strokeWidth = w, cap = StrokeCap.Round)
    }
}

@Composable
fun Spinner(size: Dp = 22.dp, color: Color = Oc.c.accent, stroke: Dp = 2.5.dp) {
    androidx.compose.material3.LoadingIndicator(Modifier.size(size), color = color)
}

/** Work indicator: ">" and a blinking cursor, like in a terminal. */
@Composable
fun PulsingLogo(size: Dp = 22.dp, color: Color = Oc.c.accent) {
    val blinkS = if (io.github.karasichek.cloudly.ui.theme.rememberMotionEnabled()) rememberInfiniteTransition(label = "cursor")
        .animateFloat(0.1f, 1f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "blink") else null
    Canvas(Modifier.size(size)) {
        val blink = blinkS?.value ?: 1f
        val s = this.size.minDimension
        val w = s * 0.095f
        val p = androidx.compose.ui.graphics.Path().apply { moveTo(s * .22f, s * .22f); lineTo(s * .58f, s * .5f); lineTo(s * .22f, s * .78f) }
        drawPath(p, color, style = Stroke(w, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawLine(color.copy(alpha = blink), Offset(s * .62f, s * .8f), Offset(s * .84f, s * .8f), strokeWidth = w, cap = StrokeCap.Round)
    }
}

@Composable
fun UsageBar(fraction: Float, modifier: Modifier = Modifier, warn: Boolean = false) {
    val c = Oc.c
    val animated by androidx.compose.animation.core.animateFloatAsState(fraction, tween(380), label = "bar")
    val fill = if (warn) c.warn else c.progressFill
    Box(modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(c.progressTrack)) {
        Box(Modifier.fillMaxWidth(animated.coerceIn(0f, 1f).coerceAtLeast(0.04f)).height(14.dp).clip(CircleShape).background(fill))
    }
}

@Composable
fun Chip(text: String, modifier: Modifier = Modifier, color: Color = Oc.c.textDim, bg: Color = Oc.c.surfaceHigh) {
    Box(modifier.clip(Oc.pill).background(bg).padding(horizontal = 12.dp, vertical = 5.dp)) {
        Txt(text, size = 13.sp, color = color, weight = FontWeight.Medium)
    }
}

@Composable
fun OcTextField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    password: Boolean = false,
    mono: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val c = Oc.c
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        textStyle = TextStyle(color = c.text, fontSize = 17.sp, fontFamily = if (mono) FontFamily.Monospace else Oc.body),
        placeholder = if (placeholder.isEmpty()) null else ({ Txt(placeholder, size = 17.sp, color = c.textDim) }),
        singleLine = singleLine,
        minLines = minLines,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        // text people write (a bug report, a note) starts with a capital, like any message; names and keys don't
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else keyboardType,
            capitalization = if (!singleLine && !mono && !password && keyboardType == KeyboardType.Text) androidx.compose.ui.text.input.KeyboardCapitalization.Sentences else androidx.compose.ui.text.input.KeyboardCapitalization.None,
        ),
        shape = Oc.round(20.dp),
        colors = TextFieldDefaults.tonalColors(),
    )
}

@Composable
fun OcSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    skipHalf: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) = MagnetSheet(onDismiss = onDismiss, title = title, onBack = onBack, half = !skipHalf, corner = 36.dp, content = content)

@Composable
fun OcDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmText: String = "OK",
    onConfirm: (() -> Unit)? = null,
    dismissText: String = "Cancel",
    danger: Boolean = false,
    confirmEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val c = Oc.c
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = Oc.round(28.dp),
        title = { Txt(title, size = 20.sp, weight = FontWeight.Medium) },
        text = content,
        confirmButton = {
            if (onConfirm != null) Box(Modifier.clip(Oc.pill).minimumInteractiveComponentSize().clickable(enabled = confirmEnabled, role = Role.Button, onClick = onConfirm).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Txt(confirmText, size = 16.sp, color = if (!confirmEnabled) c.textDim else if (danger) c.danger else c.link, weight = FontWeight.Medium)
            }
        },
        dismissButton = {
            Box(Modifier.clip(Oc.pill).minimumInteractiveComponentSize().clickable(role = Role.Button, onClick = onDismiss).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Txt(if (onConfirm == null) "OK" else dismissText, size = 16.sp, color = c.textDim)
            }
        },
    )
}

/** Picker row in dialogs/sheets: blue highlight and a check on the selected one. */
@Composable
fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit, icon: ImageVector? = null, subtitle: String? = null, badge: String? = null) {
    val c = Oc.c
    val col by animateColorAsState(if (selected) c.link else c.text, tween(Mo.SMALL, easing = Mo.Out), label = "choice")
    Row(
        Modifier.fillMaxWidth().minimumInteractiveComponentSize().selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 24.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Ico(icon, tint = col, size = 26.dp); Spacer(Modifier.width(20.dp)) }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(label, size = 19.sp, color = col)
                if (badge != null) { Spacer(Modifier.width(10.dp)); Chip(badge) }
            }
            if (subtitle != null) Txt(subtitle, size = 14.sp, color = c.textDim, modifier = Modifier.padding(top = 2.dp))
        }
        androidx.compose.animation.AnimatedVisibility(
            selected,
            enter = androidx.compose.animation.fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.scaleIn(tween(Mo.SMALL, easing = Mo.Out), initialScale = 0.6f),
            exit = androidx.compose.animation.fadeOut(tween(Mo.TAP, easing = Mo.Out)),
        ) { Ico(Ic.Check, tint = c.link, size = 24.dp) }
    }
}

@Composable
fun Segmented(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Oc.c
    val base = RoundedCornerShape(50)
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (key, label) ->
            val sel = key == selected
            SegmentedButton(
                selected = sel,
                onClick = { onSelect(key) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size, base),
                icon = {},
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = c.surfaceHigh,
                    activeContentColor = c.text,
                    activeBorderColor = c.border,
                    inactiveContainerColor = Color.Transparent,
                    inactiveContentColor = c.textDim,
                    inactiveBorderColor = c.border,
                ),
                border = BorderStroke(1.dp, c.border),
                label = { Txt(label, size = 14.sp, color = if (sel) c.text else c.textDim, weight = if (sel) FontWeight.Medium else null, maxLines = 1) },
            )
        }
    }
}

/**
 * Loading placeholder: rounded plates in the surface color with a soft light passing over them.
 * [lines] plates of falling width; with motion off the shimmer stands still.
 */
@Composable
fun Skeleton(modifier: Modifier = Modifier, lines: Int = 3, height: Dp = 16.dp) {
    val c = Oc.c
    val shimmer = if (io.github.karasichek.cloudly.ui.theme.rememberMotionEnabled()) rememberInfiniteTransition(label = "skeleton")
        .animateFloat(-1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "shine") else null
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(lines) { i ->
            Box(
                Modifier.fillMaxWidth(if (i == lines - 1 && lines > 1) 0.6f else 1f - i * 0.08f).height(height).clip(Oc.round(height / 2))
                    .background(c.surface)
                    .drawWithContent {
                        drawContent()
                        val p = shimmer?.value ?: return@drawWithContent
                        val w = size.width
                        drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(Color.Transparent, c.surfaceHigh.copy(alpha = 0.9f), Color.Transparent),
                            startX = w * p - w * 0.4f, endX = w * p + w * 0.4f,
                        ))
                    },
            )
        }
    }
}

/** A provider's mark without downloading logos: its first letter on a quiet color picked by its id. */
@Composable
fun Monogram(id: String, name: String, size: Dp = 36.dp) {
    val c = Oc.c
    // a known provider shows its own mark, in the text color on a quiet circle
    ProviderIcons.of(id)?.let { mark ->
        Box(Modifier.size(size).clip(CircleShape).background(c.text.copy(alpha = 0.07f)), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Image(mark, name, Modifier.size(size * 0.56f), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(c.text))
        }
        return
    }
    val inks = listOf(c.accent, c.link, c.ok, c.warn, c.danger, c.textDim)
    val ink = inks[(id.hashCode() and 0x7fffffff) % inks.size]
    Box(Modifier.size(size).clip(CircleShape).background(ink.copy(alpha = if (c.isDark) 0.22f else 0.16f)), contentAlignment = Alignment.Center) {
        Txt(name.trim().take(1).uppercase().ifBlank { "?" }, size = (size.value * 0.44f).sp, color = ink, weight = FontWeight.SemiBold)
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier, mood: MiniMood = MiniMood.Idle) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // cloudly: the little cloud instead of a big icon, glancing about, looking, or under its own rain
        MiniCloudIcon(72.dp, mood)
        Spacer(Modifier.height(24.dp))
        Txt(title, size = 22.sp, color = Oc.c.textDim, align = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Txt(text, size = 17.sp, color = Oc.c.textDim.copy(alpha = .85f), align = TextAlign.Center)
    }
}

/**
 * A scroll position that outlives the screen: going into a sub-screen and back (the screen leaves the
 * composition) brings you to the same place, not to the top. Kept for the app's lifetime, per [key].
 */
private val keptScroll = HashMap<String, androidx.compose.foundation.ScrollState>()

@Composable
fun rememberKeptScroll(key: String): androidx.compose.foundation.ScrollState = keptScroll.getOrPut(key) { androidx.compose.foundation.ScrollState(0) }
