from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,pairs):
 p=root/file;s=p.read_text()
 for a,b in pairs:
  assert a in s,(file,a[:100])
  s=s.replace(a,b,1)
 p.write_text(s)
edit('PlayerScheduleAlerts.kt',[
 ('ExtraToggle("Show speed in HTTP progress notification","notify_speed",true)','''ExtraToggle("Show speed in HTTP progress notification","notify_speed",true)
    ExtraToggle("Torrent completion alerts","notify_torrent_complete",true)
    ExtraToggle("Torrent failure alerts","notify_torrent_failed",true)
    ExtraToggle("Show HTTP pause action","notify_pause_action",true)'''),
 ('TextButton(onClick={Transfers.start(c)}){Text("Recheck queued downloads")}','TextButton(onClick={Transfers.start(c)}){Text("Recheck queued downloads")}\n    ScheduledTasksPanel()'),
 ('ExtraToggle("Resume saved playback position","player_resume",true)','ExtraToggle("Use external player for library audio/video","player_external",false)\n    ExtraToggle("Resume saved playback position","player_resume",true)'),
])
edit('DurableQueue.kt',[
 ('if(ExtraPrefs.bool(c,"notify_speed",true))setSubText((t.speed/1024).toString()+" KiB/s")','''if(ExtraPrefs.bool(c,"notify_speed",true))setSubText((t.speed/1024).toString()+" KiB/s")
                if(ExtraPrefs.bool(c,"notify_pause_action",true))addAction(Notification.Action.Builder(null,"Pause",TransferNotificationActions.action(c,t.id,"pause")).build())'''),
])
edit('TorrentService.kt',[
 ('TorrentStore.update(id){it.copy(state="Failed",details=e.message?:"Torrent failed")}','TorrentStore.update(id){it.copy(state="Failed",details=e.message?:"Torrent failed")};TorrentStore.tasks.value.firstOrNull{it.id==id}?.let{TransferNotificationActions.torrent(this@TorrentService,it,false)}'),
 ('TorrentStore.update(t.id){it.copy(state="Completed",progress=1f)};break','TorrentStore.update(t.id){it.copy(state="Completed",progress=1f)};TransferNotificationActions.torrent(this,t,true);break'),
])
edit('FileLibrary.kt',[
 ('fun play(f:File){val queue=','''fun play(f:File){
        if(ExtraPrefs.bool(c,"player_external",false)){
            runCatching{val u=FileLibrary.uri(c,f);val i=Intent(Intent.ACTION_VIEW).setDataAndType(u,FileLibrary.mime(f.name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.clipData=android.content.ClipData.newRawUri(f.name,u);c.startActivity(i)}.onFailure{message="No compatible external player"}
            return
        }
        val queue='''),
])
manifest=next(Path('source').rglob('app/src/main/AndroidManifest.xml'))
s=manifest.read_text()
assert '</application>' in s
s=s.replace('</application>','<receiver android:name="com.ddownloader.app.TransferActionReceiver" android:exported="false" /></application>')
manifest.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text().replace('versionCode = 27','versionCode = 28').replace('versionName = "0.9.11"','versionName = "0.9.11.1"');p.write_text(s)
