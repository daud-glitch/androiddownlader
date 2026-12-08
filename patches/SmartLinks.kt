package com.ddownloader.app

import android.webkit.WebView
import org.json.JSONArray
import java.net.URI

internal object SmartLinks {
    private val formats=setOf("pdf","zip","gz","7z","docx","xlsx","pptx","csv","txt","png","jpg","jpeg","webp","mp4","webm","mp3","m4a","wav","ogg")
    fun candidates(page:String,raw:List<String>):List<String>{
        val base=runCatching{URI(page)}.getOrNull()?:return emptyList()
        return raw.asSequence().take(500).mapNotNull{value->
            runCatching{
                val u=base.resolve(value.trim())
                if(u.scheme !in listOf("https","http")||u.host.isNullOrBlank()||u.userInfo!=null||u.toString().length>4096)null
                else if(u.path.orEmpty().substringAfterLast('.',"").lowercase() in formats)u.toString().substringBefore('#') else null
            }.getOrNull()
        }.distinct().take(50).toList()
    }
    fun scan(view:WebView,done:(List<String>)->Unit){
        val page=view.url.orEmpty()
        // Only ordinary visible document links; no hidden player requests or access-control bypass.
        view.evaluateJavascript("(function(){return Array.from(document.querySelectorAll('a[href]')).slice(0,500).map(function(a){return a.href;});})()"){raw->
            if(view.url!=page){done(emptyList());return@evaluateJavascript}
            val links=runCatching{val arr=JSONArray(raw);(0 until minOf(arr.length(),500)).map{arr.optString(it)}}.getOrDefault(emptyList())
            done(candidates(page,links))
        }
    }
}
