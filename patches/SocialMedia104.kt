package com.ddownloader.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.URI
import java.util.Locale

internal object SocialMediaRules104 {
    private fun host(url: String): String? = runCatching {
        val u=URI(url)
        require(url.length<=8192&&u.scheme.equals("https",true)&&u.userInfo==null&&u.port in listOf(-1,443))
        u.host?.lowercase(Locale.ROOT)?.trimEnd('.')
    }.getOrNull()
    private fun matches(host:String, base:String)=host==base||host.endsWith("."+base)
    fun platform(url:String):String? {
        val h=host(url)?:return null
        return when {
            matches(h,"tiktok.com")->"TikTok"
            matches(h,"instagram.com")->"Instagram"
            matches(h,"twitter.com")||matches(h,"x.com")->"X / Twitter"
            matches(h,"facebook.com")||matches(h,"fb.watch")->"Facebook"
            else->null
        }
    }
    fun mediaAllowed(url:String):Boolean {
        val h=host(url)?:return false
        return listOf("cdninstagram.com","fbcdn.net","twimg.com","tiktokcdn.com","tiktokv.com","tiktokcdn-us.com","ibytedtos.com","byteoversea.com").any{matches(h,it)}
    }
    private const val marker="#ddm-social-audio="
    fun combine(video:String,audio:String):String {
        require(mediaAllowed(video)&&mediaAllowed(audio)&&!video.contains('#')&&!audio.contains('#'))
        return video+marker+java.net.URLEncoder.encode(audio,"UTF-8")
    }
    fun split(url:String):Pair<String,String>? {
        if(!url.contains(marker))return null
        val video=url.substringBefore(marker)
        val audio=java.net.URLDecoder.decode(url.substringAfter(marker),"UTF-8")
        require(mediaAllowed(video)&&mediaAllowed(audio)&&!video.contains('#')&&!audio.contains('#'))
        return video to audio
    }
    fun filename(title:String,ext:String):String {
        val cleaned=title.replace(Regex("[^\\p{L}\\p{N} ._-]"),"_").trim(' ','.').take(95).ifBlank{"social-video"}
        return "$cleaned."+(if(ext=="webm")"webm" else "mp4")
    }
}
internal data class SocialChoice104(val url:String,val filename:String,val label:String,val audioUrl:String="")
internal object SocialResolver104 {
    private val lock=Mutex()
    // No external resolver backend; no login cookies, impersonation, DRM, or audio-only extraction.
    // Static Python bridge: URLs are passed as arguments, never interpolated into code.
    private val script="""
import json
from yt_dlp import YoutubeDL
def smoke_check():
    return json.dumps({'ready': callable(YoutubeDL)})
def resolve_public(url):
    opts = {'quiet': True, 'no_warnings': True, 'noplaylist': True,
            'skip_download': True, 'socket_timeout': 12, 'retries': 0,
            'extractor_retries': 0, 'cachedir': False}
    with YoutubeDL(opts) as ydl:
        info = ydl.extract_info(url, download=False)
    if not info or info.get('_type') in ('playlist', 'multi_video') or info.get('is_live') or info.get('has_drm'):
        return '[]'
    candidates = []
    audio = []
    video = []
    for f in info.get('formats') or []:
        if f.get('has_drm') or f.get('protocol') != 'https':
            continue
        if f.get('ext') not in ('mp4','webm','m4a'):
            continue
        headers = f.get('http_headers') or {}
        if any(k.lower() in ('cookie','authorization') for k in headers):
            continue
        u = f.get('url')
        if not isinstance(u, str):
            continue
        v, a = f.get('vcodec'), f.get('acodec')
        item = {'url': u, 'title': str(info.get('title') or 'social-video')[:150],
                'ext': f['ext'], 'height': int(f.get('height') or 0),
                'tbr': float(f.get('tbr') or 0)}
        if v not in ('none', None) and a not in ('none', None) and f['ext'] in ('mp4','webm'):
            candidates.append(item)
        elif v and v.startswith(('avc1','h264')) and a == 'none' and f['ext'] == 'mp4':
            video.append(item)
        elif v == 'none' and a and a.startswith(('mp4a','aac')) and f['ext'] in ('m4a','mp4'):
            audio.append(item)
    audio.sort(key=lambda f: f['tbr'], reverse=True)
    if audio:
        for v in video:
            v['audio_url'] = audio[0]['url']
            candidates.append(v)
    candidates.sort(key=lambda f: (f['height'], f['tbr']), reverse=True)
    return json.dumps(candidates[:60], ensure_ascii=False)
""".trimIndent()
    // Reflection avoids making the wrapper's internal Chaquopy compile dependencies part of the editor API.
    private fun call(obj:Any,name:String,vararg args:Any):Any? =
        obj.javaClass.getMethod("callAttr",String::class.java,arrayOf<Any>()::class.java).invoke(obj,name,args)
    private fun prepare(c:Context):Any {
        YtDlp.init(c.applicationContext)
        val python=Class.forName("com.chaquo.python.Python").getMethod("getInstance").invoke(null)!!
        val builtins=python.javaClass.getMethod("getBuiltins").invoke(python)!!
        val globals=call(builtins,"dict")!!
        call(builtins,"exec",script,globals)
        return globals
    }
    suspend fun verifyRuntime(c:Context):Boolean = lock.withLock {
        withContext(Dispatchers.IO){
            val function=call(prepare(c),"get","smoke_check")!!
            org.json.JSONObject(call(function,"__call__")?.toString().orEmpty()).getBoolean("ready")
        }
    }
    suspend fun resolve(c:Context,url:String):List<SocialChoice104> = lock.withLock {
        require(SocialMediaRules104.platform(url)!=null)
        withContext(Dispatchers.IO){
            val globals=prepare(c)
            val function=call(globals,"get","resolve_public")!!
            val raw=call(function,"__call__",url)?.toString().orEmpty()
            val arr=JSONArray(raw)
            val result=mutableListOf<SocialChoice104>()
            val seen=mutableSetOf<String>()
            for(i in 0 until arr.length()){
                val f=arr.getJSONObject(i)
                val link=f.optString("url")
                val height=f.optInt("height")
                val ext=f.optString("ext")
                val audio=f.optString("audio_url")
                val label=(if(height>0) "$height"+"p" else "Original")+" · "+ext.uppercase(Locale.ROOT)+(if(audio.isNotBlank())" · merge" else "")
                if(SocialMediaRules104.mediaAllowed(link)&&(audio.isBlank()||SocialMediaRules104.mediaAllowed(audio))&&seen.add(label)){
                    result.add(SocialChoice104(link,SocialMediaRules104.filename(f.optString("title"),ext),label,audio))
                }
            }
            result.take(8)
        }
    }
}
@Composable internal fun SocialMediaResolverCard104(url:String,platform:String,onSelect:(SocialChoice104)->Unit){
    key(url){
        val context=LocalContext.current
        var consent by remember{mutableStateOf(false)}
        var request by remember{mutableIntStateOf(0)}
        var busy by remember{mutableStateOf(false)}
        var result by remember{mutableStateOf<List<SocialChoice104>>(emptyList())}
        var message by remember{mutableStateOf("")}
        LaunchedEffect(request){
            if(request==0)return@LaunchedEffect
            busy=true;result=emptyList();message=""
            try{
                result=SocialResolver104.resolve(context,url)
                if(result.isEmpty())message="No permitted combined video format available. Open the original app or use its own download option."
            }catch(e:CancellationException){throw e}
            catch(_:Exception){message="This video is unavailable or the platform blocked the request. Try an authorized direct media link."}
            finally{busy=false}
        }
        Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)){
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("$platform video link",style=MaterialTheme.typography.titleMedium)
                Text("Choose a downloadable video quality. Public media only; access restrictions are respected.",style=MaterialTheme.typography.bodySmall)
                Row{
                    Checkbox(consent,{consent=it},enabled=!busy)
                    Text("I own this media or have permission to download it.",Modifier.padding(top=12.dp).weight(1f),style=MaterialTheme.typography.bodySmall)
                }
                Button(enabled=consent&&!busy,onClick={request++},modifier=Modifier.fillMaxWidth()){Text(if(busy)"Checking video…" else "Find video")}
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
                result.forEach{item->
                    OutlinedButton(enabled=consent&&!busy,onClick={onSelect(item)},modifier=Modifier.fillMaxWidth()){Text(item.label)}
                }
                if(result.isNotEmpty())Text("Start soon: social media links can expire. MP4 merge options combine H.264 video and AAC audio on device.",style=MaterialTheme.typography.bodySmall)
            }
        }
    }
}
