package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class SocialMedia104Test {
    @Test fun detectsDomains(){
        assertEquals("Instagram",SocialMediaRules104.platform("https://www.instagram.com/reel/abc/"))
        assertEquals("TikTok",SocialMediaRules104.platform("https://vm.tiktok.com/abc/"))
        assertEquals("X / Twitter",SocialMediaRules104.platform("https://x.com/user/status/1"))
        assertEquals("Facebook",SocialMediaRules104.platform("https://fb.watch/abc/"))
        assertNull(SocialMediaRules104.platform("https://instagram.com.example.org/reel/abc/"))
        assertNull(SocialMediaRules104.platform("https://instagram.com@evil.example/"))
        assertNull(SocialMediaRules104.platform("http://instagram.com/reel/a/"))
        assertNull(SocialMediaRules104.platform("https://instagram.com:8080/reel/a/"))
    }
    @Test fun queuePairRoundTrip(){
        val video="https://video.twimg.com/video.mp4?token=abc"
        val audio="https://video.twimg.com/audio.m4a?token=a+b"
        assertEquals(video to audio,SocialMediaRules104.split(SocialMediaRules104.combine(video,audio)))
        assertNull(SocialMediaRules104.split(video))
        assertTrue(runCatching{SocialMediaRules104.combine(video,"https://evil.example/a")}.isFailure)
    }
    @Test fun checksReturnedMedia(){
        assertTrue(SocialMediaRules104.mediaAllowed("https://video.twimg.com/ext/a.mp4"))
        assertFalse(SocialMediaRules104.mediaAllowed("https://twimg.com.evil.example/private"))
        assertFalse(SocialMediaRules104.mediaAllowed("http://video.twimg.com/a.mp4"))
        assertFalse(SocialMediaRules104.mediaAllowed("https://127.0.0.1/a.mp4"))
        assertEquals("a_b.mp4",SocialMediaRules104.filename("a/b","mp4"))
    }
}
