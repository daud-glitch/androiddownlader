package com.ddownloader.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

// Mirrors the private Windows 1.0.2 receiving API. The server is authoritative.
internal object ConnectRules102 {
    const val CHUNK=2*1024*1024
    const val MAX_FILE=512L*1024*1024
    const val MAX_SESSION=1024L*1024*1024
    const val MAX_FILES=20
    fun validSizes(sizes:List<Long>)=sizes.isNotEmpty()&&sizes.size<=MAX_FILES&&sizes.all{it in 0..MAX_FILE}&&sizes.sum()<=MAX_SESSION
    fun nextOffset(start:Long,count:Int,response:Long,total:Long):Long {
        require(start in 0..total&&count in 1..CHUNK&&count.toLong()<=total-start&&response==start+count){"Invalid offset returned by PC"}
        return response
    }
    fun transferId(id:String):String {
        require(id.matches(Regex("[0-9a-f]{32}"))){"Invalid transfer ID"}
        return id
    }
    // Windows emits "get/<id>/<key>/<name>" (relative to its root). Older clients may
    // provide a leading slash. Normalize only this exact route, never an arbitrary URL.
    fun offerPath(id:String,raw:String):String? {
        if(!id.matches(Regex("[0-9a-f]{16}")))return null
        val path=if(raw.startsWith("get/"))"/"+raw else raw
        val match=Regex("^/get/([0-9a-f]{16})/([0-9a-f]{32})/((?:[A-Za-z0-9._~-]|%[0-9A-Fa-f]{2})+)$").matchEntire(path)?:return null
        if(match.groupValues[1]!=id)return null
        val segment=match.groupValues[3]
        if(segment=="."||segment==".."||segment.contains(Regex("%(?:2[fF]|5[cC]|00|0[dD]|0[aA])")))return null
        // Reject a percent-encoded dot traversal segment, while accepting normal names with spaces/Unicode.
        val dots=segment.replace(Regex("%2[eE]"),".")
        if(dots=="."||dots=="..")return null
        return path
    }
    fun rangeMatches(header:String?,offset:Long,total:Long):Boolean {
        return offset in 0 until total && header=="bytes $offset-${total-1}/$total"
    }
}

internal data class Upload102(
    val key:String,val uri:Uri,val name:String,val size:Long,
    val staged:File?=null,val id:String?=null,val offset:Long=0,val rate:Long=0,val done:Boolean=false
)
internal data class Receive102(val id:String,val name:String,val size:Long,val path:String,val part:File,val etag:String?=null,val offset:Long=0,val rate:Long=0,val saved:Boolean=false)

// Lives only in this app process; no tokens or file content are sent outside the pinned PC.
// Leaving the Connect tab does not interrupt a transfer. The OS may stop the process in background.
internal class ConnectTransfers102(context:Context,private val remote:Remote031) {
    private val c=context.applicationContext
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val pause=AtomicBoolean(false)
    private val cache=File(c.cacheDir,"connect-v102")
    private val prefs=c.getSharedPreferences("connect_history_v102",Context.MODE_PRIVATE)
    private val historyKey="history_"+remote.pin.take(32)
    private val ackKey="ack_"+remote.pin.take(32)
    private fun loadList(key:String):List<String> = runCatching {
        val a=org.json.JSONArray(prefs.getString(key,"[]"))
        (0 until a.length()).mapNotNull{a.optString(it).takeIf{v->v.isNotBlank()}}.take(50)
    }.getOrDefault(emptyList())
    private fun storeList(key:String,values:List<String>){prefs.edit().putString(key,org.json.JSONArray(values).toString()).apply()}
    var uploads by mutableStateOf<List<Upload102>>(emptyList()); private set
    var incoming by mutableStateOf<Receive102?>(null); private set
    var received by mutableStateOf<Set<String>>(loadList(ackKey).toSet()); private set
    var history by mutableStateOf<List<String>>(loadList(historyKey).take(30)); private set
    var working by mutableStateOf(false); private set
    var status by mutableStateOf(""); private set
    private var job:Job?=null
    private var closed=false

    init {
        scope.launch(Dispatchers.IO){
            // A crash/restart cannot keep a transfer alive; remove only our own old cache parts.
            val oldest=System.currentTimeMillis()-24L*60*60*1000
            cache.listFiles()?.filter{it.isFile&&it.name.startsWith("ddm-")&&it.name.endsWith(".part")&&it.lastModified()<oldest}?.forEach{it.delete()}
        }
    }
    private fun log(message:String){history=(listOf(message)+history).take(30);storeList(historyKey,history)}
    fun clearHistory(){history=emptyList();storeList(historyKey,history)}
    private fun newPart():File {
        check(cache.mkdirs()||cache.isDirectory){"Cannot open private transfer cache"}
        return File.createTempFile("ddm-", ".part",cache)
    }
    private fun launch(block:suspend ()->Unit){
        if(working||closed)return
        working=true;pause.set(false);status=""
        job=scope.launch{
            try{block()}
            catch(e:CancellationException){throw e}
            catch(e:Exception){status=e.message?.take(180)?:"Transfer interrupted. Retry when the PC is available."}
            finally{uploads=uploads.map{it.copy(rate=0)};incoming=incoming?.copy(rate=0);working=false}
        }
    }
    private fun setUpload(entry:Upload102){uploads=uploads.map{if(it.key==entry.key)entry else it}}
    fun choose(uris:List<Uri>){
        if(uris.isEmpty()||working)return
        if(uploads.any{!it.done&&it.id!=null}){status="Finish or cancel the pending files first.";return}
        launch{
            val entries=withContext(Dispatchers.IO){
                require(uris.size<=ConnectRules102.MAX_FILES){"Choose up to 20 files."}
                uris.distinct().map{uri->
                    var name="File"
                    var size=-1L
                    c.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE),null,null,null)?.use{
                        if(it.moveToFirst()){name=it.getString(0)?:"File";if(!it.isNull(1))size=it.getLong(1)}
                    }
                    if(size<0)size=c.contentResolver.openAssetFileDescriptor(uri,"r")?.use{it.length}?:-1
                    require(size>=0){"Cannot determine size of $name. Choose a local file."}
                    val safe=LibraryRules.safeName(name).map{if(it in listOf(':','<','>','|','?','*','"')) '_' else it}.joinToString("").take(100)
                    require(safe.isNotBlank()){"Invalid file name"}
                    Upload102(UUID.randomUUID().toString(),uri,safe,size)
                }.also{require(ConnectRules102.validSizes(it.map{row->row.size})){"Up to 512 MiB per file and 1 GiB per approval."}}
            }
            withContext(Dispatchers.IO){uploads.forEach{it.staged?.delete()}}
            uploads=entries
            status="${entries.size} selected · tap Send files"
        }
    }
    fun send(){
        if(uploads.none{!it.done})return
        launch{
            status="Sending selected files…"
            for(original in uploads.filter{!it.done}){
                if(pause.get())break
                sendOne(original)
            }
            status=if(pause.get())"Paused. Tap Resume to continue." else "Files received by your PC."
        }
    }
    private suspend fun sendOne(original:Upload102)=withContext(Dispatchers.IO){
        var row=original
        suspend fun update(value:Upload102){row=value;withContext(Dispatchers.Main.immediate){setUpload(value)}}
        // Snapshot the selected document before sending. A changed source/URI cannot corrupt resume.
        if(row.staged==null){
            val file=newPart()
            try{
                require(android.os.StatFs(cache.path).availableBytes>=row.size){"Not enough free space for temporary file snapshot."}
                c.contentResolver.openInputStream(row.uri)?.use{input->
                    file.outputStream().use{out->
                        var total=0L;val buf=ByteArray(64*1024)
                        while(true){
                            ensureActive()
                            if(pause.get())break
                            val n=input.read(buf);if(n<0)break
                            total+=n;require(total<=row.size){"Selected file changed size."}
                            out.write(buf,0,n)
                        }
                    }
                }?:error("Cannot open selected file")
                if(pause.get()){file.delete();return@withContext}
                require(file.length()==row.size){"Selected file changed size."}
                update(row.copy(staged=file))
            }catch(e:Exception){file.delete();throw e}
        }
        if(row.id==null){
            val a=remote.api("receive/start",JSONObject().put("name",row.name).put("size",row.size))
            require(a.getLong("offset")==0L){"Invalid initial offset"}
            update(row.copy(id=ConnectRules102.transferId(a.getString("id")),offset=0))
        }else{
            val id=ConnectRules102.transferId(row.id!!)
            try{
                val offset=remote.api("receive/offset?id=$id").getLong("offset")
                require(offset in 0..row.size){"Invalid resume offset"}
                update(row.copy(offset=offset))
            }catch(e:RemoteHttp102){
                if(e.code!="transfer-not-found")throw e
                // The acknowledgement of finish may have been lost.
                try{remote.api("receive/finish",JSONObject().put("id",id))}
                catch(finish:RemoteHttp102){
                    if(finish.code=="transfer-not-found"){
                        update(row.copy(id=null,offset=0,rate=0))
                        throw IOException("Previous session ended. Tap Send files to start this file again.")
                    }
                    throw finish
                }
                row.staged?.delete();update(row.copy(done=true,offset=row.size,staged=null,rate=0))
                withContext(Dispatchers.Main.immediate){log("Sent · "+row.name)}
                return@withContext
            }
        }
        val id=ConnectRules102.transferId(row.id!!)
        val file=row.staged?:error("Missing staged file")
        val buf=ByteArray(ConnectRules102.CHUNK)
        java.io.RandomAccessFile(file,"r").use{source->
            source.seek(row.offset)
            while(row.offset<row.size&&!pause.get()){
                ensureActive()
                val length=minOf(buf.size.toLong(),row.size-row.offset).toInt()
                source.readFully(buf,0,length)
                val before=System.nanoTime()
                val response=remote.binary("receive/chunk?id=$id&offset=${row.offset}",buf,length)
                val next=ConnectRules102.nextOffset(row.offset,length,response.getLong("offset"),row.size)
                val rate=(length*1_000_000_000.0/(System.nanoTime()-before).coerceAtLeast(1)).toLong()
                update(row.copy(offset=next,rate=rate))
            }
        }
        if(pause.get()){update(row.copy(rate=0));return@withContext}
        remote.api("receive/finish",JSONObject().put("id",id))
        file.delete();update(row.copy(done=true,offset=row.size,staged=null,rate=0))
        withContext(Dispatchers.Main.immediate){log("Sent · "+row.name)}
    }
    fun pause(){if(working){pause.set(true);status="Stopping after current data block…"}}
    fun discardUploads(){
        if(working)return
        launch{
            for(row in uploads.filter{!it.done}){
                val id=row.id
                if(id!=null)try{withContext(Dispatchers.IO){remote.api("receive/cancel",JSONObject().put("id",ConnectRules102.transferId(id)))}}
                catch(e:RemoteHttp102){if(e.code !in listOf("receive-not-approved","transfer-not-found"))throw e}
                withContext(Dispatchers.IO){row.staged?.delete()}
                uploads=uploads.filterNot{it.key==row.key}
            }
            status="Pending sends cleared."
        }
    }

    fun receive(offer:JSONObject){
        if(working)return
        val id=offer.optString("id")
        val size=offer.optLong("size",-1)
        val path=ConnectRules102.offerPath(id,offer.optString("url"))
        val name=offer.optString("name","File")
        if(size<0||path==null){status="This file offer is invalid. Refresh Connect and ask the PC to send it again.";return}
        if(id in received){acknowledge(id);return}
        if(incoming!=null&&incoming?.id!=id&&!incoming!!.saved){status="Resume or discard the current receive first.";return}
        launch{
            var row=incoming?.takeIf{it.id==id}?:withContext(Dispatchers.IO){Receive102(id,name,size,path,newPart())}
            if(row.saved){acknowledgeInternal(id);return@launch}
            require(row.size==size && row.path==path){"Offer changed. Discard partial receive and choose it again."}
            incoming=row // retain the part for cleanup/retry, including insufficient storage errors
            withContext(Dispatchers.IO){
                val free=android.os.StatFs(cache.path).availableBytes
                require(size<=free && size-row.part.length()<=free-size){"Not enough free space for receive and final file."}
            }
            status="Receiving into Files…"
            val finished=withContext(Dispatchers.IO){
                remote.readOffer(row.path,row.size,row.part,row.etag,pause){offset,etag,rate->
                    row=row.copy(offset=offset,etag=etag,rate=rate)
                    withContext(Dispatchers.Main.immediate){incoming=row}
                }
            }
            if(!finished){incoming=row.copy(rate=0);status="Receive paused. Tap Resume to continue.";return@launch}
            val saved=withContext(Dispatchers.IO){FileLibrary.copy(c,name){FileInputStream(row.part)}}
            withContext(Dispatchers.IO){row.part.delete()}
            incoming=row.copy(saved=true,offset=size,rate=0)
            received=(listOf(id)+received.filter{it!=id}).take(50).toSet();storeList(ackKey,received.toList())
            log("Received · "+saved.name)
            status="Saved to Files"
            try{acknowledgeInternal(id)}catch(e:Exception){if(e is CancellationException)throw e;status="Saved locally. Refresh and tap Done to acknowledge on PC."}
        }
    }
    private suspend fun acknowledgeInternal(id:String){
        withContext(Dispatchers.IO){remote.api("sent/done",JSONObject().put("id",id))}
        status="Saved to Files"
    }
    private fun acknowledge(id:String){launch{acknowledgeInternal(id)}}
    fun discardReceive(){
        if(working)return
        launch{withContext(Dispatchers.IO){incoming?.part?.delete()};incoming=null;status="Pending receive cleared."}
    }
    fun close(){
        closed=true;pause.set(true);job?.cancel()
        // Staged copies are inside our own temporary directory only.
        val parts=uploads.mapNotNull{it.staged}+listOfNotNull(incoming?.part)
        scope.launch(Dispatchers.IO){parts.forEach{it.delete()};scope.cancel()}
    }
}

internal object ConnectTransferSession102{
    private var owner:Remote031?=null
    private var state:ConnectTransfers102?=null
    fun of(context:Context,remote:Remote031?):ConnectTransfers102?{
        if(owner!==remote){state?.close();owner=remote;state=remote?.let{ConnectTransfers102(context,it)}}
        return state
    }
}
