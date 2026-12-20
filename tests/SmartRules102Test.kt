package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class SmartRules102Test {
    private val task=Transfer("id","https://example.org/a.zip?token=old","a.zip",
        state="Queued",total=800,bytes=100,connections=8,validator="\"strong\"")
    @Test fun sharingIgnoresNonWebAndEmbeddedCredentials(){
        assertEquals(listOf("https://example.org/a.zip","https://example.org/b.zip?x=2"),
            SmartRules102.sharedLinks("Download https://example.org/a.zip\nhttps://user:pass@example.org/x\nftp://example.org/x\nhttps://example.org/b.zip?x=2\nhttps://example.org/a.zip"))
    }
    @Test fun signedUrlsRemainDistinct(){
        assertTrue(SmartRules102.sameLink("https://example.org/a#one","https://example.org/a#two"))
        assertFalse(SmartRules102.sameLink("https://example.org/a?k=1","https://example.org/a?k=2"))
    }
    @Test fun storageArithmeticIsSafe(){
        assertEquals(250L,SmartRules102.requiredSpace(100L,50L))
        assertEquals(Long.MAX_VALUE,SmartRules102.requiredSpace(Long.MAX_VALUE,50L))
        assertEquals(50L,SmartRules102.requiredSpace(-1L,50L))
    }
    @Test fun checkpointRequiresStrongMatchingIdentityAndLayout(){
        val layout="800|\"strong\"|8"
        fun matching(etag:String="\"strong\"",url:String="https://example.org/a.zip?token=new",range:String="bytes 0-0/800",saved:String=layout)=
            SmartRules102.checkpointCompatible(task,url,etag,800,range,saved)
        assertTrue(matching())
        assertFalse(matching(etag="\"different\""))
        assertFalse(matching(etag="W/\"strong\""))
        assertFalse(matching(url="https://other.org/a.zip"))
        assertFalse(matching(range="bytes 0-0/801"))
        assertFalse(matching(saved="800|\"strong\"|4"))
    }
    @Test fun waitingReasonsRespectGlobalLimits(){
        val now=100L
        val conditions=QueueConditions102(now=now,wifi=false,metered=true,budget=false)
        assertEquals("Daily mobile data limit reached",conditions.reason(task))
        assertEquals("Waiting for unmetered network",conditions.copy(budget=true,unmetered=true).reason(task))
        assertEquals("Waiting for Wi-Fi",conditions.copy(budget=true).reason(task))
        assertNull(conditions.copy(budget=true).reason(task.copy(wifi=false)))
        assertEquals("Scheduled",conditions.copy(budget=true).reason(task.copy(notBefore=now+1)))
        assertEquals("Waiting for charging",conditions.copy(budget=true,charging=false).reason(task.copy(charging=true)))
        assertEquals("Waiting for network",conditions.copy(online=false).reason(task))
        assertEquals("Waiting for an available slot",conditions.copy(wifi=true,budget=true,slotsFull=true).reason(task))
    }
    @Test fun mediaLinksAreClassifiedAndHostChecksAreExact(){
        assertEquals("Video",MediaSource110.kind("https://example.org/movie.mp4?token=x"))
        assertEquals("Audio",MediaSource110.kind("https://example.org/sound.m4a"))
        assertEquals("Stream",MediaSource110.kind("https://example.org/master.m3u8"))
        assertNull(MediaSource110.kind("blob:https://example.org/video"))
        assertNull(MediaSource110.kind("https://user:pass@example.org/file.mp4"))
        assertTrue(MediaSource110.youtube("https://m.youtube.com/watch?v=123"))
        assertTrue(MediaSource110.youtube("https://youtu.be/xyz"))
        assertTrue(MediaSource110.youtube("https://r1.googlevideo.com/file.mp4"))
        assertFalse(MediaSource110.youtube("https://youtube.com.example.org/video.mp4"))
        assertNull(MediaSource110.kind("https://r1.googlevideo.com/video.mp4"))
        assertTrue(MediaSource110.candidates("https://youtube.com/watch?v=123",listOf("https://example.org/a.mp4"),emptyList()).isEmpty())
    }
}
