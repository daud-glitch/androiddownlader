package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class AppRules103Test {
    @Test fun hiddenDownloadsLeaveListWithoutChangingOtherIds() {
        val ids=listOf("complete","cancelled","active","queued")
        assertEquals(listOf("active","queued"),ids.filter{AppRules103.visible(it,setOf("complete","cancelled"))})
        assertFalse(AppRules103.needsStop("Completed"))
        assertFalse(AppRules103.needsStop("Cancelled"))
        listOf("Active","Queued","Paused","Failed").forEach{assertTrue(AppRules103.needsStop(it))}
    }
    @Test fun updateRejectsInvalidAndNonNewerReleases() {
        val hash="a".repeat(64)
        assertTrue(AppRules103.validRelease("1.0.3",hash,48L*1024*1024))
        assertFalse(AppRules103.validRelease("../1.0.3",hash,1))
        assertFalse(AppRules103.validRelease("1.0.3","bad",1))
        assertFalse(AppRules103.validRelease("1.0.3",hash,0))
        assertFalse(AppRules103.validRelease("1.0.3",hash,251L*1024*1024))
        assertTrue(AppRules103.isNewer(70,71))
        assertFalse(AppRules103.isNewer(71,71))
        assertFalse(AppRules103.isNewer(71,70))
    }
}
