from pathlib import Path
root=next(Path('source').rglob('Transfers.kt')).parent
def edit(file,pairs):
 p=root/file
 s=p.read_text()
 for old,new in pairs:
  assert old in s,(file,old[:100])
  s=s.replace(old,new,1)
 p.write_text(s)
edit('Transfers.kt',[
 ('val priority:Int=1)','val priority:Int=1, val destination:String="", val exportUri:String="", val exportError:String="")'),
 ('j.optInt("priority",1).coerceIn(0,2))','j.optInt("priority",1).coerceIn(0,2),j.optString("destination"),j.optString("exportUri"),j.optString("exportError"))'),
 ('.put("priority",t.priority)','.put("priority",t.priority).put("destination",t.destination).put("exportUri",t.exportUri).put("exportError",t.exportError)'),
 ('priority=priority.coerceIn(0,2))','priority=priority.coerceIn(0,2),destination=DestinationPrefs.get(appContext))'),
 ('// A replacement may refer to different content. Never reuse old checkpoints.','''// Only query-token changes on the same HTTPS resource may retain checkpoints.
        // HttpEngine re-probes strong ETag, total size, range and segment layout before reuse.
        if(ResumeIdentity.sameResource(t.url,u.toString()) && ResumeIdentity.strongValidator(t.validator) && t.total>0 && File(directory(id),"layout").isFile){
            update(id){it.copy(url=u.toString(),state="Paused",speed=0,error="")}
            return
        }
        // A different resource must restart.'''),
])
edit('HttpEngine.kt',[
 ('validator=probe.getHeaderField("ETag")?.takeUnless{it.startsWith("W/") }?:""','validator=probe.getHeaderField("ETag")?.takeIf{ResumeIdentity.strongValidator(it)}?:""'),
 ('if(!segmented || checkpoint.takeIf{it.exists()}?.readText()!=layout)','if(!segmented || checkpoint.takeIf{it.exists()}?.readText()!=layout)'),
])
edit('DurableQueue.kt',[
 ('Transfers.update(id){if(it.state=="Active")it.copy(state="Completed",speed=0,actualHash=hash)else it}', '''val latest=Transfers.tasks.value.firstOrNull{it.id==id}?:t
            var exportUri=""
            var exportError=""
            if(latest.state=="Active" && latest.destination.isNotBlank()){
                try{exportUri=DestinationPrefs.export(c,latest)}
                catch(e:CancellationException){throw e}
                catch(e:Exception){exportError=e.message?:"Automatic export failed"}
            }
            Transfers.update(id){if(it.state=="Active")it.copy(state="Completed",speed=0,actualHash=hash,exportUri=exportUri,exportError=exportError)else it}'''),
])
edit('MainActivity.kt',[
 ('Text("Duplicate filenames are automatically numbered.")','Text("Duplicate filenames are automatically numbered.")\n                DestinationPanel()'),
 ('if(t.state=="Completed") ExportCompletedTransfer(t)','''if(t.state=="Completed"){
            if(t.exportUri.isNotBlank())Text("Automatically saved to selected folder")
            if(t.exportError.isNotBlank())Text("Automatic save failed: "+t.exportError+" — local file retained",color=MaterialTheme.colorScheme.error)
            ExportCompletedTransfer(t)
        }'''),
])
edit('HttpBudget.kt',[
 ('Existing partial data will be discarded to prevent mixing different files. The new link will be saved paused.','Compatible HTTPS checkpoints may be reused only after the server confirms the same strong ETag, size and byte ranges. Otherwise the download restarts. The new link is saved paused.'),
])
p=next(Path('source').rglob('app/build.gradle.kts'))
s=p.read_text().replace('versionCode = 21','versionCode = 22').replace('versionName = "0.9.8.1"','versionName = "0.9.8.2"')
p.write_text(s)
