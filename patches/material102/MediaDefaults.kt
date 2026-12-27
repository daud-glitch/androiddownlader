package com.ddownloader.app
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import android.media.MediaExtractor
import android.media.MediaMuxer
import android.media.MediaCodec
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal object MediaDefaults {
    val bitrates=listOf(64,96,128,160,192,256,320)
    fun bitrate(c:Context)=ExtraPrefs.int(c,"mp3_bitrate",128,64,320).let{if(it in bitrates)it else 128}
    fun quality(c:Context)=ExtraPrefs.int(c,"quality",0,0,2160)
    fun ordered(c:Context,variants:List<HlsVariant>):List<HlsVariant>{
        val target=quality(c);if(target==0)return variants
        fun height(v:HlsVariant)=Regex("[0-9]+x([0-9]+)").find(v.label)?.groupValues?.get(1)?.toIntOrNull()?:0
        return variants.sortedWith(compareBy<HlsVariant>{if(height(it) in 1..target)0 else if(height(it)>target)1 else 2}.thenBy{if(height(it)<=target)-height(it) else height(it)})
    }
    suspend fun remux(c:Context,uri:Uri,out:File){
        val e=MediaExtractor();var mux:MediaMuxer?=null;var started=false;var success=false
        try{
            e.setDataSource(c,uri,null)
            val m=MediaMuxer(out.path,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);mux=m
            val tracks=mutableMapOf<Int,Int>()
            for(i in 0 until e.trackCount){
                val f=e.getTrackFormat(i);val mime=f.getString("mime").orEmpty()
                if(mime.startsWith("audio/")||mime.startsWith("video/")){tracks[i]=m.addTrack(f);e.selectTrack(i)}
            }
            require(tracks.isNotEmpty()){"No compatible tracks"}
            m.start();started=true
            val buffer=java.nio.ByteBuffer.allocateDirect(16*1024*1024)
            val info=MediaCodec.BufferInfo()
            while(e.sampleTrackIndex>=0){
                currentCoroutineContext().ensureActive()
                require(e.sampleFlags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED==0){"Protected media unsupported"}
                buffer.clear();val n=e.readSampleData(buffer,0);if(n<0)break
                require(n<=buffer.capacity()){"Sample too large"}
                info.set(0,n,e.sampleTime.coerceAtLeast(0),if(e.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC!=0)MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                m.writeSampleData(tracks.getValue(e.sampleTrackIndex),buffer,info);e.advance()
            }
            m.stop();started=false;success=true
        }finally{if(started)runCatching{mux?.stop()};runCatching{mux?.release()};e.release();if(!success)out.delete()}
    }
}
@Composable internal fun MediaQualityPanel(){
    val c=LocalContext.current
    var bitrate by remember{mutableIntStateOf(MediaDefaults.bitrate(c))}
    var quality by remember{mutableIntStateOf(MediaDefaults.quality(c))}
    SettingChoice("MP3 bitrate","$bitrate kbps",MediaDefaults.bitrates.map{"$it kbps"}){label->
        bitrate=MediaDefaults.bitrates.first{"$it kbps"==label};ExtraPrefs.put(c,"mp3_bitrate",bitrate)
    }
    val qualities=listOf(0,360,480,720,1080,1440,2160)
    fun qualityLabel(v:Int)=if(v==0)"Original order" else "${v}p"
    SettingChoice("Preferred video quality",qualityLabel(quality),qualities.map{qualityLabel(it)}){label->
        quality=qualities.first{qualityLabel(it)==label};ExtraPrefs.put(c,"quality",quality)
    }
    Text("Quality preference sorts the manual selection list. It does not automatically download a stream.",style=MaterialTheme.typography.bodySmall)
}
@Composable internal fun ToolbarSettingsPanel(){
    listOf("Back" to "back","Forward" to "forward","Reload" to "reload","Home" to "home","Bookmark" to "bookmark","Download URL" to "download").forEach{(label,key)->ExtraToggle("Show "+label+" button","toolbar_"+key,true)}
}
@Composable internal fun SubtitleSettingsPanel(){
    ExtraNumber("Subtitle text size (% of default)","subtitle_size",100,75,200)
    ExtraToggle("Yellow subtitle text","subtitle_yellow",false)
    Text("Applies to the local media player when opened.",style=MaterialTheme.typography.bodySmall)
}
