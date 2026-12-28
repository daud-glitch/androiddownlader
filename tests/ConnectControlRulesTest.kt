package com.ddownloader.app
import org.junit.Assert.*
import org.junit.Test
class ConnectControlRulesTest {
    @Test fun resumeNeedsAnObservedPauseAndAnExistingIdleQueue(){
        assertTrue(ConnectControlRules.mayResume(true,false,true,false))
        assertFalse(ConnectControlRules.mayResume(false,false,true,false))
        assertFalse(ConnectControlRules.mayResume(true,true,true,false))
        assertFalse(ConnectControlRules.mayResume(true,false,false,false))
        assertFalse(ConnectControlRules.mayResume(true,false,true,true))
    }
}
