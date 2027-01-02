package io.github.karasichek.sprout

import io.github.karasichek.sprout.api.Session
import io.github.karasichek.sprout.data.AppLaunch
import io.github.karasichek.sprout.data.Attachments
import io.github.karasichek.sprout.data.ChatKind
import io.github.karasichek.sprout.data.CHAT_DIR
import io.github.karasichek.sprout.data.ContextInfo
import io.github.karasichek.sprout.data.ContextUsage
import io.github.karasichek.sprout.data.Devices
import io.github.karasichek.sprout.data.Git
import io.github.karasichek.sprout.data.Limits
import io.github.karasichek.sprout.data.MegaGeo
import io.github.karasichek.sprout.data.MemoryIO
import io.github.karasichek.sprout.data.MemGraph
import io.github.karasichek.sprout.data.Rewind
import io.github.karasichek.sprout.data.Review
import io.github.karasichek.sprout.data.Skills
import io.github.karasichek.sprout.data.Sounds
import io.github.karasichek.sprout.data.Timeline
import io.github.karasichek.sprout.data.Updater
import io.github.karasichek.sprout.data.UsageWindow
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Layer 2: the rules that decide what a chat is, what an error means and what is safe to undo. */
class DataLayerTest {
    @Test fun chatKindFromFolderSummaryAndTitle() {
        assertEquals(ChatKind.Code, ChatKind.of(Session(id = "s", directory = "/root/work/app")))
        assertEquals(ChatKind.Code, ChatKind.of(Session(id = "s", directory = CHAT_DIR, title = "Fix the crash")))
        assertEquals(
            ChatKind.Code,
            ChatKind.of(Session(id = "s", directory = CHAT_DIR, summary = buildJsonObject { put("files", JsonPrimitive(2)) })),
        )
        assertEquals(ChatKind.Code, ChatKind.of(Session(id = "s", directory = CHAT_DIR, title = "count.sh")))
        assertEquals(ChatKind.Task, ChatKind.of(Session(id = "s", directory = CHAT_DIR, title = "Plan my day")))
        assertEquals(ChatKind.Writing, ChatKind.of(Session(id = "s", directory = CHAT_DIR, title = "Write a poem")))
        assertEquals(ChatKind.Research, ChatKind.of(Session(id = "s", directory = CHAT_DIR, title = "What is the weather")))
        assertEquals(ChatKind.Talk, ChatKind.of(Session(id = "s", directory = CHAT_DIR, title = "Hello there")))
    }

    @Test fun limitErrorsAreToldApartFromBreakages() {
        assertTrue(Limits.isLimit(null, "429 too many requests"))
        assertTrue(Limits.isLimit(null, "The quota for this plan is used up"))
        assertTrue(Limits.isLimit("RateLimitError", "oops"))
        assertFalse(Limits.isLimit(null, "connection reset"))
        assertFalse(Limits.isLimit("APIError", "something went wrong"))
    }

    @Test fun versionsCompareByStage() {
        assertTrue(Updater.compare("v0.0.2-rc-2", "0.0.2 beta-3") > 0)
        assertTrue(Updater.compare("0.0.2 beta-3", "0.0.2") < 0)
        assertTrue(Updater.compare("v0.0.3-alpha-1", "0.0.2") > 0)
        assertEquals(0, Updater.compare("v0.0.2-rc-2", "0.0.2 rc 2"))
    }

    @Test fun deviceUrlsAreNormalized() {
        assertEquals("https://192.168.0.5:4096", Devices.normalize("192.168.0.5"))
        assertEquals("http://192.168.0.5:4096/chat", Devices.normalize("http://192.168.0.5:4096/chat/"))
        assertEquals("https://example.com:4096", Devices.normalize("https://example.com/"))
        assertEquals("192.168.0.5", Devices.host("http://192.168.0.5:4096/chat"))
    }

    @Test fun megaGeoUsesSitesAndCountryEndings() {
        assertEquals("San Francisco", MegaGeo.locate("www.github.com")?.city)
        assertEquals("Moscow", MegaGeo.locate("m.habr.com")?.city)
        assertEquals("Berlin", MegaGeo.locate("example.de")?.city)
        assertNull(MegaGeo.locate("nothing-we-know.com"))
    }

    @Test fun gitFolderIsFoundFromTheFilesTheAgentTouched() {
        val repos = setOf("/root/work/sprout")
        fun isRepo(p: String) = p in repos
        assertEquals(
            "/root/work/sprout",
            Git.projectDir(
                CHAT_DIR,
                listOf("/root/work/sprout/tools/bootstrap.sh", "/root/work/sprout/app/src/Main.kt"),
                ::isRepo,
            ),
        )
        assertEquals(CHAT_DIR, Git.projectDir(CHAT_DIR, emptyList(), ::isRepo))
        assertEquals(CHAT_DIR, Git.projectDir(CHAT_DIR, listOf("/root/chats/notes.txt"), ::isRepo))
        assertEquals("/root/work/app", Git.projectDir(null, listOf("/root/work/app/a.txt"), { it == "/root/work/app" }))
    }

    @Test fun contextBufferAndWindows() {
        assertEquals(0L, ContextUsage.buffer(0))
        assertEquals(1500L, ContextUsage.buffer(10_000))
        assertEquals(16_000L, ContextUsage.buffer(32_000))
        assertEquals(30_000L, ContextUsage.buffer(200_000))
        val w = UsageWindow("5-hour", 150.0, 100.0, null, official = true)
        assertEquals(1.0, w.fraction, 0.0001)
        assertEquals(150.0, w.percent, 0.0001)
        val zero = UsageWindow("week", 3.0, 0.0, null)
        assertEquals(0.0, zero.fraction, 0.0001)
        val info = ContextInfo(window = 100, used = 30, buffer = 20, parts = emptyList(), messages = 1, yours = 1, cost = 0.0, tokensIn = 0, tokensOut = 0, measured = true)
        assertEquals(50L, info.free)
        assertEquals(0.3f, info.fraction, 0.001f)
    }

    @Test fun attachmentsAndSizes() {
        assertTrue(Attachments.isTextLike("text/plain", "notes.bin"))
        assertTrue(Attachments.isTextLike("application/octet-stream", "Main.KT"))
        assertFalse(Attachments.isTextLike("image/png", "photo.png"))
        assertTrue(Attachments.takesImages(null))
        assertTrue(Attachments.takesImages(true))
        assertFalse(Attachments.takesImages(false))
        val loc = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            assertEquals("12 B", Attachments.human(12))
            assertEquals("2 KB", Attachments.human(2048))
            assertEquals("1.5 MB", Attachments.human(1_500_000))
        } finally {
            Locale.setDefault(loc)
        }
        assertEquals("notes.txt" to "/root/uploads/notes.txt", Attachments.parseAttached("<attached-file path=\"/root/uploads/notes.txt\" name=\"notes.txt\" size=\"12\"/>"))
        assertNull(Attachments.parseAttached("just some text"))
    }

    @Test fun soundsAreShortButAudible() {
        val pcm = Sounds.pcm(Sounds.S.Tap)
        assertTrue(pcm.isNotEmpty())
        assertTrue(pcm.any { it != 0.toShort() })
        assertTrue(kotlin.math.abs(pcm[0].toInt()) < 100)
        assertTrue(pcm.all { it.toInt() in -32767..32767 })
    }

    @Test fun skillHeadersAreParsedAndEscaped() {
        val md = "---\nname: my-skill\ndescription: >\n  Says one thing\n  and another\n---\n\nDo the thing.\n"
        val (name, desc, body) = Skills.parse(md)
        assertEquals("my-skill", name)
        assertEquals("Says one thing and another", desc)
        assertEquals("Do the thing.", body)
        val plain = Skills.parse("Just a body.")
        assertNull(plain.first)
        assertEquals("Just a body.", plain.third)
        assertEquals("hello-мир", Skills.slug("Hello, Мир!"))
        assertEquals("skill", Skills.slug("!!!"))
        val rendered = Skills.render("x", "a \"quoted\"\nline", "Body")
        assertTrue(rendered.startsWith("---\nname: x\n"))
        assertTrue(rendered.contains("description: \"a \\\"quoted\\\" line\""))
        assertTrue(rendered.endsWith("Body\n"))
    }

    @Test fun reverseDiffRestoresTheOldText() {
        val after = "one\nchanged\nthree"
        val patch = "@@ -1,3 +1,3 @@\n one\n-old\n+changed\n three"
        assertEquals("one\nold\nthree", Review.reverse(after, patch))
    }

    @Test fun reverseDiffUsesHunkLineWhenBlockIsDuplicated() {
        val after = "ctx\nnew\nend\nctx\nold2\nend"
        val patch = "@@ -1,3 +1,3 @@\n ctx\n-old\n+new\n end\n@@ -4,3 +4,3 @@\n ctx\n-new\n+old2\n end"
        assertEquals("ctx\nold\nend\nctx\nnew\nend", Review.reverse(after, patch))
        assertEquals("prefix\nctx\nold\nend", Review.reverse("prefix\nctx\nnew\nend", "@@ -1,3 +1,3 @@\n ctx\n-old\n+new\n end"))
    }

    @Test fun memoryImportMergesProseAndKeepsUnicodeNames() {
        withTempDir("oc-import-") { root ->
            val src = File(root, "src").apply { mkdirs() }
            val dest = File(root, "dest").apply { mkdirs() }
            File(dest, "about-me.md").writeText("# About me\n\nLives in Berlin\n- likes tea\n")
            File(src, "about-me.md").writeText("# About me\n\nLives in Berlin\n- likes tea\nSpeaks German\n- drinks coffee\n")
            File(src, "Друзья.md").writeText("# Friends\n- Anna\n")
            assertEquals(2, MemoryIO.import(src, dest))
            val merged = File(dest, "about-me.md").readText()
            assertTrue(merged.contains("Speaks German"))
            assertTrue(merged.contains("- drinks coffee"))
            assertEquals(1, merged.lines().count { it == "- likes tea" })
            assertTrue(File(dest, "друзья.md").isFile)
        }
    }

    @Test fun memoryExactOnlyWhenNoLocalShelfWouldBeLost() {
        withTempDir("oc-exact-") { root ->
            val src = File(root, "src").apply { mkdirs() }
            val dest = File(root, "dest").apply { mkdirs() }
            File(dest, "about-me.md").writeText("- tea\n")
            File(dest, "MEMORY.md").writeText("# Memory index\n")
            File(src, "about-me.md").writeText("- tea\n- coffee\n")
            assertFalse(MemoryIO.isCompleteSnapshot(src, dest))
            File(src, "MEMORY.md").writeText("# Memory index\n")
            assertTrue(MemoryIO.isCompleteSnapshot(src, dest))
        }
    }

    @Test fun unzipRejectsParentPathEntries() {
        withTempDir("oc-zip-") { root ->
            val target = File(root, "to").apply { mkdirs() }
            val bytes = ByteArrayOutputStream().use { bos ->
                ZipOutputStream(bos).use { z ->
                    z.putNextEntry(ZipEntry("../escape.md")); z.write("bad".toByteArray()); z.closeEntry()
                    z.putNextEntry(ZipEntry("ok.md")); z.write("good".toByteArray()); z.closeEntry()
                }
                bos.toByteArray()
            }
            MemoryIO.unzip(bytes.inputStream(), target)
            assertFalse(File(root, "escape.md").exists())
            assertTrue(File(target, "ok.md").isFile)
        }
    }

    @Test fun memoryGraphReadsShelvesFactsAndLinks() {
        withTempDir("oc-mem-") { dir ->
            File(dir, "about-me.md").writeText("- likes strong coffee\n- speaks german\n")
            File(dir, "projects.md").writeText("- builds sprout for android\n- [[about me]]\n")
            val g = MemGraph.read(dir, null, mutableSetOf(), true)
            assertEquals(7, g.nodes.size)
            assertEquals(4, g.nodes.count { it.kind == 2 })
            val linkFact = g.nodes.indexOfFirst { it.label == "[[about me]]" }
            assertTrue(linkFact > 0)
            assertTrue(g.links.contains(linkFact to 1))
            assertTrue(g.step() > 0f)
        }
    }

    @Test fun timelineDurationsArePlain() {
        assertEquals("999 ms", Timeline.duration(999))
        assertEquals("1.5 s", Timeline.duration(1500))
        assertEquals("2 min 3 s", Timeline.duration(123_000))
    }

    @Test fun rewindWarningCountsWhatGoesAway() {
        val risk = Rewind.Risk(2, listOf("a.txt", "b.txt"), listOf("npm install -g x"), 1)
        val lines = Rewind.warning(risk, editing = false)
        assertEquals(4, lines.size)
        assertTrue(lines[0].startsWith("2 messages after it"))
        assertTrue(lines[1].contains("a.txt, b.txt"))
        assertTrue(lines[2].startsWith("1 command it ran"))
        assertTrue(lines[3].contains("websites"))
        assertTrue(Rewind.warning(risk, editing = true)[0].startsWith("1 message after it"))
        assertTrue(Rewind.warning(Rewind.Risk(0, emptyList(), emptyList(), 0), false).isEmpty())
    }

    @Test fun appLaunchFindsAndNamesApps() {
        val apps = listOf(AppLaunch.App("Maps", "com.google.android.apps.maps"), AppLaunch.App("Telegram", "org.telegram.messenger"))
        assertEquals("org.telegram.messenger.Settings", AppLaunch.className("org.telegram.messenger", ".Settings"))
        assertEquals("com.android.settings.wifi.WifiSettings", AppLaunch.className("com.android.settings", "com.android.settings.wifi.WifiSettings"))
        assertEquals("Maps — com.google.android.apps.maps\nTelegram — org.telegram.messenger", AppLaunch.listing(apps))
        assertTrue(AppLaunch.matches("Telegram", "org.telegram.messenger", " tele "))
        assertTrue(AppLaunch.matches("Telegram", "org.telegram.messenger", "MESSENGER"))
        assertTrue(AppLaunch.matches("Maps", "com.google.android.apps.maps", ""))
        assertFalse(AppLaunch.matches("Maps", "com.google.android.apps.maps", "telegram"))
    }
}
