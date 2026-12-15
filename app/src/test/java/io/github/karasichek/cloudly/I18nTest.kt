package io.github.karasichek.cloudly

import io.github.karasichek.cloudly.data.I18n
import org.junit.Assert.assertEquals
import org.junit.Test

class I18nTest {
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
