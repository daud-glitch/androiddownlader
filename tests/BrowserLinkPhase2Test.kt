package com.ddownloader.app

import java.net.URLEncoder
import org.junit.Assert.*
import org.junit.Test

class BrowserLinkPhase2Test {
    private fun link(url: String) = "ddownloader://download?url=" + URLEncoder.encode(url, "UTF-8")

    @Test fun exactFileLinkThroughAppHandoff() {
        val file = "https://example.org/a%20b.zip?download=1&token=abc%2B%3D#part"
        assertEquals(file, BrowserLinkPhase2.fromDeepLink(link(file)))
        assertEquals("http://example.org/report.pdf", BrowserLinkPhase2.fromDeepLink(link("http://example.org/report.pdf")))
    }

    @Test fun rejectsUntrustedInputAndAmbiguousArguments() {
        listOf(null, "", "https://example.org/file.pdf", "ddownloader://wrong?url=x",
            "ddownloader://download/extra?url=x", "ddownloader://download?url=%XX",
            link("file:///sdcard/file"), link("javascript:alert(1)"),
            link("https://user:secret@example.org/file"),
            link("https://example.org/f") + "&url=https://example.org/other",
            link("https://example.org/f") + "#fragment",
            link("https://example.org/" + "x".repeat(8192))).forEach {
            assertNull(BrowserLinkPhase2.fromDeepLink(it))
        }
    }
}
