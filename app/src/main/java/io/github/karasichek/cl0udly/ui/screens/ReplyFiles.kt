package io.github.karasichek.cl0udly.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.cl0udly.api.Part
import io.github.karasichek.cl0udly.api.obj
import io.github.karasichek.cl0udly.api.str
import io.github.karasichek.cl0udly.ui.components.FileView
import io.github.karasichek.cl0udly.ui.components.Ico
import io.github.karasichek.cl0udly.ui.components.PickRow
import io.github.karasichek.cl0udly.ui.components.PickerFrame
import io.github.karasichek.cl0udly.ui.components.Txt
import io.github.karasichek.cl0udly.ui.components.ViewSrc
import io.github.karasichek.cl0udly.ui.components.tap
import io.github.karasichek.cl0udly.ui.theme.Ic
import io.github.karasichek.cl0udly.ui.theme.Oc
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/** Files the agent wrote or changed in these parts, full paths, in the order it touched them. */
fun changedFiles(parts: List<Part>): List<String> {
    val out = LinkedHashSet<String>()
    parts.forEach { p ->
        when (p.type) {
            "patch" -> (p.raw["files"] as? JsonArray)?.forEach { f -> (f as? JsonPrimitive)?.content?.let { out += it } }
            "tool" -> {
                val st = p.raw.obj("state")
                if (p.raw.str("tool") in setOf("edit", "write", "patch", "multiedit", "apply_patch") && st?.str("status") == "completed")
                    st.obj("input")?.firstStr("filePath", "path")?.let { out += it }
            }
        }
    }
    return out.toList()
}

/** "Files · 3" under a reply: a list of what it changed, each opening in the app's file viewer. */
@Composable
fun ReplyFilesButton(files: List<String>, directory: String?) {
    val c = Oc.c
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.padding(top = 4.dp).clip(Oc.pill).border(1.dp, c.border, Oc.pill).tap(scale = 0.97f) { open = true }.padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ico(Ic.File, tint = c.textDim, size = 16.dp)
        Spacer(Modifier.width(8.dp))
        Txt("Files", size = 14.sp, color = c.text)
        Txt(" · ${files.size}", size = 14.sp, color = c.textDim)
    }
    if (open) FilesSheet("Files", files, directory) { open = false }
}

@Composable
fun FilesSheet(title: String, files: List<String>, directory: String?, onDismiss: () -> Unit) {
    PickerFrame(title, onDismiss) {
        if (files.isEmpty()) Txt("Nothing changed yet.", Modifier.padding(24.dp), size = 15.sp, color = Oc.c.textDim)
        files.forEach { f ->
            val parent = f.substringBeforeLast('/', "")
            val root = directory?.trimEnd('/').orEmpty()
            val subtitle = when {
                root.isNotBlank() && (parent == root || parent.startsWith("$root/")) -> parent.removePrefix(root).trimStart('/').ifBlank { null }
                else -> parent.ifBlank { null }
            }
            PickRow(f.substringAfterLast('/'), { onDismiss(); FileView.open(ViewSrc.Remote(f, directory)) }, icon = Ic.File, subtitle = subtitle)
        }
    }
}
