package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class PairingRulesPhase1Test {
    @Test fun identitiesAreStrict() {
        assertTrue(PairingRulesPhase1.validInstallation("a".repeat(64)))
        assertFalse(PairingRulesPhase1.validInstallation("a".repeat(63)))
        assertFalse(PairingRulesPhase1.validInstallation("g".repeat(64)))
        assertTrue(PairingRulesPhase1.validDeviceId("a123abcd"))
    }
    @Test fun onlyExplicitCredentialsRejectionIsDistinct() {
        assertTrue(PairingRulesPhase1.credentialRejected(401, "not-paired"))
        assertFalse(PairingRulesPhase1.credentialRejected(401, "other"))
        assertFalse(PairingRulesPhase1.credentialRejected(503, "pairing-storage-unavailable"))
        assertFalse(PairingRulesPhase1.credentialRejected(403, "receive-not-approved"))
    }
    @Test fun oldServerFallbackIsNarrow() {
        assertTrue(PairingRulesPhase1.legacyServer(404))
        assertTrue(PairingRulesPhase1.legacyServer(405))
        assertFalse(PairingRulesPhase1.legacyServer(401))
        assertFalse(PairingRulesPhase1.legacyServer(503))
    }
    @Test fun backoffIsBounded() {
        assertEquals(2500L, PairingRulesPhase1.retryDelay(0))
        assertEquals(5000L, PairingRulesPhase1.retryDelay(1))
        assertEquals(20000L, PairingRulesPhase1.retryDelay(50))
    }
}
