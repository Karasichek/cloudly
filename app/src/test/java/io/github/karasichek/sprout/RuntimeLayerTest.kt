package io.github.karasichek.sprout

import io.github.karasichek.sprout.data.Attachments
import io.github.karasichek.sprout.data.CHAT_DIR
import io.github.karasichek.sprout.data.MEMORY_DIR
import io.github.karasichek.sprout.data.Skills
import io.github.karasichek.sprout.data.redactLogLine
import io.github.karasichek.sprout.runtime.BOOTSTRAP_DIRS
import io.github.karasichek.sprout.runtime.Downloader
import io.github.karasichek.sprout.runtime.RuntimeController
import io.github.karasichek.sprout.runtime.Storage
import io.github.karasichek.sprout.runtime.StorageUse
import io.github.karasichek.sprout.runtime.createGuestDirs
import io.github.karasichek.sprout.runtime.resolveGuestPath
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
        withTempDir("oc-bootstrap") { root ->
            createGuestDirs(root)
            BOOTSTRAP_DIRS.forEach { assertTrue("missing $it", File(root, it.trimStart('/')).isDirectory) }
            // the data layer writes to these paths: lazy mkdirs must not be their only source
            listOf(CHAT_DIR, MEMORY_DIR, Attachments.UPLOADS, Skills.DIR).forEach {
                assertTrue("$it is not bootstrapped", it in BOOTSTRAP_DIRS)
            }
        }
    }

    @Test fun sizeCountsRegularFilesWithoutFollowingLinks() {
        withTempDir("oc-storage") { dir ->
            val nested = File(dir, "nested")
            assertTrue(nested.mkdirs())
            File(nested, "data.txt").writeText("12345")
            Files.createSymbolicLink(File(dir, "link").toPath(), nested.toPath())
            assertEquals(5L, Storage.size(dir))
            assertEquals(0L, Storage.size(File(dir, "missing")))
            assertTrue(Storage.APT_SLIM.contains("Keep-Downloaded-Packages"))
            assertTrue(Storage.APT_SLIM.contains("Install-Recommends \"false\""))
            assertTrue(Storage.APT_SLIM.contains("Install-Suggests \"false\""))
            assertTrue(Storage.APT_SLIM.contains("GzipIndexes"))
        }
    }

    @Test fun deleteTreeLeavesLinkedDirsAlone() {
        withTempDir("oc-delete") { dir ->
            val keep = File(dir, "keep")
            assertTrue(keep.mkdirs())
            File(keep, "data.txt").writeText("x")
            val chat = File(dir, "chat")
            assertTrue(File(chat, "uploads").mkdirs())
            File(chat, "uploads/a.txt").writeText("a")
            Files.createSymbolicLink(File(chat, "linked").toPath(), keep.toPath())
            Storage.deleteTree(chat)
            assertTrue(!chat.exists())
            assertTrue(File(keep, "data.txt").exists())
        }
    }

    @Test fun bootstrapKeepsOnlyRuntimePackages() {
        val pkgs = RuntimeController.BOOTSTRAP_PKGS.split(" ")
        listOf("bash", "git", "ca-certificates", "tar", "gzip", "curl", "zip", "busybox-static").forEach {
            assertTrue("missing $it", it in pkgs)
        }
        listOf("nodejs", "npm", "lua5.4", "tzdata").forEach {
            assertTrue("unexpected $it", it !in pkgs)
        }
        assertTrue(RuntimeController.APT_CLEAN.contains("/var/lib/apt/lists/*"))
    }

    @Test fun digestOfDownloadedBytesIsStable() {
        withTempDir("oc-download") { dir ->
            val f = File(dir, "payload.bin")
            f.writeBytes("abc".toByteArray())
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Downloader.sha256Of(f))
        }
    }

    @Test fun guestPathsCannotEscapeTheirRoot() {
        withTempDir("oc-guest") { dir ->
            val inside = File(dir, "work/index.html").apply { parentFile?.mkdirs(); writeText("ok") }
            assertEquals(inside.canonicalPath, resolveGuestPath(dir, "/work/index.html")?.canonicalPath)
            assertNull(resolveGuestPath(dir, "/work/../../secret"))
            assertNull(resolveGuestPath(dir, "/../secret"))
            assertNull(resolveGuestPath(dir, "work/index.html"))
            val outside = Files.createTempFile("oc-outside", ".txt").toFile()
            try {
                Files.createSymbolicLink(File(dir, "link").toPath(), outside.toPath())
                assertNull(resolveGuestPath(dir, "/link"))
            } finally {
                outside.delete()
            }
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

    @Test fun redactionHidesBridgeTokens() {
        val token = "0123456789abcdef0123456789abcdef0123"
        val llm = redactLogLine("GET http://127.0.0.1:4097/llm/$token/chat failed", "", phoneToken = token)
        assertTrue(!llm.contains(token) && llm.contains("/llm/***"))
        val preview = redactLogLine("GET /preview/$token/index.html 200", previewToken = token)
        assertTrue(!preview.contains(token) && preview.contains("/preview/***"))
        assertTrue(!redactLogLine("GET /llm/$token/chat", "").contains(token))
    }
}
