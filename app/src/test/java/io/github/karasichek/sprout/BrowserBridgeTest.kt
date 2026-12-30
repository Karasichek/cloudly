package io.github.karasichek.sprout

import io.github.karasichek.sprout.data.BrowserScripts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserBridgeTest {
    @Test fun jsStringEscapesQuotesNewlinesAndControls() {
        assertEquals("\"plain\"", BrowserScripts.jsString("plain"))
        assertEquals("\"a\\\"b\\\\c\\n\\t\\r\"", BrowserScripts.jsString("a\"b\\c\n\t\r"))
        assertEquals("\"\\u0000\\u001f\\u2028\\u2029\"", BrowserScripts.jsString("\u0000\u001f\u2028\u2029"))
    }

    @Test fun scriptsEmbedArgumentsAsLiterals() {
        assertTrue(BrowserScripts.click(7).contains("window.__oc[7]"))
        val type = BrowserScripts.type(3, "he said \"hi\"\n", submit = true)
        assertTrue(type.contains("\"he said \\\"hi\\\"\\n\""))
        assertTrue(type.contains("requestSubmit"))
        assertFalse(BrowserScripts.type(3, "x", submit = false).contains("requestSubmit"))
        assertTrue(BrowserScripts.eval("1 + 1").contains("eval(\"1 + 1\")"))
        assertTrue(BrowserScripts.SNAPSHOT.contains("window.__oc = els"))
    }
}
