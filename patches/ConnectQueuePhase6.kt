package com.ddownloader.app

/** Snapshot of one explicitly approved PC offer; not persisted across app process death. */
internal data class ConnectOfferPhase6(val id:String,val name:String,val size:Long,val path:String)

internal object ConnectQueuePhase6 {
    const val MAX_BATCH=20
    fun offer(id:String,name:String,size:Long,url:String):ConnectOfferPhase6? {
        if(size<0||name.isBlank())return null
        val path=ConnectRules102.offerPath(id,url)?:return null
        return ConnectOfferPhase6(id,name,size,path)
    }
    /** Only accept exact current offers, no duplicate or changed IDs. */
    fun selected(offers:List<ConnectOfferPhase6>,ids:Set<String>,alreadySaved:Set<String>):List<ConnectOfferPhase6> {
        require(ids.isNotEmpty()&&ids.size<=MAX_BATCH){"Select 1 to 20 files"}
        val rows=offers.filter{it.id in ids}
        require(rows.size==ids.size&&rows.map{it.id}.toSet()==ids){"Offers changed. Refresh and select again."}
        require(rows.none{it.id in alreadySaved}){"A selected file was already saved. Refresh the offers."}
        return rows
    }
    fun stillOffered(offer:ConnectOfferPhase6,current:List<ConnectOfferPhase6>) =
        current.filter{it.id==offer.id}.singleOrNull()==offer
    fun removeFirst(queue:List<ConnectOfferPhase6>,id:String):List<ConnectOfferPhase6>{
        require(queue.firstOrNull()?.id==id){"Receive queue changed"}
        return queue.drop(1)
    }
    /** Cache and final copy coexist. Avoid overflow for oversized/untrusted offers. */
    fun enoughSpace(size:Long,partial:Long,free:Long):Boolean =
        size>=0 && partial in 0..size && free>=size && size-partial<=free-size
    fun nextDelay(current:Long)= (current.coerceIn(2500L,30000L)*2).coerceAtMost(30000L)
}
