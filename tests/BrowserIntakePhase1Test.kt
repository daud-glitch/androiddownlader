package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class BrowserIntakePhase1Test {
    @Test fun pendingDraftsAreFifoAndDeduplicated() {
        val a = "https://example.org/report.pdf"
        val b = "https://example.org/package.zip"
        val pending = BrowserIntakePhase1.enqueue(BrowserIntakePhase1.enqueue(emptyList(), a), b)
        assertEquals(listOf(a,b), pending)
        assertEquals(pending, BrowserIntakePhase1.enqueue(pending, a))
        assertEquals(listOf(b), pending.drop(1))
    }

    @Test fun restoreValidatesAndBoundsPendingDrafts() {
        val links = (1..20).map { "https://example.org/file$it.zip" }
        val restored = BrowserIntakePhase1.restore(listOf("file:///data/a", links.first()) + links)
        assertEquals(links.take(8), restored)
        assertEquals(emptyList<String>(), BrowserIntakePhase1.restore(null))
    }

    @Test fun confirmationRequiresCurrentMetadataAndExplicitPageOrFailureChoice() {
        fun allowed(checked: Boolean = true, page: Boolean = false, html: Boolean = false,
                    failure: Boolean = false, acknowledge: Boolean = false) =
            BrowserIntakePhase1.canConfirm(checked, page, html, failure, acknowledge)
        assertFalse(allowed(checked = false))
        assertTrue(allowed())
        assertFalse(allowed(page = true))
        assertTrue(allowed(page = true, html = true))
        assertFalse(allowed(failure = true))
        assertTrue(allowed(failure = true, acknowledge = true))
        assertFalse(allowed(checked = false, acknowledge = true))
        assertFalse(allowed(page = true, acknowledge = true))
    }
}
