from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,a,b):
 p=root/file;s=p.read_text();assert a in s,(file,a[:120]);p.write_text(s.replace(a,b,1))
p=root/'ExtraPrefs.kt';s=p.read_text()
i=s.index('@Composable internal fun ExtraNumber')
j=s.index('@Composable internal fun ExtraToggle',i)
s=s[:i]+'''@Composable internal fun ExtraNumber(label:String,k:String,d:Int,min:Int,max:Int){
    val c=LocalContext.current
    var value by remember(k){mutableIntStateOf(ExtraPrefs.int(c,k,d,min,max))}
    PresetNumber026(label,k,value,d,min,max){value=it;ExtraPrefs.put(c,k,it)}
}
'''+s[j:]
s=s.replace('Switch(value,{value=it;ExtraPrefs.put(c,k,it)})','Switch(value,{value=it;ExtraPrefs.put(c,k,it)},modifier=Modifier.semantics{contentDescription=label})')
s=s.replace('import androidx.compose.ui.unit.dp','import androidx.compose.ui.unit.dp\nimport androidx.compose.ui.semantics.semantics\nimport androidx.compose.ui.semantics.contentDescription')
p.write_text(s)
p=root/'AdvancedDownloadEditor.kt';s=p.read_text()
a='OutlinedTextField(delayText,{delayText=it},label={Text("Start delay (minutes)")},singleLine=true,supportingText={Text("0–10080")})'
assert a in s
s=s.replace(a,'PresetNumber026("Start delay","delay",delayText.toIntOrNull()?:0,0,0,10080){delayText=it.toString()}')
a='OutlinedTextField(limit,{limit=it},label={Text("Speed limit (KiB/s)")},singleLine=true,supportingText={Text("0 = unlimited")})'
assert a in s
s=s.replace(a,'PresetNumber026("Speed limit","default_task_limit",limit.toIntOrNull()?:0,0,0,100000){limit=it.toString()}')
s=s.replace('if(checking)LinearProgressIndicator(Modifier.fillMaxWidth())','if(checking){Text("Checking file metadata",modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite});LinearProgressIndicator(Modifier.fillMaxWidth())}')
s=s.replace('import androidx.compose.ui.unit.dp','import androidx.compose.ui.unit.dp\nimport androidx.compose.ui.semantics.*')
p.write_text(s)
p=root/'PremiumSettings.kt';s=p.read_text()
s=s.replace('import androidx.compose.ui.unit.dp','import androidx.compose.ui.unit.dp\nimport androidx.compose.ui.semantics.*')
s=s.replace('modifier=Modifier.fillMaxWidth()){\n            Row(Modifier.padding(horizontal=12.dp,vertical=12.dp)','modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).semantics{stateDescription=if(expanded)"Expanded" else "Collapsed"}){\n            Row(Modifier.padding(horizontal=12.dp,vertical=12.dp)',1)
s=s.replace('OutlinedButton(onClick={open=true}){Text(selected);','OutlinedButton(onClick={open=true},modifier=Modifier.heightIn(min=48.dp).semantics{contentDescription=label+": "+selected}){Text(selected);',1)
s=s.replace('Slider(value=draft.toFloat(),','Slider(modifier=Modifier.semantics{contentDescription=label},value=draft.toFloat(),',1)
p.write_text(s)
p=root/'MainActivity.kt';s=p.read_text()
a='    OutlinedTextField(search,{search=it;section=""}'
assert a in s
s=s.replace(a,'    SettingsIntro026()\n'+a,1)
s=s.replace('Text("No matching settings. Try speed, browser, storage or theme.",style=MaterialTheme.typography.bodyMedium)','Column{Text("No matching settings. Try speed, browser, storage or theme.",style=MaterialTheme.typography.bodyMedium);TextButton(onClick={search="";section=""}){Text("Clear search")}}',1)
p.write_text(s)
p=root/'Library021.kt';s=p.read_text().replace('contentDescription="File thumbnail"','contentDescription="Thumbnail of "+f.name');p.write_text(s)
p=root/'Bulk022.kt';s=p.read_text().replace('Checkbox(selected,{onSelect()})','Checkbox(selected,{onSelect()},modifier=Modifier.semantics{contentDescription="Select "+t.name})').replace('import androidx.compose.ui.unit.dp','import androidx.compose.ui.unit.dp\nimport androidx.compose.ui.semantics.*');p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 49' in s;p.write_text(s.replace('versionCode = 49','versionCode = 50').replace('versionName = "0.9.25"','versionName = "0.9.26"'))
test=p.parent/'src/test/java/com/ddownloader/app/Preset026Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Preset026Test{
 @Test fun validChoices(){
    val values=PresetRules026.options("default_task_limit",0,100000,0,777)
    assertTrue(777 in values);assertTrue(0 in values);assertTrue(values.all{it in 0..100000})
    assertEquals((0..23).toList(),PresetRules026.options("schedule_start",0,23,0,6))
    assertEquals("Unlimited",PresetRules026.display("default_task_limit",0))
    assertEquals("06:00",PresetRules026.display("schedule_start",6))
 }
}
''')
