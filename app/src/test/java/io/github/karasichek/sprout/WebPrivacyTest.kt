package io.github.karasichek.sprout

import io.github.karasichek.sprout.data.WebPrivacy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Social personal pages ask first; publications and links the user sent are allowed. */
class WebPrivacyTest {
    @Test fun personalPagesNeedTheUsersOk() {
        assertTrue(WebPrivacy.needsAsk("https://vk.com/ivan"))
        assertTrue(WebPrivacy.needsAsk("https://m.vk.com/ivan"))
        assertTrue(WebPrivacy.needsAsk("https://vk.ru/ivan"))
        assertTrue(WebPrivacy.needsAsk("curl -sL \"https://x.com/someone\""))
        assertTrue(WebPrivacy.needsAsk("https://t.me/somechannel"))
        assertTrue(WebPrivacy.needsAsk("https://t.me/s/somechannel"))
        assertTrue(WebPrivacy.needsAsk("https://www.instagram.com/someone/"))
        assertTrue(WebPrivacy.needsAsk("curl -sL https://r.jina.ai/https://vk.com/ivan"))
        assertTrue(WebPrivacy.needsAsk("curl -sL 'https://r.jina.ai/https://vk.ru/ivan'"))
        assertTrue(WebPrivacy.needsAsk("wget https://wa.me/79990000000"))
        assertTrue(WebPrivacy.needsAsk("https://www.reddit.com/user/someone"))
    }

    @Test fun publicationsAndOtherSitesAreFine() {
        assertFalse(WebPrivacy.needsAsk("https://vk.com/wall-123_456"))
        assertFalse(WebPrivacy.needsAsk("https://vk.com/video-1_2"))
        assertFalse(WebPrivacy.needsAsk("https://x.com/someone/status/123456"))
        assertFalse(WebPrivacy.needsAsk("https://twitter.com/i/status/123"))
        assertFalse(WebPrivacy.needsAsk("https://t.me/somechannel/123"))
        assertFalse(WebPrivacy.needsAsk("https://t.me/s/somechannel/123"))
        assertFalse(WebPrivacy.needsAsk("https://instagram.com/p/AbC123"))
        assertFalse(WebPrivacy.needsAsk("https://www.reddit.com/r/rust/comments/abc/title/"))
        assertFalse(WebPrivacy.needsAsk("https://www.youtube.com/watch?v=abc"))
        assertFalse(WebPrivacy.needsAsk("https://youtu.be/abc"))
        assertFalse(WebPrivacy.needsAsk("https://box.com/file"))
        assertFalse(WebPrivacy.needsAsk("https://example.com/page"))
        assertFalse(WebPrivacy.needsAsk("curl -sL https://example.com/vk.com"))
    }

    @Test fun linkTheUserSentIsAllowedOnce() {
        val sent = WebPrivacy.userLinks("Посмотри https://vk.com/ivan, и всё")
        assertEquals(setOf("vk.com/ivan"), sent)
        assertFalse(WebPrivacy.needsAsk("curl -sL https://vk.com/ivan", sent))
        assertFalse(WebPrivacy.needsAsk("webfetch https://vk.com/ivan?from=me", sent))
        assertTrue(WebPrivacy.needsAsk("curl -sL https://vk.com/ivan/photos", sent))
        assertTrue(WebPrivacy.needsAsk("curl -sL https://vk.com/petr", sent))
    }

    @Test fun rulesCoverWebAndShell() {
        val rules = WebPrivacy.askRules()
        assertTrue(rules.contains("webfetch" to "*vk.com*"))
        assertTrue(rules.contains("bash" to "*t.me*"))
        assertTrue(WebPrivacy.blocks(rules.map { it.second }))
    }

    @Test fun userinfoDoesNotHideTheHost() {
        assertTrue(WebPrivacy.needsAsk("https://evil.com@vk.com/ivan"))
        assertTrue(WebPrivacy.blocks(listOf("webfetch" to "https://evil.com@vk.com/ivan")))
    }
}
