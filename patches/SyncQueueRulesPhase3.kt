package com.ddownloader.app

internal object SyncQueueRulesPhase3 {
    fun clientId(key:String,id:String?):Boolean = id!=null && key.replace("-","")==id
    fun showBatch(total:Int):Boolean = total>1
}
