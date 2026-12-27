package com.ddownloader.app

import java.net.URI
import java.util.Locale

internal object PolishSprintRules {
    val defaults="pdf zip 7z rar tar gz iso exe msi deb rpm apk txt csv json doc docx xls xlsx ppt pptx odt ods epub png jpg jpeg webp gif svg mp4 webm ogg wav mp3".split(" ").toSet()
    fun parse(value:String):Set<String>? {
        if(value.length>1024)return null
        val parts=value.split(Regex("[,;\\s]+")).filter{it.isNotBlank()}.map{it.removePrefix(".").lowercase(Locale.ROOT)}
        if(parts.size>64||parts.any{!it.matches(Regex("[a-z0-9]{1,12}"))})return null
        return parts.toSet()
    }
    fun extension(url:String):String? {
        val path=runCatching{URI(url).path}.getOrNull().orEmpty().substringAfterLast('/')
        return path.substringAfterLast('.', "").lowercase(Locale.ROOT).takeIf{it.matches(Regex("[a-z0-9]{1,12}"))}
    }
    fun accepted(url:String,formats:Set<String>)=extension(url)?.let{it in formats}==true
    fun automatic(raw:String?)=raw?.endsWith("&source=auto")==true
    fun originalLink(raw:String?)=if(automatic(raw))raw?.removeSuffix("&source=auto") else raw
    fun remainingSpace(size:Long,partial:Long,free:Long)=size>=0&&partial in 0..size&&free>=0&&size-partial<=free
    fun validReceiveStage(name:String)=name.startsWith(".connect-")&&name.endsWith(".partial")&&name.length>17
}
