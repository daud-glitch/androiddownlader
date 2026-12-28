from pathlib import Path
import shutil
root=next(Path('source').rglob('MainActivity.kt')).parent
path=root/'RemoteConnect031.kt'
s=path.read_text()
def edit(old,new):
    global s
    assert s.count(old)==1,(old[:120],s.count(old))
    s=s.replace(old,new,1)
edit('    var data by remember(client){mutableStateOf(JSONObject())}', '''    // Transfer state is independent of the heavier desktop download list.
    var data by remember(client){mutableStateOf(JSONObject())}
    var pcData by remember(client){mutableStateOf(JSONObject())}
    var syncMode by remember(client){mutableStateOf("")}
    var pcListError by remember(client){mutableStateOf("")}
    var panel by rememberSaveable{mutableStateOf("Files")}''')
start=s.index('    LaunchedEffect(client,refreshTick,visible){')
end=s.index('    androidx.activity.compose.BackHandler',start)
s=s[:start]+'''    LaunchedEffect(client,refreshTick,visible){
        if(client==null||!visible)return@LaunchedEffect
        var failures=0
        var authenticated=false
        var cursor=""
        var legacy=false
        var shortPolling=false
        while(true){
            if(!SyncRulesPhase2.active(visible,busy)){delay(250L);continue}
            try{
                if(!authenticated){
                    withContext(Dispatchers.IO){RemoteSession031.authenticate(context,client)}
                    authenticated=true
                }
                val result=withContext(Dispatchers.IO){
                    if(legacy)client.api("list") else {
                        try{client.api(SyncRulesPhase2.path(cursor,shortPolling))}
                        catch(e:RemoteHttp102){
                            if(!SyncRulesPhase2.legacy(e.statusCode))throw e
                            legacy=true
                            client.api("list")
                        }
                    }
                }
                if(!legacy){
                    val next=result.optString("revision")
                    require(result.optInt("protocol")==2&&SyncRulesPhase2.validCursor(next)&&result.optJSONArray("sent")!=null&&result.optJSONArray("incoming")!=null&&result.optJSONObject("receive")!=null){"Invalid PC sync snapshot"}
                    cursor=next
                }
                data=result
                if(legacy)pcData=result
                syncMode=if(legacy)"Compatible polling" else if(shortPolling)"Short polling" else "Live sync"
                if(!connected)status=""
                connected=true;rejected=false;failures=0
            }catch(e:CancellationException){throw e}catch(e:Exception){
                // Long poll transport timeout can use non-waiting snapshots, never downgrade auth.
                if(!legacy && generateSequence<Throwable>(e){it.cause}.take(8).any{it is java.net.SocketTimeoutException})shortPolling=true
                connected=false;authenticated=false;status=remoteFailure031(e)
                rejected=e is RemoteHttp102&&(PairingRulesPhase1.credentialRejected(e.statusCode,e.code)||e.code=="installation-conflict")
                data=JSONObject();pcData=JSONObject();cursor="";syncMode=""
                failures=(failures+1).coerceAtMost(3)
                if(!rejected && failures>=2 && !busy && transfer?.working!=true){
                    try{
                        val moved=reconnectAddressPhase1(context,client)
                        if(moved!=null){client.relocate(moved);failures=0;status="Paired PC found. Reconnecting…";continue}
                    }catch(e:CancellationException){throw e}catch(_:Exception){/* Fall back to saved address. */}
                }
            }
            delay(if(failures>0)PairingRulesPhase1.retryDelay(failures) else SyncRulesPhase2.nextDelay(legacy,shortPolling))
        }
    }
    // Only the PC downloads tab needs the desktop's full list; it cannot block the live feed.
    LaunchedEffect(client,refreshTick,visible,panel,connected,syncMode){
        if(client==null||!visible||panel!="PC downloads"||!connected||syncMode=="Compatible polling")return@LaunchedEffect
        while(true){
            if(!busy)try{
                pcData=withContext(Dispatchers.IO){client.api("list")}
                pcListError=""
            }catch(e:CancellationException){throw e}catch(e:Exception){
                pcListError=remoteFailure031(e)
                pcData=JSONObject()
            }
            delay(2500L)
        }
    }
'''+s[end:]
# Remove the previous declaration, leaving the declaration before both effects.
edit('    val approved=connected&&receive?.optBoolean("allowed")==true\n    var panel by rememberSaveable{mutableStateOf("Files")}', '    val approved=connected&&receive?.optBoolean("allowed")==true')
edit('val downloads = remember(data){data.optJSONArray("downloads").rows()}', 'val downloads = remember(pcData,connected){if(connected)pcData.optJSONArray("downloads").rows() else emptyList()}')
edit('val files = remember(data,connected){if(connected)data.optJSONArray("sent").rows() else emptyList()}', '''val files = remember(data,connected){if(connected)data.optJSONArray("sent").rows().distinctBy{it.optString("id")} else emptyList()}
    val serverOffsets=remember(data){data.optJSONArray("incoming").rows().associate{it.optString("id") to it.optLong("offset")}}''')
edit('if(connected) "Connected securely"', 'if(connected) "Connected securely · $syncMode"')
edit('                    if(downloads.isEmpty()) RemoteCard031{', '                    if(pcListError.isNotBlank())Text(pcListError,style=MaterialTheme.typography.bodySmall,color=colors.error)\n                    if(downloads.isEmpty()) RemoteCard031{')
edit('''                                transfer.uploads.forEach{row->
                                    Text(row.name''','''                                transfer.uploads.forEach{row->
                                    val acknowledged=SyncRulesPhase2.acknowledged(row.offset,row.id?.let{serverOffsets[it]},row.size)
                                    Text(row.name''')
edit('VisualRules.fraction(row.offset,row.size)},modifier=Modifier.fillMaxWidth().height(5.dp))', 'VisualRules.fraction(acknowledged,row.size)},modifier=Modifier.fillMaxWidth().height(5.dp))')
edit('"${VisualRules.bytes(row.offset)} / ${VisualRules.bytes(row.size)}"+if(row.rate>0)', '"${VisualRules.bytes(acknowledged)} / ${VisualRules.bytes(row.size)}"+if(row.rate>0)')
path.write_text(s)
shutil.copyfile(Path('patches/SyncRulesPhase2.kt'),root/'SyncRulesPhase2.kt')
test=root.parents[3].parent/'test/java/com/ddownloader/app'
test.mkdir(parents=True,exist_ok=True)
shutil.copyfile(Path('tests/SyncRulesPhase2Test.kt'),test/'SyncRulesPhase2Test.kt')
print('Connect reliability phase 2 applied')
