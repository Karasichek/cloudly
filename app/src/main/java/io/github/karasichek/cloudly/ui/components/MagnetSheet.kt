package io.github.karasichek.cloudly.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Closes the sheet around it with its slide-down, then runs [after]; outside a sheet it just runs it. */
val LocalSheetClose = compositionLocalOf<(after: () -> Unit) -> Unit> { { it() } }

@Composable
fun MagnetSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    half: Boolean = true,
    color: Color? = null,
    corner: Dp = 32.dp,
    handle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    FloatSheet(onDismiss, title, onBack, content)
}
