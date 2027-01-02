package io.github.karasichek.sprout

import io.github.karasichek.sprout.api.ApiException
import io.github.karasichek.sprout.api.MessageInfo
import io.github.karasichek.sprout.api.ModelRef
import io.github.karasichek.sprout.api.Part
import io.github.karasichek.sprout.api.Session
import io.github.karasichek.sprout.api.Tokens
import io.github.karasichek.sprout.api.arr
import io.github.karasichek.sprout.api.bool
import io.github.karasichek.sprout.api.dbl
import io.github.karasichek.sprout.api.long
import io.github.karasichek.sprout.api.mcpActionUrl
import io.github.karasichek.sprout.api.obj
import io.github.karasichek.sprout.api.parsePermission
import io.github.karasichek.sprout.api.parseApiResponse
import io.github.karasichek.sprout.api.parseHealth
import io.github.karasichek.sprout.api.parseQuestion
import io.github.karasichek.sprout.api.str
import io.github.karasichek.sprout.data.CHAT_DIR
import io.github.karasichek.sprout.data.Devices
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Layer 1: the shape of everything the OpenCode server sends. */
class ApiLayerTest {
    private fun jsonObject(vararg pairs: Pair<String, JsonElement>) = JsonObject(pairs.toMap())

    @Test fun jsonAccessorsRejectWrongTypes() {
        val o = jsonObject(
            "s" to JsonPrimitive("hi"), "n" to JsonPrimitive(12),
            "d" to JsonPrimitive(1.5), "b" to JsonPrimitive(true),
            "nil" to JsonNull, "child" to jsonObject("x" to JsonPrimitive("y")),
        )
        assertEquals("hi", o.str("s"))
        assertEquals(12L, o.long("n"))
        assertEquals(1.5, o.dbl("d")!!, 0.0001)
        assertEquals(true, o.bool("b"))
        assertEquals("12", o.str("n"))
        assertNull(o.long("s"))
        assertNull(o.str("nil"))
        assertEquals("y", o.obj("child")?.str("x"))
        assertNull(o.arr("s"))
    }

    @Test fun permissionDefaultsAndNestedCallId() {
        val empty = parsePermission(jsonObject())
        assertEquals("", empty.id)
        assertEquals("", empty.permission)
        assertTrue(empty.patterns.isEmpty())
        assertTrue(empty.metadata.isEmpty())
        assertNull(empty.callID)

        val p = parsePermission(jsonObject(
            "id" to JsonPrimitive("perm-1"),
            "sessionID" to JsonPrimitive("ses-1"),
            "permission" to JsonPrimitive("bash"),
            "patterns" to JsonArray(listOf(JsonPrimitive("ls"), JsonPrimitive("git status"))),
            "tool" to jsonObject("callID" to JsonPrimitive("call-1")),
        ))
        assertEquals("perm-1", p.id)
        assertEquals("ses-1", p.sessionID)
        assertEquals(listOf("ls", "git status"), p.patterns)
        assertEquals("call-1", p.callID)
    }

    @Test fun questionCustomDefaultsToTrue() {
        val q = parseQuestion(jsonObject(
            "id" to JsonPrimitive("q-1"),
            "questions" to JsonArray(listOf(jsonObject(
                "question" to JsonPrimitive("Which one?"),
                "header" to JsonPrimitive("Pick"),
                "options" to JsonArray(listOf(jsonObject(
                    "label" to JsonPrimitive("A"), "description" to JsonPrimitive("First"),
                ))),
            ))),
        ))
        assertEquals("q-1", q.id)
        assertEquals(1, q.questions.size)
        assertEquals("Which one?", q.questions[0].question)
        assertEquals("A", q.questions[0].options[0].label)
        assertEquals("First", q.questions[0].options[0].description)
        assertFalse(q.questions[0].multiple)
        assertTrue(q.questions[0].custom)
        assertTrue(parseQuestion(jsonObject()).questions.isEmpty())
    }

    @Test fun tokenAndModelFallbacks() {
        assertEquals(6L, Tokens(input = 1, output = 2, reasoning = 3).sum)
        assertEquals(99L, Tokens(input = 1, total = 99).sum)
        assertEquals("m", ModelRef(id = "m").model)
        assertEquals("m2", ModelRef(id = "m", modelID = "m2").model)
        assertEquals("", ModelRef().model)
    }

    @Test fun sessionTitlesAndErrorText() {
        assertEquals("New chat", Session(id = "s", directory = CHAT_DIR).displayTitle)
        assertEquals("New session", Session(id = "s", title = "New session - 2026-11-30").displayTitle)
        assertEquals("My chat", Session(id = "s", title = "My chat").displayTitle)

        val err = MessageInfo(id = "m", error = buildJsonObject {
            put("data", buildJsonObject { put("message", "quota used") })
            put("name", "APIError")
        })
        assertEquals("quota used", err.errorMessage)
        assertEquals("APIError", err.errorName)
        assertNull(MessageInfo(id = "m").errorMessage)
    }

    @Test fun partsKeepTheirRawJson() {
        val p = Part(jsonObject("type" to JsonPrimitive("text"), "text" to JsonPrimitive("old")))
        assertEquals("text", p.type)
        assertEquals("new", p.withText("new").text)
        assertEquals("old", p.text)
    }

    @Test fun malformedQuestionsAreSkipped() {
        val q = parseQuestion(jsonObject(
            "id" to JsonPrimitive("q-2"),
            "questions" to JsonArray(listOf(
                JsonNull,
                JsonPrimitive("not an object"),
                jsonObject(
                    "question" to JsonPrimitive("Keep?"),
                    "options" to JsonArray(listOf(JsonNull, JsonPrimitive("nope"), jsonObject("label" to JsonPrimitive("Yes")))),
                ),
            )),
        ))
        assertEquals("q-2", q.id)
        assertEquals(1, q.questions.size)
        assertEquals("Keep?", q.questions[0].question)
        assertEquals(1, q.questions[0].options.size)
        assertEquals("Yes", q.questions[0].options[0].label)
    }

    @Test fun malformedSuccessBodyThrows() {
        val e = runCatching { parseApiResponse("<html><body>502 Bad Gateway</body></html>", 200) }.exceptionOrNull()
        assertTrue(e is ApiException)
        assertEquals(200, (e as ApiException).code)
        assertTrue(e.message!!.contains("<html>"))
        assertNull(parseApiResponse("", 200))
        assertEquals("ok", (parseApiResponse("{\"a\":\"ok\"}", 200) as JsonObject).str("a"))
    }

    @Test fun nonJsonSuccessBodyThrows() {
        for (body in listOf("OK", "\"OK\"", "null", "42", "{\"a\":1} tail")) {
            val e = runCatching { parseApiResponse(body, 200) }.exceptionOrNull()
            assertTrue(body, e is ApiException)
            assertEquals(200, (e as ApiException).code)
        }
        assertEquals(JsonPrimitive(true), parseApiResponse("true", 200))
    }

    @Test fun unhealthyHealthThrows() {
        val e = runCatching { parseHealth("{\"healthy\":false}", 200) }.exceptionOrNull()
        assertTrue(e is ApiException)
        assertEquals(200, (e as ApiException).code)
        assertEquals("1.2.3", parseHealth("{\"healthy\":true,\"version\":\"1.2.3\"}", 200))
        assertNull(parseHealth("{\"healthy\":true}", 200))
        assertTrue(runCatching { parseHealth("OK", 200) }.exceptionOrNull() is ApiException)
    }

    @Test fun mcpNamesAreEncodedInPath() {
        val u = mcpActionUrl("http://127.0.0.1:4096", "my tool/x?y", "connect")
        assertEquals(listOf("mcp", "my tool/x?y", "connect"), u.toHttpUrl().pathSegments)
        assertFalse(u.contains('?'))
        assertEquals("http://host:4096/mcp/a/disconnect", mcpActionUrl("http://host:4096/", "a", "disconnect"))
    }

    @Test fun remoteAddressDefaultsToHttps() {
        assertEquals("https://192.168.0.5:4096", Devices.normalize("192.168.0.5"))
        assertEquals("http://127.0.0.1:4096", Devices.normalize("127.0.0.1:4096"))
        assertEquals("http://localhost:4096", Devices.normalize("localhost"))
        assertEquals("http://192.168.0.5:4096", Devices.normalize("http://192.168.0.5:4096"))
    }
}
