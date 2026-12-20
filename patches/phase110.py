"""Android 1.1 development candidate. Applied after the published 1.0.1 patches."""
from pathlib import Path
import shutil
root=next(Path("source").rglob("MainActivity.kt")).parent
app=next(Path("source").rglob("app/build.gradle.kts")).parent
def change(path,old,new):
    p=root/path; s=p.read_text()
    assert s.count(old)==1, (path,old[:100],s.count(old))
    p.write_text(s.replace(old,new,1))

shutil.copyfile("patches/SmartDownload102.kt",root/"SmartDownload102.kt")
# Incoming share target. Do not accept arbitrary streams or start transfers automatically.
manifest=app/"src/main/AndroidManifest.xml"
s=manifest.read_text()
old='android:name=".MainActivity" android:exported="true"'
assert s.count(old)==1
s=s.replace(old,old+' android:launchMode="singleTop"')
old='<intent-filter><action android:name="android.intent.action.MAIN" /><category android:name="android.intent.category.LAUNCHER" /></intent-filter>'
assert s.count(old)==1
s=s.replace(old,old+'''
            <intent-filter>
                <action android:name="android.intent.action.SEND"/>
                <category android:name="android.intent.category.DEFAULT"/>
                <data android:mimeType="text/plain"/>
            </intent-filter>''')
manifest.write_text(s)
# FileProvider grants only the specific completed artifact URI on Open/Share.
paths=app/"src/main/res/xml/library_paths.xml"
s=paths.read_text()
assert '</paths>' in s
if 'path="transfers/"' not in s:s=s.replace('</paths>','<files-path name="completed_transfers" path="transfers/"/></paths>')
paths.write_text(s)

# Share and notification handoff. Preserve a draft while the user enters/leaves Remote Connect.
p="MainActivity.kt"
change(p,'WidgetLaunch024.consume(intent)}','WidgetLaunch024.consume(intent);Entry102.consume(intent)}')
change(p,'        WidgetLaunch024.consume(intent)\n','        WidgetLaunch024.consume(intent)\n        if(savedInstanceState==null)Entry102.consume(intent)\n')
change(p,'    var remoteOpen by rememberSaveable{mutableStateOf(false)}','''    var remoteOpen by rememberSaveable{mutableStateOf(false)}
    var remoteDraft by rememberSaveable{mutableStateOf("")}
    var focusedId by rememberSaveable{mutableStateOf("")}''')
change(p,'    var searching by rememberSaveable { mutableStateOf(false) }','''    var searching by rememberSaveable { mutableStateOf(false) }
    val incoming by Entry102.shared.collectAsState()
    LaunchedEffect(incoming){
        incoming?.let { value ->
            Entry102.shared.value=null
            if(value.isBlank())notice="No valid HTTP(S) link was found in the shared text."
            else{
                remoteOpen=false;page=Page.Downloads;fileType="Everything";downloadTab=0
                searching=false;query="";urls=value
                addMode=if(value.contains('\\n'))"Shared batch" else "Shared link"
            }
        }
    }
    val requestedTask by Entry102.focus.collectAsState()
    LaunchedEffect(requestedTask){
        requestedTask?.let { id ->
            Entry102.focus.value=null
            remoteOpen=false;addMode=null;page=Page.Downloads;fileType="Everything";downloadTab=0
            searching=false;query="";focusedId=id
        }
    }''')
change(p,'if(remoteOpen){RemoteConnect031{remoteOpen=false}}','if(remoteOpen){RemoteConnect031(initialLink=remoteDraft,onClose={remoteOpen=false;remoteDraft=""})}')
change(p,'                        ClassicGroup("Filter downloads"){','                        if(nav.drawerFilters)ClassicGroup("Filter downloads"){')
change(p,'                            PremiumDrawerRow("Batch download",','                            if(nav.drawerBatch)PremiumDrawerRow("Batch download",')
# Torrents remain accessible in queue filters if drawer categories are hidden.
change(p,'DownloadsScreen(tasks.filter{ClassicRules.matches(it.name,fileType)},settings.wifi,downloadTab,query,Modifier.widthIn(max=900.dp).fillMaxSize()){downloadTab=it}',
'''DownloadsScreen(tasks.filter{ClassicRules.matches(it.name,fileType)},settings.wifi,downloadTab,query,fileType,
                    onClearType={fileType="Everything"},focusedId=focusedId,onFocusConsumed={focusedId=""},
                    modifier=Modifier.widthIn(max=900.dp).fillMaxSize()){downloadTab=it}''')
change(p,'Page.Files -> { FileLibraryPanel(tasks); Text("Export original downloads", style = MaterialTheme.typography.titleMedium); CompletedFiles(tasks); MediaPanel(); OfflineMediaPanel(offlineUrl) }',
'''Page.Files -> { if(offlineUrl.isNotBlank()){OfflineMediaPanel(offlineUrl);TextButton(onClick={offlineUrl=""}){Text("Close stream tools")}}
                        DownloadedFiles102(tasks,{FileLibraryPanel(tasks)},{MediaPanel();OfflineMediaPanel("")}) }''')
change(p,'mode, urls, settings, onDismiss={addMode=null}, onSubmit=',
'''mode, urls, settings, onDismiss={addMode=null}, onSendPc={link->remoteDraft=link;addMode=null;remoteOpen=true}, onSubmit=''')
change(p,'''                val errors=mutableListOf<String>()
                entries.forEach { u ->
                    runCatching { Transfers.add(u,options,System.currentTimeMillis()+delay*60000,charging,limit,hash,name,paused,priority,destination) }.onFailure { errors.add(it.message ?: "Invalid download") }
                }
                addMode=null; downloadTab=0; page=Page.Downloads
                if(errors.isNotEmpty()) notice=errors.joinToString("\\n")''',
'''                addMode=null; downloadTab=0; fileType="Everything";query="";searching=false;page=Page.Downloads
                scope.launch {
                    try{
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
                            Transfers.addBatch(entries,options,System.currentTimeMillis()+delay*60000,charging,limit,hash,name,paused,priority,destination)
                        }
                    }catch(e:kotlinx.coroutines.CancellationException){throw e}
                    catch(e:Exception){notice=e.message ?: "Unable to add downloads"}
                }''')
change(p,'Text("DDownloader 0.9.8");Text("by Muhammad Daud")','Text("DDownloader "+c.packageManager.getPackageInfo(c.packageName,0).versionName);Text("by Muhammad Daud")')
# Restore basic/advanced mode and keep search spanning all categories.
change(p,'    if(section.isBlank()){\n        OutlinedTextField(search,','''    val basicMode=remember(uxRevision){!SettingsUX027.advanced(c)}
    if(section.isBlank()){
        SettingsMode027(!basicMode){SettingsUX027.setAdvanced(c,it);section=""}
        OutlinedTextField(search,''')
change(p,'}.filter{settingsMatch(search,it.first,it.second,it.third,ProfileRules027.synonyms(it.first))}',
'''} .filter{ProfileRules027.visible(it.first,!basicMode,search)&&settingsMatch(search,it.first,it.second,it.third,ProfileRules027.synonyms(it.first))}''')
# Compact list replacement: one queue filter control with three common states; remaining
# states including torrents and scheduler are kept and reachable from More.
f=root/p;s=f.read_text();i=s.index('@Composable private fun DownloadsScreen(');j=s.index('@Composable private fun SettingsScreen(',i)
s=s[:i]+'''@Composable private fun DownloadsScreen(tasks: List<Transfer>,wifiOnly:Boolean,selected:Int,query:String,fileType:String,onClearType:()->Unit,
    focusedId:String,onFocusConsumed:()->Unit,modifier:Modifier=Modifier,onSelect:(Int)->Unit) {
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var order by rememberSaveable{mutableStateOf("Default")}
    var sorting by remember{mutableStateOf(false)}
    var filters by remember{mutableStateOf(false)}
    var selection by remember(selected,query,fileType){mutableStateOf(emptySet<String>())}
    var selecting by remember{mutableStateOf(false)}
    var actionError by remember{mutableStateOf("")}
    var detailId by rememberSaveable{mutableStateOf("")}
    var confirmAll by remember{mutableStateOf(false)}
    var conditions by remember{mutableStateOf(QueueConditions102())}
    val active=tasks.filter{it.state=="Active"}
    // Snapshot once for the visible queue instead of probing the device for every row.
    LaunchedEffect(active.size){
        while(true){
            conditions=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
                QueueConditions102.read(c,Transfers.tasks.value.count{it.state=="Active"}>=AdvancedPrefs.concurrent(c))
            }
            kotlinx.coroutines.delay(if(active.isNotEmpty())1000L else 2000L)
        }
    }
    val states=listOf("All","Active","Paused","Queued","Completed","Failed","Torrents","Scheduler")
    val matches=tasks.filter{t->(selected==0||selected==7&&t.state=="Queued"&&t.notBefore>conditions.now||selected in 1..5&&t.state==states[selected])&&t.name.contains(query,true)}
    val filtered=when(order){"Name"->matches.sortedBy{it.name.lowercase()};"Size"->matches.sortedByDescending{it.total};"Progress"->matches.sortedByDescending{VisualRules.fraction(it.bytes,it.total)};else->matches}
    val listState=androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(focusedId){
        if(focusedId.isNotBlank()){
            val index=filtered.indexOfFirst{it.id==focusedId}
            if(index>=0){listState.scrollToItem(index);detailId=focusedId}
            else actionError="That download is no longer in the queue."
            onFocusConsumed()
        }
    }
    androidx.activity.compose.BackHandler(enabled=selection.isNotEmpty()||selecting){selection=emptySet();selecting=false}
    Column(modifier){
        Surface(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp),shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.secondaryContainer){
            Row(Modifier.padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(Icons.Default.Speed,null,tint=MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)){
                    Text(VisualRules.bytes(active.sumOf{it.speed.coerceAtLeast(0)})+"/s",style=MaterialTheme.typography.titleMedium)
                    Text(active.size.toString()+" active · "+(if(!conditions.online)"Offline" else if(conditions.wifi)"Wi-Fi" else if(conditions.metered)"Metered network" else "Network connected"),style=MaterialTheme.typography.labelSmall)
                }
                if(active.isNotEmpty())IconButton(onClick={confirmAll=true}){Icon(Icons.Default.Pause,"Pause active downloads")}
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
            listOf(0,1,4).forEach { index ->
                FilterChip(selected=selected==index,onClick={onSelect(index)},label={
                    Text(states[index]+" "+(if(index==0)tasks.size else tasks.count{it.state==states[index]}),maxLines=1)
                },modifier=Modifier.weight(1f).padding(horizontal=2.dp))
            }
            Box {
                IconButton(onClick={filters=true}){Icon(Icons.Default.FilterList,"More queue filters")}
                DropdownMenu(expanded=filters,onDismissRequest={filters=false}){
                    listOf(2,3,5,6,7).forEach { index ->
                        DropdownMenuItem(text={Text(states[index]+(if(index in 2..5)" ("+tasks.count{it.state==states[index]}+")" else ""))},
                            trailingIcon={if(index==selected)Icon(Icons.Default.Check,null)},onClick={onSelect(index);filters=false})
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
            Box{IconButton(onClick={sorting=true}){Icon(Icons.Default.Sort,"Sort downloads")};DropdownMenu(expanded=sorting,onDismissRequest={sorting=false}){listOf("Default","Name","Size","Progress").forEach{v->DropdownMenuItem(text={Text(v)},onClick={order=v;sorting=false})}}}
            Column(Modifier.weight(1f)){
                Text(states[selected.coerceIn(0,7)],style=MaterialTheme.typography.labelLarge)
                if(fileType!="Everything")Text(fileType,style=MaterialTheme.typography.labelSmall)
            }
            if(fileType!="Everything")IconButton(onClick=onClearType){Icon(Icons.Default.Clear,"Clear file type filter")}
            if(selected!=6)TextButton(onClick={selecting=!selecting;if(!selecting)selection=emptySet()}){Text(if(selecting)"Done" else "Select")}
        }
        if(actionError.isNotBlank())Feedback028("Download action",actionError)
        if(selected!=6&&(selecting||selection.isNotEmpty()))BulkTransferBar022(tasks,filtered,selection,{selection=it})
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=listState,contentPadding=PaddingValues(bottom=88.dp)){
            if(selected==6)item{TorrentPanel(wifiOnly)}
            else if(filtered.isEmpty())item{EmptyModule(Icons.Default.Download,"No matching downloads","Add a link or change your filters.")}
            else items(filtered,key={it.id}){t->
                Row(verticalAlignment=Alignment.CenterVertically){
                    if(selecting)Checkbox(t.id in selection,{selection=if(t.id in selection)selection-t.id else selection+t.id})
                    Box(Modifier.weight(1f)){ClassicRow(t,t.id in selection,{selection=if(t.id in selection)selection-t.id else selection+t.id},
                        conditions,openDetails={detailId=t.id},onError={actionError=it})}
                }
            }
        }
    }
    if(confirmAll)AlertDialog(onDismissRequest={confirmAll=false},title={Text("Pause active downloads?")},text={Text("Only the currently visible active downloads will be paused.")},
        confirmButton={TextButton(onClick={confirmAll=false;val ids=active.map{it.id};scope.launch{kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){ids.forEach{Transfers.start(c,"pause",it)}}}}){Text("Pause")}},
        dismissButton={TextButton(onClick={confirmAll=false}){Text("Cancel")}})
    tasks.firstOrNull{it.id==detailId}?.let{t->
        AlertDialog(onDismissRequest={detailId=""},title={Text("Download details")},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState())){
            TransferCard(t)
        }},confirmButton={TextButton(onClick={detailId=""}){Text("Close")}})
    }
}
'''+s[j:]
f.write_text(s)
# Link recovery in detailed card uses the same verified repair action.
change(p,'if(t.state=="Failed") ReplaceFailedLink(t)','''if(t.state=="Failed"){
            var repair by remember(t.id){mutableStateOf(false)}
            TextButton(onClick={repair=true}){Text("Repair link")}
            if(repair)SmartRepair102(t){repair=false}
        }''')
# Classic row adds immediately usable actions without expanding a second full card.
f=root/"Classic030.kt";s=f.read_text()
i=s.index('@Composable internal fun ClassicRow(');s=s[:i]+'''@Composable internal fun ClassicRow(t:Transfer,selected:Boolean,select:()->Unit,conditions:QueueConditions102,
    openDetails:()->Unit,onError:(String)->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var wait by remember(t.id){mutableStateOf(false)}
    var repair by remember(t.id){mutableStateOf(false)}
    var menu by remember(t.id){mutableStateOf(false)}
    val fraction=if(t.state=="Completed")1f else VisualRules.fraction(t.bytes,t.total).coerceIn(0f,1f)
    val status=QueueReason102(t,conditions)
    fun control(action:String){
        scope.launch{
            try{kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){Transfers.start(c,action,t.id)}}
            catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(e:Exception){onError(e.message?:"Download action failed")}
        }
    }
    Surface(color=if(selected)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface){
        GestureRegion022(true,select,{right->if(right&&t.state=="Active")control("pause") else if(right&&t.state=="Paused")control("resume")else openDetails()}){
            Row(Modifier.fillMaxWidth().padding(start=12.dp,end=2.dp,top=10.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Icon(classicIcon(ClassicRules.type(t.name)),null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(26.dp))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                    Text(t.name,style=MaterialTheme.typography.bodyLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(status,style=MaterialTheme.typography.labelMedium,color=Contrast028(StatusColor019(t.state),if(selected)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface))
                    if(t.total>0){
                        Text(VisualRules.bytes(t.bytes)+" / "+VisualRules.bytes(t.total)+" · "+(fraction*100).toInt()+"%",style=MaterialTheme.typography.bodySmall)
                        if(t.state in listOf("Active","Paused","Failed","Queued")&&t.bytes>0)LinearProgressIndicator(progress={fraction},modifier=Modifier.fillMaxWidth().height(3.dp))
                    }
                    if(t.state=="Active"){
                        if(t.total<=0)LinearProgressIndicator(modifier=Modifier.fillMaxWidth().height(3.dp))
                        Text(VisualRules.bytes(t.speed)+"/s"+(DashboardRules.eta(t.total,t.bytes,t.speed)?.let{" · "+DashboardRules.duration(it)+" left"}?:""),style=MaterialTheme.typography.labelSmall)
                    }
                }
                when(t.state){
                    "Active"->IconButton(onClick={control("pause")}){Icon(Icons.Default.Pause,"Pause "+t.name)}
                    "Paused","Cancelled"->IconButton(onClick={control("resume")}){Icon(Icons.Default.PlayArrow,"Resume "+t.name)}
                    "Queued"->IconButton(onClick={wait=true}){Icon(Icons.Default.Info,"Why is "+t.name+" waiting?")}
                    "Failed"->IconButton(onClick={repair=true}){Icon(Icons.Default.Build,"Repair "+t.name,tint=MaterialTheme.colorScheme.error)}
                    "Completed"->IconButton(onClick={runCatching{openCompleted102(c,t)}.onFailure{onError(it.message?:"Unable to open file")}}){Icon(Icons.Default.OpenInNew,"Open "+t.name)}
                }
                Box{
                    IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"File actions")}
                    DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                        DropdownMenuItem(text={Text("Details")},onClick={menu=false;openDetails()})
                        DropdownMenuItem(text={Text(if(selected)"Deselect" else "Select")},onClick={menu=false;select()})
                        if(t.state=="Failed")DropdownMenuItem(text={Text("Retry original link")},onClick={menu=false;control("resume")})
                        if(t.state=="Queued")DropdownMenuItem(text={Text("Pause")},onClick={menu=false;control("pause")})
                    }
                }
            }
        }
    }
    HorizontalDivider()
    if(wait)WaitDetails102(t,conditions){wait=false}
    if(repair)SmartRepair102(t){repair=false}
}
'''
# Explicit imports needed by the new row.
s=s.replace('import androidx.compose.foundation.layout.*','import androidx.compose.foundation.layout.*\nimport kotlinx.coroutines.launch')
f.write_text(s)
# Use safe FileProvider display names for the existing open/share actions too.
f=root/"PremiumCardActions.kt";s=f.read_text();i=s.index('    fun launch(share:Boolean){');j=s.index('    Row(Modifier.fillMaxWidth()',i)
s=s[:i]+'''    fun launch(share:Boolean){
        runCatching{openCompleted102(c,t,share)}.onFailure{message=it.message?:"No compatible app found"}
    }
'''+s[j:];f.write_text(s)
# Deep-link progress and completion alerts.
for path in ("DurableQueue.kt","PlayerScheduleAlerts.kt"):
    change(path,'val open=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)','val open=Entry102.pending(c,t.id)')
change("DurableQueue.kt", 'setContentText("Scheduled download • ${t.bytes/1024} KiB")','setContentText(VisualRules.bytes(t.bytes)+" downloaded")')
change("TransferActions.kt",'setContentText("Download paused").setAutoCancel(true)','setContentText("Download paused").setContentIntent(Entry102.pending(c,t.id)).setAutoCancel(true)')
# The same eligibility function now powers both the queue status and the worker.
f=root/"HttpEngine.kt";s=f.read_text();i=s.index('    internal fun transferEligible(');j=s.index('\ninternal class HttpEngine',i)
s=s[:i]+'''internal fun transferEligible(context:Context,t:Transfer):Boolean =
    QueueConditions102.read(context,false).reason(t)==null
'''+s[j:];f.write_text(s)
# Recover from transient IO failures using bounded WorkManager retries. SSL, hash,
# authentication and permanent HTTP failures remain visible for manual repair.
change("DurableQueue.kt",'(e is IllegalStateException && runAttemptCount<5)','((e is IllegalStateException || e is java.net.SocketTimeoutException || e is java.net.SocketException || e is java.net.UnknownHostException || e is java.io.EOFException) && e !is javax.net.ssl.SSLException && runAttemptCount<5)')
# Send the selected single link via existing pinned, authenticated LAN UI. Explicit send always required.
change("RemoteConnect031.kt",'@Composable fun RemoteConnect031(onClose:()->Unit){','@Composable fun RemoteConnect031(initialLink:String="",onClose:()->Unit){')
change("RemoteConnect031.kt",'var link by remember{mutableStateOf("")}','var link by androidx.compose.runtime.saveable.rememberSaveable(initialLink){mutableStateOf(initialLink)}')
change("RemoteConnect031.kt",'Text("Add a link to your PC\'s download queue.",','Text("Review the link and send it to your paired PC. If offline, keep the link here and retry when connected.",')
change("RemoteConnect031.kt",'Button(enabled=!busy&&link.isNotBlank(),onClick={val url=link.trim();run{val u=URL(url);require(u.protocol=="https"||u.protocol=="http");','Button(enabled=!busy&&SheetRules.validUrl(link.trim()),onClick={val url=link.trim();run{require(SheetRules.validUrl(url));')
# Library empty state truthfully describes imported copies.
change("Library021.kt",'Text("No files yet",style=MaterialTheme.typography.titleMedium)','Text("No imported files yet",style=MaterialTheme.typography.titleMedium)')
change("Library021.kt",'Text("Completed downloads appear here. Finish a transfer on the Queue tab, then open Files again.",','Text("Find completed HTTP transfers in Downloads. Import copies here to rename, organize or play them.",')
# Validate and persist the whole batch once, before enqueuing any work. On failure
# the original in-memory snapshot is restored and no partial batch is submitted.
f=root/"Transfers.kt";s=f.read_text();i=s.index("    @Synchronized fun add(");j=s.index("    @Synchronized fun replaceUrl",i)
s=s[:i]+'''    @Synchronized fun add(raw:String, settings:Settings, notBefore:Long=0, charging:Boolean=false, limit:Int=0, expectedHash:String="", customName:String="", startPaused:Boolean=false, priority:Int=1, destinationOverride:String?=null) {
        addBatch(listOf(raw),settings,notBefore,charging,limit,expectedHash,customName,startPaused,priority,destinationOverride)
    }
    @Synchronized fun addBatch(rawLinks:List<String>, settings:Settings, notBefore:Long=0, charging:Boolean=false, limit:Int=0, expectedHash:String="", customName:String="", startPaused:Boolean=false, priority:Int=1, destinationOverride:String?=null) {
        require(rawLinks.isNotEmpty()&&rawLinks.size<=100){"Choose between 1 and 100 links"}
        require(AdvancedRules.validHash(expectedHash));require(limit in 0..100000)
        val before=mutable.value
        val names=before.filter{it.state!="Cancelled"}.map{it.name.lowercase(java.util.Locale.ROOT)}.toMutableSet()
        val added=rawLinks.map{raw->
            require(SheetRules.validUrl(raw.trim())){"Use valid HTTP(S) links without embedded credentials"}
            val u=URL(raw.trim())
            val name=u.path.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"),"_").take(120).let { if(it.isBlank() || it=="." || it=="..") "download" else it }
            val chosen=customName.trim().ifBlank { name }
            require(SheetRules.validName(chosen)){"Invalid filename"}
            val proposed=if(u.path.endsWith(".m3u8",true)) chosen.substringBeforeLast('.')+".ts" else chosen
            val finalName=LibraryRules.uniqueName(proposed){n->n.lowercase(java.util.Locale.ROOT) in names}
            names.add(finalName.lowercase(java.util.Locale.ROOT))
            Transfer(UUID.randomUUID().toString(),u.toString(),finalName,state=if(startPaused)"Paused" else "Queued",
                connections=settings.connections.coerceIn(1,32),wifi=settings.wifi,notBefore=notBefore,charging=charging,limit=limit,
                expectedHash=expectedHash.lowercase(),priority=priority.coerceIn(0,2),destination=destinationOverride?:DestinationPrefs.get(appContext))
        }
        mutable.value=before+added
        try{save()}catch(e:Exception){mutable.value=before;throw e}
        DurableQueue.enqueueAll(appContext)
    }
    @Synchronized fun allowMobile(id:String){
        val t=mutable.value.firstOrNull{it.id==id}?:error("Unknown download")
        require(t.state=="Queued"&&t.wifi){"This download is no longer waiting for Wi-Fi."}
        val conditions=QueueConditions102.read(appContext,false)
        require(conditions.online&&conditions.metered&&!conditions.wifi&&conditions.budget&&!conditions.unmetered){"Network conditions changed. Check the global data settings."}
        update(id){it.copy(wifi=false,error="")}
        DurableQueue.enqueueAll(appContext,id)
    }
'''+s[j:]
f.write_text(s)
# Sheet quick options, validation and explicit review of shared URLs.
p="AdvancedDownloadEditor.kt"
change(p,'import androidx.compose.foundation.verticalScroll','import androidx.compose.foundation.verticalScroll\nimport androidx.compose.foundation.horizontalScroll')
change(p,'onSubmit:(List<String>,String,Settings,Long,Boolean,Int,String,Boolean,Int,String)->Unit){',
'onSendPc:(String)->Unit,onSubmit:(List<String>,String,Settings,Long,Boolean,Int,String,Boolean,Int,String)->Unit){')
change(p,'    val batch=mode=="Batch"','''    val batch=mode=="Batch"||mode=="Shared batch"
    val external=mode.startsWith("Shared")
    var inspectAllowed by rememberSaveable(mode,initial){mutableStateOf(!external)}
    var destinationPc by rememberSaveable(mode){mutableStateOf(false)}
    var duplicateOk by rememberSaveable(mode,initial){mutableStateOf(false)}
    var spaceAccepted by rememberSaveable(mode,initial){mutableStateOf(false)}
    val queue by Transfers.tasks.collectAsState()
    var free by remember{mutableLongStateOf(-1L)}
    LaunchedEffect(Unit){free=withContext(Dispatchers.IO){android.os.StatFs(c.filesDir.path).availableBytes}}''')
change(p,'    LaunchedEffect(target,refresh){','    LaunchedEffect(target,refresh,inspectAllowed,destinationPc){')
change(p,'        if(target.isNotBlank()){','        if(target.isNotBlank()&&inspectAllowed&&!destinationPc){')
change(p,'    fun submit(paused:Boolean){\n        if(valid)onSubmit(entries,if(batch)"" else name.trim(),defaults.copy(connections=connections,wifi=wifi),delayText.toLong(),charging,limit.toInt(),if(batch)"" else hash.trim(),paused,priority,destination)\n    }',
'''    val duplicateCount=remember(entries,queue){entries.count{url->queue.any{it.state!="Cancelled"&&SmartRules102.sameLink(it.url,url)}}}
    val required=metadata?.size?.takeIf{it>=0}?.let{SmartRules102.requiredSpace(it,ExtraPrefs.int(c,"storage_reserve",128,0,32768).toLong()*1048576L)}
    val lowSpace=required!=null&&free>=0&&required>free
    val canDownload=valid&&inspectAllowed&&!checking&&(duplicateCount==0||duplicateOk)&&(!lowSpace||spaceAccepted)
    LaunchedEffect(entries,required){duplicateOk=false;spaceAccepted=false}
    fun submit(paused:Boolean){
        if(canDownload)onSubmit(entries,if(batch)"" else name.trim(),defaults.copy(connections=connections,wifi=wifi),delayText.toLong(),charging,limit.toInt(),if(batch)"" else hash.trim(),paused,priority,destination)
    }''')
# Show review confirmation for external shares even on batches and PC route.
change(p,'                if(batch){\n                    Row(verticalAlignment=Alignment.CenterVertically){',
'''                if(!batch && !destinationPc && !inspectAllowed){
                    Text("Review the shared link before checking its metadata.",style=MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick={inspectAllowed=true},modifier=Modifier.fillMaxWidth(),enabled=validLinks){Text("Inspect link")}
                }
                if(batch&&external&&!inspectAllowed){
                    Text("Review the shared list before adding downloads.",style=MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick={inspectAllowed=true},enabled=validLinks,modifier=Modifier.fillMaxWidth()){Text("Confirm links")}
                }
                if(!batch){
                    Text("Download to",style=MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        FilterChip(selected=!destinationPc,onClick={destinationPc=false},label={Text("This phone")},leadingIcon={Icon(Icons.Default.PhoneAndroid,null)})
                        FilterChip(selected=destinationPc,onClick={destinationPc=true},label={Text("Paired PC")},leadingIcon={Icon(Icons.Default.Devices,null)})
                    }
                }
                if(destinationPc){
                    Text("Review and send the link in Remote Connect. Pair your PC if needed.",style=MaterialTheme.typography.bodySmall)
                }else{
                if(batch){
                    Row(verticalAlignment=Alignment.CenterVertically){''')
change(p,'                Surface(onClick={folderOpen=true},','''                if(duplicateCount>0){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Checkbox(duplicateOk,{duplicateOk=it})
                        Text("$duplicateCount link(s) already in the queue. Add another copy.",style=MaterialTheme.typography.bodySmall)
                    }
                }
                if(required!=null&&free>=0){
                    Text(VisualRules.bytes(free)+" free · Estimated working space "+VisualRules.bytes(required),
                        style=MaterialTheme.typography.bodySmall,color=if(lowSpace)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    if(lowSpace)Row(verticalAlignment=Alignment.CenterVertically){
                        Checkbox(spaceAccepted,{spaceAccepted=it})
                        Text("Queue anyway. The engine will still check storage before downloading.",style=MaterialTheme.typography.bodySmall)
                    }
                }
                Text("Start",style=MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    FilterChip(selected=!wifi&&delayText=="0",onClick={wifi=false;delayText="0"},label={Text("Any network")})
                    FilterChip(selected=wifi&&delayText=="0",onClick={wifi=true;delayText="0"},label={Text("Wi-Fi")})
                    FilterChip(selected=(delayText.toLongOrNull()?:0L)>0,onClick={if((delayText.toLongOrNull()?:0L)<=0L)delayText="60";advanced=true},label={Text("Schedule")})
                }
                if(delayText.toLongOrNull()?.let{it>0}==true)Text("Eligible after "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(System.currentTimeMillis()+delayText.toLong()*60000L)),style=MaterialTheme.typography.bodySmall)
                if(!wifi)Text("Mobile data may be used; global restrictions still apply.",style=MaterialTheme.typography.bodySmall)
                Surface(onClick={folderOpen=true},''')
change(p,'                if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)',
'''                }
                if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)''')
change(p,'''                OutlinedButton(enabled=valid&&!checking,onClick={submit(true)},modifier=Modifier.weight(1f).heightIn(min=48.dp),shape=shape){Text("Later")}
                Button(enabled=valid&&!checking,onClick={submit(false)},modifier=Modifier.weight(2f).heightIn(min=48.dp),shape=shape){Icon(Icons.Default.Download,null,modifier=Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text(if(delayText.toLongOrNull()?.let{it>0}==true)"Schedule" else "Download")}''',
'''                if(destinationPc){
                    Button(enabled=validLinks,onClick={onSendPc(target)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=shape){Text("Continue to PC")}
                }else{
                    OutlinedButton(enabled=canDownload,onClick={submit(true)},modifier=Modifier.weight(1f).heightIn(min=48.dp),shape=shape){Text("Add paused")}
                    Button(enabled=canDownload,onClick={submit(false)},modifier=Modifier.weight(2f).heightIn(min=48.dp),shape=shape){
                        Text(if(delayText.toLongOrNull()?.let{it>0}==true)"Schedule" else if(wifi)"Queue for Wi-Fi" else "Download")
                    }
                }''')
# Clear the external confirmation if URL text is changed. Existing ordinary
# paste/share user-facing controls continue to work.
change(p,'OutlinedTextField(urls,{urls=it;metadata=null;manualName=false;name="";message=""}', 'OutlinedTextField(urls,{urls=it;metadata=null;manualName=false;name="";message="";if(external)inspectAllowed=false}')
test=app/"src/test/java/com/ddownloader/app/SmartRules102Test.kt"
test.parent.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/SmartRules102Test.kt",test)
print("Android 1.1 development candidate applied")

change("AdvancedDownloadEditor.kt",'urls=value;metadata=null;manualName=false;name="";message=""','urls=value;metadata=null;manualName=false;name="";message="";if(external)inspectAllowed=false')
change("AdvancedDownloadEditor.kt",'urls=DownloadInspection.readLinks(c,uri);message="Links imported."','urls=DownloadInspection.readLinks(c,uri);message="Links imported.";if(external)inspectAllowed=false')
change("AdvancedDownloadEditor.kt",'urls="";metadata=null;manualName=false;name="";message=""','urls="";metadata=null;manualName=false;name="";message="";if(external)inspectAllowed=false')
# Guard against stale checking flags after a URL change: current target's metadata
# must be inspected before allowing a single phone transfer.
change("AdvancedDownloadEditor.kt",'var metadata by remember{mutableStateOf<SheetMetadata?>(null)}','var metadata by remember{mutableStateOf<SheetMetadata?>(null)}\n    var checkedTarget by remember{mutableStateOf("")}')
change("AdvancedDownloadEditor.kt",'metadata=null;checking=false','metadata=null;checking=false;checkedTarget=""')
change("AdvancedDownloadEditor.kt",'metadata=result\n            if','metadata=result;checkedTarget=target\n            if')
change("AdvancedDownloadEditor.kt",'val canDownload=valid&&inspectAllowed&&!checking','val canDownload=valid&&inspectAllowed&&!checking&&(batch||checkedTarget==target&&metadata!=null)')

# One media picker for direct links, with a dedicated YouTube official-options path.
shutil.copyfile("patches/MediaPicker110.kt",root/"MediaPicker110.kt")
p="Browser.kt"
change(p,'''    var smartOpen by remember(tab.id,tab.url){mutableStateOf(false)}''','''    var smartOpen by remember(tab.id,tab.url){mutableStateOf(false)}
    var qualityBusy by remember(tab.id,tab.url){mutableStateOf(false)}''')
s=(root/p).read_text()
start=s.index('    var media by remember(tab.id,tab.url)')
end=s.index('    LaunchedEffect(tab.url)',start)
s=s[:start]+'''    val scanMedia:()->Unit = {
        smartOpen=true;smartBusy=true;smartResults=emptyList()
        val origin=tab.url
        val view=tab.view
        if(view==null||MediaSource110.youtube(origin)){smartBusy=false}
        else MediaSource110.scan(view){links->
            if(tab.url==origin&&state.active?.id==tab.id){
                smartResults=links;detectedCount=links.size;smartBusy=false
            }
        }
    }
'''+s[end:]
start=s.index('                DropdownMenuItem(text={Text("Find downloadable files")}')
end=s.index('                DropdownMenuItem(text={Text("Website information")}',start)
s=s[:start]+'''                DropdownMenuItem(text={Text("Find video & files")},onClick={menu=false;scanMedia()})
'''+s[end:]
s=s.replace('                DropdownMenuItem(text={Text("Find downloadable media")},onClick={menu=false;scanMedia()})\n','')
start=s.index('            if(!focusMode)ExtendedFloatingActionButton(onClick={')
end=s.index('\n\n',start)
s=s[:start]+'''            if(!focusMode)ExtendedFloatingActionButton(onClick=scanMedia,
                modifier=Modifier.align(Alignment.BottomEnd).padding(16.dp),
                icon={Icon(Icons.Default.Download,"Find video and files")},
                text={Text(if(MediaSource110.youtube(tab.url))"YouTube options" else "Find video & files")})
'''+s[end:]
start=s.index('    if(smartOpen) { AlertDialog')
end=s.index('    if(siteOptions)',start)
s=s[:start]+'''    if(smartOpen)MediaPicker110(tab.url,smartResults,smartBusy,ExtraPrefs.bool(browserContext,"audio_first",false),scanMedia,{smartOpen=false}){url->
        smartOpen=false
        if(MediaSource110.extension(url)=="m3u8"){
            qualityBusy=true
            val origin=tab.url
            mediaScope.launch{
                try{
                    val choices=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){fetchVariants(url)}
                    if(tab.url==origin&&state.active?.id==tab.id){
                        val allowed=choices.filter{MediaSource110.kind(it.url)=="Stream"}
                        if(choices.isEmpty())onDownload(url)
                        else if(allowed.isNotEmpty())variants=MediaDefaults.ordered(browserContext,allowed)
                        else variantError="No supported stream choices."
                    }
                }catch(e:kotlinx.coroutines.CancellationException){throw e}
                catch(_:Exception){if(tab.url==origin)variantError="Could not load playlist. Try again."}
                finally{qualityBusy=false}
            }
        }else onDownload(url)
    }
    if(qualityBusy)AlertDialog(onDismissRequest={},title={Text("Checking stream quality")},text={LinearProgressIndicator(Modifier.fillMaxWidth())},confirmButton={})
'''+s[end:]
start=s.index('    media?.let { urls ->')
end=s.index('    state.pendingDownload?.let',start)
s=s[:start]+s[end:]
s=s.replace('variants=null;state.pendingDownload=v.url','variants=null;onDownload(v.url)')
s=s.replace('state.pendingDownload?.let { url -> AlertDialog','state.pendingDownload?.let { url -> if(MediaSource110.youtube(url)){AlertDialog(onDismissRequest={state.pendingDownload=null},title={Text("YouTube options")},text={YoutubeOptions110(url)},confirmButton={TextButton(onClick={state.pendingDownload=null}){Text("Close")}})}else AlertDialog')
(root/p).write_text(s)
p="AdvancedDownloadEditor.kt"
change(p,'    val target=if(!batch&&validLinks)entries.first() else ""','    val target=if(!batch&&validLinks)entries.first() else ""\n    val hasYoutube=entries.any(MediaSource110::youtube)')
change(p,'if(target.isNotBlank()&&inspectAllowed&&!destinationPc)','if(target.isNotBlank()&&inspectAllowed&&!destinationPc&&!hasYoutube)')
change(p,'val canDownload=valid&&inspectAllowed','val canDownload=!hasYoutube&&valid&&inspectAllowed')
change(p,'                if(!batch && !destinationPc && !inspectAllowed){','''                if(hasYoutube){
                    if(batch)Text("Remove YouTube links from the batch. Open each using YouTube's official options.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                    else YoutubeOptions110(target)
                }else{
                if(!batch && !destinationPc && !inspectAllowed){''')
change(p,'                if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)','                }\n                if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)')
change(p,'                if(destinationPc){\n                    Button(enabled=validLinks','                if(hasYoutube){TextButton(onClick=onDismiss,modifier=Modifier.fillMaxWidth()){Text("Close")}}\n                else if(destinationPc){\n                    Button(enabled=validLinks')
# Single notification/update controller and persistent, reopenable notice.
shutil.copyfile("patches/UpdateUI110.kt",root/"UpdateUI110.kt")
p="OfficialUpdates.kt"
s=(root/p).read_text()
s=s[:s.index('@Composable internal fun OfficialUpdateStartupHost()')]
s=s.replace('if (code <= 0L || size <= 0L || !hash.matches','if (code <= 0L || size !in 1L..MAX_APK || !name.matches(Regex("[0-9]+\\\\.[0-9]+\\\\.[0-9]+")) || !hash.matches')
s=s.replace('            .remove("pending_notes")\n            .apply()','            .remove("pending_notes")\n            .apply()\n        c.getSystemService(NotificationManager::class.java).cancel(9260)')
s=s.replace('var total = 0L','var total = 0L\n                var lastPct=-1')
s=s.replace('withContext(Dispatchers.Main) { progress(pct) }','if(pct!=lastPct){lastPct=pct;withContext(Dispatchers.Main) { progress(pct) }}')
s=s.replace('Intent(c, MainActivity::class.java).putExtra("dd_open_update", true)','Intent(c, MainActivity::class.java).putExtra("dd_open_update", true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)')
(root/p).write_text(s)
change("SmartDownload102.kt",'        if(intent==null)return','        if(intent==null)return\n        if(intent.getBooleanExtra("dd_open_update",false))UpdateNotice102.request()')
change("MainActivity.kt",'Scaffold(topBar = { TopAppBar(title = {','Scaffold(topBar = { Column { TopAppBar(title = {')
change("MainActivity.kt",'actionIconContentColor=MaterialTheme.colorScheme.onSurfaceVariant)) }, bottomBar={','actionIconContentColor=MaterialTheme.colorScheme.onSurfaceVariant)); OfficialUpdateBanner102() } }, bottomBar={')

import runpy
runpy.run_path("patches/simple_ui.py")
