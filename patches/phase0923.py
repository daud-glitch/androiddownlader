from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,a,b):
 p=root/file;s=p.read_text();assert a in s,(file,a[:100]);p.write_text(s.replace(a,b,1))
# Initialize and handle memory callbacks without touching persistent data.
edit('MainActivity.kt','class MainActivity : ComponentActivity() {','''class MainActivity : ComponentActivity() {
    override fun onTrimMemory(level:Int){super.onTrimMemory(level);Performance023.trim(this,level)}
    override fun onResume(){super.onResume();Performance023.foreground(this)}
''')
edit('MainActivity.kt','GestureSettings022()','GestureSettings022()\n                PerformancePanel023()')
edit('MainActivity.kt','val graph=remember(revision){DashboardPrefs.graph(c)}','''val performanceRevision by Performance023.revision.collectAsState()
    val profile=remember(performanceRevision){Performance023.profile(c)}
    val graph=remember(revision,profile){DashboardPrefs.graph(c)&&profile.chart}''')
# Make the chart toggle truthful when suppressed by a profile.
edit('MainActivity.kt','DashboardLayoutControls(mode,graph,{DashboardPrefs.setMode(c,it)},{DashboardPrefs.setGraph(c,it)})','DashboardLayoutControls(mode,graph,{DashboardPrefs.setMode(c,it)},{if(profile.chart)DashboardPrefs.setGraph(c,it)})\n                if(!profile.chart)Text("Speed chart disabled by performance profile",style=MaterialTheme.typography.bodySmall)')
# Retain only configured number of inactive views; keep active tab intact.
edit('Browser.kt','retained.dropLast(1).forEach(::dispose)','retained.dropLast((Performance023.profile(context).views-1).coerceAtLeast(0)).forEach(::dispose)')
edit('Browser.kt','    fun close() { saveTabs(); tabs.forEach(::dispose) }','''    fun trimViews(){tabs.filter{it.id!=selected&&it.view!=null}.dropLast((Performance023.profile(context).views-1).coerceAtLeast(0)).forEach(::dispose)}
    fun close() { saveTabs(); tabs.forEach(::dispose) }''')
edit('Browser.kt','    val tab = state.active ?: return','''    val performanceRevision by Performance023.revision.collectAsState()
    LaunchedEffect(performanceRevision){state.trimViews()}
    val tab = state.active ?: return''')
# Configure cache without allocating a zero-sized LruCache; suppress writes at zero budget.
edit('Library021.kt','    private val gate=Semaphore(2)','''    @Volatile private var budget=4*1024*1024
    fun configure(mib:Int){budget=mib.coerceIn(0,8)*1024*1024;if(budget==0)cache.evictAll() else cache.resize(budget)}
    fun clear(){cache.evictAll()}
    fun cachedBytes()=cache.size()
    private val gate=Semaphore(2)''')
edit('Library021.kt','if(bitmap!=null)cache.put(key,bitmap)','if(bitmap!=null&&budget>0)cache.put(key,bitmap)')
edit('Library021.kt','    val bitmap by produceState<Bitmap?>(null,f.path,f.lastModified(),enabled){\n        value=if(enabled)LibraryThumb021.get(f) else null','''    val c=LocalContext.current
    val revision by Performance023.revision.collectAsState()
    val profile=remember(revision){Performance023.profile(c)}
    val bitmap by produceState<Bitmap?>(null,f.path,f.lastModified(),enabled,profile){
        LibraryThumb021.configure(profile.cacheMiB)
        value=if(enabled&&profile.thumbnails)LibraryThumb021.get(f) else null''')
# Do not change the network polling safety checks; adjust only HTTP progress reporting interval and normalize rate.
edit('HttpEngine.kt','delay(1000);val now=bytes.get();Transfers.update(t.id,false){it.copy(bytes=now,speed=(now-previous).coerceAtLeast(0))};previous=now;onProgress()','''val interval=Performance023.profile(context).interval;val started=android.os.SystemClock.elapsedRealtime();delay(interval);val now=bytes.get();val elapsed=(android.os.SystemClock.elapsedRealtime()-started).coerceAtLeast(1);Transfers.update(t.id,false){it.copy(bytes=now,speed=((now-previous).coerceAtLeast(0).toDouble()*1000/elapsed).toLong())};previous=now;onProgress()''')
p=root/'PremiumVisuals.kt';s=p.read_text()
a='tween(if(ExtraPrefs.bool(androidx.compose.ui.platform.LocalContext.current,"ui_animation",false))400 else 0)'
if a not in s:
 a='tween(if(ExtraPrefs.bool(androidx.compose.ui.platform.LocalContext.current,"ui_animation",true))400 else 0)'
assert a in s
s=s.replace(a,'tween(if(Performance023.profile(androidx.compose.ui.platform.LocalContext.current).animations&&ExtraPrefs.bool(androidx.compose.ui.platform.LocalContext.current,"ui_animation",false))400 else 0)',1)
p.write_text(s)
p=root/'SettingsArchive.kt';s=p.read_text()
s=s.replace('"General" to "awake",','"General" to "awake performance_mode",',1)
s=s.replace('private fun validExtra(k:String,v:Any):Boolean{','private fun validExtra(k:String,v:Any):Boolean{\n        if(k=="performance_mode")return v is Int&&v in 0..3',1)
s=s.replace('DashboardPrefs.revision.value++;UiPrefs.version.value++','DashboardPrefs.revision.value++;UiPrefs.version.value++;Performance023.foreground(c);Performance023.revision.value++',1)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 46' in s;p.write_text(s.replace('versionCode = 46','versionCode = 47').replace('versionName = "0.9.22"','versionName = "0.9.23"'))
test=p.parent/'src/test/java/com/ddownloader/app/Performance023Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Performance023Test{
 @Test fun profiles(){
    assertEquals("Lite",PerformanceRules023.resolve(0,true,false).name)
    assertEquals("Balanced",PerformanceRules023.resolve(0,false,false).name)
    assertEquals(3,PerformanceRules023.resolve(3,false,false).views)
    assertEquals(0,PerformanceRules023.resolve(3,false,true).cacheMiB)
    assertEquals(2000L,PerformanceRules023.resolve(1,false,false).interval)
    assertFalse(PerformanceRules023.resolve(1,false,false).chart)
    assertTrue(PerformanceRules023.resolve(3,false,false).animations)
 }
}
''')
