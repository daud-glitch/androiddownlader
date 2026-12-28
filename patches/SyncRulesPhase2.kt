package com.ddownloader.app

internal object SyncRulesPhase2 {
    fun validCursor(cursor:String)=cursor.matches(Regex("[0-9a-f]{64}"))
    fun path(cursor:String,shortPolling:Boolean):String {
        require(cursor.isEmpty()||validCursor(cursor))
        return "sync?after=$cursor&wait_ms=${if(shortPolling)0 else 8000}"
    }
    fun legacy(status:Int)=status==404||status==405
    fun active(visible:Boolean,busy:Boolean)=visible&&!busy
    fun nextDelay(legacy:Boolean,shortPolling:Boolean)=if(legacy)2500L else if(shortPolling)1500L else 100L
    fun acknowledged(local:Long,server:Long?,size:Long):Long = maxOf(local,server?:0L).coerceIn(0L,size.coerceAtLeast(0L))
}
