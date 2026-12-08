package com.ddownloader.app
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.Locale

internal object ResponseIdentity {
    private val extensions=mapOf("application/pdf" to "pdf","application/zip" to "zip","application/x-zip-compressed" to "zip","application/gzip" to "gz","video/mp4" to "mp4","video/webm" to "webm","audio/mpeg" to "mp3","audio/mp4" to "m4a","image/jpeg" to "jpg","image/png" to "png","image/webp" to "webp","text/plain" to "txt","text/html" to "html","application/json" to "json","text/csv" to "csv")
    fun mime(raw:String?)=raw.orEmpty().substringBefore(';').trim().lowercase(Locale.ROOT)
    fun isPage(raw:String?)=mime(raw) in setOf("text/html","application/xhtml+xml")
    private fun decode(s:String)=runCatching{URLDecoder.decode(s.replace("+","%2B"),"UTF-8")}.getOrDefault(s)
    fun suggestedName(disposition:String?,url:URL,type:String?):String{
        val header=disposition.orEmpty()
        val extended=Regex("(?i)(?:^|;)\\s*filename\\*\\s*=\\s*UTF-8'[^']*'([^;]+)").find(header)?.groupValues?.get(1)?.let{decode(it.trim().trim('"'))}
        val ordinary=Regex("(?i)(?:^|;)\\s*filename\\s*=\\s*(?:\"([^\"]*)\"|([^;]*))").find(header)?.let{it.groupValues[1].ifBlank{it.groupValues[2].trim()}}
        val path=decode(url.path.substringAfterLast('/'))
        var name=(extended?:ordinary?:path).substringAfterLast('/').substringAfterLast('\\').filterNot{it.isISOControl()}.replace(Regex("[<>:\"|?*]"),"_").trim().trim('.')
        if(name.isBlank())name="download"
        val ext=extensions[mime(type)]
        if(ext!=null&&!name.endsWith("."+ext,true)){
            val suffix=name.substringAfterLast('.',"").lowercase(Locale.ROOT)
            val compatible=(ext=="jpg"&&suffix=="jpeg")||(ext=="html"&&suffix=="htm")
            if(!compatible)name=if(suffix.isNotEmpty()&&suffix.length<=8)name.substringBeforeLast('.')+"."+ext else name+"."+ext
        }
        if(name.length>120){val suffix=name.substringAfterLast('.',"");name=if(suffix.length in 1..12)name.take(119-suffix.length)+"."+suffix else name.take(120)}
        return name
    }
    fun validate(type:String?,name:String,disposition:String?){
        val m=mime(type)
        require(!isPage(m)||name.endsWith(".html",true)||name.endsWith(".htm",true)){"Web page received instead of file. Open the link in Browser."}
        require(m!="text/plain"||name.endsWith(".txt",true)||name.endsWith(".log",true)||name.endsWith(".csv",true)||!name.contains('.')||disposition.orEmpty().startsWith("attachment",true)){"Text response received instead of expected binary file."}
    }
}
