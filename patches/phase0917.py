from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
i=s.index('@Composable private fun DownloadsScreen(')
j=s.index('@Composable private fun SettingsScreen(',i)
part=s[i:j]
a='    val wide=androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=840\n    val rows=remember(filtered,wide){filtered.chunked(if(wide)2 else 1)}'
assert a in part
part=part.replace(a,'''    val revision by DashboardPrefs.revision.collectAsState()
    val appearance by AppearancePrefs.state.collectAsState()
    val mode=remember(revision,appearance){DashboardPrefs.mode(c)}
    val graph=remember(revision){DashboardPrefs.graph(c)}
    val columns=DashboardRules.columns(mode,androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp)
    val rows=remember(filtered,columns){filtered.chunked(columns)}''')
assert 'CompactTransferSummary(tasks)' in part
part=part.replace('CompactTransferSummary(tasks)','DashboardHeader(tasks,selected,onSelect,graph)\n                DashboardLayoutControls(mode,graph,{DashboardPrefs.setMode(c,it)},{DashboardPrefs.setGraph(c,it)})',1)
part=part.replace('row.forEach{t->Box(Modifier.weight(1f)){key(t.id){TransferCard(t)}}}\n                if(wide&&row.size==1)Spacer(Modifier.weight(1f))','row.forEach{t->Box(Modifier.weight(1f)){key(t.id){AdaptiveTransferTile(t,mode){TransferCard(t)}}}}\n                repeat(columns-row.size){Spacer(Modifier.weight(1f))}')
s=s[:i]+part+s[j:];p.write_text(s)
p=root/'AppearanceOptions.kt';s=p.read_text()
a='Row{Text("Compact download cards",Modifier.weight(1f));Switch(v.compact,{AppearancePrefs.save(c,v.copy(compact=it))})}'
assert a in s
s=s.replace(a,'''val dashboardRevision by DashboardPrefs.revision.collectAsState()
    val layout=remember(dashboardRevision,v){DashboardPrefs.mode(c)}
    SettingChoice("Download layout",layout,listOf("Compact","Detailed","Grid")){DashboardPrefs.setMode(c,it)}
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("Show active speed chart",Modifier.weight(1f));Switch(remember(dashboardRevision){DashboardPrefs.graph(c)},{DashboardPrefs.setGraph(c,it)})}''')
s=s.replace('AppearancePrefs.save(c,AppearanceOptions())','AppearancePrefs.save(c,AppearanceOptions());DashboardPrefs.setMode(c,"Compact");DashboardPrefs.setGraph(c,true)')
p.write_text(s)
p=root/'SettingsArchive.kt';s=p.read_text()
# Preserve dashboard settings in the existing allowlisted extra preferences when those keys are present.
s=s.replace('private val boolKeys=("','private val boolKeys=("dashboard_graph ',1)
s=s.replace('private val intKeys=("','private val intKeys=("dashboard_layout ',1)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 40' in s;p.write_text(s.replace('versionCode = 40','versionCode = 41').replace('versionName = "0.9.16"','versionName = "0.9.17"'))
test=p.parent/'src/test/java/com/ddownloader/app/Dashboard017Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Dashboard017Test {
    @Test fun layoutColumns(){
        assertEquals(1,DashboardRules.columns("Compact",360))
        assertEquals(2,DashboardRules.columns("Detailed",840))
        assertEquals(1,DashboardRules.columns("Grid",320))
        assertEquals(2,DashboardRules.columns("Grid",390))
        assertEquals(3,DashboardRules.columns("Grid",700))
    }
    @Test fun eta(){
        assertEquals(4L,DashboardRules.eta(100,90,3))
        assertEquals(1L,DashboardRules.eta(100,99,500))
        assertNull(DashboardRules.eta(-1,10,5))
        assertNull(DashboardRules.eta(100,100,5))
        assertNull(DashboardRules.eta(100,10,0))
    }
}
''')
