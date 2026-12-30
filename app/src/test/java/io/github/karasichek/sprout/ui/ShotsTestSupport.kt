package io.github.karasichek.sprout.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import io.github.karasichek.sprout.Graph
import io.github.karasichek.sprout.api.EventHub
import io.github.karasichek.sprout.api.OpenCodeApi
import io.github.karasichek.sprout.data.Catalog
import io.github.karasichek.sprout.data.ChatHub
import io.github.karasichek.sprout.data.Devices
import io.github.karasichek.sprout.data.Prefs
import io.github.karasichek.sprout.data.UsageTracker
import io.github.karasichek.sprout.runtime.RuntimeController
import io.github.karasichek.sprout.runtime.RuntimePaths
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
