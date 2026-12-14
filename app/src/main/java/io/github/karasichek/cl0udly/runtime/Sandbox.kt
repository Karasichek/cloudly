package io.github.karasichek.cl0udly.runtime

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * The proot environment runs on threads of its own: a hung command, a long download or the server
 * itself must not take a thread from the pool that the UI and rendering share, and the other way
 * round. Supervising the server and the event stream each hold a thread for as long as they run,
 * so the pool keeps a few more; idle threads go away after a minute.
 */
object Sandbox {
    val dispatcher: CoroutineDispatcher by lazy {
        ThreadPoolExecutor(
            8, 8, 60L, TimeUnit.SECONDS, LinkedBlockingQueue(),
            { r -> Thread(r, "sandbox").apply { isDaemon = true } },
        ).apply { allowCoreThreadTimeOut(true) }.asCoroutineDispatcher()
    }
}
