package com.ddownloader.app
import android.app.ActivityManager
import android.content.Context
import android.content.ComponentCallbacks2
import android.os.Debug
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow

internal data class PerformanceProfile023(val name:String,val views:Int,val cacheMiB:Int,val interval:Long,val chart:Boolean,val thumbnails:Boolean,val animations:Boolean)
internal object PerformanceRules023 {
    val profiles=listOf(
        PerformanceProfile023("Lite",1,0,2000L,false,false,false),
        PerformanceProfile023("Balanced",2,4,1000L,true,true,false),
        PerformanceProfile023("Enhanced",3,8,1000L,true,true,true)
    )
    fun resolve(mode:Int,lowRam:Boolean,pressure:Boolean):PerformanceProfile023 =
        if(pressure)profiles[0] else if(mode==0)profiles[if(lowRam)0 else 1] else profiles[(mode-1).coerceIn(0,2)]
}
internal object Performance023{
    val revision=MutableStateFlow(0)
    @Volatile private var pressure=false
    fun lowRam(c:Context)=c.getSystemService(ActivityManager::class.java).isLowRamDevice
    fun mode(c:Context)=ExtraPrefs.int(c,"performance_mode",0,0,3)
    fun profile(c:Context)=PerformanceRules023.resolve(mode(c),lowRam(c),pressure)
    fun set(c:Context,mode:Int){
        ExtraPrefs.put(c,"performance_mode",mode.coerceIn(0,3))
        pressure=false
        LibraryThumb021.configure(profile(c).cacheMiB)
        revision.value++
    }
    fun trim(c:Context,level:Int){
        LibraryThumb021.clear()
        if(level==ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW||level==ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL||level>=ComponentCallbacks2.TRIM_MEMORY_BACKGROUND){
            pressure=true
            LibraryThumb021.configure(0)
            revision.value++
        }
    }
    fun foreground(c:Context){
        if(pressure){
            val info=ActivityManager.MemoryInfo()
            c.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
            if(!info.lowMemory){pressure=false;revision.value++}
        }
        LibraryThumb021.configure(profile(c).cacheMiB)
    }
}
@Composable internal fun PerformancePanel023(){
    val c=LocalContext.current
    val revision by Performance023.revision.collectAsState()
    val mode=remember(revision){Performance023.mode(c)}
    val p=remember(revision){Performance023.profile(c)}
    val names=listOf("Auto (recommended)","Lite","Balanced","Enhanced")
    var snapshot by remember{mutableStateOf("")}
    Text("Performance mode",style=MaterialTheme.typography.titleMedium)
    SettingChoice("Profile",names[mode],names){Performance023.set(c,names.indexOf(it))}
    Text("Effective profile: "+p.name,style=MaterialTheme.typography.titleSmall)
    Text(if(Performance023.lowRam(c))"Android reports a low-RAM device." else "Android reports a standard-memory device.",style=MaterialTheme.typography.bodySmall)
    Text("Retained WebViews: "+p.views+" · Thumbnail cache: "+p.cacheMiB+" MiB")
    Text("Progress update target: "+p.interval+" ms")
    Text("Speed chart: "+if(p.chart)"Available" else "Disabled")
    Text("Thumbnails: "+if(p.thumbnails)"Available" else "Disabled")
    Text("Progress animations: "+if(p.animations)"Optional" else "Disabled")
    Text("Auto chooses Lite on low-RAM devices and Balanced elsewhere. Memory pressure temporarily limits features. Download connections, integrity checks and queue settings are unchanged.",style=MaterialTheme.typography.bodySmall)
    TextButton(onClick={
        val mem=Debug.MemoryInfo();Debug.getMemoryInfo(mem)
        val system=ActivityManager.MemoryInfo();c.getSystemService(ActivityManager::class.java).getMemoryInfo(system)
        snapshot="Process PSS: "+mem.totalPss+" KiB · Available device RAM: "+system.availMem/1048576+" MiB · Cached thumbnails: "+LibraryThumb021.cachedBytes()/1024+" KiB"
    }){Text("Collect memory snapshot")}
    if(snapshot.isNotBlank())Text(snapshot,style=MaterialTheme.typography.bodySmall)
    TextButton(onClick={LibraryThumb021.clear();snapshot="Thumbnail cache cleared. Downloaded files are unchanged."}){Text("Clear thumbnail cache")}
}
