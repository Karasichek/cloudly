package io.github.karasichek.cloudly

import io.github.karasichek.cloudly.data.Attachments
import io.github.karasichek.cloudly.data.CHAT_DIR
import io.github.karasichek.cloudly.data.MEMORY_DIR
import io.github.karasichek.cloudly.data.Skills
import io.github.karasichek.cloudly.data.redactLogLine
import io.github.karasichek.cloudly.runtime.BOOTSTRAP_DIRS
import io.github.karasichek.cloudly.runtime.Downloader
import io.github.karasichek.cloudly.runtime.Storage
import io.github.karasichek.cloudly.runtime.StorageUse
import io.github.karasichek.cloudly.runtime.createGuestDirs
import io.github.karasichek.cloudly.runtime.resolveGuestPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Layer 3: the sandbox's disk accounting and download integrity. */
class RuntimeLayerTest {
    @Test fun storageUseSplitsOnlyWhatCanBeFreed() {
        val u = StorageUse(opencode = 100, previous = 20, aptCache = 30, home = 40, system = 10)
        assertEquals(200L, u.total)
        assertEquals(50L, u.freeable)
    }

    @Test fun bootstrapCreatesEveryGuestDir() {
        val root = Files.createTempDirectory("oc-bootstrap").toFile()
        try {
            createGuestDirs(root)
            BOOTSTRAP_DIRS.forEach { assertTrue("missing $it", File(root, it.trimStart('/')).isDirectory) }
            // the data layer writes to these paths: lazy mkdirs must not be their only source
            listOf(CHAT_DIR, MEMORY_DIR, Attachments.UPLOADS, Skills.DIR).forEach {
                assertTrue("$it is not bootstrapped", it in BOOTSTRAP_DIRS)
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun sizeCountsRegularFilesWithoutFollowingLinks() {
        val dir = Files.createTempDirectory("oc-storage").toFile()
        try {
            val nested = File(dir, "nested")
            assertTrue(nested.mkdirs())
            File(nested, "data.txt").writeText("12345")
            Files.createSymbolicLink(File(dir, "link").toPath(), nested.toPath())
            assertEquals(5L, Storage.size(dir))
            assertEquals(0L, Storage.size(File(dir, "missing")))
            assertTrue(Storage.APT_SLIM.contains("Keep-Downloaded-Packages"))
            assertTrue(Storage.APT_SLIM.contains("GzipIndexes"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun digestOfDownloadedBytesIsStable() {
        val dir = Files.createTempDirectory("oc-download").toFile()
        try {
            val f = File(dir, "payload.bin")
            f.writeBytes("abc".toByteArray())
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Downloader.sha256Of(f))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun guestPathsCannotEscapeTheirRoot() {
        val dir = Files.createTempDirectory("oc-guest").toFile()
        try {
            val inside = File(dir, "work/index.html").apply { parentFile?.mkdirs(); writeText("ok") }
            assertEquals(inside.canonicalPath, resolveGuestPath(dir, "/work/index.html")?.canonicalPath)
            assertNull(resolveGuestPath(dir, "/work/../../secret"))
            assertNull(resolveGuestPath(dir, "/../secret"))
            assertNull(resolveGuestPath(dir, "work/index.html"))
            val outside = Files.createTempFile("oc-outside", ".txt").toFile()
            Files.createSymbolicLink(File(dir, "link").toPath(), outside.toPath())
            assertNull(resolveGuestPath(dir, "/link"))
            outside.delete()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun redactionLeavesNoTokenBehind() {
        val line = "GET /mcp Authorization: Bearer eyJhbGciOi.aaaa.bbbb from 127.0.0.1"
        val s = redactLogLine(line, "srvpass123")
        assertTrue(s.contains("***"))
        assertTrue(!s.contains("eyJhbGciOi") && !s.contains("Bearer") && !s.contains("srvpass123"))
        val basic = redactLogLine("Authorization: Basic dXNlcjpwYXNz", "")
        assertTrue(!basic.contains("dXNlcjpwYXNz"))
        assertTrue(!redactLogLine("api_key=sk-abcdefgh123456", "").contains("sk-abcdefgh123456"))
    }
}
