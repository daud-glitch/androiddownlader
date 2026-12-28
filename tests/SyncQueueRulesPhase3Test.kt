package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class SyncQueueRulesPhase3Test {
    @Test fun singleRowDoesNotNeedBatchProgress() {
        assertFalse(SyncQueueRulesPhase3.showBatch(0))
        assertFalse(SyncQueueRulesPhase3.showBatch(1))
        assertTrue(SyncQueueRulesPhase3.showBatch(2))
    }
    @Test fun registeredClientIdIsNotLegacyServerId() {
        val key="12345678-1234-1234-1234-123456789abc"
        assertTrue(SyncQueueRulesPhase3.clientId(key,"12345678123412341234123456789abc"))
        assertFalse(SyncQueueRulesPhase3.clientId(key,"a".repeat(32)))
        assertFalse(SyncQueueRulesPhase3.clientId(key,null))
    }
}
