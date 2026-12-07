package com.ddownloader.app
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.*
import java.net.URI

@Composable internal fun TorrentDetailsPanel(t:TorrentTask){
    var peers by remember(t.id){mutableStateOf(false)}
    var trackers by remember(t.id){mutableStateOf(false)}
    var tracker by remember(t.id){mutableStateOf("")}
    var status by remember(t.id){mutableStateOf("")}
    Row{TextButton(onClick={peers=!peers}){Text(if(peers)"Hide peers" else "Peer details")};TextButton(onClick={trackers=!trackers}){Text(if(trackers)"Hide trackers" else "Trackers")}}
    if(peers){
        Text("Connected peer snapshot (refreshes during transfer)")
        if(t.peerRows.isEmpty())Text("No peer statistics currently available")
        t.peerRows.forEach{Text(it,style=MaterialTheme.typography.bodySmall)}
    }
    if(trackers){
        Text("Trackers reported by the running session")
        t.trackerRows.forEach{Text(it,style=MaterialTheme.typography.bodySmall)}
        Text("Additional trackers")
        val editable=t.state in listOf("Paused","Failed","Select files")
        t.extraTrackers.forEach{url->Row{Text(url.substringBefore('?'),Modifier.weight(1f));TextButton(enabled=editable,onClick={TorrentStore.update(t.id){it.copy(extraTrackers=it.extraTrackers-url)}}){Text("Remove")}}}
        OutlinedTextField(tracker,{tracker=it},label={Text("Authorized tracker URL")},singleLine=true,enabled=editable,modifier=Modifier.fillMaxWidth())
        TextButton(enabled=editable,onClick={
            val raw=tracker.trim()
            val valid=runCatching{val u=URI(raw);u.scheme in listOf("https","http","udp")&&!u.host.isNullOrBlank()&&u.userInfo==null&&u.fragment==null&&raw.length<=2048}.getOrDefault(false)
            if(valid&&t.extraTrackers.size<20){TorrentStore.update(t.id){it.copy(extraTrackers=(it.extraTrackers+raw).distinct())};tracker="";status="Saved for next session"}else status="Invalid tracker or limit reached"
        }){Text("Add tracker")}
        Text("Tracker changes apply after restart. Original metadata trackers are preserved.",style=MaterialTheme.typography.bodySmall)
        if(status.isNotBlank())Text(status)
    }
}
@Composable internal fun FolderOperationsPanel(folder:DocumentFile,loading:Boolean,refresh:()->Unit){
    val scope=rememberCoroutineScope()
    var name by remember(folder.uri){mutableStateOf("")}
    var message by remember(folder.uri){mutableStateOf("")}
    var busy by remember(folder.uri){mutableStateOf(false)}
    var candidates by remember(folder.uri){mutableStateOf<List<DocumentFile>>(emptyList())}
    var confirm by remember(folder.uri){mutableStateOf(false)}
    fun run(action:()->String){busy=true;scope.launch{try{message=withContext(Dispatchers.IO){action()}}catch(e:CancellationException){throw e}catch(e:Exception){message=e.message?:"Operation failed"}finally{busy=false}}}
    OutlinedTextField(name,{name=it},label={Text("New subfolder name")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy&&!loading)
    TextButton(enabled=!busy&&!loading&&name.isNotBlank(),onClick={val n=name;run{val safe=LibraryRules.safeName(n);require(folder.canWrite()){"Folder is read-only"};require(folder.findFile(safe)==null){"Name already exists"};require(folder.createDirectory(safe)!=null){"Creation failed"};"Folder created. Use Refresh to update the list."}}){Text("Create subfolder")}
    TextButton(enabled=!busy&&!loading,onClick={busy=true;scope.launch{try{candidates=withContext(Dispatchers.IO){folder.listFiles().filter{it.isDirectory&&it.canWrite()&&it.listFiles().isEmpty()}.take(100)};confirm=true}catch(e:CancellationException){throw e}catch(e:Exception){message="Unable to scan folders"}finally{busy=false}}}){Text("Review empty subfolders")}
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Remove empty subfolders?")},text={Column{Text("Only the displayed immediate empty subfolders will be considered. Non-empty folders are preserved.");candidates.take(20).forEach{Text(it.name.orEmpty())};Text("Found "+candidates.size+" empty folders")}},confirmButton={TextButton(enabled=candidates.isNotEmpty(),onClick={confirm=false;val selected=candidates.take(20);run{val count=selected.count{it.isDirectory&&it.canWrite()&&it.listFiles().isEmpty()&&it.delete()};"Removed "+count+" empty folders. Use Refresh."}}){Text("Remove displayed folders")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
    TextButton(enabled=!busy&&!loading,onClick=refresh){Text("Refresh folder")}
    if(busy)LinearProgressIndicator()
    if(message.isNotBlank())Text(message)
}
