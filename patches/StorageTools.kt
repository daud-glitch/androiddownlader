package com.ddownloader.app
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.*
import java.io.File

@Composable internal fun AuthorizedFolderPanel(){
    val c=LocalContext.current;val scope=rememberCoroutineScope()
    var folder by remember{mutableStateOf<DocumentFile?>(null)}
    var parents by remember{mutableStateOf<List<DocumentFile>>(emptyList())}
    var entries by remember{mutableStateOf<List<DocumentFile>>(emptyList())}
    var error by remember{mutableStateOf("")}
    var hidden by remember{mutableStateOf(false)}
    var search by remember{mutableStateOf("")}
    var loading by remember{mutableStateOf(false)}
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){u->
        if(u!=null){parents=emptyList();folder=DocumentFile.fromTreeUri(c,u);error=""}
    }
    LaunchedEffect(folder){val f=folder;entries=emptyList();if(f!=null){loading=true;try{entries=withContext(Dispatchers.IO){f.listFiles().take(2000).sortedWith(compareByDescending<DocumentFile>{it.isDirectory}.thenBy{it.name.orEmpty().lowercase()})}}catch(e:CancellationException){throw e}catch(e:Exception){error="Unable to list folder"}finally{loading=false}}}
    TextButton(onClick={pick.launch(null)}){Text("Browse selected device folder")}
    folder?.let{f->
        Text(f.name?:"Selected folder",style=MaterialTheme.typography.titleMedium)
        Row{TextButton(enabled=parents.isNotEmpty(),onClick={folder=parents.last();parents=parents.dropLast(1)}){Text("Up")};TextButton(onClick={folder=null;parents=emptyList()}){Text("Close")}}
        OutlinedTextField(search,{search=it},label={Text("Search this folder")},singleLine=true)
        Row{Checkbox(hidden,{hidden=it});Text("Show hidden files",Modifier.padding(top=12.dp))}
        if(loading)LinearProgressIndicator()
        entries.filter{(hidden||!it.name.orEmpty().startsWith("."))&&it.name.orEmpty().contains(search,true)}.take(200).forEach{d->
            TextButton(onClick={
                if(d.isDirectory){parents=parents+f;folder=d}
                else runCatching{c.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(d.uri,d.type?:"application/octet-stream").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),"Open file"))}.onFailure{error="No compatible viewer"}
            }){Text((if(d.isDirectory)"Folder: " else "File: ")+d.name.orEmpty())}
        }
        Text("Displays up to 200 matching entries. Access is limited to the selected folder.",style=MaterialTheme.typography.bodySmall)
    }
    if(error.isNotBlank())Text(error)
}
@Composable internal fun StorageToolsPanel(){
    val c=LocalContext.current;val scope=rememberCoroutineScope()
    var report by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)};var confirm by remember{mutableStateOf(false)}
    TextButton(enabled=!busy,onClick={busy=true;scope.launch{try{
        report=withContext(Dispatchers.IO){
            val files=FileLibrary.list(c)
            val groups=files.groupBy{LibraryRules.category(it.name)}.map{(k,v)->k+": "+v.size+" files, "+(v.sumOf{it.length()}/1048576)+" MiB"}
            val duplicates=files.groupBy{it.length()}.values.filter{it.size>1}.flatMap{same->same.groupBy{f->f.inputStream().use{AdvancedRules.sha256(it)}}.values.filter{it.size>1}}
            (groups+listOf("Exact duplicate groups: "+duplicates.size)+duplicates.take(20).map{g->g.joinToString(" / "){it.name}}).joinToString("\n")
        }
    }catch(e:CancellationException){throw e}catch(e:Exception){report="Scan failed: "+e.message}finally{busy=false}}}){Text("Scan library size and duplicate files")}
    TextButton(enabled=!busy,onClick={confirm=true}){Text("Remove old temporary media files")}
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Clear old temporary media?")},text={Text("Only temporary media conversion files older than seven days are removed. Download checkpoints and library files are preserved.")},confirmButton={TextButton(onClick={confirm=false;busy=true;scope.launch{try{report=withContext(Dispatchers.IO){val cutoff=System.currentTimeMillis()-7L*86400000;val files=c.cacheDir.listFiles().orEmpty().filter{it.isFile&&(it.name.startsWith("media-")||it.name.startsWith("remux-"))&&it.lastModified()<cutoff};"Removed "+files.count{it.delete()}+" old temporary files"}}finally{busy=false}}}){Text("Clear")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
    if(busy)LinearProgressIndicator()
    if(report.isNotBlank())Text(report)
}
