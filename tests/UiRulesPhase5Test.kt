package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class UiRulesPhase5Test {
    @Test fun statusNavigationKeepsAllDestinations() {
        assertEquals((0..7).toList(), (UiRulesPhase5.primaryStatuses + UiRulesPhase5.otherStatuses).sorted())
        assertTrue(3 in UiRulesPhase5.primaryStatuses)
    }
    @Test fun settingsSubpagesHaveOneParentAndBackReturnsThere() {
        val destinations = UiRulesPhase5.related.values.flatten()
        assertEquals(destinations.size, destinations.toSet().size)
        assertEquals("downloads", UiRulesPhase5.parent("downloads"))
        assertEquals("", UiRulesPhase5.parent(""))
        assertTrue("player" in UiRulesPhase5.related.getValue("storage"))
    }
    @Test fun searchRanksTitleAndRejectsUnrelatedResults() {
        val exact = UiRulesPhase5.score("  Speed  ", "Speed", "", "")!!
        val term = UiRulesPhase5.score("speed", "Downloads", "", "speed limit")!!
        assertTrue(exact > term)
        assertNull(UiRulesPhase5.score("speed banana", "Speed", "", "limit"))
        assertNotNull(UiRulesPhase5.score("SPEED   PROFILE", "Downloads", "Speed limit", "profile"))
    }
    @Test fun filteringCannotRetainHiddenSelection() {
        assertEquals(setOf("b"), UiRulesPhase5.visibleSelection(setOf("a","b"),setOf("b","c")))
        assertTrue(UiRulesPhase5.visibleSelection(setOf("a"),emptySet()).isEmpty())
    }
    @Test fun locationsHavePlainLanguageLabels() {
        assertEquals("All locations",UiRulesPhase5.sourceLabel("Everywhere"))
        assertEquals("Imported / received",UiRulesPhase5.sourceLabel("Library"))
        assertEquals("Downloads",UiRulesPhase5.sourceLabel("Downloads"))
    }
}
