package com.ddownloader.app

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

internal object BrowserAds {
    private val domains=setOf("doubleclick.net","googlesyndication.com","googleadservices.com",
        "adservice.google.com","adnxs.com","adsystem.com","amazon-adsystem.com","adsrvr.org",
        "pubmatic.com","rubiconproject.com","openx.net","criteo.com","criteo.net","adform.net",
        "casalemedia.com","smartadserver.com","moatads.com","taboola.com","outbrain.com",
        "advertising.com","yieldmo.com","contextweb.com","lijit.com","teads.tv","adroll.com",
        "ads-twitter.com","media.net","serving-sys.com","bidswitch.net","indexww.com")
    fun normalize(host:String?)=host.orEmpty().lowercase().trimEnd('.')
    fun isAd(host:String?):Boolean {
        var name=normalize(host)
        while(name.isNotEmpty()){
            if(name in domains)return true
            name=name.substringAfter('.',"")
        }
        return false
    }
    fun shouldBlock(page:String?,target:String?,main:Boolean,enabled:Boolean,exception:Boolean,tracker:Boolean):Boolean{
        val site=normalize(page)
        val host=normalize(target)
        if(main||host.isBlank()||site.isBlank()||host==site||host.endsWith("."+site)||site.endsWith("."+host))return false
        return (enabled&&!exception&&isAd(host))||(tracker&&TrackerRules.blocked(host))
    }
    fun exception(c:Context,site:String)=ExtraPrefs.bool(c,"ads_allow_"+normalize(site),false)
    fun intercept(c:Context,site:String,r:WebResourceRequest,count:AtomicInteger):WebResourceResponse? {
        if(r.isForMainFrame||r.url.scheme !in listOf("https","http"))return null
        val host=r.url.host
        if(!isAd(host)&&!TrackerRules.blocked(host))return null
        if(!shouldBlock(site,host,false,ExtraPrefs.bool(c,"browser_ads",true),exception(c,site),PrivacyPrefs.enabled(c)))return null
        count.incrementAndGet()
        return WebResourceResponse("text/plain","UTF-8",204,"No Content",mapOf("Cache-Control" to "no-store"),java.io.ByteArrayInputStream(byteArrayOf()))
    }
}
@Composable internal fun ShieldPanel(tab:BrowserTab,onClose:()->Unit){
    val c=LocalContext.current
    val site=BrowserAds.normalize(Uri.parse(tab.url).host)
    var ads by remember{mutableStateOf(ExtraPrefs.bool(c,"browser_ads",true))}
    var allowed by remember(site){mutableStateOf(BrowserAds.exception(c,site))}
    var trackers by remember{mutableStateOf(PrivacyPrefs.enabled(c))}
    AlertDialog(onDismissRequest=onClose,title={Text("Browser protection")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(site,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text(tab.blocked.get().toString()+" requests blocked on this page",style=MaterialTheme.typography.bodySmall)
            Row(verticalAlignment=Alignment.CenterVertically){Text("Block known ads",Modifier.weight(1f));Switch(ads,{ads=it;ExtraPrefs.put(c,"browser_ads",it)})}
            if(ads&&site.isNotBlank())Row(verticalAlignment=Alignment.CenterVertically){Text("Allow ads on this site",Modifier.weight(1f));Switch(allowed,{allowed=it;ExtraPrefs.put(c,"ads_allow_"+site,it)})}
            Row(verticalAlignment=Alignment.CenterVertically){Text("Block known trackers",Modifier.weight(1f));Switch(trackers,{trackers=it;PrivacyPrefs.set(c,it)})}
            Text("Tracker protection is independent. Reload to apply changes to this page.",style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton(onClick={onClose();tab.view?.reload()}){Text("Reload")}},dismissButton={TextButton(onClick=onClose){Text("Done")}})
}

internal data class PlayingMedia(val id:String,val kind:String,val urls:List<String>,val top:Float,val left:Float,val bottom:Float,val youtube:Boolean)
internal object PlayerProbe {
    // Read visible, playing HTML elements only. No JavaScript bridge, cookies, network sniffing or playback controls.
    const val script="""(function(){
        if(document.hidden)return null;
        const viewport=window.visualViewport;
        const w=viewport?viewport.width:innerWidth,h=viewport?viewport.height:innerHeight;
        if(!w||!h)return null;
        const ox=viewport?viewport.offsetLeft:0,oy=viewport?viewport.offsetTop:0;
        const yt=/(^|\.)(youtube\.com|youtu\.be|youtube-nocookie\.com)\.?$/i.test(location.hostname);
        const nodes=document.querySelectorAll('video,audio');
        let best=null,area=0;
        for(let i=0;i<Math.min(nodes.length,40);i++){
            const e=nodes[i];
            if(e.paused||e.ended||e.readyState<2||(!yt&&(e.mediaKeys||e.srcObject||e.controlsList&&e.controlsList.contains('nodownload'))))continue;
            const r=e.getBoundingClientRect(),s=getComputedStyle(e);
            if(s.visibility!=='visible'||s.display==='none'||Number(s.opacity)===0)continue;
            const x=Math.max(0,r.left-ox),y=Math.max(0,r.top-oy);
            const width=Math.min(w,r.right-ox)-x,end=Math.min(h,r.bottom-oy),height=end-y;
            if(width<100||height<24||width*height<=area)continue;
            const kind=e.tagName==='AUDIO'?'Audio':'Video';
            let urls=[];
            if(!yt){
                const src=e.currentSrc||e.src;
                if(!/^https?:\/\//i.test(src)||src.length>4096)continue;
                urls=[src];
                for(const a of Array.from(e.querySelectorAll('source[src]')).slice(0,12)){
                    if(a.src&&a.src.length<=4096)urls.push(a.src);
                }
            }
            best={kind:kind,urls:urls,top:y/h,left:x/w,bottom:end/h,index:i};
            area=width*height;
        }
        return best;
    })()"""
    fun sources(raw:List<String>,kind:String)=raw.filter{
        val k=MediaSource110.kind(it)
        k==kind||k=="Stream"||kind=="Video"&&k=="Audio"
    }.distinct().take(13)
    fun decode(page:String,raw:String?):PlayingMedia?=runCatching{
        val o=JSONObject(raw?:return null)
        val yt=MediaSource110.youtubePage(page)
        val kind=o.getString("kind")
        if(kind!="Video"&&kind!="Audio")return null
        val arr=o.getJSONArray("urls")
        val links=if(yt)emptyList() else sources((0 until minOf(arr.length(),13)).map{arr.getString(it)},kind)
        if(!yt&&links.isEmpty())return null
        fun pos(name:String)=o.getDouble(name).toFloat().coerceIn(0f,1f)
        PlayingMedia(page+"#"+o.getInt("index")+"#"+links.firstOrNull().orEmpty(),kind,links,pos("top"),pos("left"),pos("bottom"),yt)
    }.getOrNull()
}

@Composable internal fun BoxScope.PlaybackBar(tab:BrowserTab,onPrimary:(String)->Unit,onChoices:(PlayingMedia)->Unit){
    val c=LocalContext.current
    if(!ExtraPrefs.bool(c,"player_bar",true))return
    val page=tab.url
    var found by remember(tab.id,page,tab.generation){mutableStateOf<PlayingMedia?>(null)}
    var dismissed by remember(tab.id,page,tab.generation){mutableStateOf("")}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(tab.id,page,tab.generation,lifecycle){
        var sequence=0
        while(true){
            val view=tab.view
            val ticket=++sequence
            if(view!=null&&view.isAttachedToWindow&&view.isShown&&view.settings.javaScriptEnabled&&lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)){
                val origin=view.url
                view.evaluateJavascript(PlayerProbe.script){raw->
                    if(sequence==ticket&&tab.view===view&&view.url==origin&&tab.url==page){
                        found=PlayerProbe.decode(origin?:page,raw)
                    }
                }
            }else found=null
            delay(if(found==null)1150L else 480L)
        }
    }
    val item=found?:return
    if(item.id==dismissed)return
    BoxWithConstraints(Modifier.fillMaxSize()){
        val width=minOf(244.dp,(maxWidth-12.dp).coerceAtLeast(0.dp))
        val x=(maxWidth*item.left+6.dp).coerceIn(0.dp,(maxWidth-width-6.dp).coerceAtLeast(0.dp))
        val top=maxHeight*item.top
        val bottom=maxHeight*item.bottom
        // Dock above short players so audio controls stay usable.
        val y=(if(bottom-top<110.dp){if(top>=54.dp)top-52.dp else bottom+4.dp}else top+6.dp)
            .coerceIn(0.dp,(maxHeight-50.dp).coerceAtLeast(0.dp))
        Surface(Modifier.offset(x,y).width(width),shape=RoundedCornerShape(15.dp),
            color=Color(0xF51A2A41),contentColor=Color.White,shadowElevation=4.dp){
            Row(verticalAlignment=Alignment.CenterVertically){
                Row(Modifier.weight(1f).heightIn(min=48.dp).clickable{
                    if(item.youtube)onChoices(item) else onPrimary(item.urls.first())
                }.padding(start=12.dp),verticalAlignment=Alignment.CenterVertically){
                    Icon(if(item.youtube)Icons.Default.OpenInNew else Icons.Default.Download,null,Modifier.size(19.dp),tint=Color(0xFF98D8FF))
                    Spacer(Modifier.width(7.dp))
                    Text(if(item.youtube)"YouTube options" else if(item.kind=="Audio")"Download audio" else "Download video",
                        style=MaterialTheme.typography.labelLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
                }
                if(!item.youtube)IconButton(onClick={onChoices(item)}){Icon(Icons.Default.ExpandMore,"Media options")}
                IconButton(onClick={dismissed=item.id}){Icon(Icons.Default.Close,"Hide media bar",Modifier.size(18.dp))}
            }
        }
    }
}
