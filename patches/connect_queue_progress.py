from pathlib import Path
import shutil
root=next(Path("source").rglob("MainActivity.kt")).parent
p=root/"ConnectTransfers102.kt"
s=p.read_text()
def edit(old,new):
    global s
    assert s.count(old)==1,(old[:100],s.count(old))
    s=s.replace(old,new,1)
edit('    private val pause=AtomicBoolean(false)','''    private val pause=AtomicBoolean(false)
    private data class ProgressReport(val id:String,val bytes:Long,val state:String)
    private val progressReports=kotlinx.coroutines.channels.Channel<ProgressReport>(kotlinx.coroutines.channels.Channel.CONFLATED)
    // Serialized best-effort reports on a separate I/O coroutine. Never block the file reader.
    private val progressWorker=scope.launch(Dispatchers.IO){
        for(report in progressReports){
            try{
                remote.api("sent/progress",JSONObject().put("id",report.id).put("bytes",report.bytes).put("state",report.state))
            }catch(e:CancellationException){throw e}
            catch(_:Exception){/* Older or temporarily disconnected PCs keep normal transfers working. */}
        }
    }''')
edit('''        val current=withContext(Dispatchers.IO){
            val array=remote.api("list").optJSONArray("sent")
            if(array==null)emptyList() else (0 until array.length()).mapNotNull{i->
                array.optJSONObject(i)?.let{x->ConnectQueuePhase6.offer(x.optString("id"),x.optString("name","File"),x.optLong("size",-1),x.optString("url"))}
            }
        }''','''        val (current,supportsProgress)=withContext(Dispatchers.IO){
            val response=remote.api("list")
            val array=response.optJSONArray("sent")
            val offers=if(array==null)emptyList() else (0 until array.length()).mapNotNull{i->
                array.optJSONObject(i)?.let{x->ConnectQueuePhase6.offer(x.optString("id"),x.optString("name","File"),x.optLong("size",-1),x.optString("url"))}
            }
            offers to (response.optInt("progress_version")==1)
        }
        fun report(bytes:Long,state:String){
            if(supportsProgress)progressReports.trySend(ProgressReport(id,bytes,state))
        }''')
edit('''        val payloadStarted=System.nanoTime()
        val finished=try{withContext(Dispatchers.IO){''','''        val payloadStarted=System.nanoTime()
        var lastReport:Long?=null
        report(startOffset,"receiving")
        val finished=try{withContext(Dispatchers.IO){''')
edit('''                row=row.copy(offset=offset,etag=etag,rate=rate)
                withContext(Dispatchers.Main.immediate){incoming=row}''','''                row=row.copy(offset=offset,etag=etag,rate=rate)
                val now=System.nanoTime()
                if(ConnectProgressRules.shouldReport(lastReport,now,offset==size)){
                    report(offset,"receiving")
                    lastReport=now
                }
                withContext(Dispatchers.Main.immediate){incoming=row}''')
edit('''            incoming=row.copy(offset=endOffset,rate=0,timing=row.timing.payload(PerformanceRulesSprint3.measuredDelta(startOffset,endOffset),System.nanoTime()-payloadStarted))
            throw e''','''            incoming=row.copy(offset=endOffset,rate=0,timing=row.timing.payload(PerformanceRulesSprint3.measuredDelta(startOffset,endOffset),System.nanoTime()-payloadStarted))
            report(endOffset,"interrupted")
            throw e''')
edit('''        if(!finished){incoming=row.copy(rate=0);status="Receive paused. Tap Resume queue.";return false}''','''        if(!finished){report(endOffset,"paused");incoming=row.copy(rate=0);status="Receive paused. Tap Resume queue.";return false}
        report(endOffset,"finalizing")''')
edit('''        val saved=withContext(Dispatchers.IO){FileLibrary.finalizeReceive(c,row.part,name,size)}''','''        val saved=try{withContext(Dispatchers.IO){FileLibrary.finalizeReceive(c,row.part,name,size)}}
        catch(e:Exception){if(e !is CancellationException)report(endOffset,"interrupted");throw e}''')
edit('''        closed=true;pause.set(true);job?.cancel()''','''        closed=true;pause.set(true);job?.cancel()
        progressReports.close();progressWorker.cancel()''')
p.write_text(s)
shutil.copyfile("patches/ConnectProgressRules.kt",root/"ConnectProgressRules.kt")
test=root.parents[3].parent/"test/java/com/ddownloader/app"
test.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/ConnectProgressRulesTest.kt",test/"ConnectProgressRulesTest.kt")
print("Connect recipient progress applied")
