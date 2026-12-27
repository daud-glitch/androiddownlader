package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class ConnectQueuePhase6Test {
    private fun row(id:String,size:Long=5L)=ConnectQueuePhase6.offer(id,"File.txt",size,"get/$id/${"a".repeat(32)}/File.txt")!!
    private val a=row("0123456789abcdef")
    private val b=row("fedcba9876543210")
    @Test fun onlyExplicitCurrentOffersInServerOrder() {
        assertEquals(listOf(b,a),ConnectQueuePhase6.selected(listOf(b,a),setOf(a.id,b.id),emptySet()))
        assertEquals(listOf(a),ConnectQueuePhase6.selected(listOf(b,a),setOf(a.id),emptySet()))
        assertThrows(IllegalArgumentException::class.java){ConnectQueuePhase6.selected(listOf(a),setOf(b.id),emptySet())}
        assertThrows(IllegalArgumentException::class.java){ConnectQueuePhase6.selected(listOf(a,a),setOf(a.id),emptySet())}
        assertThrows(IllegalArgumentException::class.java){ConnectQueuePhase6.selected(listOf(a),setOf(a.id),setOf(a.id))}
    }
    @Test fun invalidAndExternalOffersRejected() {
        assertNull(ConnectQueuePhase6.offer(a.id,"File",-1,a.path))
        assertNull(ConnectQueuePhase6.offer(a.id,"File",1,"https://external.example/"+a.path))
        assertNull(ConnectQueuePhase6.offer(b.id,"File",1,a.path))
        assertEquals(0L,row(a.id,0).size)
    }
    @Test fun resumeRequiresExactCurrentOffer(){
        assertTrue(ConnectQueuePhase6.stillOffered(a,listOf(a,b)))
        assertFalse(ConnectQueuePhase6.stillOffered(a,listOf(a.copy(size=6))))
        assertFalse(ConnectQueuePhase6.stillOffered(a,listOf(b)))
        assertFalse(ConnectQueuePhase6.stillOffered(a,listOf(a,a)))
    }
    @Test fun batchLimitAndHeadCompletion() {
        val items=(1..21).map{row(it.toString(16).padStart(16,'0'))}
        assertThrows(IllegalArgumentException::class.java){ConnectQueuePhase6.selected(items,items.map{it.id}.toSet(),emptySet())}
        assertEquals(listOf(b),ConnectQueuePhase6.removeFirst(listOf(a,b),a.id))
        assertThrows(IllegalArgumentException::class.java){ConnectQueuePhase6.removeFirst(listOf(a,b),b.id)}
    }
    @Test fun reserveForFinalFileWithoutOverflow() {
        assertTrue(ConnectQueuePhase6.enoughSpace(100,25,175))
        assertFalse(ConnectQueuePhase6.enoughSpace(100,25,174))
        assertFalse(ConnectQueuePhase6.enoughSpace(Long.MAX_VALUE,0,Long.MAX_VALUE))
        assertTrue(ConnectQueuePhase6.enoughSpace(0,0,0))
        assertFalse(ConnectQueuePhase6.enoughSpace(5,6,100))
    }
    @Test fun reconnectBackoffIsBounded(){
        assertEquals(5000L,ConnectQueuePhase6.nextDelay(2500))
        assertEquals(30000L,ConnectQueuePhase6.nextDelay(20000))
        assertEquals(30000L,ConnectQueuePhase6.nextDelay(Long.MAX_VALUE))
    }
}
