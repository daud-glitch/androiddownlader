package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class FinalRulesPhase7Test {
    @Test fun rejectsUnsafeRedirectsAndCredentials(){
        val current="https://example.test/dir/file"
        assertEquals("https://example.test/new.zip",FinalRulesPhase7.redirect(current,"../new.zip"))
        assertEquals("https://cdn.example.test/file",FinalRulesPhase7.redirect(current,"//cdn.example.test/file"))
        assertEquals("https://example.test/file",FinalRulesPhase7.redirect("http://example.test/file","https://example.test/file"))
        listOf("http://example.test/file","file:///tmp/file","content://private/file","https://user:pass@example.test/file","https://example.test:0/","\nhttps://example.test/file").forEach{assertNull(FinalRulesPhase7.redirect(current,it))}
        assertNull(FinalRulesPhase7.redirect(current,null))
    }
    @Test fun checkpointsBoundToExactEndpointWithoutPlaintextUrl(){
        val a="https://example.test/file?key=secret"
        val b="https://cdn.example.test/file?key=secret"
        val hash=FinalRulesPhase7.sourceKey(a)
        assertEquals(64,hash.length)
        assertFalse(hash.contains("secret"))
        assertEquals(hash,FinalRulesPhase7.sourceKey("$a#view"))
        assertNotEquals(hash,FinalRulesPhase7.sourceKey(b))
        assertNotEquals(hash,FinalRulesPhase7.sourceKey(a.replace("secret","different")))
        val old=HttpPlanPhase4.layout(100,"etag",1)
        assertNotEquals(old,HttpPlanPhase4.layout(100,FinalRulesPhase7.layoutTag("etag",hash),1))
    }
    @Test fun rejectsUnexpectedContentEncoding(){
        assertTrue(FinalRulesPhase7.identityEncoding(null))
        assertTrue(FinalRulesPhase7.identityEncoding("identity"))
        assertFalse(FinalRulesPhase7.identityEncoding("gzip"))
        assertFalse(FinalRulesPhase7.identityEncoding("br"))
    }
    @Test fun onlyLatestScanMayPublish(){
        assertTrue(FinalRulesPhase7.latestScan(2,2))
        assertFalse(FinalRulesPhase7.latestScan(1,2))
    }
    @Test fun boundedRedirectStatusSet(){
        assertEquals(8,FinalRulesPhase7.MAX_REDIRECTS)
        for(code in listOf(301,302,303,307,308))assertTrue(FinalRulesPhase7.isRedirect(code))
        for(code in listOf(200,206,304,400,500))assertFalse(FinalRulesPhase7.isRedirect(code))
    }
}
