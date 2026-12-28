package com.ddownloader.app
internal object ConnectRecoveryRules {
    fun stageName(name:String,receive:Boolean):Boolean =
        if(receive)name.matches(Regex("\\.connect-[A-Za-z0-9_-]+\\.partial"))
        else name.matches(Regex("ddm-[A-Za-z0-9_-]+\\.part"))
    fun validPartial(length:Long,size:Long,tag:String?):Boolean =
        length in 0..size && (length==0L||!tag.isNullOrBlank())
}
