package com.ddownloader.app

import java.net.URI
import java.security.MessageDigest

/** Rules for ordinary HTTP transfers, independent of download/UI state. */
internal object FinalRulesPhase7 {
    const val MAX_REDIRECTS=8
    fun endpoint(raw:String):String? {
        if(raw.length !in 1..8192||raw.any{it.isWhitespace()||it.isISOControl()})return null
        val u=runCatching{URI(raw)}.getOrNull()?:return null
        if(!u.scheme.equals("https",true)&&!u.scheme.equals("http",true))return null
        if(u.host.isNullOrBlank()||u.rawUserInfo!=null||u.port==0||u.port>65535)return null
        return u.toString().substringBefore('#')
    }
    fun redirect(current:String,location:String?):String? {
        if(location.isNullOrEmpty()||location.length>8192||location.any{it.isWhitespace()||it.isISOControl()})return null
        val resolved=runCatching{URI(current).resolve(URI(location)).normalize().toString()}.getOrNull()?:return null
        val target=endpoint(resolved)?:return null
        if(URI(current).scheme.equals("https",true)&&!URI(target).scheme.equals("https",true))return null
        return target
    }
    fun isRedirect(status:Int)=status in setOf(301,302,303,307,308)
    /** Store only the digest, never signed URLs or query tokens in the layout checkpoint. */
    fun sourceKey(url:String):String =
        MessageDigest.getInstance("SHA-256").digest(requireNotNull(endpoint(url)).toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it.toInt() and 255)}
    fun layoutTag(validator:String,source:String)="$validator|$source"
    fun identityEncoding(value:String?)=value.isNullOrBlank()||value.trim().equals("identity",true)
    fun latestScan(generation:Long,current:Long)=generation==current
}
