from pathlib import Path
import shutil
root=next(Path("source").rglob("MainActivity.kt")).parent
def edit(name, changes):
    p=root/name
    s=p.read_text()
    for old,new in changes:
        assert s.count(old)==1,(name,old[:140],s.count(old))
        s=s.replace(old,new,1)
    p.write_text(s)
p=root/"ConnectTransfers102.kt"
s=p.read_text()
start=s.index("    fun receive(offer:JSONObject){")
end=s.index("    private suspend fun acknowledgeInternal",start)
s=s[:start]+'''    var receiveQueue by mutableStateOf<List<ConnectOfferPhase6>>(emptyList()); private set
    var batchTotal by mutableIntStateOf(0); private set

    fun receive(offer:JSONObject){
        if(working)return
        val row=ConnectQueuePhase6.offer(offer.optString("id"),offer.optString("name","File"),offer.optLong("size",-1),offer.optString("url"))
        if(row==null){status="This file offer is invalid. Refresh Connect and ask the PC to send it again.";return}
        if(row.id in received){acknowledge(row.id);return}
        if(receiveQueue.isNotEmpty()){status="Resume or discard the pending receive queue first.";return}
        receiveBatch(listOf(row),setOf(row.id))
    }
    fun receiveBatch(offers:List<ConnectOfferPhase6>,ids:Set<String>){
        if(working||closed)return
        if(receiveQueue.isNotEmpty()||incoming?.saved==false){status="Resume or discard the current receive first.";return}
        val selected=try{ConnectQueuePhase6.selected(offers,ids,received)}
        catch(e:IllegalArgumentException){status=e.message.orEmpty();return}
        receiveQueue=selected
        batchTotal=selected.size
        resumeReceiveQueue()
    }
    fun resumeReceiveQueue(){
        if(receiveQueue.isEmpty())return
        launch{
            while(receiveQueue.isNotEmpty()&&!pause.get()){
                val offer=receiveQueue.first()
                if(!receiveOne(offer))return@launch
                receiveQueue=ConnectQueuePhase6.removeFirst(receiveQueue,offer.id)
            }
            status=if(receiveQueue.isEmpty())"$batchTotal file(s) saved to Files" else "Receive paused. Tap Resume queue."
        }
    }
    private suspend fun receiveOne(offer:ConnectOfferPhase6):Boolean {
        val (id,name,size,path)=offer
        if(id in received){
            // If the previous acknowledgement failed, do not save another copy.
            acknowledgeInternal(id)
            return true
        }
        // Revalidate against an authenticated live list before using the offer key.
        // A removed, changed or revoked offer cannot start/resume from cached UI state.
        val current=withContext(Dispatchers.IO){
            val array=remote.api("list").optJSONArray("sent")
            if(array==null)emptyList() else (0 until array.length()).mapNotNull{i->
                array.optJSONObject(i)?.let{x->ConnectQueuePhase6.offer(x.optString("id"),x.optString("name","File"),x.optLong("size",-1),x.optString("url"))}
            }
        }
        require(ConnectQueuePhase6.stillOffered(offer,current)){"Offer changed or expired. Discard pending queue and ask PC to send again."}
        var row=incoming?.takeIf{it.id==id}?:withContext(Dispatchers.IO){Receive102(id,name,size,path,newPart())}
        require(row.size==size&&row.path==path&&row.name==name){"Offer changed. Discard partial receive and select again."}
        incoming=row
        withContext(Dispatchers.IO){
            val free=android.os.StatFs(cache.path).availableBytes
            require(ConnectQueuePhase6.enoughSpace(size,row.part.length(),free)){"Not enough free space for receive and final file."}
        }
        status="Receiving ${batchTotal-receiveQueue.size+1} of $batchTotal · $name"
        val finished=try{withContext(Dispatchers.IO){
            remote.readOffer(row.path,row.size,row.part,row.etag,pause){offset,etag,rate->
                row=row.copy(offset=offset,etag=etag,rate=rate)
                withContext(Dispatchers.Main.immediate){incoming=row}
            }
        }}catch(e:Exception){
            if(e is CancellationException)throw e
            incoming=row.copy(offset=withContext(Dispatchers.IO){row.part.length()},rate=0)
            throw e
        }
        if(!finished){incoming=row.copy(rate=0);status="Receive paused. Tap Resume queue.";return false}
        // The user explicitly selected this offer. Keep the partial until final local copy succeeds.
        val saved=withContext(Dispatchers.IO){FileLibrary.copy(c,name){FileInputStream(row.part)}}
        incoming=row.copy(saved=true,offset=size,rate=0)
        received=(listOf(id)+received.filter{it!=id}).take(50).toSet()
        storeList(ackKey,received.toList())
        log("Received · "+saved.name)
        withContext(Dispatchers.IO){row.part.delete()}
        try{acknowledgeInternal(id)}catch(e:Exception){
            if(e is CancellationException)throw e
            status="Saved locally. Tap Resume queue to acknowledge on PC."
            return false
        }
        return true
    }
'''+s[end:]
old='launch{withContext(Dispatchers.IO){incoming?.part?.delete()};incoming=null;status="Pending receive cleared."}'
assert s.count(old)==1
s=s.replace(old,'launch{withContext(Dispatchers.IO){incoming?.part?.delete()};incoming=null;receiveQueue=emptyList();batchTotal=0;status="Pending receive queue cleared. Saved files kept."}')
p.write_text(s)

edit("RemoteConnect031.kt",[
 ('internal class RemoteHttp102(val code:String,message:String):java.io.IOException(message)','internal class RemoteHttp102(val code:String,message:String,val statusCode:Int=0):java.io.IOException(message)'),
 ('throw RemoteHttp102(error.ifBlank{code.toString()},reason)','throw RemoteHttp102(error.ifBlank{code.toString()},reason,code)'),
 ('@Composable fun RemoteConnect031(onClose:()->Unit,modifier:Modifier=Modifier,embedded:Boolean=false){','@Composable fun RemoteConnect031(onClose:()->Unit,modifier:Modifier=Modifier,embedded:Boolean=false,onFiles:(()->Unit)?=null){'),
 ('    var connected by remember{mutableStateOf(false)}\n    var busy by remember{mutableStateOf(false)}\n    var data by remember{mutableStateOf(JSONObject())}',
  '    val client=RemoteSession031.client\n    var connected by remember(client){mutableStateOf(false)}\n    var revoked by remember(client){mutableStateOf(false)}\n    var refreshTick by remember(client){mutableIntStateOf(0)}\n    var busy by remember{mutableStateOf(false)}\n    var data by remember(client){mutableStateOf(JSONObject())}'),
 ('    val client=RemoteSession031.client\n    LaunchedEffect(Unit){','    LaunchedEffect(Unit){'),
 ('''    LaunchedEffect(client){
        connected=false
        var retry=2500L
        while(client!=null){
            if(!busy)try{data=withContext(Dispatchers.IO){client.api("list")};if(!connected)status="";connected=true;retry=2500L}catch(e:CancellationException){throw e}catch(e:Exception){connected=false;status=remoteFailure031(e);retry=(retry*2).coerceAtMost(30000L)}
            delay(retry)
        }
    }''','''    LaunchedEffect(client,refreshTick){
        if(client==null)return@LaunchedEffect
        var retry=2500L
        revoked=false
        while(true){
            if(!busy)try{
                data=withContext(Dispatchers.IO){client.api("list")}
                if(!connected)status=""
                connected=true;retry=2500L
            }catch(e:CancellationException){throw e}catch(e:Exception){
                connected=false;status=remoteFailure031(e)
                if(e is RemoteHttp102&&e.statusCode==401){revoked=true;data=JSONObject();break}
                retry=ConnectQueuePhase6.nextDelay(retry)
            }
            delay(retry)
        }
    }'''),
 ('    val files = data.optJSONArray("sent").rows()',
  '''    val files = if(connected)data.optJSONArray("sent").rows() else emptyList()
    val offers=files.mapNotNull{x->ConnectQueuePhase6.offer(x.optString("id"),x.optString("name","File"),x.optLong("size",-1),x.optString("url"))}
    var selectedOffers by remember(client){mutableStateOf(emptySet<String>())}
    var discardQueue by remember(client){mutableStateOf(false)}
    val selectable=offers.filter{it.id !in (transfer?.received.orEmpty())}
    val selectableIds=selectable.map{it.id}.toSet()
    LaunchedEffect(selectableIds){selectedOffers=selectedOffers.intersect(selectableIds)}
    if(discardQueue&&transfer!=null)AlertDialog(
        onDismissRequest={discardQueue=false},title={Text("Discard pending receives?")},
        text={Text("Unfinished local copies and the pending queue will be cleared. Files already saved will remain.")},
        confirmButton={TextButton(onClick={discardQueue=false;transfer.discardReceive()}){Text("Discard")}},
        dismissButton={TextButton(onClick={discardQueue=false}){Text("Keep queue")}}
    )'''),
 ('val approved=receive?.optBoolean("allowed")==true','val approved=connected&&receive?.optBoolean("allowed")==true'),
 ('else "Paired · reconnecting",connected)','else if(revoked)"Pairing revoked" else "Paired · reconnecting",connected)'),
 ('OutlinedButton(enabled=!busy,onClick={run{val d=client.api("list");withContextMain031{data=d}}},modifier=Modifier.weight(1f)){Text("Refresh")}',
  'OutlinedButton(enabled=!busy,onClick={refreshTick++},modifier=Modifier.weight(1f)){Text("Refresh")}' ),
 ('Button(enabled=!busy&&link.isNotBlank(),onClick=', 'Button(enabled=!busy&&connected&&link.isNotBlank(),onClick='),
 ('if(state!="Complete") OutlinedButton(enabled=!busy,onClick=', 'if(state!="Complete") OutlinedButton(enabled=!busy&&connected,onClick='),
 ('if(!approved)Text("On your PC: Options > Remote, select this phone, then Allow receiving.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)',
  'if(!connected)Text("Reconnect to your PC before sending.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant) else if(!approved)Text("On your PC: Options > Remote, select this phone, then Allow receiving.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)'),
 ('if(files.isEmpty())Text("No incoming offers",style=MaterialTheme.typography.bodyMedium)',
  '''if(!connected)Text("Reconnect to view incoming offers.",style=MaterialTheme.typography.bodyMedium)
                                else if(files.isEmpty())Text("No incoming offers",style=MaterialTheme.typography.bodyMedium)
                                if(transfer.receiveQueue.isNotEmpty()){
                                    val remaining=transfer.receiveQueue.size
                                    Text("${transfer.batchTotal-remaining} of ${transfer.batchTotal} files completed",style=MaterialTheme.typography.titleSmall)
                                    LinearProgressIndicator(progress={((transfer.batchTotal-remaining).toFloat()/transfer.batchTotal.coerceAtLeast(1)).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                                    transfer.receiveQueue.firstOrNull()?.let{Text(it.name,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)}
                                    transfer.incoming?.takeIf{it.id==transfer.receiveQueue.firstOrNull()?.id}?.let{row->
                                        LinearProgressIndicator(progress={if(row.saved)1f else VisualRules.fraction(row.offset,row.size)},modifier=Modifier.fillMaxWidth())
                                        Text(VisualRules.bytes(row.offset)+" / "+VisualRules.bytes(row.size)+if(row.rate>0)" · "+VisualRules.bytes(row.rate)+"/s" else "",style=MaterialTheme.typography.bodySmall)
                                    }
                                    if(!transfer.working){
                                        Button(enabled=connected,onClick={transfer.resumeReceiveQueue()},modifier=Modifier.fillMaxWidth()){Text("Resume queue")}
                                        TextButton(onClick={discardQueue=true}){Text("Discard pending queue")}
                                    }
                                }else if(selectable.isNotEmpty()){
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                        Text("${selectedOffers.size} selected",Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                                        TextButton(enabled=!transfer.working,onClick={selectedOffers=if(selectedOffers.isNotEmpty())emptySet() else selectable.take(ConnectQueuePhase6.MAX_BATCH).map{it.id}.toSet()}){Text(if(selectedOffers.isNotEmpty())"Clear" else "Select up to 20")}
                                    }
                                    Button(enabled=connected&&!transfer.working&&selectedOffers.isNotEmpty(),onClick={
                                        transfer.receiveBatch(selectable,selectedOffers);selectedOffers=emptySet()
                                    },modifier=Modifier.fillMaxWidth()){Text("Receive selected files")}
                                }'''),
 ('                                    val current=transfer.incoming?.takeIf{it.id==x.optString("id")}',
  '                                    val offer=offers.firstOrNull{it.id==x.optString("id")}\n                                    val current=transfer.incoming?.takeIf{it.id==x.optString("id")}'),
 ('''                                    Text(x.optString("name"),style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                                    Text(VisualRules.bytes(x.optLong("size")),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)''',
  '''                                    Row(verticalAlignment=Alignment.CenterVertically){
                                        if(offer!=null&&!saved&&transfer.receiveQueue.isEmpty())Checkbox(
                                            checked=offer.id in selectedOffers,
                                            onCheckedChange={checked->selectedOffers=if(checked&&selectedOffers.size<ConnectQueuePhase6.MAX_BATCH)selectedOffers+offer.id else selectedOffers-offer.id},
                                            enabled=!transfer.working&&(offer.id in selectedOffers||selectedOffers.size<ConnectQueuePhase6.MAX_BATCH)
                                        )
                                        Column(Modifier.weight(1f)){
                                            Text(x.optString("name"),style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                                            Text(VisualRules.bytes(x.optLong("size")),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                                        }
                                    }'''),
 ('''                                    OutlinedButton(enabled=!transfer.working&&connected,onClick={transfer.receive(x)},modifier=Modifier.fillMaxWidth()){
                                        Text(if(saved)"Done · acknowledge" else if(current!=null&&current.offset>0)"Resume receive" else "Receive file")
                                    }''',
  '''                                    if(offer==null)Text("Invalid offer · ask the PC to send again",style=MaterialTheme.typography.bodySmall,color=colors.error)
                                    else if(saved||transfer.receiveQueue.isEmpty())OutlinedButton(enabled=!transfer.working&&connected,onClick={transfer.receive(x);selectedOffers=emptySet()},modifier=Modifier.fillMaxWidth()){
                                        Text(if(saved)"Saved · acknowledge" else "Receive file")
                                    }'''),
 ('if(transfer.incoming?.saved==false&&!transfer.working)TextButton(onClick={transfer.discardReceive()}){Text("Discard partial receive")}',
  'if(onFiles!=null)TextButton(onClick=onFiles){Text("Open Files")}'),
])
edit("RemoteConnect031.kt",[
 ('''                    if(transfer!=null&&transfer.working&&panel!="Files")RemoteCard031{
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(transfer.status.ifBlank{"Transfer in progress"},style=MaterialTheme.typography.bodySmall)
                        TextButton(onClick={panel="Files"}){Text("View transfer")}
                    }''',
  '''                    if(transfer!=null&&transfer.status.isNotBlank())RemoteCard031{
                        if(transfer.working)LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(transfer.status,style=MaterialTheme.typography.bodyMedium)
                        if(transfer.working){
                            TextButton(onClick={transfer.pause()}){Text("Pause transfer")}
                            Text("Keep DDownloader running while files transfer.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                        }
                        if(panel!="Files")TextButton(onClick={panel="Files"}){Text("View transfer")}
                    }'''),
 ('''                            if(transfer.status.isNotBlank())RemoteCard031{
                                if(transfer.working)LinearProgressIndicator(Modifier.fillMaxWidth())
                                Text(transfer.status,style=MaterialTheme.typography.bodyMedium)
                                if(transfer.working){TextButton(onClick={transfer.pause()}){Text("Pause transfer")};Text("Keep DDownloader running while files transfer.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)}
                            }
''',''),
])
edit("MainActivity.kt",[
 ('Page.Connect -> RemoteConnect031(onClose={page=Page.Downloads},modifier=body,embedded=true)',
  'Page.Connect -> RemoteConnect031(onClose={page=Page.Downloads},modifier=body,embedded=true,onFiles={fileTool="";page=Page.Files})')
])
shutil.copyfile("patches/ConnectQueuePhase6.kt",root/"ConnectQueuePhase6.kt")
test_root=root.parents[3].parent/"test/java/com/ddownloader/app"
test_root.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/ConnectQueuePhase6Test.kt",test_root/"ConnectQueuePhase6Test.kt")
print("Phase 6 overlay applied:",root)
