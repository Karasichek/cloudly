package io.github.karasichek.cloudly

import io.github.karasichek.cloudly.data.DefaultAssistant
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultAssistantTest {
    @Test fun pkgOfFlattenedComponents() {
        assertEquals("io.github.karasichek.cloudly", DefaultAssistant.pkgOf("io.github.karasichek.cloudly/.AssistActivity"))
        assertEquals("com.google.android.googlequicksearchbox", DefaultAssistant.pkgOf("com.google.android.googlequicksearchbox/com.google.android.voiceinteraction.GmVoiceInteractionService"))
        assertEquals("", DefaultAssistant.pkgOf(null))
        assertEquals("", DefaultAssistant.pkgOf(""))
    }
}
