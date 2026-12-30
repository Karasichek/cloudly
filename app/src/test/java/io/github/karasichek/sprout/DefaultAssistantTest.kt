package io.github.karasichek.sprout

import io.github.karasichek.sprout.data.DefaultAssistant
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultAssistantTest {
    @Test fun pkgOfFlattenedComponents() {
        assertEquals("io.github.karasichek.sprout", DefaultAssistant.pkgOf("io.github.karasichek.sprout/.AssistActivity"))
        assertEquals("com.google.android.googlequicksearchbox", DefaultAssistant.pkgOf("com.google.android.googlequicksearchbox/com.google.android.voiceinteraction.GmVoiceInteractionService"))
        assertEquals("", DefaultAssistant.pkgOf(null))
        assertEquals("", DefaultAssistant.pkgOf(""))
    }
}
