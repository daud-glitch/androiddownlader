package com.ddownloader.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import java.net.URI

internal object MediaSource110 {
    private fun uri(raw:String):URI? = runCatching{URI(raw)}.getOrNull()?.takeIf {
        it.scheme?.lowercase() in listOf("http","https") && !it.host.isNullOrBlank() && it.userInfo==null && raw.length<=4096
    }
    private fun hostMatches(host:String, domain:String)=host==domain||host.endsWith("."+domain)
    fun youtubePage(raw:String):Boolean {
        val host=uri(raw)?.host?.lowercase()?.trimEnd('.')?:return false
        return listOf("youtube.com","youtu.be","youtube-nocookie.com").any{hostMatches(host,it)}
    }
    fun youtube(raw:String):Boolean {
        val host=uri(raw)?.host?.lowercase()?.trimEnd('.')?:return false
        return youtubePage(raw)||hostMatches(host,"googlevideo.com")
    }
    fun kind(raw:String):String? {
        val u=uri(raw)?:return null
        if(youtube(raw))return null
        return when(u.path.orEmpty().substringAfterLast('.',"").lowercase()){
            "mp4","webm","mkv","mov","avi","m4v","3gp"->"Video"
            "mp3","aac","m4a","wav","flac","ogg","opus"->"Audio"
            "m3u8","mpd"->"Stream"
            else->"File"
        }
    }
    fun extension(raw:String)=uri(raw)?.path.orEmpty().substringAfterLast('.',"").lowercase()
    fun candidates(page:String,media:List<String>,links:List<String>):List<String>{
        if(youtube(page))return emptyList()
        val direct=media.take(150).filter{kind(it) in listOf("Video","Audio","Stream")}
        return (direct+SmartLinks.candidates(page,links)).filter{kind(it)!=null}.distinct().take(50)
    }
    fun scan(view:WebView,done:(List<String>)->Unit){
        val page=view.url.orEmpty()
        if(youtube(page)){done(emptyList());return}
        // Inspect only ordinary visible document elements, never hidden requests or player internals.
        view.evaluateJavascript("""(function(){const visible=e=>{const r=e.getBoundingClientRect(),s=getComputedStyle(e);return r.width>0&&r.height>0&&s.visibility!=='hidden'&&s.display!=='none'};const m=Array.from(document.querySelectorAll('video,audio')).slice(0,150).filter(visible).flatMap(e=>[e.currentSrc,e.src,...Array.from(e.querySelectorAll('source[src]')).map(x=>x.src)]).filter(Boolean).slice(0,150);const a=Array.from(document.querySelectorAll('a[href]')).slice(0,500).filter(visible).map(e=>e.href);return [m,a]})()"""){raw->
            if(view.url!=page){done(emptyList());return@evaluateJavascript}
            val result=runCatching{
                val a=JSONArray(raw)
                fun list(i:Int):List<String>{val arr=a.getJSONArray(i);return (0 until minOf(arr.length(),500)).map{arr.optString(it)}}
                candidates(page,list(0),list(1))
            }.getOrDefault(emptyList())
            done(result)
        }
    }
}
private fun openMediaPage110(c:Context,url:String){
    runCatching{c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}
        .onFailure{android.widget.Toast.makeText(c,"Could not open link",android.widget.Toast.LENGTH_SHORT).show()}
}
@Composable internal fun YoutubeOptions110(url:String,modifier:Modifier=Modifier){
    val c=androidx.compose.ui.platform.LocalContext.current
    Column(modifier,verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("YouTube video",style=MaterialTheme.typography.titleMedium)
        Text("Use YouTube’s official offline option where available, or export your own uploads through YouTube Studio.",style=MaterialTheme.typography.bodyMedium)
        if(MediaSource110.youtubePage(url))Button(onClick={openMediaPage110(c,url)},modifier=Modifier.fillMaxWidth()){Text("Open in YouTube")}
        OutlinedButton(onClick={openMediaPage110(c,"https://studio.youtube.com/")},modifier=Modifier.fillMaxWidth()){Text("Manage your uploads")}
        TextButton(onClick={openMediaPage110(c,"https://support.google.com/youtube/answer/56100")}){Text("How to export your videos")}
    }
}
@Composable internal fun MediaPicker110(page:String,urls:List<String>,busy:Boolean,audioFirst:Boolean,onRescan:()->Unit,onClose:()->Unit,onSelect:(String)->Unit){
    var filter by remember(page){mutableStateOf(if(audioFirst)"Audio" else "All")}
    AlertDialog(onDismissRequest=onClose,title={Text(if(MediaSource110.youtube(page))"YouTube options" else "Find video & files")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(MediaSource110.youtube(page))YoutubeOptions110(page)
            else{
                Text("Choose a file or unprotected stream you have permission to save.",style=MaterialTheme.typography.bodySmall)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    listOf("All","Video","Audio","Stream","File").forEach{kind->
                        FilterChip(selected=filter==kind,onClick={filter=kind},label={Text(kind)})
                    }
                }
                val shown=urls.filter{filter=="All"||MediaSource110.kind(it)==filter}
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                else if(shown.isEmpty())Text("No matching links. Load the media or use the site's normal download option.")
                else LazyColumn(Modifier.heightIn(max=320.dp)){
                    items(shown,key={it}){url->
                        Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f)){
                                Text(Uri.parse(url).lastPathSegment.orEmpty().ifBlank{"Download"},maxLines=2)
                                Text(MediaSource110.kind(url).orEmpty()+" • "+Uri.parse(url).host.orEmpty(),style=MaterialTheme.typography.labelSmall,maxLines=2)
                            }
                            IconButton(onClick={onSelect(url)}){Icon(Icons.Default.Download,"Select download")}
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick=onClose){Text("Close")}},dismissButton={
        if(!MediaSource110.youtube(page))TextButton(enabled=!busy,onClick=onRescan){Text("Scan again")}
    })
}
