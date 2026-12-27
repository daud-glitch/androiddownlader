package com.ddownloader.app

import java.io.EOFException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

internal data class HttpRangePhase4(val first:Long,val last:Long,val total:Long)
internal data class HttpSegmentPhase4(val start:Long,val end:Long) {
    val length get()=if(end<0)-1L else end-start+1
}
internal class NetworkWaitPhase4(message:String):IOException(message)
internal class NetworkHandoverPhase4:IOException("Network changed; reconnecting")
internal class HttpStatusPhase4(val status:Int):IOException("HTTP $status")
internal class IncompleteHttpPhase4:EOFException("Incomplete transfer")

internal object HttpPlanPhase4 {
    private const val MIN_SEGMENT=2L*1024*1024
    private val rangePattern=Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)")
    fun range(header:String?):HttpRangePhase4? {
        val match=rangePattern.matchEntire(header.orEmpty())?:return null
        val (a,b,c)=match.destructured
        val first=a.toLongOrNull()?:return null
        val last=b.toLongOrNull()?:return null
        val total=c.toLongOrNull()?:return null
        return if(first<=last&&last<total)HttpRangePhase4(first,last,total)else null
    }
    fun probeTotal(status:Int,header:String?,length:Long):Long=when(status){
        200->length.coerceAtLeast(-1)
        206->range(header)?.takeIf{it.first==0L&&it.last==0L}?.total
            ?:throw IllegalArgumentException("Invalid byte-range probe")
        416->if(header=="bytes */0")0L else throw HttpStatusPhase4(status)
        else->throw HttpStatusPhase4(status)
    }
    fun supportsResume(status:Int,tag:String,total:Long)=status==206&&total>0&&ResumeIdentity.strongValidator(tag)
    fun layout(total:Long,tag:String,count:Int)="$total|$tag|$count"
    fun count(total:Long,tag:String,resumable:Boolean,requested:Int,oldLayout:String?):Int {
        if(!resumable||total<=0)return 1
        val oldCount=oldLayout?.substringAfterLast('|')?.toIntOrNull()
        if(oldCount!=null&&oldCount in 1..32&&oldCount.toLong()<=total&&oldLayout==layout(total,tag,oldCount))return oldCount
        val useful=(total/MIN_SEGMENT).coerceAtLeast(1)
        return minOf(requested.coerceIn(1,32).toLong(),useful,total).toInt()
    }
    fun segments(total:Long,count:Int,resumable:Boolean):List<HttpSegmentPhase4> {
        if(!resumable)return listOf(HttpSegmentPhase4(0,if(total>0)total-1 else -1))
        require(total>0&&count in 1..32&&count.toLong()<=total)
        return (0 until count).map{i->HttpSegmentPhase4((total/count)*i,if(i==count-1)total-1 else (total/count)*(i+1)-1)}
    }
    fun matchesRange(header:String?,first:Long,last:Long,total:Long,tag:String?,expectedTag:String):Boolean =
        range(header)==HttpRangePhase4(first,last,total)&&tag==expectedTag&&ResumeIdentity.strongValidator(expectedTag)
    fun storageNeeded(total:Long,alreadySaved:Long,count:Int):Long {
        if(total<0)return 0
        val remaining=total-alreadySaved.coerceIn(0,total)
        return if(count==1)remaining else if(Long.MAX_VALUE-remaining<total)Long.MAX_VALUE else remaining+total
    }
    fun speed(previous:Long,current:Long,elapsed:Long):Long =
        ((current-previous).coerceAtLeast(0).toDouble()*1000/elapsed.coerceAtLeast(1)).toLong()
    fun retryable(e:Throwable):Boolean=when(e){
        is HttpStatusPhase4->e.status in setOf(408,429,500,502,503,504)
        is NetworkHandoverPhase4,is NetworkWaitPhase4,is SocketTimeoutException,is SocketException,
        is UnknownHostException,is EOFException->true
        else->false
    }
    fun retryDelay(baseSeconds:Int,attempt:Int):Long =
        (baseSeconds.coerceIn(1,60).toLong()*(1L shl (attempt-1).coerceIn(0,6))).coerceAtMost(120)*1000
    fun bufferSize(taskCap:Int,globalCap:Int):Int {
        val cap=when{taskCap<=0->globalCap;globalCap<=0->taskCap;else->minOf(taskCap,globalCap)}
        if(cap<=0)return 65536
        return (cap.toLong()*1024/4).coerceIn(256,65536).toInt()
    }
    val profiles=linkedMapOf("Eco (512 KiB/s)" to 512,"Balanced (2 MiB/s)" to 2048,"Unlimited" to 0)
    fun profileLabel(cap:Int)=profiles.entries.firstOrNull{it.value==cap}?.key?:"Custom ($cap KiB/s)"
}
