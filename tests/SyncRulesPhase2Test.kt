package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class SyncRulesPhase2Test {
    @Test fun cursorCannotInjectQuery() {
        val cursor="a".repeat(64)
        assertEquals("sync?after=$cursor&wait_ms=8000",SyncRulesPhase2.path(cursor,false))
        assertEquals("sync?after=&wait_ms=0",SyncRulesPhase2.path("",true))
        assertFalse(SyncRulesPhase2.validCursor("&wait_ms=999"))
        assertTrue(runCatching{SyncRulesPhase2.path("&wait_ms=999",false)}.isFailure)
    }
    @Test fun fallbackNeverMisclassifiesAuthenticationErrors() {
        assertTrue(SyncRulesPhase2.legacy(404));assertTrue(SyncRulesPhase2.legacy(405))
        for(code in listOf(401,403,429,503))assertFalse(SyncRulesPhase2.legacy(code))
    }
    @Test fun pollingHasBoundedCadence() {
        assertTrue(SyncRulesPhase2.active(true,false))
        assertFalse(SyncRulesPhase2.active(false,false))
        assertFalse(SyncRulesPhase2.active(true,true))
        assertEquals(100L,SyncRulesPhase2.nextDelay(false,false))
        assertEquals(1500L,SyncRulesPhase2.nextDelay(false,true))
        assertEquals(2500L,SyncRulesPhase2.nextDelay(true,false))
    }
    @Test fun progressDoesNotRegressOrExceedFileSize() {
        assertEquals(20L,SyncRulesPhase2.acknowledged(20,10,100))
        assertEquals(30L,SyncRulesPhase2.acknowledged(20,30,100))
        assertEquals(100L,SyncRulesPhase2.acknowledged(20,200,100))
        assertEquals(0L,SyncRulesPhase2.acknowledged(-1,null,100))
    }
}
