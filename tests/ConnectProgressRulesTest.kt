package com.ddownloader.app
import org.junit.Assert.*
import org.junit.Test
class ConnectProgressRulesTest {
    @Test fun limitsProgressReportsWithoutDroppingFinalSample(){
        assertTrue(ConnectProgressRules.shouldReport(null,10,false))
        assertFalse(ConnectProgressRules.shouldReport(10,500_000_010,false))
        assertTrue(ConnectProgressRules.shouldReport(10,1_000_000_010,false))
        assertTrue(ConnectProgressRules.shouldReport(10,11,true))
    }
}
