package com.ddownloader.app

import java.net.URI

/** Untrusted share text is treated as a draft; this never creates a transfer. */
internal object BrowserShare102 {
    private const val MAX_TEXT = 16384
    private const val MAX_URL = 8192
    private val httpLink = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

    fun validLink(value: String): String? {
        if (value.length !in 1..MAX_URL || value.any { it.isWhitespace() || it.isISOControl() }) return null
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", true) && !uri.scheme.equals("http", true)) return null
        if (uri.host.isNullOrBlank() || uri.rawUserInfo != null || uri.port > 65535) return null
        return value
    }

    fun fromText(text: CharSequence?): String? {
        if (text == null || text.length > MAX_TEXT) return null
        val value = text.toString().trim()
        validLink(value)?.let { return it }
        val links = httpLink.findAll(value).map { it.value }.distinct().take(2).toList()
        return links.singleOrNull()?.let(::validLink)
    }
}
