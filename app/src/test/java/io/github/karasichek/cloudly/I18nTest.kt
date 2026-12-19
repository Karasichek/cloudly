package io.github.karasichek.cloudly

import io.github.karasichek.cloudly.data.I18n
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class I18nTest {
    @Test fun russianAssetsAreWellFormed() {
        val dir = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .map { File(it, "app/src/main/assets/i18n") }.firstOrNull { it.isDirectory }
            ?: error("i18n assets not found from ${System.getProperty("user.dir")}")
        val dict = File(dir, "ru.tsv").readLines().filter { it.isNotBlank() }
        assertTrue("ru.tsv is unexpectedly small", dict.size > 2000)
        dict.forEach { line ->
            val tab = line.indexOf('\t')
            assertTrue("Bad ru.tsv row: $line", tab > 0 && line.substring(tab + 1).isNotBlank())
        }
        val patterns = File(dir, "ru.patterns.tsv").readLines().filter { it.isNotBlank() }
        assertTrue("ru.patterns.tsv is empty", patterns.isNotEmpty())
        patterns.forEach { line ->
            val tab = line.indexOf('\t')
            assertTrue("Bad ru.patterns.tsv row: $line", tab > 0 && line.substring(tab + 1).isNotBlank())
            Regex("^${line.substring(0, tab)}$")
        }
    }

    @Test fun dynamicPhrasesFollowPatterns() {
        val before = I18n.lang
        I18n.lang = "ru"
        try {
            assertEquals("ТЫ · 12:34", I18n.t("YOU · 12:34"))
            assertEquals("Скачиваю OpenCode 1.2", I18n.t("Downloading OpenCode 1.2"))
            assertEquals("Сервер остановился (код 1). Перезапускаю…", I18n.t("Server stopped (code 1). Restarting…"))
        } finally {
            I18n.lang = before
        }
    }
}
