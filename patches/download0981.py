from pathlib import Path
root=next(Path('source').rglob('Transfers.kt')).parent
def edit(file, pairs):
 p=root/file
 s=p.read_text()
 for old,new in pairs:
  assert old in s,(file,old[:120])
  s=s.replace(old,new,1)
 p.write_text(s)
edit('Transfers.kt',[
 ('val actualHash:String="")','val actualHash:String="", val priority:Int=1)'),
 ('j.optString("actualHash"))','j.optString("actualHash"),j.optInt("priority",1).coerceIn(0,2))'),
 ('.put("actualHash",t.actualHash)', '.put("actualHash",t.actualHash).put("priority",t.priority)'),
 ('mutable.value.none{it.id==id&&it.state=="Queued"})return false;', '''mutable.value.none{it.id==id&&it.state=="Queued"})return false;
        val candidate=mutable.value.first{it.id==id}
        if(mutable.value.any{it.state=="Queued" && it.priority>candidate.priority && transferEligible(appContext,it)})return false;'''),
 ('customName:String="", startPaused:Boolean=false)', 'customName:String="", startPaused:Boolean=false, priority:Int=1)'),
 ('val finalName=if(u.path.endsWith(".m3u8",true)) chosen.substringBeforeLast(\'.\')+".ts" else chosen','''val proposed=if(u.path.endsWith(".m3u8",true)) chosen.substringBeforeLast('.')+".ts" else chosen
        val finalName=LibraryRules.uniqueName(proposed){n->mutable.value.any{it.name.equals(n,true)&&it.state!="Cancelled"}}'''),
 ('expectedHash=expectedHash.lowercase())','expectedHash=expectedHash.lowercase(),priority=priority.coerceIn(0,2))'),
 ('    fun directory(id:String)', '''    @Synchronized fun replaceUrl(id:String,raw:String){
        val t=mutable.value.firstOrNull{it.id==id}?:error("Unknown transfer")
        require(t.state=="Failed"){"Only failed downloads can replace their link"}
        val u=URL(raw.trim())
        require(u.protocol in listOf("http","https") && u.host.isNotBlank() && u.userInfo==null){"Invalid HTTP(S) link"}
        require(URL(t.url).path.endsWith(".m3u8",true)==u.path.endsWith(".m3u8",true)){"Use the same resource type"}
        // A replacement may refer to different content. Never reuse old checkpoints.
        directory(id).listFiles()?.forEach{f->require(f.delete()){"Cannot clear old checkpoint"}}
        update(id){it.copy(url=u.toString(),state="Paused",total=-1,bytes=0,speed=0,validator="",actualHash="",error="")}
    }
    fun directory(id:String)'''),
])
edit('HttpEngine.kt',[
 ('return AdvancedRules.eligible(','''if(ExtraPrefs.bool(context,"unmetered_http",false) && cm.isActiveNetworkMetered)return false
        if(!HttpBudget.allowed(context,cm.isActiveNetworkMetered))return false
        return AdvancedRules.eligible('''),
 ('delay(1000L*attempts)','delay(ExtraPrefs.int(context,"retry_delay",1,1,60)*1000L*attempts)'),
 ('pacer.limit(n,t.limit);out.write(buf,0,n); bytes+=n','pacer.limit(n,t.limit);HttpBudget.record(context,n);out.write(buf,0,n); bytes+=n'),
 ('pacer.limit(n,t.limit);out.write(buffer,0,n);offset+=n','pacer.limit(n,t.limit);HttpBudget.record(context,n);out.write(buffer,0,n);offset+=n'),
])
edit('DurableQueue.kt',[
 ('filter{it.state=="Queued"}.forEach','filter{it.state=="Queued"}.sortedByDescending{it.priority}.forEach'),
 ('if(t.wifi)NetworkType.UNMETERED','if(t.wifi||ExtraPrefs.bool(c,"unmetered_http",false))NetworkType.UNMETERED'),
])
edit('AdvancedDownloadEditor.kt',[
 ('onSubmit:(List<String>,String,Settings,Long,Boolean,Int,String,Boolean)->Unit','onSubmit:(List<String>,String,Settings,Long,Boolean,Int,String,Boolean,Int)->Unit'),
 ('var checking by remember { mutableStateOf(false) }','var checking by remember { mutableStateOf(false) }\n    var priority by rememberSaveable(mode){mutableIntStateOf(ExtraPrefs.int(context,"default_priority",1,0,2))}'),
 ('else hash.trim(),paused)','else hash.trim(),paused,priority)'),
 ('            HorizontalDivider()','''            TextButton(onClick={
                val clipboard=context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val pasted=clipboard.primaryClip?.let{if(it.itemCount>0)it.getItemAt(0).coerceToText(context).toString() else ""}
                if(!pasted.isNullOrBlank() && pasted.length<=262144){urls=pasted;metadata=""}
            }){Text("Paste links from clipboard")}
            HorizontalDivider()
            Text("Queue priority")
            Row{listOf("Low","Normal","High").forEachIndexed{i,label->FilterChip(selected=priority==i,onClick={priority=i},label={Text(label)},modifier=Modifier.padding(end=4.dp))}}'''),
])
edit('MainActivity.kt',[
 ('hash, paused ->','hash, paused, priority ->'),
 ('limit,hash,name,paused)','limit,hash,name,paused,priority)'),
 ('ExtraToggle("Default charging-only downloads","default_charging",false)','''ExtraToggle("Default charging-only downloads","default_charging",false)
                ExtraNumber("Retry interval (seconds; increases per attempt)","retry_delay",1,1,60)
                ExtraNumber("Default priority (0 low, 1 normal, 2 high)","default_priority",1,0,2)
                Text("Duplicate filenames are automatically numbered.")'''),
 ('TextButton(onClick={network=DownloadInspection.network(c)})','''ExtraToggle("Require unmetered network for HTTP downloads","unmetered_http",false)
                ExtraNumber("Daily metered HTTP limit (MiB; 0 unlimited)","metered_budget",0,0,100000)
                TextButton(onClick={network=DownloadInspection.network(c)+" · Metered HTTP payload today: "+(HttpBudget.used(c)/1048576)+" MiB"})'''),
 ('        Row { if(t.state in listOf("Active","Queued"))','''        Text("Priority: "+listOf("Low","Normal","High")[t.priority.coerceIn(0,2)])
        if(t.state in listOf("Queued","Paused","Failed")){
            Row{listOf("Low","Normal","High").forEachIndexed{i,label->FilterChip(selected=t.priority==i,onClick={Transfers.update(t.id){it.copy(priority=i)}},label={Text(label)},modifier=Modifier.padding(end=4.dp))}}
        }
        if(t.state=="Failed") ReplaceFailedLink(t)
        if(t.state=="Completed") ExportCompletedTransfer(t)
        Row { if(t.state in listOf("Active","Queued"))'''),
])
p=next(Path('source').rglob('app/build.gradle.kts'))
s=p.read_text().replace('versionCode = 20','versionCode = 21').replace('versionName = "0.9.8"','versionName = "0.9.8.1"')
p.write_text(s)
