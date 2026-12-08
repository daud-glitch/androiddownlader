package com.ddownloader.app
import android.app.*
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import java.util.concurrent.atomic.AtomicBoolean

internal object NotificationRules024{
    fun percent(bytes:Long,total:Long):Int?=if(total>0)((bytes.toDouble()/total)*100).coerceIn(0.0,100.0).toInt()else null
    fun retry(state:String)=state=="Failed"
}
internal object WidgetLaunch024{
    const val ADD="com.ddownloader.app.widget.ADD"
    val requests=MutableStateFlow(0)
    fun consume(i:Intent?){if(i?.action==ADD){i.action=null;requests.value++}}
}
internal object WidgetUpdates024{
    private val started=AtomicBoolean(false)
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
    private var last=0L
    private var lastSignature=""
    fun start(c:Context){
        val app=c.applicationContext
        if(!started.compareAndSet(false,true))return
        scope.launch{
            Transfers.tasks.collect{tasks->
                val signature=tasks.groupingBy{it.state}.eachCount().toSortedMap().toString()
                val now=SystemClock.elapsedRealtime()
                if(signature!=lastSignature||now-last>=15000L){
                    lastSignature=signature;last=now
                    Notification024.summary(app)
                    refresh(app)
                }
            }
        }
    }
    fun refresh(c:Context){
        val manager=AppWidgetManager.getInstance(c)
        listOf(CompactWidget024::class.java to false,DashboardWidget024::class.java to true).forEach{(cls,large)->
            val ids=manager.getAppWidgetIds(ComponentName(c,cls))
            if(ids.isNotEmpty())runCatching{render(c,manager,ids,large)}
        }
    }
    fun render(c:Context,m:AppWidgetManager,ids:IntArray,large:Boolean){
        val tasks=Transfers.tasks.value
        val active=tasks.filter{it.state=="Active"}
        val speed=active.sumOf{it.speed.coerceAtLeast(0)}
        val open=PendingIntent.getActivity(c,240,Intent(c,MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val add=PendingIntent.getActivity(c,241,Intent(c,MainActivity::class.java).setAction(WidgetLaunch024.ADD).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val views=RemoteViews(c.packageName,if(large)R.layout.dd_widget_dashboard else R.layout.dd_widget_compact)
        views.setTextViewText(R.id.widget_active,active.size.toString()+" active")
        views.setTextViewText(R.id.widget_speed,VisualRules.bytes(speed)+"/s")
        views.setOnClickPendingIntent(R.id.widget_root,open)
        views.setOnClickPendingIntent(R.id.widget_add,add)
        if(large){
            views.setTextViewText(R.id.widget_counts,tasks.count{it.state=="Queued"}.toString()+" queued · "+tasks.count{it.state=="Completed"}+" done")
            val known=active.filter{it.total>0}
            val percent=if(known.isEmpty())0 else (known.sumOf{it.bytes.toDouble()}/known.sumOf{it.total.toDouble()}*100).coerceIn(0.0,100.0).toInt()
            views.setProgressBar(R.id.widget_progress,100,percent,active.isNotEmpty()&&known.size!=active.size)
        }
        m.updateAppWidget(ids,views)
    }
}
class CompactWidget024:AppWidgetProvider(){
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){Transfers.init(c);WidgetUpdates024.render(c,m,ids,false)}
}
class DashboardWidget024:AppWidgetProvider(){
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){Transfers.init(c);WidgetUpdates024.render(c,m,ids,true)}
}
internal object Notification024{
    fun decorate(c:Context,b:Notification.Builder,t:Transfer):Notification.Builder{
        val percent=NotificationRules024.percent(t.bytes,t.total)
        val eta=DashboardRules.eta(t.total,t.bytes,t.speed)
        val description=VisualRules.bytes(t.bytes)+(if(t.total>0)" / "+VisualRules.bytes(t.total) else "")+
            (if(ExtraPrefs.bool(c,"notify_speed",true))" · "+VisualRules.bytes(t.speed)+"/s" else "")+
            (if(ExtraPrefs.bool(c,"notify_eta",true)&&eta!=null)" · "+DashboardRules.duration(eta)+" left" else "")
        b.setContentText(description).setStyle(Notification.BigTextStyle().bigText(description)).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setProgress(100,percent?:0,percent==null)
        if(ExtraPrefs.bool(c,"notify_group",true))b.setGroup("dd_http_active")
        return b
    }
    fun summary(c:Context){
        val nm=c.getSystemService(NotificationManager::class.java)
        val active=Transfers.tasks.value.count{it.state=="Active"}
        if(active<2||!ExtraPrefs.bool(c,"notify_group",true)){nm.cancel(242);return}
        nm.createNotificationChannel(NotificationChannel("dd_summary","Download summaries",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(c,242,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        runCatching{nm.notify(242,Notification.Builder(c,"dd_summary").setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("DDownloader").setContentText("$active active downloads").setGroup("dd_http_active").setGroupSummary(true).setOnlyAlertOnce(true).setContentIntent(open).build())}
    }
}
@Composable internal fun WidgetNotificationPanel024(){
    val c=LocalContext.current
    ExtraToggle("Show estimated remaining time","notify_eta",true)
    ExtraToggle("Show retry action on failure","notify_retry",true)
    TextButton(onClick={c.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,c.packageName))}){Text("Android notification settings")}
    Text("Home screen widgets",style=MaterialTheme.typography.titleMedium)
    Text("Add DDownloader Compact (2 × 2) or Dashboard (4 × 2) from your launcher's widget picker. Updates follow transfers; Android may delay background refreshes.",style=MaterialTheme.typography.bodySmall)
    TextButton(onClick={WidgetUpdates024.refresh(c)}){Text("Refresh installed widgets")}
}
