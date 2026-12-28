from pathlib import Path
import shutil
root=next(Path("source").rglob("MainActivity.kt")).parent
p=root/"ConnectTransfers102.kt"
s=p.read_text()
def edit(old,new):
    global s
    assert s.count(old)==1,(old[:100],s.count(old))
    s=s.replace(old,new,1)
edit('    private var serverCancelled:Set<String> = emptySet()','''    private var serverCancelled:Set<String> = emptySet()
    private var pcPausedUploads:Set<String> = emptySet()
    private var pcPausedOffers:Set<String> = emptySet()
    private data class PcHold(val id:String,val upload:Boolean,val seen:Boolean)
    private var pcHold:PcHold?=null
    private var activeReceiveId:String?=null
    fun reconcileControls(pausedUploads:Set<String>,pausedOffers:Set<String>){
        pcPausedUploads=pausedUploads
        pcPausedOffers=pausedOffers
        val activeUpload=uploads.firstOrNull{it.key==activeUploadKey}?.id
        val activeReceive=activeReceiveId
        if(working&&!pause.get()){
            if(activeUpload!=null&&activeUpload in pausedUploads){
                pcHold=PcHold(activeUpload,true,true);pause.set(true)
            }else if(activeReceive!=null&&activeReceive in pausedOffers){
                pcHold=PcHold(activeReceive,false,true);pause.set(true)
            }
        }
        val hold=pcHold?:return
        val paused=hold.id in (if(hold.upload)pausedUploads else pausedOffers)
        val queued=if(hold.upload)uploads.any{!it.done&&it.id==hold.id} else receiveQueue.any{it.id==hold.id}
        if(!queued){pcHold=null;return}
        if(paused){pcHold=hold.copy(seen=true);if(!working)status="Paused by PC. Resume on your computer.";return}
        if(ConnectControlRules.mayResume(hold.seen,paused,queued,working)){
            pcHold=null
            // This can only resume a transfer already started by the phone user.
            if(hold.upload)send() else resumeReceiveQueue()
        }
    }''')
edit('''    fun send(){
        if(uploads.none{!it.done})return''','''    fun send(){
        if(uploads.none{!it.done})return
        if(uploads.firstOrNull{!it.done}?.id?.let{it in pcPausedUploads}==true){status="Paused by PC. Resume on your computer.";return}
        pcHold=null''')
edit('''                    activeUploadKey=key
                    sendOne(row)''','''                    if(row.id?.let{it in pcPausedUploads}==true){status="A queued file is paused by PC.";return@launch}
                    activeUploadKey=key
                    try{sendOne(row)}catch(e:RemoteHttp102){
                        if(e.code!="transfer-paused")throw e
                        if(!pause.get()&&row.id!=null)pcHold=PcHold(row.id,true,row.id in pcPausedUploads)
                        status="Paused by PC. Resume on your computer."
                        return@launch
                    }''')
edit('''status=if(pause.get())"Paused. Tap Resume to continue."''','''status=if(pcHold!=null)"Paused by PC. Resume on your computer." else if(pause.get())"Paused. Tap Resume to continue."''')
edit('''    fun pause(){if(working){pause.set(true);status="Stopping after current data block…"}}''','''    fun pause(){if(working){pcHold=null;pause.set(true);status="Stopping after current data block…"}}''')
edit('''    fun resumeReceiveQueue(){
        if(receiveQueue.isEmpty())return
        launch{
            while(receiveQueue.isNotEmpty()&&!pause.get()){
                val offer=receiveQueue.first()
                if(!receiveOne(offer))return@launch
                receiveQueue=ConnectQueuePhase6.removeFirst(receiveQueue,offer.id)
            }
            status=if(receiveQueue.isEmpty())"$batchTotal file(s) saved to Files" else "Receive paused. Tap Resume queue."
        }
    }''','''    fun resumeReceiveQueue(){
        if(receiveQueue.isEmpty())return
        if(receiveQueue.first().id in pcPausedOffers){status="Paused by PC. Resume on your computer.";return}
        pcHold=null
        launch{
            try{
                while(receiveQueue.isNotEmpty()&&!pause.get()){
                    val offer=receiveQueue.first()
                    if(offer.id in pcPausedOffers){status="A queued file is paused by PC.";return@launch}
                    activeReceiveId=offer.id
                    if(!receiveOne(offer))return@launch
                    receiveQueue=ConnectQueuePhase6.removeFirst(receiveQueue,offer.id)
                }
                status=if(receiveQueue.isEmpty())"$batchTotal file(s) saved to Files" else "Receive paused. Tap Resume queue."
            }finally{activeReceiveId=null}
        }
    }''')
edit('''            report(endOffset,"interrupted")
            throw e''','''            // A server pause can interrupt the HTTP body before the next sync snapshot.
            val held=if(pcHold?.id==id)true else if(!pause.get())withContext(Dispatchers.IO){
                runCatching{
                    val rows=remote.api("list").optJSONArray("sent")
                    rows!=null&&(0 until rows.length()).any{i->rows.optJSONObject(i)?.let{it.optString("id")==id&&it.optBoolean("pc_paused")}==true}
                }.getOrDefault(false)
            }else false
            if(held){
                pcHold=PcHold(id,false,true)
                report(endOffset,"paused")
                status="Paused by PC. Resume on your computer."
                return false
            }
            report(endOffset,"interrupted")
            throw e''')
edit('''if(!finished){report(endOffset,"paused");incoming=row.copy(rate=0);status="Receive paused. Tap Resume queue.";return false}''','''if(!finished){report(endOffset,"paused");incoming=row.copy(rate=0);status=if(pcHold?.id==id)"Paused by PC. Resume on your computer." else "Receive paused. Tap Resume queue.";return false}''')
p.write_text(s)
p=root/"RemoteConnect031.kt"
s=p.read_text()
edit('''                    error=="transfer-offset"->"PC offset changed. Tap Resume."''','''                    error=="transfer-offset"->"PC offset changed. Tap Resume."
                    error=="transfer-paused"->"Paused by PC. Resume on your computer."''')
edit('''            transfer?.reconcileQueue(ids,offers.map{it.id}.toSet())''','''            transfer?.reconcileQueue(ids,offers.map{it.id}.toSet())
            val pausedUploads=data.optJSONArray("incoming").rows().filter{it.optBoolean("paused")}.map{it.optString("id")}.toSet()
            val pausedOffers=files.filter{it.optBoolean("pc_paused")}.map{it.optString("id")}.toSet()
            transfer?.reconcileControls(pausedUploads,pausedOffers)''')
p.write_text(s)
shutil.copyfile("patches/ConnectControlRules.kt",root/"ConnectControlRules.kt")
test=root.parents[3].parent/"test/java/com/ddownloader/app"
test.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/ConnectControlRulesTest.kt",test/"ConnectControlRulesTest.kt")
print("Connect transfer controls applied")
