package com.ddownloader.app
import org.junit.Assert.*
import org.junit.Test
class ConnectRecoveryRulesTest {
    @Test fun onlyOwnedStageNamesAreAllowed(){
        assertTrue(ConnectRecoveryRules.stageName(".connect-123.partial",true))
        assertTrue(ConnectRecoveryRules.stageName("ddm-123.part",false))
        assertFalse(ConnectRecoveryRules.stageName("../ddm-123.part",false))
        assertFalse(ConnectRecoveryRules.stageName("other.apk",true))
    }
    @Test fun partialMustHaveMatchingLengthAndIdentity(){
        assertTrue(ConnectRecoveryRules.validPartial(3,5,"tag"))
        assertTrue(ConnectRecoveryRules.validPartial(0,5,null))
        assertFalse(ConnectRecoveryRules.validPartial(6,5,"tag"))
        assertFalse(ConnectRecoveryRules.validPartial(3,5,null))
    }
}
