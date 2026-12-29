package com.ddownloader.app

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object AppRules103 {
    fun visible(id:String,removed:Set<String>)=id !in removed
    fun needsStop(state:String)=state!="Completed"&&state!="Cancelled"
    fun validRelease(name:String,hash:String,size:Long)=
        name.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+"))&&hash.matches(Regex("[a-f0-9]{64}"))&&size in 1L..250L*1024*1024
    fun isNewer(installed:Long,available:Long)=available>installed
}
/** A list removal is not file deletion: completed files remain in Files and exported folders. */
internal object DownloadHistory103 {
    private const val PREF="download_history_103"
    private const val HIDDEN="removed_ids"
    val hidden=MutableStateFlow<Set<String>>(emptySet())
    @Synchronized fun init(c:Context) {
        hidden.value=c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getStringSet(HIDDEN,emptySet()).orEmpty().toSet()
    }
    @Synchronized fun remove(c:Context,ids:Set<String>):Int {
        val targets=Transfers.tasks.value.filter{it.id in ids && it.id !in hidden.value}
        if(targets.isEmpty())return 0
        // Stop unfinished jobs before removing their visible history. Keep their files/checkpoints.
        targets.forEach { task ->
            if(AppRules103.needsStop(task.state))Transfers.start(c,"cancel",task.id)
        }
        val next=hidden.value+targets.map{it.id}
        check(c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putStringSet(HIDDEN,next).commit()){"Could not save download history"}
        hidden.value=next
        return targets.size
    }
}
@Composable internal fun RemoveDownloads103(targets:List<Transfer>,onDismiss:()->Unit,onRemoved:()->Unit={}){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    val unfinished=targets.any{it.state!="Completed"&&it.state!="Cancelled"}
    AlertDialog(
        onDismissRequest={if(!busy)onDismiss()},
        icon={Icon(Icons.Default.DeleteOutline,null,tint=MaterialTheme.colorScheme.error)},
        title={Text(if(targets.size==1)"Remove download?" else "Remove ${targets.size} downloads?")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(targets.size==1)Text(targets.single().name,style=MaterialTheme.typography.titleSmall)
                Text("Remove from Downloads only. Saved files remain in Files and on your device.")
                if(unfinished)Text("Unfinished downloads will be stopped. Existing partial data is retained.",style=MaterialTheme.typography.bodySmall)
                if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton={TextButton(enabled=!busy,onClick={
            busy=true;error=""
            scope.launch {
                try {
                    val count=withContext(Dispatchers.IO){DownloadHistory103.remove(c.applicationContext,targets.map{it.id}.toSet())}
                    Toast.makeText(c,"Removed $count from Downloads",Toast.LENGTH_SHORT).show()
                    onRemoved();onDismiss()
                }catch(e:CancellationException){throw e}
                catch(e:Exception){error=e.message?:"Unable to remove downloads"}
                finally{busy=false}
            }
        }){Text("Remove",color=MaterialTheme.colorScheme.error)}},
        dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text("Keep")}}
    )
}

/** Shared semantic settings visuals. Each option has a stable icon, aligned label and control. */
private fun settingsIcon103(key:String):Pair<ImageVector,String>{
    val s=key.lowercase()
    return when {
        "wifi" in s || "wi-fi" in s || "network" in s || "unmetered" in s || "metered" in s -> Icons.Default.Wifi to "browser"
        "charging" in s || "battery" in s || "awake" in s -> Icons.Default.BatteryChargingFull to "scheduler"
        "torrent_dht" in s || "torrent_lsd" in s || "peer" in s || "discovery" in s -> Icons.Default.Hub to "browser"
        "torrent_up" in s || "upload" in s || "seeding ratio" in s || "torrent_ratio" in s -> Icons.Default.Upload to "connect"
        "torrent_down" in s || "download speed" in s -> Icons.Default.Download to "downloads"
        "seed" in s || "timeout" in s || "interval" in s || "schedule" in s || "delay" in s -> Icons.Default.Schedule to "scheduler"
        "speed" in s || "limit" in s || "profile" in s || "global" in s || "concurrent" in s || "connections" in s -> Icons.Default.Speed to "downloads"
        "retry" in s || "retries" in s -> Icons.Default.Refresh to "downloads"
        "theme" in s || "accent" in s || "color" in s || "appearance" in s -> Icons.Default.Palette to "appearance"
        "text" in s || "font" in s || "zoom" in s || "subtitle" in s -> Icons.Default.FormatSize to "appearance"
        "layout" in s || "grid" in s || "order" in s || "navigation" in s || "toolbar" in s -> Icons.Default.ViewList to "navigation"
        "folder" in s || "file" in s || "storage" in s -> Icons.Default.Folder to "storage"
        "browser" in s || "search" in s || "website" in s || "homepage" in s -> Icons.Default.Language to "browser"
        "sound" in s || "notif" in s || "alert" in s || "vibration" in s -> Icons.Default.Notifications to "notifications"
        "privacy" in s || "cookie" in s || "tracker" in s -> Icons.Default.Security to "privacy"
        "media" in s || "player" in s || "audio" in s || "video" in s -> Icons.Default.PlayArrow to "media"
        "chart" in s || "performance" in s -> Icons.Default.Speed to "performance"
        "torrent" in s || "sequential" in s -> Icons.Default.Hub to "connect"
        else -> Icons.Default.Tune to "downloads"
    }
}
@Composable internal fun SettingIcon103(key:String){
    val (image,tone)=settingsIcon103(key)
    PolishIconSprint2(image,tone,true)
}
@Composable internal fun SettingToggle103(label:String,key:String,checked:Boolean,onChange:(Boolean)->Unit,summary:String=""){
    Row(Modifier.fillMaxWidth().heightIn(min=60.dp).padding(horizontal=8.dp,vertical=7.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        SettingIcon103(key+" "+label)
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
            Text(label,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium)
            if(summary.isNotBlank())Text(summary,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked,onChange,modifier=Modifier.semantics{contentDescription=label})
    }
}
@Composable internal fun SettingValue103(label:String,key:String,value:String,onClick:()->Unit,dropdown:Boolean=false){
    Surface(onClick=onClick,color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(12.dp),
        modifier=Modifier.fillMaxWidth().heightIn(min=60.dp)){
        Row(Modifier.padding(horizontal=8.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            SettingIcon103(key+" "+label)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(label,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium)
                Text(value,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)
            }
            Icon(if(dropdown)Icons.Default.ArrowDropDown else Icons.Default.ChevronRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
