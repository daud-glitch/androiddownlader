package com.ddownloader.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.File

internal object FileLibrary {
    val revision=MutableStateFlow(0)
    fun changed(){revision.update{it+1}}
    fun root(c: Context) = File(c.filesDir,"library").apply { mkdirs() }
    fun uri(c: Context, f: File): Uri = FileProvider.getUriForFile(c,"${c.packageName}.files",f)
    fun mime(name: String): String = MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: when(LibraryRules.category(name)){"Video"->"video/*";"Audio"->"audio/*";else->"application/octet-stream"}
    fun displayName(c:Context,u:Uri):String = c.contentResolver.query(u,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null} ?: "imported-file"
    @Synchronized fun copy(c:Context,name:String, input:()->java.io.InputStream):File {
        val root=root(c); val dest=File(root,LibraryRules.uniqueName(name){File(root,it).exists()}); val tmp=File.createTempFile(".import-",".partial",root)
        try { input().use { src -> tmp.outputStream().use { dst -> src.copyTo(dst) } }; check(tmp.renameTo(dest)){"Could not finalize file"}; changed(); return dest } finally {tmp.delete()}
    }
    fun list(c:Context):List<File> = root(c).listFiles()?.filter{it.isFile&&!it.name.startsWith(".")}?.toList() ?: emptyList()
}

internal data class FileEntry102(val file:File,val name:String,val source:String,val bytes:Long,val modified:Long){
    val key:String get()=file.path
    val managed:Boolean get()=source=="Library"
    val type:String get()=LibraryRules.category(name)
}
internal object FileViewRules102{
    val categories=listOf("All","Video","Audio","Images","Documents","Archives","Apps","Torrents","Other","Large")
    val sources=listOf("Everywhere","Library","Downloads","Torrents")
    fun matches(row:FileEntry102,query:String,category:String,source:String)=
        (source=="Everywhere"||row.source==source)&&LibraryRules021.matches(row.name,row.bytes,category,query.trim())
    fun order(rows:List<FileEntry102>,sort:String,reverse:Boolean):List<FileEntry102>{
        val ordered=when(sort){
            "Name"->rows.sortedWith(compareBy<FileEntry102>{it.name.lowercase()}.thenBy{it.key})
            "Size"->rows.sortedWith(compareByDescending<FileEntry102>{it.bytes}.thenBy{it.name.lowercase()})
            else->rows.sortedWith(compareByDescending<FileEntry102>{it.modified}.thenBy{it.name.lowercase()})
        }
        return if(reverse)ordered.reversed() else ordered
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun FileLibraryPanel(tasks:List<Transfer>,onTool:(String)->Unit={}){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    remember{TorrentStore.init(c);true}
    val torrents by TorrentStore.tasks.collectAsState()
    val revision by FileLibrary.revision.collectAsState()
    var entries by remember{mutableStateOf<List<FileEntry102>>(emptyList())}
    var available by remember{mutableStateOf(0L)}
    var loading by remember{mutableStateOf(true)}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var query by rememberSaveable{mutableStateOf("")}
    var category by rememberSaveable{mutableStateOf("All")}
    var source by rememberSaveable{mutableStateOf("Everywhere")}
    var sort by rememberSaveable{mutableStateOf("Newest")}
    var reverse by rememberSaveable{mutableStateOf(ExtraPrefs.bool(c,"file_descending",false))}
    var grid by rememberSaveable{mutableStateOf(ExtraPrefs.bool(c,"file_grid",false))}
    val thumbnails=remember{ExtraPrefs.bool(c,"library_thumbnails",true)}
    var selecting by rememberSaveable{mutableStateOf(false)}
    var selection by remember{mutableStateOf(setOf<String>())}
    var selectedExport by remember{mutableStateOf<FileEntry102?>(null)}
    var rename by remember{mutableStateOf<FileEntry102?>(null)}
    var newName by remember{mutableStateOf("")}
    var delete by remember{mutableStateOf<List<FileEntry102>>(emptyList())}
    var properties by remember{mutableStateOf<FileEntry102?>(null)}
    var openCopy by remember{mutableStateOf<FileEntry102?>(null)}
    var moveConfirm by remember{mutableStateOf(false)}
    var bulkMove by remember{mutableStateOf(false)}
    var bulkTargets by remember{mutableStateOf<List<FileEntry102>>(emptyList())}
    var menu by remember{mutableStateOf(false)}
    var filterMenu by remember{mutableStateOf(false)}
    var sortMenu by remember{mutableStateOf(false)}
    var selectionMenu by remember{mutableStateOf(false)}
    var pageLimit by remember(query,category,source,sort,reverse){mutableIntStateOf(40)}
    val completed=tasks.filter{it.state=="Completed"}.map{it.id to it.name}
    val finishedTorrents=torrents.filter{it.state=="Completed"}
    suspend fun refresh(){
        val result=withContext(Dispatchers.IO){
            val files=mutableListOf<FileEntry102>()
            FileLibrary.list(c).forEach{f->files+=FileEntry102(f,f.name,"Library",f.length(),f.lastModified())}
            completed.forEach{(id,name)->
                val f=File(Transfers.directory(id),"completed.bin")
                if(f.isFile)files+=FileEntry102(f,name,"Downloads",f.length(),f.lastModified())
            }
            finishedTorrents.forEach{t->
                val dir=File(TorrentStore.dir(t.id),"data")
                t.selected.orEmpty().forEach{idx->t.files.getOrNull(idx)?.let{name->
                    val f=File(dir,name)
                    if(f.isFile&&runCatching{f.canonicalPath.startsWith(dir.canonicalPath+File.separator)}.getOrDefault(false))
                        files+=FileEntry102(f,f.name,"Torrents",f.length(),f.lastModified())
                }}
            }
            files.distinctBy{it.key} to StatFs(FileLibrary.root(c).path).availableBytes
        }
        entries=result.first;available=result.second;selection=selection.intersect(entries.map{it.key}.toSet());loading=false
    }
    LaunchedEffect(completed,finishedTorrents,revision){try{refresh()}catch(e:CancellationException){throw e}catch(e:Exception){loading=false;message="Unable to refresh files"}}
    fun work(action:()->String,after:()->Unit={}){
        if(busy)return
        busy=true
        scope.launch{
            try{message=withContext(Dispatchers.IO){action()};refresh();after()}
            catch(e:CancellationException){throw e}catch(e:Exception){message=e.message?:"File operation failed"}
            finally{busy=false}
        }
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->
        if(uris.isNotEmpty())work(action={var count=0;uris.forEach{u->FileLibrary.copy(c,FileLibrary.displayName(c,u)){c.contentResolver.openInputStream(u)?:error("Cannot read selected file")};count++};"Imported $count file(s)"})
    }
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        val row=selectedExport
        if(uri!=null&&row!=null)work(action={require(row.file.isFile){"File no longer exists"};c.contentResolver.openOutputStream(uri,"w")?.use{out->row.file.inputStream().use{it.copyTo(out)}}?:error("Cannot write destination");"Exported ${row.name}"})
    }
    val bulkExport=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
        if(uri!=null){
            val rows=bulkTargets;val move=bulkMove
            work(action={
                val dir=androidx.documentfile.provider.DocumentFile.fromTreeUri(c,uri)?:error("Cannot access folder")
                require(dir.canWrite()){"Folder is read-only"}
                var count=0;val failures=mutableListOf<String>()
                for(row in rows){
                    var created:androidx.documentfile.provider.DocumentFile?=null;var verified=false
                    try{
                        require(row.managed&&row.file.isFile){"Library file unavailable"}
                        val name=LibraryRules.uniqueName(row.name){dir.findFile(it)!=null}
                        val dest=dir.createFile(FileLibrary.mime(row.name),name)?:error("Cannot create destination")
                        created=dest
                        c.contentResolver.openOutputStream(dest.uri,"w")?.use{out->row.file.inputStream().use{it.copyTo(out)}}?:error("Cannot write file")
                        val expected=row.file.inputStream().use{AdvancedRules.sha256(it)}
                        val actual=c.contentResolver.openInputStream(dest.uri)?.use{AdvancedRules.sha256(it)}?:error("Cannot verify destination")
                        require(expected==actual){"Copy verification failed"}
                        verified=true
                        if(move)check(row.file.delete()){"Copy verified; source could not be deleted"}
                        count++
                    }catch(e:Exception){if(!verified)created?.delete();failures+=row.name}
                }
                FileLibrary.changed()
                "${if(move)"Moved" else "Exported"} $count / ${rows.size} files"+if(failures.isEmpty())"" else " · Failed: "+failures.joinToString(", ")
            },after={selection=emptySet();selecting=false})
        }
    }
    val visible=remember(entries,query,category,source,sort,reverse){FileViewRules102.order(entries.filter{FileViewRules102.matches(it,query,category,source)},sort,reverse)}
    val selectedRows=entries.filter{it.managed&&it.key in selection}
    fun external(f:File,share:Boolean){
        runCatching{
            val u=FileLibrary.uri(c,f)
            val intent=if(share)Intent(Intent.ACTION_SEND).setType(FileLibrary.mime(f.name)).putExtra(Intent.EXTRA_STREAM,u) else Intent(Intent.ACTION_VIEW).setDataAndType(u,FileLibrary.mime(f.name))
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);intent.clipData=android.content.ClipData.newRawUri(f.name,u)
            c.startActivity(Intent.createChooser(intent,if(share)"Share file" else "Open file"))
        }.onFailure{message="No compatible app is available"}
    }
    fun play(f:File){
        if(ExtraPrefs.bool(c,"player_external",false)){external(f,false);return}
        runCatching{
            val queue=visible.filter{it.managed&&it.type in listOf("Audio","Video")}.map{it.file}.take(100).toMutableList()
            if(f !in queue){if(queue.size>=100)queue.removeAt(queue.lastIndex);queue.add(f)}
            c.startActivity(Intent(c,LibraryPlayerActivity::class.java).putParcelableArrayListExtra("uris",ArrayList(queue.map{FileLibrary.uri(c,it)})).putStringArrayListExtra("titles",ArrayList(queue.map{it.name})).putExtra("index",queue.indexOf(f)))
        }.onFailure{message="Unable to open player"}
    }
    fun open(f:File){if(LibraryRules.category(f.name) in listOf("Audio","Video"))play(f) else external(f,false)}
    fun copyToLibrary(row:FileEntry102,openAfter:Boolean){
        var copied:File?=null
        work(action={copied=FileLibrary.copy(c,row.name){row.file.inputStream()};"Saved ${copied?.name} to Files"},after={if(openAfter)copied?.let{open(it)}})
    }
    fun export(row:FileEntry102){selectedExport=row;exporter.launch(row.name)}
    fun toggle(row:FileEntry102){if(row.managed)selection=if(row.key in selection)selection-row.key else selection+row.key}
    fun clearSelection(){selection=emptySet();selecting=false}
    androidx.activity.compose.BackHandler(enabled=selecting){clearSelection()}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){
            Text("${entries.size} files",style=MaterialTheme.typography.titleMedium)
            Text(VisualRules.bytes(available)+" free",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalButton(enabled=!busy,onClick={importer.launch(arrayOf("*/*"))},contentPadding=PaddingValues(horizontal=12.dp)){
            Icon(Icons.Default.Add,null,Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text("Import")
        }
        Box{
            IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"File tools")}
            DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                DropdownMenuItem(text={Text("Refresh")},onClick={menu=false;scope.launch{runCatching{refresh()}}},leadingIcon={Icon(Icons.Default.Refresh,null)})
                DropdownMenuItem(text={Text(if(grid)"List view" else "Grid view")},onClick={menu=false;grid=!grid;ExtraPrefs.put(c,"file_grid",grid)},leadingIcon={Icon(if(grid)Icons.Default.ViewList else Icons.Default.GridView,null)})
                DropdownMenuItem(text={Text("Select library files")},enabled=!busy,onClick={menu=false;selecting=true},leadingIcon={Icon(Icons.Default.CheckBox,null)})
                HorizontalDivider()
                listOf("Browse device folder" to Icons.Default.FolderOpen,"Media conversion" to Icons.Default.Movie,"Offline media" to Icons.Default.Download).forEach{(label,icon)->
                    DropdownMenuItem(text={Text(label)},onClick={menu=false;onTool(label)},leadingIcon={Icon(icon,null)})
                }
                DropdownMenuItem(text={Text("Stop background audio")},onClick={menu=false;c.stopService(Intent(c,AudioService::class.java))},leadingIcon={Icon(Icons.Default.Stop,null)})
            }
        }
    }
    OutlinedTextField(query,{query=it},placeholder={Text("Search all files")},leadingIcon={Icon(Icons.Default.Search,null)},trailingIcon={if(query.isNotBlank())IconButton(onClick={query=""}){Icon(Icons.Default.Close,"Clear search")}},modifier=Modifier.fillMaxWidth(),singleLine=true,shape=RoundedCornerShape(20.dp))
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Box(Modifier.weight(1f)){
            OutlinedButton(onClick={filterMenu=true},modifier=Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=10.dp)){
                Icon(Icons.Default.FilterList,null,Modifier.size(18.dp));Spacer(Modifier.width(4.dp))
                Text(if(category=="All"&&source=="Everywhere")"All files" else if(source=="Everywhere")category else if(category=="All")source else "$source · $category",maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                Icon(Icons.Default.ArrowDropDown,null,Modifier.size(18.dp))
            }
            DropdownMenu(expanded=filterMenu,onDismissRequest={filterMenu=false}){
                Text("File type",Modifier.padding(horizontal=16.dp,vertical=8.dp),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                FileViewRules102.categories.forEach{v->DropdownMenuItem(text={Text(v)},onClick={category=v;filterMenu=false},trailingIcon={if(category==v)Icon(Icons.Default.Check,null)})}
                HorizontalDivider()
                Text("Location",Modifier.padding(horizontal=16.dp,vertical=8.dp),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                FileViewRules102.sources.forEach{v->DropdownMenuItem(text={Text(v)},onClick={source=v;filterMenu=false},trailingIcon={if(source==v)Icon(Icons.Default.Check,null)})}
                DropdownMenuItem(text={Text("Clear filters")},onClick={source="Everywhere";category="All";filterMenu=false})
            }
        }
        Box{
            OutlinedButton(onClick={sortMenu=true},contentPadding=PaddingValues(horizontal=10.dp)){
                Icon(Icons.Default.Sort,null,Modifier.size(18.dp));Spacer(Modifier.width(4.dp));Text(sort);Icon(Icons.Default.ArrowDropDown,null,Modifier.size(18.dp))
            }
            DropdownMenu(expanded=sortMenu,onDismissRequest={sortMenu=false}){
                listOf("Newest","Name","Size").forEach{v->DropdownMenuItem(text={Text(v)},onClick={sort=v;sortMenu=false},trailingIcon={if(sort==v)Icon(Icons.Default.Check,null)})}
                HorizontalDivider()
                DropdownMenuItem(text={Text("Reverse order")},onClick={reverse=!reverse;ExtraPrefs.put(c,"file_descending",reverse);sortMenu=false},trailingIcon={if(reverse)Icon(Icons.Default.Check,null)})
            }
        }
    }
    if(selecting){
        Surface(color=MaterialTheme.colorScheme.secondaryContainer,shape=RoundedCornerShape(14.dp)){
            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                Text("${selection.size} selected",Modifier.weight(1f).padding(start=8.dp),style=MaterialTheme.typography.titleSmall)
                TextButton(onClick={selection=visible.filter{it.managed}.map{it.key}.toSet()}){Text("All")}
                Box{
                    IconButton(onClick={selectionMenu=true},enabled=selectedRows.isNotEmpty()&&!busy){Icon(Icons.Default.MoreVert,"Selected file actions")}
                    DropdownMenu(expanded=selectionMenu,onDismissRequest={selectionMenu=false}){
                        DropdownMenuItem(text={Text("Share")},onClick={selectionMenu=false;runCatching{shareLibrary022(c,selectedRows.map{it.file})}.onFailure{message="Sharing failed"}})
                        DropdownMenuItem(text={Text("Copy to folder")},onClick={selectionMenu=false;bulkTargets=selectedRows;bulkMove=false;bulkExport.launch(null)})
                        DropdownMenuItem(text={Text("Move to folder")},onClick={selectionMenu=false;moveConfirm=true})
                        DropdownMenuItem(text={Text("Invert visible selection")},onClick={selectionMenu=false;selection=BulkRules022.invert(selection,visible.filter{it.managed}.map{it.key}.toSet())})
                        DropdownMenuItem(text={Text("Delete library copies",color=MaterialTheme.colorScheme.error)},onClick={selectionMenu=false;delete=selectedRows})
                    }
                }
                IconButton(onClick={clearSelection()}){Icon(Icons.Default.Close,"Exit selection")}
            }
        }
    }
    if(busy||loading)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(message.isNotBlank())Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(12.dp)){
        Row(Modifier.fillMaxWidth().padding(start=12.dp),verticalAlignment=Alignment.CenterVertically){Text(message,Modifier.weight(1f).padding(vertical=8.dp),style=MaterialTheme.typography.bodySmall);IconButton(onClick={message=""}){Icon(Icons.Default.Close,"Dismiss")}}
    }
    if(!loading&&visible.isEmpty()){
        Column(Modifier.fillMaxWidth().padding(vertical=36.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
            Icon(Icons.Default.FolderOpen,null,Modifier.size(44.dp),tint=MaterialTheme.colorScheme.primary)
            Text(if(entries.isEmpty())"No files yet" else "No matching files",style=MaterialTheme.typography.titleMedium)
            Text(if(entries.isEmpty())"Completed downloads and files received from your PC appear here." else "Try another search or clear the filters.",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(entries.isEmpty())TextButton(onClick={importer.launch(arrayOf("*/*"))}){Text("Import a file")}
            else TextButton(onClick={query="";category="All";source="Everywhere"}){Text("Clear search and filters")}
        }
    }
    val rowContent:@Composable (FileEntry102,Modifier)->Unit={row,modifier->
        var expanded by remember(row.key){mutableStateOf(false)}
        val activate={if(selecting){toggle(row)}else if(row.managed)open(row.file) else openCopy=row}
        val fileIcon:@Composable ()->Unit={
            if(selecting&&row.managed)Checkbox(row.key in selection,{toggle(row)})
            else if(row.managed)LibraryThumbnail021(row.file,thumbnails)
            else FileTypeIcon(row.name)
        }
        val info:@Composable ()->Unit={
            Text(row.name,style=MaterialTheme.typography.bodyMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text(VisualRules.bytes(row.bytes)+" · "+row.source,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        val actions:@Composable ()->Unit={
                if(!selecting)Box{
                    IconButton(enabled=!busy,onClick={expanded=true}){Icon(Icons.Default.MoreVert,"Actions for "+row.name)}
                    DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
                        DropdownMenuItem(text={Text(if(row.managed)"Open" else "Open library copy…")},onClick={expanded=false;activate()})
                        if(!row.managed)DropdownMenuItem(text={Text("Copy to library")},onClick={expanded=false;copyToLibrary(row,false)})
                        if(row.managed){
                            if(row.type=="Audio")DropdownMenuItem(text={Text("Play in background")},onClick={expanded=false;c.startService(Intent(c,AudioService::class.java).setAction("com.ddownloader.PLAY_AUDIO").setData(FileLibrary.uri(c,row.file)).putExtra("title",row.name))})
                            DropdownMenuItem(text={Text("Share")},onClick={expanded=false;external(row.file,true)})
                            DropdownMenuItem(text={Text("Rename")},onClick={expanded=false;rename=row;newName=row.name})
                            DropdownMenuItem(text={Text("Duplicate")},onClick={expanded=false;copyToLibrary(row,false)})
                        }
                        DropdownMenuItem(text={Text("Export / save as")},onClick={expanded=false;export(row)})
                        DropdownMenuItem(text={Text("Properties & checksum")},onClick={expanded=false;properties=row})
                        if(row.managed)DropdownMenuItem(text={Text("Delete",color=MaterialTheme.colorScheme.error)},onClick={expanded=false;delete=listOf(row)})
                    }
                }
        }
        Surface(onClick=activate,enabled=!busy&&(!selecting||row.managed),modifier=modifier,shape=RoundedCornerShape(14.dp),color=MaterialTheme.colorScheme.surface){
            BoxWithConstraints(Modifier.padding(horizontal=10.dp,vertical=8.dp)){
                if(maxWidth<230.dp&&!selecting){
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){fileIcon();Spacer(Modifier.weight(1f));actions()}
                        info()
                    }
                }else Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    fileIcon();Column(Modifier.weight(1f)){info()};actions()
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val showGrid=grid&&maxWidth>=320.dp&&!selecting&&androidx.compose.ui.platform.LocalDensity.current.fontScale<=1.25f
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
            if(showGrid)visible.take(pageLimit).chunked(2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                pair.forEach{row->key(row.key){rowContent(row,Modifier.weight(1f))}}
                if(pair.size==1)Spacer(Modifier.weight(1f))
            }}
            else visible.take(pageLimit).forEach{row->key(row.key){rowContent(row,Modifier.fillMaxWidth())}}
        }
    }
    if(visible.size>pageLimit)OutlinedButton(onClick={pageLimit+=40},modifier=Modifier.fillMaxWidth()){Text("Show more (${minOf(pageLimit,visible.size)} of ${visible.size})")}
    openCopy?.let{row->
        AlertDialog(onDismissRequest={openCopy=null},title={Text("Open ${row.name}?")},text={Text("Create a library copy so the file can open in a player or viewer. The original download stays unchanged.")},confirmButton={TextButton(onClick={openCopy=null;copyToLibrary(row,true)}){Text("Copy and open")}},dismissButton={TextButton(onClick={openCopy=null}){Text("Cancel")}})
    }
    rename?.let{row->
        AlertDialog(onDismissRequest={rename=null},title={Text("Rename file")},text={OutlinedTextField(newName,{newName=it},singleLine=true)},confirmButton={TextButton(onClick={rename=null;work(action={val dest=File(FileLibrary.root(c),LibraryRules.safeName(newName));require(!dest.exists()||dest==row.file){"Filename already exists"};check(row.file==dest||row.file.renameTo(dest)){"Rename failed"};FileLibrary.changed();"Renamed"})}){Text("Save")}},dismissButton={TextButton(onClick={rename=null}){Text("Cancel")}})
    }
    if(delete.isNotEmpty())AlertDialog(onDismissRequest={delete=emptyList()},title={Text("Delete ${delete.size} library file(s)?")},text={Text("Only selected library copies will be deleted. Original downloads are preserved.")},confirmButton={TextButton(onClick={val targets=delete;delete=emptyList();work(action={val n=targets.count{it.managed&&it.file.delete()};FileLibrary.changed();"Deleted $n of ${targets.size} files"},after={clearSelection()})}){Text("Delete")}},dismissButton={TextButton(onClick={delete=emptyList()}){Text("Cancel")}})
    if(moveConfirm)AlertDialog(onDismissRequest={moveConfirm=false},title={Text("Move selected files?")},text={Text("Copies will be verified before source library files are removed. Original downloads are preserved.")},confirmButton={TextButton(onClick={moveConfirm=false;bulkTargets=selectedRows;bulkMove=true;bulkExport.launch(null)}){Text("Choose folder")}},dismissButton={TextButton(onClick={moveConfirm=false}){Text("Cancel")}})
    properties?.let{row->
        if(row.managed)LibraryProperties021(row.file){properties=null}
        else{
            var hash by remember(row.key){mutableStateOf("")}
            var hashing by remember(row.key){mutableStateOf(false)}
            AlertDialog(onDismissRequest={properties=null},title={Text("File properties")},text={
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(row.name,style=MaterialTheme.typography.titleMedium)
                    Text(row.source+" · "+VisualRules.bytes(row.bytes))
                    Text("Type: "+row.type)
                    TextButton(enabled=!hashing,onClick={hashing=true;scope.launch{try{hash=withContext(Dispatchers.IO){row.file.inputStream().use{AdvancedRules.sha256(it)}}}catch(e:CancellationException){throw e}catch(e:Exception){hash="Checksum unavailable"}finally{hashing=false}}}){Text("Calculate SHA-256")}
                    if(hashing)LinearProgressIndicator()
                    if(hash.isNotBlank())Text(hash,style=MaterialTheme.typography.bodySmall)
                }
            },confirmButton={TextButton(onClick={properties=null}){Text("Close")}})
        }
    }
}
