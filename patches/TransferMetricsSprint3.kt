package com.ddownloader.app

/** Process-local measurements of actual file I/O, not a Wi-Fi link-rate benchmark. */
internal data class TransferTimingSprint3(val bytes:Long=0,val payloadNanos:Long=0,val prepareNanos:Long=0,val finalizeNanos:Long=0) {
    private fun plus(a:Long,b:Long):Long = if(b<=0)a else if(a>Long.MAX_VALUE-b)Long.MAX_VALUE else a+b
    fun payload(count:Long,nanos:Long)=copy(bytes=plus(bytes,count),payloadNanos=plus(payloadNanos,nanos))
    fun prepared(nanos:Long)=copy(prepareNanos=plus(prepareNanos,nanos))
    fun finalized(nanos:Long)=copy(finalizeNanos=plus(finalizeNanos,nanos))
    fun rate():Long?=if(bytes<=0||payloadNanos<=0)null else (bytes.toDouble()*1_000_000_000.0/payloadNanos).toLong()
}
internal data class TransferReportSprint3(val direction:String,val fileBytes:Long,val timing:TransferTimingSprint3)
internal object PerformanceRulesSprint3 {
    fun poll(visible:Boolean,busy:Boolean,transferring:Boolean)=visible&&!busy&&!transferring
    fun measuredDelta(before:Long,after:Long)=if(before>=0&&after>=before)after-before else 0L
    fun elapsed(start:Long,end:Long)=if(end>=start)end-start else 0L
}
