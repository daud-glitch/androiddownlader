from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,pairs):
 p=root/file;s=p.read_text()
 for a,b in pairs:
  assert a in s,(file,a[:100])
  s=s.replace(a,b,1)
 p.write_text(s)
edit('MainActivity.kt',[
 ('Text("Manage notification channels, sound and vibration in Android settings.")','NotificationOptionsPanel()'),
 ('Text("Set start delay, Wi-Fi and charging conditions in the download editor. Recurring schedules are not yet available.")','SchedulerOptionsPanel()'),
 ('"Media Player" -> { SubtitleSettingsPanel();Text("Additional playback defaults are planned.") }','"Media Player" -> PlayerOptionsPanel()'),
])
edit('HttpEngine.kt',[
 ('internal fun transferEligible(context:Context,t:Transfer):Boolean {','internal fun transferEligible(context:Context,t:Transfer):Boolean {\n        if(!ScheduleWindow.allowed(context))return false'),
])
edit('DurableQueue.kt',[
 ('.setContentIntent(open).setOngoing(true).build()','.setContentIntent(open).setOngoing(true).apply{if(ExtraPrefs.bool(c,"notify_speed",true))setSubText((t.speed/1024).toString()+" KiB/s")}.build()'),
 ('            Result.success()\n        }catch(e:CancellationException)','            Transfers.tasks.value.firstOrNull{it.id==id&&it.state=="Completed"}?.let{TransferAlerts.terminal(c,it,true)}\n            Result.success()\n        }catch(e:CancellationException)'),
 ('if(retry)Result.retry() else Result.failure()','if(retry)Result.retry() else {Transfers.tasks.value.firstOrNull{it.id==id&&it.state=="Failed"}?.let{TransferAlerts.terminal(c,it,false)};Result.failure()}'),
])
edit('LibraryPlayerActivity.kt',[
 ('?:history.getLong("position:','?:if(!ExtraPrefs.bool(this,"player_resume",true))0L else history.getLong("position:'),
 ('p.prepare();p.playWhenReady=true','p.prepare();p.setPlaybackSpeed(ExtraPrefs.int(this,"player_speed",100,50,200)/100f);p.shuffleModeEnabled=ExtraPrefs.bool(this,"player_shuffle",false);p.repeatMode=if(ExtraPrefs.bool(this,"player_repeat",false))Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF;p.playWhenReady=true'),
 ('mutableStateOf(1f)','mutableStateOf(ExtraPrefs.int(this@LibraryPlayerActivity,"player_speed",100,50,200)/100f)'),
 ('player=p;setShowNextButton(true)','player=p;resizeMode=if(ExtraPrefs.bool(this@LibraryPlayerActivity,"player_fit",true))androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT else androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM;setShowNextButton(true)'),
])
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text().replace('versionCode = 26','versionCode = 27').replace('versionName = "0.9.10.1"','versionName = "0.9.11"');p.write_text(s)
