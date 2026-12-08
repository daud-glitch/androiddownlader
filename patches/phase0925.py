from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,a,b):
 p=root/file;s=p.read_text();assert a in s,(file,a[:140]);p.write_text(s.replace(a,b,1))
# Attach ledger to actual HTTP engine payload accounting, not UI counters.
p=root/'HttpEngine.kt';s=p.read_text()
assert s.count('HttpBudget.record(context,n)')>=2
s=s.replace('HttpBudget.record(context,n)','HttpBudget.record(context,n);Stats025.payload(context,n)')
a='val elapsed=(android.os.SystemClock.elapsedRealtime()-started).coerceAtLeast(1);Transfers.update'
assert a in s
s=s.replace(a,'val elapsed=(android.os.SystemClock.elapsedRealtime()-started).coerceAtLeast(1);Stats025.sample(context,((now-previous).coerceAtLeast(0).toDouble()*1000/elapsed).toLong(),elapsed);Transfers.update',1)
p.write_text(s)
# Record terminal transitions synchronously after state persistence, including cancellation.
edit('Transfers.kt','mutable.value=mutable.value.map { if(it.id==id) change(it) else it }; if(persist) save()','val before=mutable.value.firstOrNull{it.id==id};mutable.value=mutable.value.map { if(it.id==id) change(it) else it }; if(persist) save();if(persist)mutable.value.firstOrNull{it.id==id}?.let{Stats025.outcome(appContext,before,it)}')
# Add dedicated drawer page, retain existing main navigation and existing dashboard.
edit('MainActivity.kt','Settings("Settings", Icons.Default.Settings)','Settings("Settings", Icons.Default.Settings), Statistics("Statistics",Icons.Default.BarChart)')
edit('MainActivity.kt','listOf(Page.Browser,Page.Files,Page.Settings,Page.Home).forEachIndexed','listOf(Page.Browser,Page.Files,Page.Settings,Page.Home,Page.Statistics).forEachIndexed')
edit('MainActivity.kt','listOf(3,6,0,8)[index]','listOf(3,6,0,8,9)[index]')
edit('MainActivity.kt','Page.Browser -> Unit','Page.Browser -> Unit\n                    Page.Statistics -> StatisticsPanel025()')
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 48' in s;p.write_text(s.replace('versionCode = 48','versionCode = 49').replace('versionName = "0.9.24"','versionName = "0.9.25"'))
test=p.parent/'src/test/java/com/ddownloader/app/Stats025Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate
class Stats025Test{
 @Test fun ranges(){
  val today=LocalDate.of(2026,12,8)
  assertEquals("2026-12-08",StatRules025.since(today,0))
  assertEquals("2026-12-02",StatRules025.since(today,1))
  assertEquals("2026-12-01",StatRules025.since(today,2))
 }
 @Test fun rate(){assertNull(StatRules025.success(0,0,0));assertEquals(75.0,StatRules025.success(3,1,0)!!,0.001)}
 @Test fun csvSafety(){assertTrue(StatRules025.csv("=1+1").contains("'=1+1"));assertEquals("\\"a,b\\"",StatRules025.csv("a,b"))}
}
''')
