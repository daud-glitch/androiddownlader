package com.ddownloader.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.ContentValues
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

internal data class StatDay025(val day:String,val wifi:Long,val mobile:Long,val other:Long,val millis:Long,val peak:Long){
    val bytes get()=wifi+mobile+other
}
internal data class StatEvent025(val id:String,val day:String,val name:String,val category:String,val state:String,val bytes:Long)
internal data class StatSnapshot025(val days:List<StatDay025>,val events:List<StatEvent025>,val library:Long){
    val bytes get()=days.sumOf{it.bytes}
    val completed get()=events.count{it.state=="Completed"}
    val failed get()=events.count{it.state=="Failed"}
    val cancelled get()=events.count{it.state=="Cancelled"}
}
internal object StatRules025{
    fun since(today:LocalDate,range:Int):String=when(range){0->today.toString();1->today.minusDays(6).toString();2->today.withDayOfMonth(1).toString();else->"0000-01-01"}
    fun success(done:Int,failed:Int,cancelled:Int):Double?=(done+failed+cancelled).let{if(it==0)null else done*100.0/it}
    fun csv(s:String):String {
        val safe=if(s.trimStart().firstOrNull() in listOf('=','+','-','@','\t','\r'))"'"+s else s
        return "\""+safe.replace("\"","\"\"")+"\""
    }
}
private class StatDb025(c:Context):SQLiteOpenHelper(c,"download_statistics.db",null,1){
    override fun onCreate(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE daily(day TEXT PRIMARY KEY,wifi INTEGER NOT NULL DEFAULT 0,mobile INTEGER NOT NULL DEFAULT 0,other INTEGER NOT NULL DEFAULT 0,millis INTEGER NOT NULL DEFAULT 0,peak INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE outcomes(id TEXT PRIMARY KEY,day TEXT NOT NULL,name TEXT NOT NULL,category TEXT NOT NULL,state TEXT NOT NULL,bytes INTEGER NOT NULL)")
    }
    override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){}
}
internal object Stats025{
    private var helper:StatDb025?=null
    @Synchronized private fun db(c:Context):SQLiteDatabase{
        val h=helper?:StatDb025(c.applicationContext).also{helper=it}
        return h.writableDatabase
    }
    // Count HTTP payload observed at engine write sites, not estimated network billing.
    private var day=""
    private var wifi=0L
    private var mobile=0L
    private var other=0L
    private var millis=0L
    private var peak=0L
    private var lastFlush=0L
    private var lastNetwork=0L
    private var network="other"
    @Synchronized fun payload(c:Context,n:Int){
        if(n<=0)return
        val date=LocalDate.now().toString()
        if(day.isNotEmpty()&&day!=date)flush(c)
        day=date
        val now=android.os.SystemClock.elapsedRealtime()
        if(lastNetwork==0L||now-lastNetwork>=1000){
            lastNetwork=now
            network=runCatching{
                val cm=c.getSystemService(ConnectivityManager::class.java)
                val caps=cm.getNetworkCapabilities(cm.activeNetwork)
                when{caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true->"wifi";caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)==true->"mobile";else->"other"}
            }.getOrDefault("other")
        }
        when(network){"wifi"->wifi+=n;"mobile"->mobile+=n;else->other+=n}
        if(now-lastFlush>=15000)flush(c)
    }
    @Synchronized fun sample(c:Context,speed:Long,elapsed:Long){
        val date=LocalDate.now().toString()
        if(day.isNotEmpty()&&day!=date)flush(c)
        day=date
        if(speed>0){millis+=elapsed.coerceIn(0,10000);peak=maxOf(peak,speed)}
    }
    @Synchronized fun flush(c:Context){
        if(day.isEmpty())return
        try{
            val d=db(c)
            d.execSQL("INSERT OR IGNORE INTO daily(day) VALUES(?)",arrayOf<Any>(day))
            d.execSQL("UPDATE daily SET wifi=wifi+?,mobile=mobile+?,other=other+?,millis=millis+?,peak=MAX(peak,?) WHERE day=?",arrayOf<Any>(wifi,mobile,other,millis,peak,day))
            wifi=0;mobile=0;other=0;millis=0;peak=0
            lastFlush=android.os.SystemClock.elapsedRealtime()
        }catch(_:Exception){/* statistics must never interrupt a download */}
    }
    @Synchronized fun outcome(c:Context,before:Transfer?,after:Transfer){
        if(after.state !in listOf("Completed","Failed","Cancelled")||before?.state==after.state)return
        flush(c)
        runCatching{
            val values=ContentValues().apply{
                put("id",after.id);put("day",LocalDate.now().toString());put("name",after.name);put("category",LibraryRules.category(after.name));put("state",after.state);put("bytes",after.bytes.coerceAtLeast(0))
            }
            db(c).insertWithOnConflict("outcomes",null,values,SQLiteDatabase.CONFLICT_REPLACE)
        }
    }
    @Synchronized fun snapshot(c:Context,from:String):StatSnapshot025{
        flush(c)
        val d=db(c)
        val days=mutableListOf<StatDay025>()
        d.rawQuery("SELECT day,wifi,mobile,other,millis,peak FROM daily WHERE day>=? ORDER BY day",arrayOf(from)).use{r->while(r.moveToNext())days.add(StatDay025(r.getString(0),r.getLong(1),r.getLong(2),r.getLong(3),r.getLong(4),r.getLong(5)))}
        val events=mutableListOf<StatEvent025>()
        d.rawQuery("SELECT id,day,name,category,state,bytes FROM outcomes WHERE day>=? ORDER BY day DESC,id",arrayOf(from)).use{r->while(r.moveToNext())events.add(StatEvent025(r.getString(0),r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getLong(5)))}
        return StatSnapshot025(days,events,FileLibrary.list(c).sumOf{it.length()})
    }
    @Synchronized fun reset(c:Context){
        val d=db(c)
        d.beginTransaction()
        try{d.delete("daily",null,null);d.delete("outcomes",null,null);d.setTransactionSuccessful()}finally{d.endTransaction()}
        wifi=0;mobile=0;other=0;millis=0;peak=0;day=""
    }
    fun export(s:StatSnapshot025,json:Boolean):String{
        if(json){
            return JSONObject().put("schema",1).put("scope","HTTP payload and latest terminal outcome per task since tracking began")
                .put("days",JSONArray(s.days.map{JSONObject().put("day",it.day).put("wifiBytes",it.wifi).put("mobileBytes",it.mobile).put("otherBytes",it.other).put("sampledTransferMillis",it.millis).put("peakBytesPerSecond",it.peak)}))
                .put("outcomes",JSONArray(s.events.map{JSONObject().put("day",it.day).put("name",it.name).put("category",it.category).put("state",it.state).put("bytes",it.bytes)})).toString(2)
        }
        return buildString{
            append("record,date,name,category,state,bytes,wifi_bytes,mobile_bytes,other_bytes,sampled_transfer_ms,peak_bytes_per_second\n")
            s.days.forEach{append("daily,"+it.day+",,,,"+it.bytes+","+it.wifi+","+it.mobile+","+it.other+","+it.millis+","+it.peak+"\n")}
            s.events.forEach{append("outcome,"+it.day+","+StatRules025.csv(it.name)+","+StatRules025.csv(it.category)+","+it.state+","+it.bytes+",,,,,\n")}
        }
    }
}
@Composable internal fun StatisticsPanel025(){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var range by remember{mutableIntStateOf(1)}
    var snap by remember{mutableStateOf<StatSnapshot025?>(null)}
    var refresh by remember{mutableIntStateOf(0)}
    var query by remember{mutableStateOf("")}
    var limit by remember(range,query){mutableIntStateOf(40)}
    var message by remember{mutableStateOf("")}
    var reset by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    val csv=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){u->
        val data=snap;if(u!=null&&data!=null)scope.launch{try{withContext(Dispatchers.IO){c.contentResolver.openOutputStream(u,"w")?.use{it.write(Stats025.export(data,false).toByteArray())}?:error("No output")};message="CSV exported"}catch(e:CancellationException){throw e}catch(e:Exception){message="Export failed"}}
    }
    val json=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){u->
        val data=snap;if(u!=null&&data!=null)scope.launch{try{withContext(Dispatchers.IO){c.contentResolver.openOutputStream(u,"w")?.use{it.write(Stats025.export(data,true).toByteArray())}?:error("No output")};message="JSON exported"}catch(e:CancellationException){throw e}catch(e:Exception){message="Export failed"}}
    }
    LaunchedEffect(range,refresh){
        busy=true
        try{snap=withContext(Dispatchers.IO){Stats025.snapshot(c,StatRules025.since(LocalDate.now(),range))}}
        catch(e:CancellationException){throw e}catch(e:Exception){message="Statistics unavailable"}finally{busy=false}
    }
    Text("Download statistics",style=MaterialTheme.typography.headlineSmall)
    val ranges=listOf("Today","Last 7 days","This month","All time")
    SettingChoice("Date range",ranges[range],ranges){range=ranges.indexOf(it)}
    Text("Local HTTP statistics recorded from v0.9.25 onward. No reconstructed history or external tracking.",style=MaterialTheme.typography.bodySmall)
    TextButton(onClick={refresh++},enabled=!busy){Text("Refresh statistics")}
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    snap?.let{s->
        Card(Modifier.fillMaxWidth(),shape=CardShape019()){
            Column(Modifier.padding(CardPadding019()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("HTTP payload received",style=MaterialTheme.typography.labelMedium)
                Text(VisualRules.bytes(s.bytes),style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.primary)
                Text("Completed "+s.completed+" · Failed "+s.failed+" · Cancelled "+s.cancelled)
                Text("Success rate: "+(StatRules025.success(s.completed,s.failed,s.cancelled)?.let{"%.1f%%".format(it)}?:"Not available"))
                Text("Peak sampled transfer speed: "+VisualRules.bytes(s.days.maxOfOrNull{it.peak}?:0)+"/s")
                val ms=s.days.sumOf{it.millis}
                Text("Approx. payload per sampled transfer-second: "+if(ms>0)VisualRules.bytes((s.bytes.toDouble()*1000/ms).toLong())+"/s" else "Not available")
            }
        }
        Text("Daily download volume",style=MaterialTheme.typography.titleMedium)
        val max=s.days.maxOfOrNull{it.bytes}?.coerceAtLeast(1)?:1
        s.days.takeLast(31).forEach{d->
            Row{Text(d.day,Modifier.weight(1f));Text(VisualRules.bytes(d.bytes))}
            LinearProgressIndicator(progress={(d.bytes.toDouble()/max).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
        }
        if(s.days.isEmpty())Text("No recorded activity")
        Text("Network payload estimate",style=MaterialTheme.typography.titleMedium)
        listOf("Wi-Fi" to s.days.sumOf{it.wifi},"Mobile" to s.days.sumOf{it.mobile},"Other / unknown" to s.days.sumOf{it.other}).forEach{(label,value)->Row{Text(label,Modifier.weight(1f));Text(VisualRules.bytes(value))}}
        Text("Network attribution samples the active network; excludes protocol overhead and is not carrier billing.",style=MaterialTheme.typography.bodySmall)
        Text("Completed file categories",style=MaterialTheme.typography.titleMedium)
        s.events.filter{it.state=="Completed"}.groupingBy{it.category}.eachCount().entries.sortedByDescending{it.value}.forEach{(category,count)->Row{Text(category,Modifier.weight(1f));Text(count.toString())}}
        Text("Managed library storage: "+VisualRules.bytes(s.library))
        Text("History — latest terminal outcome per task",style=MaterialTheme.typography.titleMedium)
        OutlinedTextField(query,{query=it},label={Text("Search history")},modifier=Modifier.fillMaxWidth(),singleLine=true)
        val matches=s.events.filter{it.name.contains(query,true)||it.state.contains(query,true)}
        matches.take(limit).forEach{event->
            HorizontalDivider()
            Text(event.name,maxLines=2,style=MaterialTheme.typography.titleSmall)
            Text(event.day+" · "+event.state+" · "+VisualRules.bytes(event.bytes),style=MaterialTheme.typography.bodySmall)
        }
        if(matches.size>limit)TextButton(onClick={limit+=40}){Text("Show more")}
        Row{TextButton(enabled=!busy,onClick={csv.launch("DDownloader-statistics.csv")}){Text("Export CSV")};TextButton(enabled=!busy,onClick={json.launch("DDownloader-statistics.json")}){Text("Export JSON")}}
    }
    TextButton(enabled=!busy,onClick={reset=true}){Text("Reset statistics",color=MaterialTheme.colorScheme.error)}
    if(reset)AlertDialog(onDismissRequest={reset=false},title={Text("Reset statistics?")},text={Text("Delete recorded statistics and outcome history only. Downloads and files remain intact.")},confirmButton={TextButton(onClick={reset=false;scope.launch{try{withContext(Dispatchers.IO){Stats025.reset(c)};refresh++;message="Statistics reset"}catch(e:CancellationException){throw e}catch(e:Exception){message="Reset failed"}}}){Text("Reset")}},dismissButton={TextButton(onClick={reset=false}){Text("Cancel")}})
    if(message.isNotBlank())Text(message)
}
