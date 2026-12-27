from pathlib import Path
import shutil
root=next(Path("source").rglob("MainActivity.kt")).parent
def edit(name,changes):
    path=root/name;s=path.read_text()
    for old,new in changes:
        assert s.count(old)==1,(name,old[:120],s.count(old))
        s=s.replace(old,new,1)
    path.write_text(s)
edit("ConnectTransfers102.kt",[
 ('val staged:File?=null,val id:String?=null,val offset:Long=0,val rate:Long=0,val done:Boolean=false',
  'val staged:File?=null,val id:String?=null,val offset:Long=0,val rate:Long=0,val done:Boolean=false,val timing:TransferTimingSprint3=TransferTimingSprint3()'),
 ('val rate:Long=0,val saved:Boolean=false)','val rate:Long=0,val saved:Boolean=false,val timing:TransferTimingSprint3=TransferTimingSprint3())'),
 ('    var working by mutableStateOf(false); private set',
  '''    var lastSend by mutableStateOf<TransferReportSprint3?>(null); private set
    var lastReceive by mutableStateOf<TransferReportSprint3?>(null); private set
    var working by mutableStateOf(false); private set'''),
 ('fun clearHistory(){history=emptyList();storeList(historyKey,history)}','fun clearHistory(){history=emptyList();lastSend=null;lastReceive=null;storeList(historyKey,history)}'),
 ('        if(row.staged==null){\n            val file=newPart()','        if(row.staged==null){\n            val prepareStarted=System.nanoTime()\n            val file=newPart()'),
 ('val total=','val total=') if False else ('val buf=ByteArray(64*1024)','val buf=ByteArray(256*1024)'),
 ('update(row.copy(staged=file))','update(row.copy(staged=file,timing=row.timing.prepared(System.nanoTime()-prepareStarted)))'),
 ('update(row.copy(id=null,offset=0,rate=0))','update(row.copy(id=null,offset=0,rate=0,timing=TransferTimingSprint3(prepareNanos=row.timing.prepareNanos)))'),
 ('withContext(Dispatchers.Main.immediate){log("Sent · "+row.name)}\n                return@withContext',
  'withContext(Dispatchers.Main.immediate){lastSend=TransferReportSprint3("Android → PC",row.size,row.timing);log("Sent · "+row.name)}\n                return@withContext'),
 ('                source.readFully(buf,0,length)\n                val before=System.nanoTime()',
  '                val before=System.nanoTime()\n                source.readFully(buf,0,length)'),
 ('                val rate=(length*1_000_000_000.0/(System.nanoTime()-before).coerceAtLeast(1)).toLong()\n                update(row.copy(offset=next,rate=rate))',
  '                val elapsed=(System.nanoTime()-before).coerceAtLeast(1)\n                val rate=(length*1_000_000_000.0/elapsed).toLong()\n                update(row.copy(offset=next,rate=rate,timing=row.timing.payload(length.toLong(),elapsed)))'),
 ('        remote.api("receive/finish",JSONObject().put("id",id))\n        file.delete();update(row.copy(done=true,offset=row.size,staged=null,rate=0))\n        withContext(Dispatchers.Main.immediate){log("Sent · "+row.name)}',
  '''        val finalStarted=System.nanoTime()
        remote.api("receive/finish",JSONObject().put("id",id))
        file.delete();update(row.copy(done=true,offset=row.size,staged=null,rate=0,timing=row.timing.finalized(System.nanoTime()-finalStarted)))
        withContext(Dispatchers.Main.immediate){lastSend=TransferReportSprint3("Android → PC",row.size,row.timing);log("Sent · "+row.name)}'''),
 ('        val finished=try{withContext(Dispatchers.IO){',
  '''        val startOffset=withContext(Dispatchers.IO){row.part.length()}
        val payloadStarted=System.nanoTime()
        val finished=try{withContext(Dispatchers.IO){'''),
 ('            incoming=row.copy(offset=withContext(Dispatchers.IO){row.part.length()},rate=0)\n            throw e',
  '''            val endOffset=withContext(Dispatchers.IO){row.part.length()}
            incoming=row.copy(offset=endOffset,rate=0,timing=row.timing.payload(PerformanceRulesSprint3.measuredDelta(startOffset,endOffset),System.nanoTime()-payloadStarted))
            throw e'''),
 ('        if(!finished){incoming=row.copy(rate=0);status="Receive paused. Tap Resume queue.";return false}',
  '''        val endOffset=withContext(Dispatchers.IO){row.part.length()}
        row=row.copy(offset=endOffset,timing=row.timing.payload(PerformanceRulesSprint3.measuredDelta(startOffset,endOffset),System.nanoTime()-payloadStarted))
        incoming=row
        if(!finished){incoming=row.copy(rate=0);status="Receive paused. Tap Resume queue.";return false}'''),
 ('        val saved=withContext(Dispatchers.IO){FileLibrary.finalizeReceive(c,row.part,name,size)}\n        incoming=row.copy(saved=true,offset=size,rate=0)',
  '''        val finalStarted=System.nanoTime()
        val saved=withContext(Dispatchers.IO){FileLibrary.finalizeReceive(c,row.part,name,size)}
        row=row.copy(timing=row.timing.finalized(System.nanoTime()-finalStarted))
        incoming=row.copy(saved=true,offset=size,rate=0)
        lastReceive=TransferReportSprint3("PC → Android",size,row.timing)'''),
])
edit("RemoteConnect031.kt",[
 ('    LaunchedEffect(client,refreshTick){\n        if(client==null)return@LaunchedEffect\n        var retry=2500L\n        revoked=false',
  '''    val lifecycle=(context as? androidx.activity.ComponentActivity)?.lifecycle
    var visible by remember(lifecycle){mutableStateOf(lifecycle?.currentState?.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)?:true)}
    DisposableEffect(lifecycle){
        val observer=androidx.lifecycle.LifecycleEventObserver{_,_->visible=lifecycle?.currentState?.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)?:true}
        lifecycle?.addObserver(observer)
        onDispose{lifecycle?.removeObserver(observer)}
    }
    LaunchedEffect(client,refreshTick,visible){
        if(client==null||!visible||revoked)return@LaunchedEffect
        var retry=2500L'''),
 ('            if(!busy)try{','            if(PerformanceRulesSprint3.poll(visible,busy,transfer?.working==true))try{'),
 ('OutlinedButton(enabled=!busy,onClick={refreshTick++},modifier=Modifier.weight(1f))','OutlinedButton(enabled=!busy&&transfer?.working!=true,onClick={revoked=false;refreshTick++},modifier=Modifier.weight(1f))'),
 ('val downloads = data.optJSONArray("downloads").rows()','val downloads = remember(data){data.optJSONArray("downloads").rows()}'),
 ('val files = if(connected)data.optJSONArray("sent").rows() else emptyList()','val files = remember(data,connected){if(connected)data.optJSONArray("sent").rows() else emptyList()}'),
 ('val offers=files.mapNotNull{x->ConnectQueuePhase6.offer(x.optString("id"),x.optString("name","File"),x.optLong("size",-1),x.optString("url"))}',
  'val offers=remember(files){files.mapNotNull{x->ConnectQueuePhase6.offer(x.optString("id"),x.optString("name","File"),x.optLong("size",-1),x.optString("url"))}}'),
 ('                            Text("Transfer history",style=MaterialTheme.typography.titleMedium)',
  '''                            Text("Transfer history",style=MaterialTheme.typography.titleMedium)
                            listOfNotNull(transfer?.lastSend,transfer?.lastReceive).forEach{report->
                                HorizontalDivider(color=colors.outlineVariant)
                                Text(report.direction,style=MaterialTheme.typography.titleSmall)
                                val t=report.timing
                                Text("File size: "+VisualRules.bytes(report.fileBytes),style=MaterialTheme.typography.bodySmall)
                                Text("Measured average: "+(t.rate()?.let{VisualRules.bytes(it)+"/s"}?:"Not available"),style=MaterialTheme.typography.bodyMedium)
                                Text("Measured I/O: "+VisualRules.bytes(t.bytes)+" · "+String.format(java.util.Locale.ROOT,"%.2f s",t.payloadNanos/1e9),style=MaterialTheme.typography.bodySmall)
                                Text("Preparation: "+String.format(java.util.Locale.ROOT,"%.2f s",t.prepareNanos/1e9)+" · Finalization: "+String.format(java.util.Locale.ROOT,"%.2f s",t.finalizeNanos/1e9),style=MaterialTheme.typography.bodySmall)
                            }
                            if(transfer?.lastSend!=null||transfer?.lastReceive!=null)Text("Current session measurements include file I/O and protocol overhead, exclude time paused, and are not raw Wi-Fi link speed. A retry may have incomplete or repeated measured bytes.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)'''),
])
edit("MainActivity.kt",[
 ('    override fun onCreate(savedInstanceState: Bundle?) {\n        installSplashScreen()',
  '    override fun onCreate(savedInstanceState: Bundle?) {\n        val activityStarted=android.os.SystemClock.elapsedRealtime()\n        installSplashScreen()'),
 ('            DDownloader(sharedBrowserLink)\n        }\n    }','            DDownloader(sharedBrowserLink)\n        }\n        StartupMetricsSprint3.observe(this,activityStarted)\n    }'),
])
edit("Settings102.kt",[
 ('        "diagnostics"->SettingsGroup102("Device"){\n            Text("Android API: "+android.os.Build.VERSION.SDK_INT)',
  '''        "diagnostics"->SettingsGroup102("Device"){
            val firstDraw by StartupMetricsSprint3.firstDrawMs.collectAsState()
            Text("Android API: "+android.os.Build.VERSION.SDK_INT)
            Text("Activity first content draw: "+(firstDraw?.let{"$it ms"}?:"Not measured"),style=MaterialTheme.typography.bodySmall)
            Text("Measured from activity creation, not full cold process startup.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)'''),
])
edit("FileLibrary.kt",[
 ('''        require(stage.canonicalFile.parentFile==root&&stage.isFile&&PolishSprintRules.validReceiveStage(stage.name)&&stage.length()==size){"Invalid receive stage"}
        val dest=File(root,LibraryRules.uniqueName(name){File(root,it).exists()})
        check(stage.renameTo(dest)){"Cannot finalize received file; retry when storage is available"}''',
  '''        val dest=File(root,LibraryRules.uniqueName(name){File(root,it).exists()})
        ReceiveFinalizeSprint3.commit(root,stage,dest,size)'''),
])
for name in ["TransferMetricsSprint3.kt","StartupMetricsSprint3.kt","ReceiveFinalizeSprint3.kt"]:
    shutil.copyfile(Path("patches")/name,root/name)
test=root.parents[3].parent/"test/java/com/ddownloader/app"
test.mkdir(parents=True,exist_ok=True)
for name in ["TransferMetricsSprint3Test.kt","ReceiveFinalizeSprint3Test.kt"]:shutil.copyfile(Path("tests")/name,test/name)
print("Sprint 3 applied")
