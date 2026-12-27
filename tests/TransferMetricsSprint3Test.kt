package com.ddownloader.app
import org.junit.Assert.*
import org.junit.Test
class TransferMetricsSprint3Test {
    @Test fun ratesUseOnlyActivePayloadTime(){
        val t=TransferTimingSprint3().prepared(8_000_000_000L).payload(1024,1_000_000_000).payload(3072,1_000_000_000).finalized(3_000_000_000L)
        assertEquals(4096L,t.bytes)
        assertEquals(2048L,t.rate() ?: -1L)
        assertEquals(2_000_000_000L,t.payloadNanos)
    }
    @Test fun zeroAndInvalidInputsNeverInventSpeed(){
        assertNull(TransferTimingSprint3().rate())
        assertNull(TransferTimingSprint3().payload(100,0).rate())
        assertEquals(0L,PerformanceRulesSprint3.measuredDelta(50,40))
        assertEquals(20L,PerformanceRulesSprint3.measuredDelta(50,70))
        assertEquals(0L,PerformanceRulesSprint3.elapsed(100,99))
    }
    @Test fun accumulatorsSaturateWithoutWrapping(){
        assertEquals(Long.MAX_VALUE,TransferTimingSprint3(bytes=Long.MAX_VALUE-1).payload(5,2).bytes)
    }
    @Test fun statusPollingOnlyWhenIdleAndVisible(){
        assertTrue(PerformanceRulesSprint3.poll(true,false,false))
        assertFalse(PerformanceRulesSprint3.poll(true,true,false))
        assertFalse(PerformanceRulesSprint3.poll(true,false,true))
        assertFalse(PerformanceRulesSprint3.poll(false,false,false))
    }
}
