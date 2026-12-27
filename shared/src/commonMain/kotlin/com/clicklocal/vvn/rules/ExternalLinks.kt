package com.clicklocal.vvn.rules

/**
 * Normalize manually entered database links for venue detail. Ports `instagram-url.ts` and
 * `venue-website-url.ts`.
 */
object ExternalLinks {

    private val HANDLE_JUNK = Regex("""[^A-Za-z0-9._]""")

    /**
     * Build an Instagram profile from a handle such as "@pan.dulce", a full URL or
     * something in between. Return `null` if no usable profile remains.
     */
    fun instagramProfileUrl(raw: String?): String? {
        var value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null

        // For a URL, keep the first path segment.
        val withoutScheme = value.removePrefix("https://").removePrefix("http://")
        if (withoutScheme.startsWith("instagram.com", ignoreCase = true) ||
            withoutScheme.startsWith("www.instagram.com", ignoreCase = true)
        ) {
            value = withoutScheme.substringAfter('/', "").substringBefore('/').substringBefore('?')
        }

        val handle = HANDLE_JUNK.replace(value.removePrefix("@"), "")
        if (handle.isEmpty()) return null
        return "https://instagram.com/$handle"
    }

    /** Website URL with a scheme. Return `null` if empty or missing a host. */
    fun websiteUrl(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        val withScheme = when {
            value.startsWith("http://", ignoreCase = true) -> value
            value.startsWith("https://", ignoreCase = true) -> value
            else -> "https://$value"
        }
        // Require a host with a dot. A bare "foo" is not a usable site.
        val host = withScheme.substringAfter("://").substringBefore('/')
        if (!host.contains('.') || host.startsWith('.') || host.endsWith('.')) return null
        return withScheme
    }

    private val WHATSAPP_HOSTS = setOf("wa.me", "www.wa.me", "api.whatsapp.com", "wa.link")

    /**
     * Business-owned WhatsApp link saved as its website, such as a `wa.me` link with a
     * prefilled message. Returns the link unchanged, or `null` for a regular website.
     * Hosts must match exactly so lookalike domains are never shown as WhatsApp.
     */
    fun whatsAppLink(raw: String?): String? {
        val url = websiteUrl(raw) ?: return null
        if (!url.startsWith("https://", ignoreCase = true)) return null
        val host = url.substring("https://".length).takeWhile { it !in "/?#\\" }
        return url.takeIf { host.lowercase() in WHATSAPP_HOSTS }
    }
}
