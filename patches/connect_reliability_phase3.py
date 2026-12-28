from pathlib import Path
import shutil
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'ConnectTransfers102.kt'
s=p.read_text()
def edit(old,new):
    global s
    assert s.count(old)==1,(old[:100],s.count(old))
    s=s.replace(old,new,1)
edit('val staged:File?=null,val id:String?=null,val offset:Long=0', 'val staged:File?=null,val id:String?=null,val registered:Boolean=false,val offset:Long=0')
edit('    fun choose(uris:List<Uri>){','    fun choose(uris:List<Uri>,liveQueue:Boolean=false){')
edit('if(uris.isEmpty()||working)return','if(uris.isEmpty()||working||removing.isNotEmpty())return')
edit('Upload102(UUID.randomUUID().toString(),uri,safe,size)', '''val key=UUID.randomUUID().toString()
                    Upload102(key,uri,safe,size,id=if(liveQueue)key.replace("-","") else null)''')
edit('''            uploads=entries
            status="${entries.size} selected · tap Send files"''','''            uploads=entries
            if(liveQueue)for(entry in entries){
                if(pause.get())break
                setUpload(register(entry))
            }
            status="${entries.size} selected · tap Send files"''')
edit('    fun send(){','''    private suspend fun register(row:Upload102):Upload102 {
        val id=ConnectRules102.transferId(row.id?:error("Missing queue ID"))
        val result=withContext(Dispatchers.IO){remote.api("receive/start",JSONObject().put("id",id).put("name",row.name).put("size",row.size))}
        require(result.getString("id")==id){"PC returned a different transfer ID"}
        val offset=result.getLong("offset")
        require(offset in 0..row.size){"Invalid queue offset"}
        return row.copy(registered=true,offset=offset)
    }
    fun send(){''')
edit('''        // Snapshot the selected document before sending.''','''        if(row.id!=null&&!row.registered)update(register(row))
        // Snapshot the selected document before sending.''')
edit('row.copy(id=ConnectRules102.transferId(a.getString("id")),offset=0)','row.copy(id=ConnectRules102.transferId(a.getString("id")),registered=true,offset=0)')
# Do not silently turn a cancelled registered transfer into a new transfer.
edit('''                        update(row.copy(id=null,offset=0,rate=0,timing=TransferTimingSprint3(prepareNanos=row.timing.prepareNanos)))
                        throw IOException("Previous session ended. Tap Send files to start this file again.")''','''                        if(!SyncQueueRulesPhase3.clientId(row.key,row.id)){
                            update(row.copy(id=null,registered=false,offset=0,rate=0,timing=TransferTimingSprint3(prepareNanos=row.timing.prepareNanos)))
                            throw IOException("Previous session ended. Tap Send files to start this file again.")
                        }
                        throw IOException("This queued transfer was removed or expired on the PC. Remove it and select it again if needed.")''')
edit('''    fun discardUploads(){''','''    fun removeUpload(key:String){
        if(working)return
        val row=uploads.firstOrNull{it.key==key&&!it.done}?:return
        launch{
            val id=row.id
            if(id!=null)try{withContext(Dispatchers.IO){remote.api("receive/cancel",JSONObject().put("id",ConnectRules102.transferId(id)))}}
            catch(e:RemoteHttp102){if(e.code !in listOf("receive-not-approved","transfer-not-found"))throw e}
            withContext(Dispatchers.IO){row.staged?.delete()}
            uploads=uploads.filterNot{it.key==row.key}
            status="File removed from send queue."
        }
    }
    // Called only from a successfully authenticated Phase 3 snapshot; errors/offline are not cancellation.
    fun reconcileQueue(cancelled:Set<String>,offered:Set<String>){
        if(working){
            if(incoming?.let{!it.saved&&it.id !in offered}==true)pause.set(true)
            return
        }
        val removed=uploads.filter{!it.done&&it.id in cancelled}
        val withdrawn=receiveQueue.filter{it.id !in offered}
        if(removed.isEmpty()&&withdrawn.isEmpty())return
        val part=incoming?.takeIf{row->!row.saved&&withdrawn.any{it.id==row.id}}?.part
        if(part!=null)incoming=null
        uploads=uploads.filterNot{row->removed.any{it.key==row.key}}
        receiveQueue=receiveQueue.filterNot{row->withdrawn.any{it.id==row.id}}
        batchTotal=(batchTotal-withdrawn.count{it.id !in received}).coerceAtLeast(0)
        scope.launch(Dispatchers.IO){removed.forEach{it.staged?.delete()};part?.delete()}
        status="Transfer queue updated by PC."
    }
    fun discardUploads(){''')
edit('status="Receiving ${batchTotal-receiveQueue.size+1} of $batchTotal · $name"','status="Receiving file from PC"')
edit('''    fun discardReceive(){''','''    fun rejectOffer(id:String){
        if(working||id in received)return
        launch{
            withContext(Dispatchers.IO){remote.api("sent/done",JSONObject().put("id",id))}
            if(incoming?.let{it.id==id&&!it.saved}==true){
                withContext(Dispatchers.IO){incoming?.part?.delete()}
                incoming=null
            }
            if(receiveQueue.any{it.id==id})batchTotal=(batchTotal-1).coerceAtLeast(0)
            receiveQueue=receiveQueue.filterNot{it.id==id}
            status="File declined. PC queue updated."
        }
    }
    fun discardReceive(){''')
edit('    private var job:Job?=null','''    private var job:Job?=null
    var sending by mutableStateOf(false); private set
    var activeUploadKey by mutableStateOf<String?>(null); private set
    private var removing by mutableStateOf<Set<String>>(emptySet())
    private var serverCancelled:Set<String> = emptySet()
    fun canRemoveUpload(row:Upload102):Boolean = !row.done&&row.key !in removing&&(!working||(sending&&activeUploadKey!=row.key))''')
edit('''            for(original in uploads.filter{!it.done}){
                if(pause.get())break
                sendOne(original)
            }
            status=if(pause.get())"Paused. Tap Resume to continue." else "Files received by your PC."''','''            sending=true
            try{
                for(key in uploads.filter{!it.done}.map{it.key}){
                    if(pause.get())break
                    val row=uploads.firstOrNull{it.key==key&&!it.done}?:continue
                    if(key in removing||row.id in serverCancelled)continue
                    activeUploadKey=key
                    sendOne(row)
                }
                status=if(pause.get())"Paused. Tap Resume to continue." else if(uploads.any{!it.done})"Pending files remain in the queue." else "Files received by your PC."
            }finally{activeUploadKey=null;sending=false}''')
edit('''        if(working)return
        val row=uploads.firstOrNull{it.key==key&&!it.done}?:return
        launch{
            val id=row.id
            if(id!=null)try{withContext(Dispatchers.IO){remote.api("receive/cancel",JSONObject().put("id",ConnectRules102.transferId(id)))}}
            catch(e:RemoteHttp102){if(e.code !in listOf("receive-not-approved","transfer-not-found"))throw e}
            withContext(Dispatchers.IO){row.staged?.delete()}
            uploads=uploads.filterNot{it.key==row.key}
            status="File removed from send queue."
        }''','''        val row=uploads.firstOrNull{it.key==key}?:return
        if(!canRemoveUpload(row))return
        removing=removing+key
        scope.launch{
            try{
                val id=row.id
                if(id!=null)try{withContext(Dispatchers.IO){remote.api("receive/cancel",JSONObject().put("id",ConnectRules102.transferId(id)))}}
                catch(e:RemoteHttp102){if(e.code !in listOf("receive-not-approved","transfer-not-found"))throw e}
                withContext(Dispatchers.IO){row.staged?.delete()}
                uploads=uploads.filterNot{it.key==row.key}
                if(!working)status="File removed from send queue."
            }catch(e:CancellationException){throw e}
            catch(e:Exception){status=e.message?.take(180)?:"Could not remove file. Retry."}
            finally{removing=removing-key}
        }''')
edit('    fun reconcileQueue(cancelled:Set<String>,offered:Set<String>){','    fun reconcileQueue(cancelled:Set<String>,offered:Set<String>){\n        serverCancelled=cancelled')
p.write_text(s)
p=root/'RemoteConnect031.kt'
s=p.read_text()
edit('transfer?.choose(uris)','transfer?.choose(uris,data.optInt("queue_version")==1)')
edit('''    LaunchedEffect(selectableIds){selectedOffers=selectedOffers.intersect(selectableIds)}''','''    LaunchedEffect(selectableIds){selectedOffers=selectedOffers.intersect(selectableIds)}
    LaunchedEffect(data,connected,transfer?.working){
        if(connected&&data.optInt("queue_version")==1){
            val cancelled=data.optJSONArray("cancelled")
            val ids=if(cancelled==null)emptySet() else (0 until cancelled.length()).map{cancelled.optString(it)}.toSet()
            transfer?.reconcileQueue(ids,offers.map{it.id}.toSet())
        }
    }''')
edit('''                        if(transfer.working)LinearProgressIndicator(Modifier.fillMaxWidth())
''','')
edit('''                                    Text(if(row.done)"Received by PC" else "${VisualRules.bytes(acknowledged)} / ${VisualRules.bytes(row.size)}"+if(row.rate>0)"  ·  "+VisualRules.bytes(row.rate)+"/s" else "",style=MaterialTheme.typography.bodySmall)''','''                                    Text(if(row.done)"Received by PC" else if(acknowledged==0L&&row.rate==0L)"Queued · "+VisualRules.bytes(row.size) else "${VisualRules.bytes(acknowledged)} / ${VisualRules.bytes(row.size)}"+if(row.rate>0)"  ·  "+VisualRules.bytes(row.rate)+"/s" else "",style=MaterialTheme.typography.bodySmall)
                                    if(!row.done)TextButton(enabled=transfer.canRemoveUpload(row)&&(row.id==null||connected),onClick={transfer.removeUpload(row.key)}){Text("Remove file")}''')
edit('''Text(if(transfer.uploads.any{!it.done&&it.id!=null})"Resume sending" else "Send selected files")''','''Text(if(transfer.uploads.any{!it.done&&it.offset>0})"Resume sending" else "Send selected files")''')
start=s.index('                                    Text("${transfer.batchTotal-remaining} of')
end=s.index('                                    if(!transfer.working){',start)
s=s[:start]+'''                                    // A single file has one row and one progress indicator below.
                                    if(SyncQueueRulesPhase3.showBatch(transfer.batchTotal)){
                                        Text("${transfer.batchTotal-remaining} of ${transfer.batchTotal} files completed",style=MaterialTheme.typography.titleSmall)
                                        LinearProgressIndicator(progress={((transfer.batchTotal-remaining).toFloat()/transfer.batchTotal.coerceAtLeast(1)).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                                    }
'''+s[end:]
edit('''                                        Text(if(saved)"Saved · acknowledge" else "Receive file")
                                    }''','''                                        Text(if(saved)"Saved · acknowledge" else "Receive file")
                                    }
                                    if(offer!=null&&!saved)TextButton(enabled=connected&&!transfer.working,onClick={transfer.rejectOffer(offer.id);selectedOffers=selectedOffers-offer.id}){Text("Decline file")}''')
p.write_text(s)
shutil.copyfile(Path('patches/SyncQueueRulesPhase3.kt'),root/'SyncQueueRulesPhase3.kt')
test=root.parents[3].parent/'test/java/com/ddownloader/app'
test.mkdir(parents=True,exist_ok=True)
shutil.copyfile(Path('tests/SyncQueueRulesPhase3Test.kt'),test/'SyncQueueRulesPhase3Test.kt')
print("Connect reliability phase 3 applied")
