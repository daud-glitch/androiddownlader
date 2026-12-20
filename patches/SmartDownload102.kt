package com.ddownloader.app

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.ClipData
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.StatFs
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal object SmartRules102 {
    fun sharedLinks(text:String):List<String> =
        Regex("""https?://[^\s<>"']+""").findAll(text.take(262144))
            .map{it.value}
            .filter(SheetRules::validUrl).distinct().take(101).toList()
    fun sameLink(a:String,b:String):Boolean = a.substringBefore('#')==b.substringBefore('#')
    // HTTP currently merges a second copy of the file. Retain a conservative reserve.
    fun requiredSpace(size:Long,reserve:Long):Long {
        if(size<0)return reserve.coerceAtLeast(0L)
        val safe=reserve.coerceAtLeast(0L)
        return if(size>(Long.MAX_VALUE-safe)/2)Long.MAX_VALUE else size*2+safe
    }
    fun checkpointCompatible(old:Transfer,link:String,etag:String,total:Long,range:String,layout:String):Boolean{
        if(!ResumeIdentity.sameResource(old.url,link)||!ResumeIdentity.strongValidator(old.validator)||
            etag!=old.validator||total<=0||total!=old.total||range!="bytes 0-0/$total")return false
        val count=minOf(old.connections.toLong(),total)
        return layout=="$total|$etag|$count"
    }
    fun reason(t:Transfer,now:Long,online:Boolean,onWifi:Boolean,metered:Boolean,charging:Boolean,
               scheduleAllowed:Boolean,unmeteredOnly:Boolean,budgetAllowed:Boolean,slotsFull:Boolean):String? = when{
        t.notBefore>now->"Scheduled"
        !online->"Waiting for network"
        t.charging&&!charging->"Waiting for charging"
        !scheduleAllowed->"Waiting for schedule or battery"
        !budgetAllowed->"Daily mobile data limit reached"
        unmeteredOnly&&metered->"Waiting for unmetered network"
        t.wifi&&!onWifi->"Waiting for Wi-Fi"
        slotsFull->"Waiting for an available slot"
        else->null
    }
}

internal data class QueueConditions102(val now:Long=System.currentTimeMillis(),val online:Boolean=true,val wifi:Boolean=true,
    val metered:Boolean=false,val charging:Boolean=true,val schedule:Boolean=true,
    val unmetered:Boolean=false,val budget:Boolean=true,val slotsFull:Boolean=false){
    fun reason(t:Transfer)=SmartRules102.reason(t,now,online,wifi,metered,charging,schedule,unmetered,budget,slotsFull)
    companion object {
        fun read(c:Context,slotsFull:Boolean):QueueConditions102{
            val cm=c.getSystemService(ConnectivityManager::class.java)
            val net=cm.getNetworkCapabilities(cm.activeNetwork)
            val battery=c.registerReceiver(null,android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val plugged=(battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)?:0)!=0
            val metered=cm.isActiveNetworkMetered
            return QueueConditions102(System.currentTimeMillis(),
                net?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true,
                net?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true,metered,plugged,
                ScheduleWindow.allowed(c),ExtraPrefs.bool(c,"unmetered_http",false),
                HttpBudget.allowed(c,metered),slotsFull)
        }
    }
}
internal object Entry102 {
    val shared=MutableStateFlow<String?>(null)
    val focus=MutableStateFlow<String?>(null)
    fun consume(intent:Intent?){
        if(intent==null)return
        if(intent.action==Intent.ACTION_SEND && intent.type?.startsWith("text/")==true){
            shared.value=SmartRules102.sharedLinks(runCatching{intent.getStringExtra(Intent.EXTRA_TEXT)}.getOrNull().orEmpty()).joinToString("\n")
        }
        if(intent.action=="com.ddownloader.OPEN_TRANSFER"){
            focus.value=intent.getStringExtra("transfer_id")?.takeIf{it.matches(Regex("[a-fA-F0-9-]{36}"))}
        }
    }
    fun pending(c:Context,id:String):PendingIntent{
        val intent=Intent(c,MainActivity::class.java).setAction("com.ddownloader.OPEN_TRANSFER")
            .setData(Uri.parse("ddownloader://transfer/"+id)).putExtra("transfer_id",id)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(c,0,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
internal data class Recovery102(val reusable:Boolean,val bytes:Long,val explanation:String)
internal suspend fun inspectRecovery102(t:Transfer,newLink:String):Recovery102 = withContext(Dispatchers.IO){
    if(!SheetRules.validUrl(newLink))return@withContext Recovery102(false,0,"Enter a valid HTTP(S) link.")
    if(!ResumeIdentity.sameResource(t.url,newLink)||!ResumeIdentity.strongValidator(t.validator))
        return@withContext Recovery102(false,0,"The original resource identity cannot be confirmed. Restart may be required.")
    val dir=Transfers.directory(t.id)
    val layout=runCatching{File(dir,"layout").readText()}.getOrDefault("")
    try{
        val connection=URL(newLink).openConnection() as HttpURLConnection
        val accepted=try{
            connection.instanceFollowRedirects=false
            connection.connectTimeout=8000;connection.readTimeout=8000
            connection.setRequestProperty("Range","bytes=0-0")
            connection.setRequestProperty("Accept-Encoding","identity")
            connection.responseCode==206&&SmartRules102.checkpointCompatible(t,newLink,connection.getHeaderField("ETag").orEmpty(),t.total,
                connection.getHeaderField("Content-Range").orEmpty(),layout)
        }finally{connection.disconnect()}
        if(!accepted)return@withContext Recovery102(false,0,"The server did not confirm the same file and byte ranges. Progress may be lost.")
        val count=minOf(t.connections.toLong(),t.total).toInt()
        val bytes=(0 until count).sumOf { index->
            val length=if(index==count-1)t.total-(t.total/count)*index else t.total/count
            File(dir,"part-$index").length().takeIf{it<=length}?:0L
        }.coerceAtMost(t.total)
        Recovery102(bytes>0,bytes,if(bytes>0)"The server currently confirms matching ranges and file identity. The engine will verify again before reuse." else "The file matches, but no reusable segment bytes were found.")
    }catch(e:CancellationException){throw e}catch(e:Exception){Recovery102(false,0,"Unable to verify the new link. Saved progress has not been changed.")}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun SmartRepair102(t:Transfer,onDismiss:()->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var link by rememberSaveable(t.id){mutableStateOf(t.url)}
    var checking by remember(t.id){mutableStateOf(false)}
    var result by remember(t.id){mutableStateOf<Recovery102?>(null)}
    var error by remember(t.id){mutableStateOf("")}
    var restartConfirmed by remember(t.id){mutableStateOf(false)}
    AlertDialog(onDismissRequest={if(!checking)onDismiss()},title={Text("Repair download")},text={
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(t.name,maxLines=2,overflow=TextOverflow.Ellipsis)
            if(t.error.isNotBlank())Text(t.error.take(220),color=MaterialTheme.colorScheme.error)
            OutlinedTextField(link,{link=it;result=null;restartConfirmed=false;error=""},enabled=!checking,
                label={Text("New download link")},modifier=Modifier.fillMaxWidth(),maxLines=3)
            OutlinedButton(enabled=!checking&&SheetRules.validUrl(link.trim()),onClick={
                val candidate=link.trim();checking=true;result=null;error=""
                scope.launch{try{result=inspectRecovery102(t,candidate)}finally{checking=false}}
            },modifier=Modifier.fillMaxWidth()){Text(if(checking)"Checking…" else "Check link & saved progress")}
            if(checking)LinearProgressIndicator(Modifier.fillMaxWidth())
            result?.let{r->
                Text(r.explanation,style=MaterialTheme.typography.bodyMedium)
                if(r.reusable)Text(VisualRules.bytes(r.bytes)+" potentially reusable",color=MaterialTheme.colorScheme.primary)
                else Row(verticalAlignment=Alignment.CenterVertically){
                    Checkbox(restartConfirmed,{restartConfirmed=it})
                    Text("I understand this may restart the download.")
                }
            }
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={
        TextButton(enabled=!checking&&result!=null&&(result?.reusable==true||restartConfirmed),onClick={
            checking=true;error=""
            scope.launch{
                try{withContext(Dispatchers.IO){Transfers.replaceUrl(t.id,link.trim());Transfers.start(c,"resume",t.id)};onDismiss()}
                catch(e:CancellationException){throw e}catch(e:Exception){error=e.message.orEmpty().take(200)}
                finally{checking=false}
            }
        }){Text("Replace & resume")}
    },dismissButton={TextButton(enabled=!checking,onClick=onDismiss){Text("Cancel")}})
}

@Composable internal fun QueueReason102(t:Transfer,conditions:QueueConditions102):String{
    return when(t.state){
        "Queued"->conditions.reason(t)?:if(t.error.isNotBlank())"Retry pending" else "Ready to start"
        "Failed"->when{
            t.error.contains("storage",true)->"Insufficient storage"
            t.error.contains("SHA-256",true)->"Checksum mismatch"
            t.error.contains(Regex("HTTP (401|403|404|410)"))->"Link unavailable or expired"
            else->"Needs attention"
        }
        "Completed"->if(t.exportError.isNotBlank())"Saved locally · export failed" else "Completed"
        "Active"->if(t.total>0&&t.bytes>=t.total)"Verifying / saving" else "Downloading"
        else->t.state
    }
}
@Composable internal fun WaitDetails102(t:Transfer,conditions:QueueConditions102,onClose:()->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    val canUseMobile=conditions.online&&!conditions.wifi&&t.wifi&&conditions.metered&&!conditions.unmetered&&conditions.budget&&conditions.schedule&&(!t.charging||conditions.charging)&&t.notBefore<=conditions.now
    AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text(conditions.reason(t)?:"Ready to start")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(t.name,maxLines=2)
            if(t.notBefore>conditions.now)Text("Eligible after "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(t.notBefore)))
            if(canUseMobile)Text("Allow mobile data for this download only. Global metered-data limits still apply. "+
                (if(t.total>0)"Estimated remaining: "+VisualRules.bytes((t.total-t.bytes).coerceAtLeast(0))+". Restarts and retries may use more data." else "The remaining size is unknown."))
            else Text("The queue automatically rechecks its conditions. Android may delay the next attempt.")
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={if(canUseMobile)TextButton(enabled=!busy,onClick={
        busy=true;scope.launch{
            try{withContext(Dispatchers.IO){Transfers.allowMobile(id=t.id)};onClose()}
            catch(e:CancellationException){throw e}catch(e:Exception){error=e.message.orEmpty().take(180)}
            finally{busy=false}
        }
    }){Text("Allow mobile data")}else TextButton(onClick=onClose){Text("OK")}},dismissButton={if(canUseMobile)TextButton(enabled=!busy,onClick=onClose){Text("Keep waiting")}})
}

internal fun openCompleted102(c:Context,t:Transfer,share:Boolean=false){
    require(t.state=="Completed")
    val f=File(Transfers.directory(t.id),"completed.bin")
    require(f.isFile){"The downloaded file is missing."}
    val uri=androidx.core.content.FileProvider.getUriForFile(c,"${c.packageName}.files",f,t.name)
    val mime=FileLibrary.mime(t.name)
    val intent=if(share)Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM,uri)
        else Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime)
    intent.clipData=ClipData.newRawUri(t.name,uri)
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    c.startActivity(Intent.createChooser(intent,if(share)"Share file" else "Open file"))
}
@Composable internal fun DownloadedFiles102(tasks:List<Transfer>,onLibrary:@Composable ()->Unit,onTools:@Composable ()->Unit){
    val c=LocalContext.current
    var tab by rememberSaveable{mutableIntStateOf(0)}
    var query by rememberSaveable{mutableStateOf("")}
    var limit by remember(query){mutableIntStateOf(40)}
    val completed=tasks.filter{it.state=="Completed"}
    val matches=completed.asReversed().filter{it.name.contains(query,true)}
    TabRow(selectedTabIndex=tab){listOf("Downloads","Library","Media tools").forEachIndexed{i,label->
        Tab(selected=tab==i,onClick={tab=i},text={Text(label,maxLines=1)})
    }}
    when(tab){
        0->{
            Text("Completed downloads · "+completed.size,style=MaterialTheme.typography.titleMedium)
            OutlinedTextField(query,{query=it},label={Text("Search downloaded files")},singleLine=true,
                modifier=Modifier.fillMaxWidth(),leadingIcon={Icon(Icons.Default.Search,null)})
            if(matches.isEmpty())Text(if(completed.isEmpty())"Completed HTTP downloads will appear here." else "No matching downloads.")
            matches.take(limit).forEach{t->key(t.id){
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                    Icon(classicIcon(ClassicRules.type(t.name)),null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(26.dp))
                    Column(Modifier.weight(1f).padding(horizontal=10.dp)){
                        Text(t.name,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Text(VisualRules.bytes(t.total)+" · "+(if(t.exportUri.isNotBlank())"Exported + local" else "App storage"),style=MaterialTheme.typography.bodySmall)
                    }
                }
                CompletedActions(t)
            }}
            if(matches.size>limit)TextButton(onClick={limit+=40}){Text("Show more ("+minOf(matches.size,limit)+"/"+matches.size+")")}
            TextButton(onClick={tab=1}){Text("Imported files, torrents and storage management")}
        }
        1->onLibrary()
        2->onTools()
    }
}
