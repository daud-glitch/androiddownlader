package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class Connect102Test {
    @Test fun capsMatchWindows(){
        assertEquals(2097152,ConnectRules102.CHUNK)
        assertTrue(ConnectRules102.validSizes(listOf(0,ConnectRules102.MAX_FILE,ConnectRules102.MAX_FILE)))
        assertFalse(ConnectRules102.validSizes(listOf(ConnectRules102.MAX_FILE+1)))
        assertFalse(ConnectRules102.validSizes(listOf(ConnectRules102.MAX_FILE,ConnectRules102.MAX_FILE,1)))
        assertFalse(ConnectRules102.validSizes(List(21){0L}))
        assertFalse(ConnectRules102.validSizes(listOf(-1)))
        assertFalse(ConnectRules102.validSizes(emptyList()))
    }
    @Test fun acceptsOnlyAcknowledgedOffset(){
        assertEquals(8L,ConnectRules102.nextOffset(4,4,8,8))
        assertThrows(IllegalArgumentException::class.java){ConnectRules102.nextOffset(4,4,7,8)}
        assertThrows(IllegalArgumentException::class.java){ConnectRules102.nextOffset(4,5,9,8)}
        assertThrows(IllegalArgumentException::class.java){ConnectRules102.nextOffset(0,ConnectRules102.CHUNK+1,2097153,3000000)}
    }
    @Test fun transferIdsAreOpaque(){
        val id="0123456789abcdef".repeat(2)
        assertEquals(id,ConnectRules102.transferId(id))
        assertThrows(IllegalArgumentException::class.java){ConnectRules102.transferId("../outside")}
        assertThrows(IllegalArgumentException::class.java){ConnectRules102.transferId(id+"?x")}
    }
    @Test fun acceptsWindowsRelativeAndAbsoluteRootOfferPaths(){
        // Exact live Windows Sent::shown_to contract: 8 random bytes ID and 16 random bytes key.
        val id="0123456789abcdef"
        val path="get/$id/${"abcdef0123456789".repeat(2)}/photo%20%C3%A9.jpg"
        assertEquals("/$path",ConnectRules102.offerPath(id,path))
        assertEquals("/$path",ConnectRules102.offerPath(id,"/$path"))
        assertNull(ConnectRules102.offerPath("fedcba9876543210",path))
        listOf("https://example.org/$path","//$path","../$path","$path?x=1","$path#fragment",
            path.substringBeforeLast('/')+"/..",path.substringBeforeLast('/')+"/%2e%2e",
            path.substringBeforeLast('/')+"/a%2Fb",path.substringBeforeLast('/')+"/a%5Cb",
            path.substringBeforeLast('/')+"/%0A","get/$id/short/file.txt").forEach{assertNull(it,ConnectRules102.offerPath(id,it))}
        assertNull(ConnectRules102.offerPath("",path))
    }
    @Test fun unifiedFileSearchUsesDisplayedNameAndSource(){
        val a=FileEntry102(java.io.File("completed.bin"),"Report.pdf","Downloads",123L,2L)
        val b=FileEntry102(java.io.File("library/photo.jpg"),"Photo.jpg","Library",456L,1L)
        assertTrue(FileViewRules102.matches(a,"report","Documents","Everywhere"))
        assertFalse(FileViewRules102.matches(a,"completed","All","Everywhere"))
        assertFalse(FileViewRules102.matches(a,"","All","Library"))
        assertTrue(FileViewRules102.matches(b,"PHOTO","Images","Library"))
        assertEquals(listOf(a,b),FileViewRules102.order(listOf(b,a),"Newest",false))
        assertEquals(listOf(b,a),FileViewRules102.order(listOf(a,b),"Size",false))
    }
    @Test fun strictlyMatchesRange(){
        assertTrue(ConnectRules102.rangeMatches("bytes 5-9/10",5,10))
        assertFalse(ConnectRules102.rangeMatches("bytes 0-9/10",5,10))
        assertFalse(ConnectRules102.rangeMatches("bytes 5-9/11",5,10))
        assertFalse(ConnectRules102.rangeMatches(null,5,10))
        assertFalse(ConnectRules102.rangeMatches("bytes 10-9/10",10,10))
    }
}
