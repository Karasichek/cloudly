package io.github.karasichek.cloudly.runtime

import io.github.karasichek.cloudly.BuildConfig
import io.github.karasichek.cloudly.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * After an update (and then once a month) the app counts the space it takes. Some people had 11 GB, mostly
 * OpenCode's undo history and download caches: when more than [FREEABLE] can go without touching chats or
 * projects, it offers to free it once. Nothing is deleted without the tap.
 */
object StorageCheck {
    private const val FREEABLE = 1_000_000_000L
    private const val MONTH = 30L * 24 * 3600_000

    /** What to offer now; the dialog shows while it is set. */
    val offer = MutableStateFlow<StorageUse?>(null)

    suspend fun maybe() {
        val p = Graph.prefs
        if (!Graph.paths.localSupported || !p.runtimeReady) return
        val updated = p.storageCheckedVersion != BuildConfig.VERSION_CODE.toLong()
        if (!updated && System.currentTimeMillis() - p.storageCheckedAt < MONTH) return
        // let the app settle first: counting a big Ubuntu takes a few seconds of disk
        delay(8000)
        val u = withContext(Dispatchers.IO) { Storage.measure(Graph.paths) }
        p.storageCheckedVersion = BuildConfig.VERSION_CODE.toLong(); p.storageCheckedAt = System.currentTimeMillis()
        if (u.freeable + u.snapshots > FREEABLE) offer.value = u
    }

    /** Frees caches, old OpenCode and (if [undo]) the undo history; chats, projects and settings stay. */
    suspend fun free(undo: Boolean) {
        withContext(Dispatchers.IO) { Storage.clean(Graph.paths) }
        Graph.prefs.ocPrevVersion = ""
        if (undo) Graph.runtime.clearUndoHistory()
        offer.value = null
    }
}
