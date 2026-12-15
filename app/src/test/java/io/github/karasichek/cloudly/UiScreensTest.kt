package io.github.karasichek.cloudly

import io.github.karasichek.cloudly.api.MessageInfo
import io.github.karasichek.cloudly.api.Part
import io.github.karasichek.cloudly.api.str
import io.github.karasichek.cloudly.data.ChatMessage
import io.github.karasichek.cloudly.ui.screens.Chapters
import io.github.karasichek.cloudly.ui.screens.assistantText
import io.github.karasichek.cloudly.ui.screens.changedFiles
import io.github.karasichek.cloudly.ui.screens.messagePlain
import io.github.karasichek.cloudly.ui.screens.messageText
import io.github.karasichek.cloudly.ui.screens.nextTipIndex
import io.github.karasichek.cloudly.ui.screens.stepsSummary
import io.github.karasichek.cloudly.ui.screens.tipList
import io.github.karasichek.cloudly.ui.screens.toolSummary
import io.github.karasichek.cloudly.ui.screens.troubleOf
import io.github.karasichek.cloudly.ui.screens.userText
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Layer 6: what a chat screen shows and how the error card classifies a failure. */
class UiScreensTest {
    private fun part(type: String, vararg pairs: Pair<String, JsonElement>) =
        Part(JsonObject(mapOf("type" to JsonPrimitive(type)) + pairs.toMap()))

    private fun message(id: String, role: String, vararg parts: Part) =
        ChatMessage(id, MessageInfo(id = id, role = role)).also { it.parts.addAll(parts) }

    private fun tool(name: String, status: String, path: String) = part(
        "tool",
        "tool" to JsonPrimitive(name),
        "state" to buildJsonObject {
            put("status", JsonPrimitive(status))
            put("input", buildJsonObject { put("filePath", JsonPrimitive(path)) })
        },
    )

    @Test fun userTextSkipsSyntheticAttachments() {
        val m = message(
            "m1", "user",
            part("text", "text" to JsonPrimitive("look at this")),
            part("text", "text" to JsonPrimitive("<attached-file .../>"), "synthetic" to JsonPrimitive("true")),
        )
        assertEquals("look at this", userText(m))
        assertEquals("look at this", messageText(m))

        val reply = message(
            "m2", "assistant",
            part("text", "text" to JsonPrimitive("first")),
            part("text", "text" to JsonPrimitive("second")),
        )
        assertEquals("first\n\nsecond", assistantText(reply))
        assertEquals("first\n\nsecond", messageText(reply))
    }

    @Test fun plainTextDropsMarkdownDecoration() {
        val m = message("m1", "assistant", part("text", "text" to JsonPrimitive("# Title\n**bold** [link](https://example.com)")))
        assertEquals("Title\nbold link", messagePlain(m))
    }

    @Test fun chapterTitlesAreTrimmedAndCut() {
        assertEquals("Hello world", Chapters.titleFrom("  ## Hello world  "))
        assertEquals("Chapter", Chapters.titleFrom("   "))
        assertEquals(40, Chapters.titleFrom("x".repeat(100)).length)
    }

    @Test fun changedFilesAreOrderedAndUnique() {
        val parts = listOf(
            part("patch", "files" to kotlinx.serialization.json.JsonArray(listOf(JsonPrimitive("/root/a.txt"), JsonPrimitive("/root/b.txt"), JsonPrimitive("/root/a.txt")))),
            tool("write", "completed", "/root/a.txt"),
            tool("edit", "running", "/root/c.txt"),
            tool("bash", "completed", "/root/d.sh"),
        )
        assertEquals(listOf("/root/a.txt", "/root/b.txt"), changedFiles(parts))
    }

    @Test fun stepsSummaryCountsDistinctFilesAndFailures() {
        val parts = listOf(
            Part(JsonObject(mapOf("type" to JsonPrimitive("reasoning")))),
            tool("write", "completed", "/root/a.txt"),
            tool("edit", "completed", "/root/a.txt"),
            tool("bash", "error", "ls"),
        )
        assertEquals("Thought, ran a command, edited a file · 1 failed", stepsSummary(parts))
        assertEquals(
            "a.txt",
            toolSummary(buildJsonObject { put("filePath", JsonPrimitive("/root/work/a.txt")) }),
        )
        assertEquals("", toolSummary(null))
    }

    @Test fun errorCardNamesTheActualProblem() {
        assertEquals("You stopped this reply", troubleOf("MessageAbortedError", "").title)
        assertTrue(troubleOf(null, "401 unauthorized").signIn)
        assertTrue(troubleOf(null, "context length exceeded").compact)
        assertFalse(troubleOf(null, "context length exceeded").retry)
        assertFalse(troubleOf(null, "network timeout").model)
        assertTrue(troubleOf("APIError", "who knows").retry)
        assertEquals("Continue the work, or pick another model.", troubleOf("APIError", "who knows").hint)
    }

    @Test fun tipRotationStaysInsideItsOwnList() {
        for (code in listOf(false, true)) {
            val list = tipList(code)
            assertTrue(list.isNotEmpty())
            var i = 0
            repeat(list.size * 3 + 1) {
                i = nextTipIndex(i, list.size)
                assertTrue(i in list.indices)
                assertTrue(list[i].isNotBlank())
            }
        }
        assertEquals(0, nextTipIndex(3, 4))
        assertEquals(0, nextTipIndex(0, 0))
    }
}
