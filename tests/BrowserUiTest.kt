package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class BrowserUiTest {
    @Test fun matchOnlyKnownHostsAndTheirSubdomains(){
        assertTrue(BrowserAds.isAd("tpc.GOOGLESYNDICATION.COM."))
        assertTrue(BrowserAds.isAd("adnxs.com"))
        assertFalse(BrowserAds.isAd("notadnxs.com"))
        assertFalse(BrowserAds.isAd("adnxs.com.example.org"))
        assertFalse(BrowserAds.isAd(null))
    }
    @Test fun protectNavigationAndKeepTrackerPreferenceIndependent(){
        fun blocked(main:Boolean=false,enabled:Boolean=true,skip:Boolean=false,tracker:Boolean=false,target:String="a.adnxs.com")=
            BrowserAds.shouldBlock("example.org",target,main,enabled,skip,tracker)
        assertTrue(blocked())
        assertFalse(blocked(main=true))
        assertFalse(blocked(enabled=false))
        assertFalse(blocked(skip=true))
        assertFalse(blocked(target="static.example.org"))
        assertTrue(blocked(skip=true,tracker=true,target="google-analytics.com"))
        assertFalse(blocked(tracker=false,target="google-analytics.com"))
    }
    @Test fun offerOnlyMatchingAndDistinctMedia(){
        val file="https://example.org/clip.mp4?x=4"
        val playlist="https://example.org/master.m3u8"
        val sound="https://example.org/song.mp3"
        val raw=listOf(file,file,playlist,sound,"blob:https://example.org/1","https://user:pass@example.org/secret.mp4","https://example.org/file.zip","https://r1.googlevideo.com/clip.mp4")
        assertEquals(listOf(file,playlist,sound),PlayerProbe.sources(raw,"Video"))
        assertEquals(listOf(playlist,sound),PlayerProbe.sources(raw,"Audio"))
    }
}
