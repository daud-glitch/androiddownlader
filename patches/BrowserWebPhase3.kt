package com.ddownloader.app

import java.net.URI
import java.util.Locale

internal data class BrowserFileAnchorPhase3(val url: String, val download: Boolean = false)
internal data class BrowserTabRecordPhase3(val url: String, val desktop: Boolean = false)

/** Browser input policy. No programmatic downloads, stream extraction or browser credentials. */
internal object BrowserWebPhase3 {
    private val streamManifests = setOf("m3u8", "mpd")
    private val preferredFiles = setOf("pdf","zip","7z","rar","tar","gz","iso","exe","msi","deb","rpm","apk",
        "txt","csv","json","xml","yaml","yml","doc","docx","xls","xlsx","ppt","pptx","odt","ods","epub",
        "png","jpg","jpeg","webp","gif","svg","mp4","webm","ogg","wav","mp3","flac","m4a")
    private fun extension(url: String) = runCatching {
        URI(url).path.orEmpty().substringAfterLast('/').substringAfterLast('.', "").lowercase(Locale.ROOT)
    }.getOrDefault("")

    fun draft(raw: String): String? = BrowserShare102.validLink(raw)?.takeUnless { extension(it) in streamManifests }

    /** Anchors are ordinary visible document links supplied by WebView; never raw media sources. */
    fun candidates(anchors: List<BrowserFileAnchorPhase3>): List<String> =
        anchors.asSequence().take(500).mapNotNull { a ->
            val url = draft(a.url) ?: return@mapNotNull null
            if (a.download || extension(url) in preferredFiles ||
                SmartLinks.candidates(url, listOf(url)).isNotEmpty()) url.substringBefore('#') else null
        }.distinct().take(50).toList()

    fun restore(records: List<BrowserTabRecordPhase3>): List<BrowserTabRecordPhase3> =
        records.asSequence().take(8).mapNotNull { r -> BrowserShare102.validLink(r.url)?.let { r.copy(url=it) } }.toList()

    fun pending(queue: List<String>, raw: String): List<String> =
        draft(raw)?.let { BrowserIntakePhase1.enqueue(queue, it) } ?: queue
}
