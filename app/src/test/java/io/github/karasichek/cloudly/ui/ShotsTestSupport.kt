package io.github.karasichek.cloudly.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.api.EventHub
import io.github.karasichek.cloudly.api.OpenCodeApi
import io.github.karasichek.cloudly.data.Catalog
import io.github.karasichek.cloudly.data.ChatHub
import io.github.karasichek.cloudly.data.Devices
import io.github.karasichek.cloudly.data.Prefs
import io.github.karasichek.cloudly.data.UsageTracker
import io.github.karasichek.cloudly.runtime.RuntimeController
import io.github.karasichek.cloudly.runtime.RuntimePaths
import org.junit.Assert.assertTrue
import java.io.File

internal fun wireShots(activity: ComponentActivity, configure: Prefs.() -> Unit) {
    val a = activity.application
    Graph.app = a
    a.applicationInfo.nativeLibraryDir = a.filesDir.absolutePath
    Graph.prefs = Prefs(a).apply(configure)
    Graph.paths = RuntimePaths(a)
    Graph.devices = Devices(Graph.prefs)
    Graph.api = OpenCodeApi(Graph.prefs)
    Graph.runtime = RuntimeController(a, Graph.paths, Graph.prefs, Graph.api)
    Graph.events = EventHub(Graph.api, Graph.runtime)
    Graph.chats = ChatHub(Graph.api, Graph.events, Graph.prefs)
    Graph.usage = UsageTracker(a, Graph.api, Graph.prefs, Graph.events)
    Graph.catalog = Catalog(Graph.api, Graph.prefs, Graph.events)
}

internal fun saveShot(compose: ComposeTestRule, dir: File, name: String) {
    dir.mkdirs()
    val image = compose.onRoot().captureToImage().asAndroidBitmap()
    assertTrue("empty screenshot $name", image.width > 0 && image.height > 0)
    val file = File(dir, "$name.png")
    file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    assertTrue("screenshot not written: $name", file.length() > 0)
}
