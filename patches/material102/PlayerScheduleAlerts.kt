package com.ddownloader.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime

internal object TransferAlerts {
    fun terminal(c:Context,t:Transfer,success:Boolean){
        if(!ExtraPrefs.bool(c,if(success)"notify_complete" else "notify_failed",true))return
        val nm=c.getSystemService(NotificationManager::class.java)
        val channel=if(success)"http_complete" else "http_failed"
        nm.createNotificationChannel(NotificationChannel(channel,if(success)"Completed downloads" else "Failed downloads",NotificationManager.IMPORTANCE_DEFAULT))
        val open=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        val builder=Notification.Builder(c,channel).setSmallIcon(if(success)android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error)
            .setContentTitle(if(success)"Download completed" else "Download failed").setContentText(t.name).setContentIntent(open).setAutoCancel(true)
        if(!success&&ExtraPrefs.bool(c,"notify_retry",true))builder.addAction(Notification.Action.Builder(null,"Retry",TransferNotificationActions.action(c,t.id,"retry")).build())
        builder.setVisibility(Notification.VISIBILITY_PRIVATE)
        runCatching{nm.notify(t.id.hashCode() xor 0x40000000,builder.build())}
    }
}
internal object ScheduleWindow {
    fun allowed(c:Context):Boolean {
        val minBattery=ExtraPrefs.int(c,"schedule_battery",0,0,100)
        val bm=c.getSystemService(BatteryManager::class.java)
        val level=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if(minBattery>0&&(level<0||level<minBattery))return false
        if(!ExtraPrefs.bool(c,"schedule_window",false))return true
        val now=LocalDateTime.now()
        val start=ExtraPrefs.int(c,"schedule_start",0,0,23)
        val stop=ExtraPrefs.int(c,"schedule_stop",6,0,23)
        val mask=ExtraPrefs.int(c,"schedule_days",127,1,127)
        return allows(now.dayOfWeek.value,now.hour,start,stop,mask)
    }
    fun allows(day:Int,hour:Int,start:Int,stop:Int,mask:Int):Boolean{
        val owner=if(start>stop&&hour<stop)if(day==1)7 else day-1 else day
        val inWindow=if(start==stop)true else if(start<stop)hour in start until stop else hour>=start||hour<stop
        return inWindow&&(mask and (1 shl (owner-1)))!=0
    }
}
@Composable internal fun NotificationOptionsPanel(){
    ExtraToggle("Completed HTTP download alerts","notify_complete",true)
    ExtraToggle("Failed HTTP download alerts","notify_failed",true)
    ExtraToggle("Group HTTP result notifications","notify_group",true)
    ExtraToggle("Show speed in HTTP progress notification","notify_speed",true)
    ExtraToggle("Torrent completion alerts","notify_torrent_complete",true)
    ExtraToggle("Torrent failure alerts","notify_torrent_failed",true)
    ExtraToggle("Show HTTP pause action","notify_pause_action",true)
    WidgetNotificationPanel024()
    Text("Android controls notification sound and vibration. Required foreground-service notifications remain visible.",style=MaterialTheme.typography.bodySmall)
}
@Composable internal fun SchedulerOptionsPanel(){
    val c=LocalContext.current
    ExtraToggle("Enable recurring HTTP download window","schedule_window",false)
    val uxRevision by SettingsUX027.revision.collectAsState()
    val scheduled=remember(uxRevision){ExtraPrefs.bool(c,"schedule_window",false)}
    if(scheduled){
    ExtraNumber("Start hour (local time, 0–23)","schedule_start",0,0,23)
    ExtraNumber("Stop hour (local time, 0–23)","schedule_stop",6,0,23)
    var mask by remember{mutableIntStateOf(ExtraPrefs.int(c,"schedule_days",127,1,127))}
    Text("Allowed start days")
    listOf("Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday").forEachIndexed{i,d->Row{Checkbox(checked=(mask and (1 shl i))!=0,onCheckedChange={on->val next=if(on)mask or (1 shl i) else mask and (1 shl i).inv();if(next!=0){mask=next;ExtraPrefs.put(c,"schedule_days",mask)}});Text(d,Modifier.padding(top=12.dp))}}
    Text("Overnight windows belong to their start day. Equal hours mean all day. HTTP transfers wait outside allowed windows and retry through WorkManager; exact start times are not guaranteed.",style=MaterialTheme.typography.bodySmall)
    }else Text("Enable recurring window to configure hours and days. Saved values are retained.",style=MaterialTheme.typography.bodySmall)
    ExtraNumber("Minimum battery percentage (0 disabled)","schedule_battery",0,0,100)
    TextButton(onClick={Transfers.start(c)}){Text("Recheck queued downloads")}
    ScheduledTasksPanel()
}
@Composable internal fun PlayerOptionsPanel(){
    val c=LocalContext.current
    var speed by remember{mutableIntStateOf(ExtraPrefs.int(c,"player_speed",100,50,200))}
    val speeds=listOf(50,75,100,125,150,200)
    SettingChoice("Playback speed",(speed/100f).toString()+"x",speeds.map{(it/100f).toString()+"x"}){label->
        speed=speeds.first{(it/100f).toString()+"x"==label};ExtraPrefs.put(c,"player_speed",speed)
    }
    ExtraToggle("Resume saved playback position","player_resume",true)
    ExtraToggle("Shuffle playlist","player_shuffle",false)
    ExtraToggle("Repeat playlist","player_repeat",false)
    ExtraToggle("Fit video to screen (off: fill)","player_fit",true)
    SubtitleSettingsPanel()
}
