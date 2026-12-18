package io.github.karasichek.cloudly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Oc

/** Picker windows ("Select model", "Add to session"): a floating sheet. */
@Composable
fun PickerFrame(
    title: String,
    onDismiss: () -> Unit,
    onBack: (() -> Unit)? = null,
    skipHalf: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    FloatSheet(onDismiss, title, onBack, content)
}

@Composable
fun PickHeader(text: String, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null) {
    val c = Oc.c
    if (Oc.almost) PickHeaderLine(leading, modifier.padding(start = 24.dp, top = 28.dp, bottom = 10.dp)) { Txt(text, size = 15.sp, color = c.textDim, weight = FontWeight.Medium) }
    else PickHeaderLine(leading, modifier.padding(start = 20.dp, top = 22.dp, bottom = 10.dp)) { Txt(text, size = 15.sp, color = c.textDim) }
}

@Composable
private fun PickHeaderLine(leading: (@Composable () -> Unit)?, modifier: Modifier, text: @Composable () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) { leading(); Spacer(Modifier.width(8.dp)) }
        text()
    }
}

@Composable
fun PickSearch(value: String, onChange: (String) -> Unit, placeholder: String) {
    Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { OcTextField(value, onChange, placeholder = placeholder) }
}

/** Picker row: large in Claude, one mono line in Terminal with the selected one filled with the accent, compact with a check in Desktop. */
@Composable
fun PickRow(
    label: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    icon: ImageVector? = null,
    subtitle: String? = null,
    trailing: String? = null,
    badge: String? = null,
    chevron: Boolean = false,
    /** A long press: in the model menu it hides that model. */
    onLongClick: (() -> Unit)? = null,
) {
    Box(Modifier.longPressOver(onLongClick)) {
        if (trailing != null || chevron) {
            SettingsGroupRow(label, subtitle ?: trailing, icon, chevron, onClick)
        } else ChoiceRow(label, selected, onClick, icon = icon, subtitle = subtitle, badge = badge)
    }
}

@Composable
private fun SettingsGroupRow(label: String, subtitle: String?, icon: ImageVector?, chevron: Boolean, onClick: () -> Unit) {
    SettingsRow(label, subtitle = subtitle, icon = icon, chevron = chevron, onClick = onClick)
}

/** A provider's mark next to its name at the top of a model list; unknown ids fall back to the monogram. */
@Composable
fun ProviderHeading(id: String, name: String, modifier: Modifier = Modifier) {
    PickHeader(name, modifier, leading = { Monogram(id, name, 20.dp) })
}

/**
 * A provider's header in a model list with a quiet "Hide" at the end: people asked to drop the providers
 * they never use from the top of the menu. The one in use can't be hidden.
 */
@Composable
fun ProviderHeader(id: String, name: String, modifier: Modifier = Modifier) {
    val c = Oc.c
    val canHide = id != io.github.karasichek.cloudly.Graph.prefs.providerId
    Row(modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        ProviderHeading(id, name, Modifier.weight(1f))
        if (canHide) Txt("Hide", Modifier.clip(Oc.pill).tap(scale = 1f) { io.github.karasichek.cloudly.Graph.prefs.hideProvider(id, true) }.padding(horizontal = 10.dp, vertical = 6.dp), size = 13.sp, color = c.textDim)
    }
}

/** Under a model list: how many providers are hidden, a tap brings them all back. */
@Composable
fun HiddenProvidersRow() {
    val c = Oc.c
    val prefs = io.github.karasichek.cloudly.Graph.prefs
    val n = prefs.hiddenProviders.split(',').count { it.isNotBlank() }
    val models = prefs.hiddenModels.split(',').count { it.isNotBlank() }
    if (n > 0) Txt(
        "Show hidden providers ($n)",
        Modifier.padding(horizontal = 16.dp, vertical = 10.dp).clip(Oc.pill).tap(scale = 1f) { prefs.hiddenProviders = "" }.padding(horizontal = 8.dp, vertical = 8.dp),
        size = 14.sp, color = c.link,
    )
    // a long press on a model hides it; this brings them all back
    if (models > 0) Txt(
        "Show hidden models ($models)",
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clip(Oc.pill).tap(scale = 1f) { prefs.hiddenModels = "" }.padding(horizontal = 8.dp, vertical = 8.dp),
        size = 14.sp, color = c.link,
    )
}
