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
import androidx.compose.ui.semantics.*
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
@Composable internal fun AdvancedDownloadEditor(onOpenPage:(String)->Unit,mode:String,initial:String,defaults:Settings,onDismiss:()->Unit,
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
    var renameOpen by remember{mutableStateOf(false)}
    var folderOpen by remember{mutableStateOf(false)}
    var draftName by remember{mutableStateOf("")}
    val shape=RoundedCornerShape(16.dp)
    fun pasteLink(){
        val clip=c.getSystemService(ClipboardManager::class.java).primaryClip
        val value=clip?.takeIf{it.itemCount>0}?.getItemAt(0)?.coerceToText(c)?.toString()
        if(!value.isNullOrBlank()&&value.length<=262144){urls=value;metadata=null;manualName=false;name="";message=""}
        else message="Clipboard has no usable link."
    }
    ModalBottomSheet(onDismissRequest=onDismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.surface){
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal=16.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(if(batch)"Batch downloads" else "New download",modifier=Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall)
                IconButton(onClick=onDismiss){Icon(Icons.Default.Close,"Close")}
            }
            Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()).padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                OutlinedTextField(urls,{urls=it;metadata=null;manualName=false;name="";message=""},label={Text(if(batch)"Links (one per line)" else "Download link")},minLines=if(batch)3 else 1,maxLines=if(batch)6 else 2,modifier=Modifier.fillMaxWidth(),shape=shape,textStyle=MaterialTheme.typography.bodyMedium,trailingIcon={
                    Row{
                        IconButton(onClick={pasteLink()}){Icon(Icons.Default.ContentPaste,"Paste link")}
                        if(urls.isNotBlank())IconButton(onClick={urls="";metadata=null;manualName=false;name="";message=""}){Icon(Icons.Default.Close,"Clear link")}
                    }
                })
                if(batch){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(entries.size.toString()+" links",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                        TextButton(onClick={importPicker.launch(arrayOf("text/plain"))}){Text("Import TXT")}
                    }
                }else if(checking){
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp)
                        Text("Checking link…",style=MaterialTheme.typography.bodySmall)
                    }
                }else{
                    val m=metadata
                    if(m?.page==true&&!pageAllowed){
                        Card(Modifier.fillMaxWidth(),shape=shape,colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)){
                            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                Text("Download page detected",style=MaterialTheme.typography.titleSmall)
                                Text("Open the page to select the file.",style=MaterialTheme.typography.bodySmall)
                                Button(onClick={onOpenPage(target)},modifier=Modifier.fillMaxWidth()){Text("Open in Browser")}
                                TextButton(onClick={name="webpage.html";manualName=true}){Text("Save webpage instead")}
                            }
                        }
                    }else{
                        Surface(onClick={draftName=name;renameOpen=true},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),shape=shape,color=MaterialTheme.colorScheme.surfaceVariant){
                            Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                FileTypeIcon(name.ifBlank{"download"})
                                Column(Modifier.weight(1f)){
                                    Text(name.ifBlank{"Automatic filename"},style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Text(if(m!=null&&m.error.isBlank())listOfNotNull(if(m.size>=0)VisualRules.bytes(m.size) else null,m.mime.takeIf{it.isNotBlank()}).joinToString(" · ").ifBlank{"Unknown size"} else "Tap to rename",style=MaterialTheme.typography.bodySmall)
                                }
                                Icon(Icons.Default.Edit,"Rename file",modifier=Modifier.size(20.dp))
                            }
                        }
                        if(m?.error?.isNotBlank()==true)Row(verticalAlignment=Alignment.CenterVertically){
                            Text(m.error,modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                            TextButton(onClick={refresh++}){Text("Retry check")}
                        }
                    }
                }
                Surface(onClick={folderOpen=true},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),shape=shape,color=MaterialTheme.colorScheme.surfaceVariant){
                    Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        Icon(Icons.Default.Folder,"",tint=MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)){
                            Text("Save to",style=MaterialTheme.typography.titleSmall)
                            Text(if(destination.isBlank())"App storage" else runCatching{DocumentsContract.getTreeDocumentId(Uri.parse(destination))}.getOrDefault("Selected folder"),style=MaterialTheme.typography.bodySmall,maxLines=2)
                        }
                        Icon(Icons.Default.ChevronRight,"Change folder")
                    }
                }
                Surface(onClick={advanced=!advanced},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=shape,color=MaterialTheme.colorScheme.surfaceVariant){
                    Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        Icon(Icons.Default.Settings,null,tint=MaterialTheme.colorScheme.primary)
                        Text("Advanced options",Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                        Icon(if(advanced)Icons.Default.ExpandLess else Icons.Default.ExpandMore,if(advanced)"Collapse" else "Expand")
                    }
                }
                if(advanced){
                    PresetNumber026("Connections","connections",connections,defaults.connections,1,32){connections=it}
                    SettingChoice("Priority",listOf("Low","Normal","High")[priority],listOf("Low","Normal","High")){priority=listOf("Low","Normal","High").indexOf(it).coerceIn(0,2)}
                    Row(verticalAlignment=Alignment.CenterVertically){Text("Wi-Fi only",Modifier.weight(1f));Switch(wifi,{wifi=it})}
                    Row(verticalAlignment=Alignment.CenterVertically){Text("Charging only",Modifier.weight(1f));Switch(charging,{charging=it})}
                    PresetNumber026("Start delay","delay",delayText.toIntOrNull()?:0,0,0,10080){delayText=it.toString()}
                    PresetNumber026("Speed limit","default_task_limit",limit.toIntOrNull()?:0,0,0,100000){limit=it.toString()}
                    if(!batch)OutlinedTextField(hash,{hash=it},label={Text("Expected SHA-256 (optional)")},modifier=Modifier.fillMaxWidth(),isError=hash.isNotBlank()&&!hash.trim().matches(Regex("[a-fA-F0-9]{64}")))
                }
                if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
                if(urls.isNotBlank()&&!validLinks)Text("Enter valid HTTP(S) links.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                if(validLinks&&pageAllowed&&!valid)Text("Check filename or advanced options.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton(enabled=valid&&!checking,onClick={submit(true)},modifier=Modifier.weight(1.4f).heightIn(min=48.dp),shape=shape){Text("Later")}
                Button(enabled=valid&&!checking,onClick={submit(false)},modifier=Modifier.weight(2f).heightIn(min=48.dp),shape=shape){Icon(Icons.Default.Download,null,modifier=Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text(if(delayText.toLongOrNull()?.let{it>0}==true)"Schedule" else "Download")}
            }
        }
    }
    if(renameOpen)AlertDialog(onDismissRequest={renameOpen=false},title={Text("Filename")},text={OutlinedTextField(draftName,{draftName=it},singleLine=true,label={Text("Name and extension")},isError=!SheetRules.validName(draftName),supportingText={Text("Leave empty for automatic naming.")})},confirmButton={TextButton(enabled=SheetRules.validName(draftName),onClick={name=draftName;manualName=draftName.isNotBlank();renameOpen=false}){Text("Apply")}},dismissButton={TextButton(onClick={renameOpen=false}){Text("Cancel")}})
    if(folderOpen)AlertDialog(onDismissRequest={folderOpen=false},title={Text("Save to")},text={Column{
        TextButton(onClick={destination="";folderOpen=false}){Text("App storage")}
        TextButton(onClick={folderOpen=false;folderPicker.launch(null)}){Text("Choose folder")}
    }},confirmButton={TextButton(onClick={folderOpen=false}){Text("Close")}})
}
