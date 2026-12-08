package com.ddownloader.app

import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.net.URI
import java.net.URL
import java.net.HttpURLConnection

internal object SheetRules {
    fun validUrl(raw:String)=runCatching{
        val u=URI(raw)
        u.scheme in listOf("http","https")&&!u.host.isNullOrBlank()&&u.userInfo==null&&raw.length<=8192
    }.getOrDefault(false)
    fun validName(name:String)=name.length<=120&&name.trim() !in listOf(".","..")&&name.none{it=='/'||it=='\\'||it.isISOControl()}
}
internal data class SheetMetadata(val name:String="",val mime:String="",val size:Long=-1,val page:Boolean=false,val error:String="")
internal object SheetProbe {
    suspend fun inspect(raw:String):SheetMetadata=withContext(Dispatchers.IO){
        if(!SheetRules.validUrl(raw))return@withContext SheetMetadata(error="Enter a valid HTTP(S) link.")
        fun request(method:String):Pair<Int,SheetMetadata>{
            val c=URL(raw).openConnection() as HttpURLConnection
            try{
                c.instanceFollowRedirects=true
                c.connectTimeout=8000;c.readTimeout=8000
                c.requestMethod=method
                c.setRequestProperty("Accept-Encoding","identity")
                if(method=="GET")c.setRequestProperty("Range","bytes=0-0")
                val code=c.responseCode
                if(code !in 200..299)return code to SheetMetadata(error="Metadata unavailable (HTTP "+code+").")
                val type=ResponseIdentity.mime(c.contentType)
                val size=if(code==206)c.getHeaderField("Content-Range").orEmpty().substringAfterLast('/').toLongOrNull()?:-1L else c.contentLengthLong
                return code to SheetMetadata(ResponseIdentity.suggestedName(c.getHeaderField("Content-Disposition"),c.url,type),type,size,ResponseIdentity.isPage(type))
            }finally{c.disconnect()}
        }
        try{
            val (status,head)=request("HEAD")
            if(status==405||status==501||status==403||status in 200..299&&head.mime.isBlank())request("GET").second else head
        }catch(e:CancellationException){throw e}catch(e:Exception){SheetMetadata(error="Metadata unavailable. You can still enter a filename and continue.")}
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun AdvancedDownloadEditor(mode:String,initial:String,defaults:Settings,onDismiss:()->Unit,
    onSubmit:(List<String>,String,Settings,Long,Boolean,Int,String,Boolean,Int,String)->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    val batch=mode=="Batch"
    var urls by rememberSaveable(mode,initial){mutableStateOf(initial)}
    var name by rememberSaveable(mode,initial){mutableStateOf("")}
    var manualName by rememberSaveable(mode,initial){mutableStateOf(false)}
    var connections by rememberSaveable(mode){mutableIntStateOf(defaults.connections.coerceIn(1,32))}
    var wifi by rememberSaveable(mode){mutableStateOf(defaults.wifi)}
    var charging by rememberSaveable(mode){mutableStateOf(ExtraPrefs.bool(c,"default_charging",false))}
    var priority by rememberSaveable(mode){mutableIntStateOf(ExtraPrefs.int(c,"default_priority",1,0,2))}
    var delayText by rememberSaveable(mode){mutableStateOf("0")}
    var limit by rememberSaveable(mode){mutableStateOf(ExtraPrefs.int(c,"default_task_limit",0,0,100000).toString())}
    var hash by rememberSaveable(mode){mutableStateOf("")}
    var destination by rememberSaveable(mode){mutableStateOf(DestinationPrefs.get(c))}
    var advanced by rememberSaveable{mutableStateOf(false)}
    var metadata by remember{mutableStateOf<SheetMetadata?>(null)}
    var checking by remember{mutableStateOf(false)}
    var refresh by remember{mutableIntStateOf(0)}
    var message by remember{mutableStateOf("")}
    val entries=remember(urls){urls.lineSequence().map{it.trim()}.filter{it.isNotEmpty()}.distinct().take(101).toList()}
    val validLinks=entries.isNotEmpty()&&(batch||entries.size==1)&&entries.size<=100&&entries.all(SheetRules::validUrl)
    val target=if(!batch&&validLinks)entries.first() else ""
    LaunchedEffect(target,refresh){
        metadata=null;checking=false
        if(target.isNotBlank()){
            checking=true
            delay(650)
            val result=SheetProbe.inspect(target)
            ensureActive()
            metadata=result
            if(!manualName&&!result.page&&result.name.isNotBlank())name=result.name
            checking=false
        }
    }
    val folderPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
        if(uri!=null)runCatching{
            c.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            destination=uri.toString()
        }.onFailure{message="Unable to retain access to that folder."}
    }
    val importPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)scope.launch{
            try{urls=DownloadInspection.readLinks(c,uri);message="Links imported."}
            catch(e:CancellationException){throw e}catch(e:Exception){message="Unable to import links."}
        }
    }
    val pageAllowed=metadata?.page!=true||name.endsWith(".html",true)||name.endsWith(".htm",true)
    val valid=validLinks&&pageAllowed&&delayText.toLongOrNull()?.let{it in 0L..10080L}==true&&limit.toIntOrNull()?.let{it in 0..100000}==true&&(batch||SheetRules.validName(name)&&(hash.isBlank()||hash.trim().matches(Regex("[a-fA-F0-9]{64}"))))
    fun submit(paused:Boolean){
        if(valid)onSubmit(entries,if(batch)"" else name.trim(),defaults.copy(connections=connections,wifi=wifi),delayText.toLong(),charging,limit.toInt(),if(batch)"" else hash.trim(),paused,priority,destination)
    }
    ModalBottomSheet(onDismissRequest=onDismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal=18.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                ColorTile(Icons.Default.Download,androidx.compose.ui.graphics.Color(0xFF2563EB),40)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)){
                    Text(if(batch)"Batch downloads" else "Add download",style=MaterialTheme.typography.titleLarge)
                    Text("Choose file and transfer options",style=MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick=onDismiss){Icon(Icons.Default.Close,"Close")}
            }
            Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()).padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                OutlinedTextField(urls,{urls=it;metadata=null;if(!manualName)name=""},label={Text(if(batch)"URLs — one per line" else "Download URL")},minLines=if(batch)3 else 1,maxLines=if(batch)6 else 3,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(onClick={
                        val clip=c.getSystemService(ClipboardManager::class.java).primaryClip
                        val value=clip?.takeIf{it.itemCount>0}?.getItemAt(0)?.coerceToText(c)?.toString()
                        if(!value.isNullOrBlank()&&value.length<=262144){urls=value;metadata=null;manualName=false;name=""}else message="Clipboard has no usable link."
                    }){Icon(Icons.Default.ContentPaste,null);Spacer(Modifier.width(5.dp));Text("Paste")}
                    if(batch)OutlinedButton(onClick={importPicker.launch(arrayOf("text/plain"))}){Text("Import TXT")}
                    else TextButton(enabled=validLinks&&!checking,onClick={refresh++}){Text("Check link")}
                }
                if(batch)Text(entries.size.toString()+" unique links (maximum 100)",style=MaterialTheme.typography.bodySmall)
                if(checking)LinearProgressIndicator(Modifier.fillMaxWidth())
                metadata?.let{m->
                    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){
                        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            FileTypeIcon(m.name.ifBlank{name})
                            Column(Modifier.weight(1f)){
                                Text(if(m.page)"Webpage detected" else if(m.error.isNotBlank())"File preview unavailable" else m.name,style=MaterialTheme.typography.titleSmall)
                                Text(if(m.error.isNotBlank())m.error else m.mime.ifBlank{"Unknown type"}+" · "+if(m.size>=0)VisualRules.bytes(m.size) else "Unknown size",style=MaterialTheme.typography.bodySmall)
                                if(m.page)Text("Use the actual file link from Browser, or enter an .html filename to save the webpage.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if(!batch)OutlinedTextField(name,{name=it;manualName=true},label={Text("Filename and extension")},singleLine=true,modifier=Modifier.fillMaxWidth(),supportingText={Text("Leave empty for automatic naming.")})
                Text("Save location",style=MaterialTheme.typography.titleSmall)
                Text(if(destination.isBlank())"App-managed storage" else runCatching{DocumentsContract.getTreeDocumentId(Uri.parse(destination))}.getOrDefault("Selected folder"),style=MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(onClick={folderPicker.launch(null)}){Icon(Icons.Default.Folder,null);Spacer(Modifier.width(4.dp));Text("Choose folder")}
                    TextButton(enabled=destination.isNotBlank(),onClick={destination=""}){Text("App storage")}
                }
                Text("A verified local copy is retained; a selected folder receives a copy after completion.",style=MaterialTheme.typography.bodySmall)
                SettingsSlider("Connections","Parallel connections for this transfer.",connections,1,32){connections=it}
                SettingChoice("Priority",listOf("Low","Normal","High")[priority],listOf("Low","Normal","High")){priority=listOf("Low","Normal","High").indexOf(it).coerceIn(0,2)}
                SettingsCategory(13,"Advanced options","Network, schedule, speed limit and checksum",advanced,{advanced=!advanced}){
                    Row(verticalAlignment=Alignment.CenterVertically){Text("Wi-Fi only",Modifier.weight(1f));Switch(wifi,{wifi=it})}
                    Row(verticalAlignment=Alignment.CenterVertically){Text("Charging only",Modifier.weight(1f));Switch(charging,{charging=it})}
                    OutlinedTextField(delayText,{delayText=it},label={Text("Start delay (minutes)")},singleLine=true,supportingText={Text("0–10080")})
                    OutlinedTextField(limit,{limit=it},label={Text("Speed limit (KiB/s)")},singleLine=true,supportingText={Text("0 = unlimited")})
                    if(!batch)OutlinedTextField(hash,{hash=it},label={Text("Expected SHA-256 (optional)")})
                }
                if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
                if(!valid)Text("Enter a valid link and valid transfer options.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton(enabled=valid,onClick={submit(true)},modifier=Modifier.weight(1f)){Text("Download later")}
                Button(enabled=valid&&!checking,onClick={submit(false)},modifier=Modifier.weight(1f)){Text(if(delayText.toLongOrNull()?.let{it>0}==true)"Schedule" else "Download now")}
            }
        }
    }
}
