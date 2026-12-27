package com.ddownloader.app
import org.junit.Assert.*
import org.junit.Test
class PolishSprintRulesTest {
    @Test fun formatsCanBeAddedRemovedAndCleared(){
        assertEquals(setOf("pdf","exe","abc"),PolishSprintRules.parse(".PDF, exe;abc"))
        assertEquals(emptySet<String>(),PolishSprintRules.parse(""))
        assertNull(PolishSprintRules.parse("*.exe"))
        assertTrue(PolishSprintRules.accepted("https://example.test/setup.EXE?q=secret",setOf("exe")))
        assertFalse(PolishSprintRules.accepted("https://example.test/setup.EXE?q=.pdf",setOf("pdf")))
        assertFalse(PolishSprintRules.accepted("https://example.test/file",setOf("zip")))
    }
    @Test fun automaticMetadataDoesNotChangeManualLinks(){
        val raw="ddownloader://download?url=https%3A%2F%2Fexample.test%2Fa.zip"
        assertFalse(PolishSprintRules.automatic(raw))
        assertTrue(PolishSprintRules.automatic(raw+"&source=auto"))
        assertEquals(raw,PolishSprintRules.originalLink(raw+"&source=auto"))
        assertEquals("https://example.test/a.zip",BrowserLinkPhase2.fromDeepLink(PolishSprintRules.originalLink(raw+"&source=auto")))
    }
    @Test fun receivingOnlyRequiresRemainingSpace(){
        assertTrue(PolishSprintRules.remainingSpace(100,60,40))
        assertFalse(PolishSprintRules.remainingSpace(100,60,39))
        assertFalse(PolishSprintRules.remainingSpace(Long.MAX_VALUE,-1,Long.MAX_VALUE))
        assertTrue(PolishSprintRules.remainingSpace(0,0,0))
        assertTrue(PolishSprintRules.validReceiveStage(".connect-123456.partial"))
        assertFalse(PolishSprintRules.validReceiveStage("normal.zip"))
    }
}
