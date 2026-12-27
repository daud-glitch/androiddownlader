package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test
import java.net.SocketTimeoutException

class HttpPlanPhase4Test {
    @Test fun exactRangesAndSafeFallback() {
        assertEquals(123L,HttpPlanPhase4.probeTotal(206,"bytes 0-0/123",-1))
        assertEquals(0L,HttpPlanPhase4.probeTotal(416,"bytes */0",-1))
        assertEquals(100L,HttpPlanPhase4.probeTotal(200,null,100))
        assertTrue(runCatching{HttpPlanPhase4.probeTotal(206,"bytes 0-9/10",-1)}.isFailure)
        assertNull(HttpPlanPhase4.range("bytes 0-10/10"))
        assertTrue(HttpPlanPhase4.supportsResume(206,"\"strong\"",123))
        assertFalse(HttpPlanPhase4.supportsResume(206,"W/\"weak\"",123))
        assertTrue(HttpPlanPhase4.matchesRange("bytes 5-9/10",5,9,10,"\"v\"","\"v\""))
        assertFalse(HttpPlanPhase4.matchesRange("bytes 5-9/10",5,9,10,"\"changed\"","\"v\""))
    }
    @Test fun adaptiveConnectionsPreserveExistingValidResumeLayout() {
        val tag="\"a|b\""
        val total=10L*1024*1024
        assertEquals(1,HttpPlanPhase4.count(100,tag,true,32,null))
        assertEquals(5,HttpPlanPhase4.count(total,tag,true,32,null))
        assertEquals(8,HttpPlanPhase4.count(total,tag,true,32,HttpPlanPhase4.layout(total,tag,8)))
        assertEquals(5,HttpPlanPhase4.count(total,tag,true,32,HttpPlanPhase4.layout(total,"\"different\"",8)))
        assertEquals(1,HttpPlanPhase4.count(total,tag,false,32,null))
        val segments=HttpPlanPhase4.segments(17,4,true)
        assertEquals(listOf(4L,4L,4L,5L),segments.map{it.length})
        assertEquals(17L,segments.sumOf{it.length})
    }
    @Test fun storageAndSpeedUseActualResumeBaseline() {
        assertEquals(5L,HttpPlanPhase4.storageNeeded(10,5,1))
        assertEquals(15L,HttpPlanPhase4.storageNeeded(10,5,2))
        assertEquals(Long.MAX_VALUE,HttpPlanPhase4.storageNeeded(Long.MAX_VALUE,0,2))
        assertEquals(0L,HttpPlanPhase4.speed(1000,1000,1000))
        assertEquals(2000L,HttpPlanPhase4.speed(1000,2000,500))
    }
    @Test fun wifiOnlyAndConsentPolicy() {
        assertFalse(AdvancedRules.eligible(100,0,true,false,false,false,true))
        assertTrue(AdvancedRules.eligible(100,0,false,false,false,false,true))
        assertFalse(AdvancedRules.eligible(100,0,false,false,false,false,false))
        assertFalse(AdvancedRules.eligible(100,0,false,true,true,false,true))
    }
    @Test fun transientErrorsBackOffAndPermanentFailuresDoNotLoop() {
        assertTrue(HttpPlanPhase4.retryable(SocketTimeoutException()))
        assertTrue(HttpPlanPhase4.retryable(NetworkHandoverPhase4()))
        assertTrue(HttpPlanPhase4.retryable(HttpStatusPhase4(503)))
        assertFalse(HttpPlanPhase4.retryable(HttpStatusPhase4(403)))
        assertFalse(HttpPlanPhase4.retryable(IllegalArgumentException("Invalid file")))
        assertFalse(HttpPlanPhase4.retryable(javax.net.ssl.SSLHandshakeException("invalid certificate")))
        assertEquals(1000L,HttpPlanPhase4.retryDelay(1,1))
        assertEquals(4000L,HttpPlanPhase4.retryDelay(1,3))
        assertEquals(120000L,HttpPlanPhase4.retryDelay(60,10))
        assertEquals(65536,HttpPlanPhase4.bufferSize(0,0))
        assertEquals(256,HttpPlanPhase4.bufferSize(1,0))
        assertEquals(1024,HttpPlanPhase4.bufferSize(8,4))
        assertEquals("Unlimited",HttpPlanPhase4.profileLabel(0))
        assertEquals("Custom (123 KiB/s)",HttpPlanPhase4.profileLabel(123))
    }
}
