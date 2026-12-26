package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class Connect102Test {
    @Test fun capsMatchWindows(){
        assertEquals(2097152,ConnectRules102.CHUNK)
        assertTrue(ConnectRules102.validSizes(listOf(0,ConnectRules102.MAX_FILE,ConnectRules102.MAX_FILE)))
        assertFalse(ConnectRules102.validSizes(listOf(ConnectRules102.MAX_FILE+1)))
        assertFalse(ConnectRules102.validSizes(listOf(ConnectRules102.MAX_FILE,ConnectRules102.MAX_FILE,1)))
        assertFalse(ConnectRules102.validSizes(List(21){0L}))
        assertFalse(ConnectRules102.validSizes(listOf(-1)))
        assertFalse(ConnectRules102.validSizes(emptyList()))
    }
    @Test fun acceptsOnlyAcknowledgedOffset(){
        assertEquals(8L,ConnectRules102.nextOffset(4,4,8,8))
        assertThrows(IllegalArgumentException::class.java){ConnectRules102.nextOffset(4,4,7,8)}
        assertThrows(IllegalArgumentException::class.java){ConnectRules102.nextOffset(4,5,9,8)}
        assertThrows(IllegalArgumentException::class.java){ConnectRules102.nextOffset(0,ConnectRules102.CHUNK+1,2097153,3000000)}
    }
    @Test fun transferIdsAreOpaque(){
        val id="0123456789abcdef".repeat(2)
        assertEquals(id,ConnectRules102.transferId(id))
        assertThrows(IllegalArgumentException::class.java){ConnectRules102.transferId("../outside")}
        assertThrows(IllegalArgumentException::class.java){ConnectRules102.transferId(id+"?x")}
    }
    @Test fun strictlyMatchesRange(){
        assertTrue(ConnectRules102.rangeMatches("bytes 5-9/10",5,10))
        assertFalse(ConnectRules102.rangeMatches("bytes 0-9/10",5,10))
        assertFalse(ConnectRules102.rangeMatches("bytes 5-9/11",5,10))
        assertFalse(ConnectRules102.rangeMatches(null,5,10))
        assertFalse(ConnectRules102.rangeMatches("bytes 10-9/10",10,10))
    }
}
