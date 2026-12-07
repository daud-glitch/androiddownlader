package com.ddownloader.app
import android.app.*
import android.content.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

class TransferActionReceiver:BroadcastReceiver(){
    override fun onReceive(c:Context,i:Intent){
        val id=i.getStringExtra("id")?:return
        val action=i.getStringExtra("action")?:return
        if(action!="pause"&&action!="resume")return
        Transfers.init(c)
        val t=Transfers.tasks.value.firstOrNull{it.id==id}?:return
        if(action=="pause"&&t.state in listOf("Active","Queued")){
            Transfers.start(c,"pause",id)
            TransferNotificationActions.paused(c,t)
        }else if(action=="resume"&&t.state=="Paused"){
            c.getSystemService(NotificationManager::class.java).cancel(TransferNotificationActions.pausedId(id))
            Transfers.start(c,"resume",id)
        }
    }
}
internal object TransferNotificationActions {
    fun pausedId(id:String)=id.hashCode() xor 0x20000000
    fun action(c:Context,id:String,action:String):PendingIntent{
        val intent=Intent(c,TransferActionReceiver::class.java).setData(android.net.Uri.parse("ddownloader://transfer/"+id+"/"+action)).putExtra("id",id).putExtra("action",action)
        return PendingIntent.getBroadcast(c,0,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    fun paused(c:Context,t:Transfer){
        val nm=c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("http_paused","Paused downloads",NotificationManager.IMPORTANCE_LOW))
        val n=Notification.Builder(c,"http_paused").setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(t.name).setContentText("Download paused").setAutoCancel(true).addAction(Notification.Action.Builder(null,"Resume",action(c,t.id,"resume")).build()).build()
        runCatching{nm.notify(pausedId(t.id),n)}
    }
    fun torrent(c:Context,t:TorrentTask,success:Boolean){
        if(!ExtraPrefs.bool(c,if(success)"notify_torrent_complete" else "notify_torrent_failed",true))return
        val nm=c.getSystemService(NotificationManager::class.java)
        val channel=if(success)"torrent_complete" else "torrent_failed"
        nm.createNotificationChannel(NotificationChannel(channel,if(success)"Completed torrents" else "Failed torrents",NotificationManager.IMPORTANCE_DEFAULT))
        val open=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        val n=Notification.Builder(c,channel).setSmallIcon(if(success)android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error).setContentTitle(if(success)"Torrent completed" else "Torrent failed").setContentText(t.files.firstOrNull()?:"Torrent "+t.id.take(8)).setContentIntent(open).setAutoCancel(true).build()
        runCatching{nm.notify(t.id.hashCode() xor 0x10000000,n)}
    }
}
@Composable internal fun ScheduledTasksPanel(){
    val c=LocalContext.current
    val tasks by Transfers.tasks.collectAsState()
    var selected by remember{mutableStateOf<String?>(null)}
    var delayMinutes by remember{mutableStateOf("0")}
    Text("Scheduled and waiting HTTP tasks",style=MaterialTheme.typography.titleMedium)
    val waiting=tasks.filter{it.state in listOf("Queued","Paused")}
    if(waiting.isEmpty())Text("No scheduled or paused tasks")
    waiting.forEach{t->
        key(t.id){OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
            Text(t.name,style=MaterialTheme.typography.titleSmall)
            Text(t.state+" · "+if(t.notBefore>System.currentTimeMillis())java.text.DateFormat.getDateTimeInstance().format(java.util.Date(t.notBefore)) else "Eligible when conditions allow")
            Row{TextButton(onClick={selected=t.id;delayMinutes="0"}){Text("Reschedule")};TextButton(onClick={Transfers.start(c,if(t.state=="Paused")"resume" else "pause",t.id)}){Text(if(t.state=="Paused")"Resume" else "Pause")}}
        }}}
    }
    selected?.let{id->
        val minutes=delayMinutes.toLongOrNull()
        AlertDialog(onDismissRequest={selected=null},title={Text("Reschedule download")},text={OutlinedTextField(delayMinutes,{delayMinutes=it},label={Text("Start delay in minutes (0–10080)")},singleLine=true)},confirmButton={TextButton(enabled=minutes!=null&&minutes in 0L..10080L,onClick={
            val task=Transfers.tasks.value.firstOrNull{it.id==id}
            if(task!=null&&task.state in listOf("Queued","Paused")){
                Transfers.update(id){it.copy(notBefore=System.currentTimeMillis()+(minutes?:0L)*60000L,state="Queued")}
                DurableQueue.enqueueAll(c,id)
            }
            selected=null
        }){Text("Save schedule")}},dismissButton={TextButton(onClick={selected=null}){Text("Cancel")}})
    }
}
