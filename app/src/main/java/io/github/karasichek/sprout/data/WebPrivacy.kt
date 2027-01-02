package io.github.karasichek.sprout.data

/**
 * Social networks and messengers: the agent may open a single publication (a post, video or photo)
 * and a direct link the user sent in the chat, but a personal page, profile, channel or chat needs
 * the user's OK first. Asked through OpenCode's own permission prompt, so the turn pauses.
 */
object WebPrivacy {
    /** Hosts whose personal pages ask first. Subdomains and proxy links (r.jina.ai/https://…) are caught too. */
    private val DOMAINS = listOf(
        "vk.com", "vk.ru", "vk.me",
        "ok.ru",
        "x.com", "twitter.com",
        "t.me", "telegram.me", "telegram.dog",
        "instagram.com", "threads.net",
        "facebook.com", "fb.com", "fb.me", "m.me", "messenger.com",
        "tiktok.com",
        "reddit.com",
        "linkedin.com",
        "youtube.com", "youtu.be",
        "pinterest.com",
        "snapchat.com",
        "wa.me", "whatsapp.com",
        "discord.com", "discord.gg",
        "signal.me",
        "max.ru",
    )

    /** Host part of the token and of any URL nested in it (a web proxy like r.jina.ai/https://…). */
    private val HOST_IN_URL = Regex("(?i)(?:https?://|//|^)([^/?#:\\s]+)")

    /** A concrete publication, not a profile or a feed. */
    private val PUBLICATIONS = listOf(
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*vk\\.(?:com|ru|me)/(?:wall|video|photo|doc|market|topic|audio|clip|story)[-0-9]"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*(?:x\\.com|twitter\\.com)/(?:[a-z0-9_]+|i)/status(?:es)?/\\d"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*(?:t\\.me|telegram\\.me|telegram\\.dog)/(?:(?:s/)?[a-z0-9_]+/\\d+|c/\\d+/\\d+)"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*instagram\\.com/(?:p|reel|reels|tv)/[a-z0-9_-]"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*threads\\.net/@[a-z0-9_.]+/post/[a-z0-9_-]"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*(?:facebook\\.com|fb\\.com)/(?:[a-z0-9.]+/posts/|permalink\\.php|photo\\.php|story\\.php|share/|reel/|watch|videos?/)"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*tiktok\\.com/@[a-z0-9_.]+/video/\\d"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*ok\\.ru/(?:video|photo|music|movie)/\\d"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*reddit\\.com/(?:r/[a-z0-9_]+/comments/[a-z0-9]+|gallery/[a-z0-9]+)"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*linkedin\\.com/(?:posts/[a-z0-9_-]+|feed/update/[^/?#\\s]+)"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*(?:youtube\\.com/(?:watch|shorts/|live/|embed/)|youtu\\.be/)"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*pinterest\\.com/pin/\\d"),
        Regex("(?i)(?:^|[^a-z0-9-])(?:[a-z0-9-]+\\.)*snapchat\\.com/spotlight/"),
    )

    private val TOKEN = Regex("[^\\s\"'<>()]+")

    /** (permission, pattern) pairs: ask before webfetch or a shell command touches a gated host. */
    fun askRules(): List<Pair<String, String>> = DOMAINS.flatMap { listOf("webfetch" to "*$it*", "bash" to "*$it*") }

    /** True when the text (URL, shell command) wants a personal page or chat that the user did not send. */
    fun needsAsk(text: String, allowedLinks: Set<String> = emptySet()): Boolean = tokens(text).any { t ->
        gated(t) && !isPublication(t) && !allowed(t, allowedLinks)
    }

    /** Any of the permission request's patterns needs the user's OK. */
    fun blocks(patterns: List<String>, allowedLinks: Set<String> = emptySet()): Boolean =
        patterns.any { needsAsk(it, allowedLinks) }

    /** Links the user sent themselves in the message: those the agent may follow directly. */
    fun userLinks(text: String): Set<String> = tokens(text).filter { t ->
        gated(t) && (t.startsWith("http://", true) || t.startsWith("https://", true) || t.contains('/'))
    }.map { normalize(it) }.toSet()

    private fun tokens(text: String) = TOKEN.findAll(text).map { clean(it.value) }.filter { it.isNotEmpty() }

    private fun gated(token: String) = HOST_IN_URL.findAll(token).any { m ->
        val h = m.groupValues[1].lowercase().substringAfterLast('@').trim('*').trimEnd('.')
        DOMAINS.any { d -> h == d || h.endsWith(".$d") }
    }

    private fun isPublication(token: String) = PUBLICATIONS.any { it.containsMatchIn(token) }

    private fun allowed(token: String, allowedLinks: Set<String>): Boolean {
        val n = normalize(token)
        return allowedLinks.any { it == n || n.startsWith("$it?") || n.startsWith("$it#") }
    }

    private fun clean(token: String) = token.trim().trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}')

    private fun normalize(token: String) = clean(token).lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')
}
