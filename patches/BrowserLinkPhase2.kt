package com.ddownloader.app

import java.net.URI
import java.net.URLDecoder

/** User-clicked app links are drafts, never automatic downloads. */
internal object BrowserLinkPhase2 {
    fun fromDeepLink(raw: String?): String? {
        if (raw == null || raw.length > 25000 || raw.any { it.isISOControl() }) return null
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        if (!uri.scheme.equals("ddownloader", true) ||
            !uri.rawAuthority.equals("download", true) ||
            !uri.rawPath.isNullOrEmpty() || uri.rawFragment != null) return null
        val query = uri.rawQuery ?: return null
        if (!query.startsWith("url=") || query.contains('&')) return null
        val decoded = runCatching { URLDecoder.decode(query.substring(4), "UTF-8") }.getOrNull() ?: return null
        return BrowserShare102.validLink(decoded)
    }
}
