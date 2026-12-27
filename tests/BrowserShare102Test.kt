package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class BrowserShare102Test {
    @Test fun directAndTextLinks() {
        assertEquals("https://example.org/file.pdf?name=a%20b", BrowserShare102.fromText("https://example.org/file.pdf?name=a%20b"))
        assertEquals("http://example.org/file.zip", BrowserShare102.fromText("Download file\nhttp://example.org/file.zip"))
        assertEquals("https://example.org/a", BrowserShare102.fromText("https://example.org/a\nhttps://example.org/a"))
    }

    @Test fun rejectsUnsupportedOrAmbiguousInput() {
        listOf(null, "", "javascript:alert(1)", "file:///sdcard/a", "content://app/a",
            "https://user:pass@example.org/file", "https://", "https://example.org:99999/file",
            "https://example.org/a https://example.org/b", "x".repeat(16385)).forEach {
            assertNull(it?.take(40), BrowserShare102.fromText(it))
        }
    }

    @Test fun doesNotModifyTheUrl() {
        val url = "https://example.org/a%2Fb.zip?token=x%2B%3D#fragment"
        assertEquals(url, BrowserShare102.fromText(url))
    }
}
