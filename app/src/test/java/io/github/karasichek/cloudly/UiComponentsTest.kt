package io.github.karasichek.cloudly

import io.github.karasichek.cloudly.data.UsageWindow
import io.github.karasichek.cloudly.ui.components.Fmt
import io.github.karasichek.cloudly.ui.components.Greetings
import io.github.karasichek.cloudly.ui.components.OutFiles
import io.github.karasichek.cloudly.ui.components.ProviderIcons
import io.github.karasichek.cloudly.ui.components.SLASH_TOKEN
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Locale

/** Layer 5: the small pure helpers inside UI components. */
class UiComponentsTest {
    private lateinit var locale: Locale

    @Before fun useKnownLocale() {
        locale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After fun restoreLocale() {
        Locale.setDefault(locale)
    }

    @Test fun moneyAndTokensAreReadable() {
        assertEquals("$1.20", Fmt.money(1.2))
        assertEquals("$120", Fmt.money(120.0))
        assertEquals("<$0.01", Fmt.price(0.001))
        assertEquals("$0.00", Fmt.price(0.0))
        assertEquals("999", Fmt.tokens(999))
        assertEquals("1.5k", Fmt.tokens(1500))
        assertEquals("12k", Fmt.tokens(12_000))
        assertEquals("1.2M", Fmt.tokens(1_200_000))
        assertEquals("85%", Fmt.percent(85.0))
        assertEquals("1 reply", Fmt.count(1, "reply", "replies"))
        assertEquals("3 replies", Fmt.count(3, "reply", "replies"))
    }

    @Test fun officialWindowsHaveNoMoneyLine() {
        val estimated = UsageWindow("5-hour", 1.2, 12.0, null)
        assertEquals("≈ $1.20 of $12.00", Fmt.spent(estimated))
        assertEquals("≈ $1.20 / $12.00", Fmt.spent(estimated, " / "))
        assertEquals(null, Fmt.spent(estimated.copy(official = true)))
    }

    @Test fun writtenFilesOnlyListsHandoutsFromWriteTools() {
        fun write(path: String) = buildJsonObject {
            put("tool", "write")
            put("state", buildJsonObject { put("input", buildJsonObject { put("filePath", path) }) })
        }
        val patch = buildJsonObject {
            put("tool", "patch")
            put("state", buildJsonObject { put("input", buildJsonObject { put("filePath", "/root/outbox/ignored.pdf") }) })
        }
        val parts: List<JsonObject> = listOf(
            write("/root/outbox/report.pdf"), write("/root/outbox/report.pdf"),
            write("/root/outbox/README.md"), write("/root/work/Main.kt"), patch,
        )
        assertEquals("`/root/outbox/report.pdf`", OutFiles.written(parts))
        assertTrue(OutFiles.handout.contains("pdf"))
        assertFalse(OutFiles.handout.contains("kt"))
    }

    @Test fun slashCommandsAreMatchedAtWordStart() {
        assertTrue(SLASH_TOKEN.containsMatchIn("/skill"))
        assertTrue(SLASH_TOKEN.containsMatchIn("hello /name args"))
        assertFalse(SLASH_TOKEN.containsMatchIn("hi/name"))
        assertEquals("name", SLASH_TOKEN.find("hello /name args")!!.groupValues[2])
    }

    @Test fun greetingsHaveTwoLinesAndNoPlaceholder() {
        val lines = Greetings.pick("Ada", false).lines()
        assertEquals(2, lines.size)
        assertTrue(lines.all { it.isNotBlank() && !it.contains("{name}") })
        assertTrue(Greetings.pick("", true).lines()[0].isNotBlank())
    }

    @Test fun providerIconsResolveKnownIdsAndFallBackForUnknown() {
        assertEquals("openai", ProviderIcons.resolve("openai"))
        assertEquals("anthropic", ProviderIcons.resolve("anthropic"))
        assertEquals("gemini", ProviderIcons.resolve("google"))
        assertEquals("githubcopilot", ProviderIcons.resolve("github-copilot"))
        assertEquals("zhipu", ProviderIcons.resolve("zai"))
        assertEquals("ollama", ProviderIcons.resolve("ollama-home"))
        assertNull(ProviderIcons.resolve("my-local-server"))
    }
}
