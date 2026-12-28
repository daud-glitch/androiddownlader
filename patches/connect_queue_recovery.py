from pathlib import Path
import shutil
root=next(Path("source").rglob("MainActivity.kt")).parent
p=root/"ConnectTransfers102.kt"
s=p.read_text()
def edit(old,new):
    global s
    assert s.count(old)==1,(old[:100],s.count(old))
    s=s.replace(old,new,1)
edit('import kotlinx.coroutines.*','import kotlinx.coroutines.*\nimport kotlinx.coroutines.flow.collect')
edit('    var batchTotal by mutableIntStateOf(0); private set','''    var batchTotal by mutableIntStateOf(0); private set
    private val journalId=java.security.MessageDigest.getInstance("SHA-256")
        .digest((remote.pin+":"+remote.deviceId).toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
    private val journal=android.util.AtomicFile(File(c.noBackupFilesDir,"connect-queue-$journalId.json"))
    private var journalLoaded=false
    private var journalWorker:Job?=null
    private fun stage(root:File,name:String,receive:Boolean):File?=runCatching{
        require(ConnectRecoveryRules.stageName(name,receive))
        val candidate=File(root,name).canonicalFile
        require(candidate.parentFile==root.canonicalFile&&candidate.isFile)
        candidate
    }.getOrNull()
    // Secrets and offer URLs are deliberately not written to the journal.
    // Recreate an offer only from an authenticated live snapshot after reconnect.
    private fun queueJson():String {
        val out=org.json.JSONArray()
        uploads.filter{!it.done&&it.staged!=null}.forEach{row->
            out.put(JSONObject().put("key",row.key).put("id",row.id?:"").put("name",row.name).put("size",row.size)
                .put("stage",row.staged!!.name).put("registered",row.registered))
        }
        val ins=org.json.JSONArray()
        receiveQueue.forEach{row->
            val j=JSONObject().put("id",row.id).put("name",row.name).put("size",row.size)
            incoming?.takeIf{it.id==row.id&&!it.saved}?.let{j.put("stage",it.part.name).put("etag",it.etag?:"")}
            ins.put(j)
        }
        return JSONObject().put("uploads",out).put("receives",ins).toString()
    }
    private fun startJournal(){
        if(journalWorker!=null)return
        journalWorker=scope.launch{
            snapshotFlow{queueJson()}.collect{value->
                withContext(Dispatchers.IO){
                    runCatching{
                        val stream=journal.startWrite()
                        try{stream.write(value.toByteArray(Charsets.UTF_8));journal.finishWrite(stream)}
                        catch(e:Exception){journal.failWrite(stream);throw e}
                    }
                }
            }
        }
    }
    fun recoverQueue(offers:List<ConnectOfferPhase6>,cancelled:Set<String>){
        if(journalLoaded||working||!PairingRulesPhase1.validDeviceId(remote.deviceId))return
        journalLoaded=true
        scope.launch{
        val restored=withContext(Dispatchers.IO){
            runCatching{
                require(journal.baseFile.length()<=131072)
                JSONObject(journal.readFully().toString(Charsets.UTF_8))
            }.getOrDefault(JSONObject())
        }
        if(closed)return@launch
        val send=mutableListOf<Upload102>()
        val sendRows=restored.optJSONArray("uploads")
        if(sendRows!=null)for(i in 0 until minOf(sendRows.length(),ConnectRules102.MAX_FILES)){
            val j=sendRows.optJSONObject(i)?:continue
            val id=j.optString("id").takeIf{it.matches(Regex("[0-9a-f]{32}"))}
            if(id!=null&&id in cancelled)continue
            val size=j.optLong("size",-1)
            val key=j.optString("key")
            val name=j.optString("name")
            if(size !in 0..ConnectRules102.MAX_FILE||name.isBlank()||key.isBlank())continue
            val file=withContext(Dispatchers.IO){stage(cache,j.optString("stage"),false)}?:continue
            if(file.length()!=size)continue
            if(send.any{it.key==key||it.staged==file})continue
            send.add(Upload102(key,Uri.EMPTY,name,size,staged=file,id=id,registered=id!=null&&j.optBoolean("registered")))
        }
        val queued=mutableListOf<ConnectOfferPhase6>()
        var partial:Receive102?=null
        val receiveRows=restored.optJSONArray("receives")
        if(receiveRows!=null)for(i in 0 until minOf(receiveRows.length(),ConnectQueuePhase6.MAX_BATCH)){
            val j=receiveRows.optJSONObject(i)?:continue
            val id=j.optString("id")
            if(id in received||queued.any{it.id==id})continue
            val offer=offers.singleOrNull{it.id==id&&it.name==j.optString("name")&&it.size==j.optLong("size",-1)}?:continue
            if(j.has("stage")){
                val file=withContext(Dispatchers.IO){stage(FileLibrary.root(c),j.optString("stage"),true)}?:continue
                val tag=j.optString("etag").takeIf{it.isNotBlank()}
                val length=file.length()
                if(!ConnectRecoveryRules.validPartial(length,offer.size,tag)||partial!=null)continue
                partial=Receive102(offer.id,offer.name,offer.size,offer.path,file,tag,length)
            }
            queued.add(offer)
        }
        if(!working&&!closed){
            if(uploads.isEmpty()&&send.isNotEmpty()&&ConnectRules102.validSizes(send.map{it.size}))uploads=send
            if(receiveQueue.isEmpty()&&queued.isNotEmpty()){
                receiveQueue=queued;batchTotal=queued.size;incoming=partial
            }
            if(uploads.isNotEmpty()||receiveQueue.isNotEmpty())status="Recovered pending transfers. Tap Resume to continue."
        }
        if(!closed)startJournal()
        }
    }''')
edit('''        scope.launch(Dispatchers.IO){parts.forEach{it.delete()};scope.cancel()}''','''        scope.launch(Dispatchers.IO){
            journalWorker?.cancelAndJoin()
            journal.delete()
            parts.forEach{it.delete()}
            scope.cancel()
        }''')
p.write_text(s)
p=root/"RemoteConnect031.kt"
s=p.read_text()
edit('''            transfer?.reconcileQueue(ids,offers.map{it.id}.toSet())''','''            transfer?.recoverQueue(offers,ids)
            transfer?.reconcileQueue(ids,offers.map{it.id}.toSet())''')
p.write_text(s)
shutil.copyfile("patches/ConnectRecoveryRules.kt",root/"ConnectRecoveryRules.kt")
test=root.parents[3].parent/"test/java/com/ddownloader/app"
test.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/ConnectRecoveryRulesTest.kt",test/"ConnectRecoveryRulesTest.kt")
print("Connect Android queue recovery applied")
