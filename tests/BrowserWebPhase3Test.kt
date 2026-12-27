package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class BrowserWebPhase3Test {
    @Test fun visibleFileAnchorsRespectExplicitDownloadAndDeduplicate() {
        val base = "https://example.org/"
        assertEquals(listOf(base+"setup.exe",base+"file.custom",base+"export?id=1"), BrowserWebPhase3.candidates(listOf(
            BrowserFileAnchorPhase3(base+"setup.exe#part"), BrowserFileAnchorPhase3(base+"setup.exe"),
            BrowserFileAnchorPhase3(base+"file.custom"), BrowserFileAnchorPhase3(base+"export?id=1",true),
            BrowserFileAnchorPhase3(base+"index.html"), BrowserFileAnchorPhase3("blob:https://example.org/file",true),
            BrowserFileAnchorPhase3(base+"playlist.m3u8",true),BrowserFileAnchorPhase3("https://user:pass@example.org/f.zip")
        )))
        assertEquals(50, BrowserWebPhase3.candidates((1..600).map { BrowserFileAnchorPhase3(base+"file"+it+".pdf") }).size)
    }

    @Test fun pendingDraftsRetainOriginalSignedUrlAndNeverOverwrite() {
        val a="https://example.org/file.pdf?token=a%2Bb&part=1"
        val b="https://example.org/file.zip"
        val q=BrowserWebPhase3.pending(BrowserWebPhase3.pending(emptyList(),a),b)
        assertEquals(listOf(a,b),q)
        assertEquals(q,BrowserWebPhase3.pending(q,a))
        assertEquals(q,BrowserWebPhase3.pending(q,"file:///tmp/a"))
        assertEquals(q,BrowserWebPhase3.pending(q,"https://example.org/manifest.mpd"))
    }

    @Test fun restoredTabsKeepDesktopModeAndRejectInvalidUrls() {
        val desktop=BrowserTabRecordPhase3("https://example.org/a",true)
        val mobile=BrowserTabRecordPhase3("https://example.org/b",false)
        assertEquals(listOf(desktop,mobile),BrowserWebPhase3.restore(listOf(desktop,BrowserTabRecordPhase3("file:///tmp/a",true),mobile)))
        assertEquals(8,BrowserWebPhase3.restore((1..10).map{BrowserTabRecordPhase3("https://example.org/"+it)}).size)
    }
}
