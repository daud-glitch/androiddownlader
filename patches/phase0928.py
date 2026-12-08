from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,a,b):
 p=root/file;s=p.read_text();assert a in s,(file,a[:120]);p.write_text(s.replace(a,b,1))
# Responsive setting rows; use actual available constraints, including font scale.
p=root/'PremiumSettings.kt';s=p.read_text()
i=s.index('@Composable internal fun SettingChoice(');j=s.index('@Composable internal fun SettingsSlider(',i)
s=s[:i]+'''@Composable internal fun SettingChoice(label:String,selected:String,options:List<String>,onSelect:(String)->Unit){
    var open by remember{mutableStateOf(false)}
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val availableWidth=maxWidth
        val stack=PolishRules028.stacked(availableWidth.value.toInt(),androidx.compose.ui.platform.LocalDensity.current.fontScale)
        val chooser:@Composable ()->Unit={
            Box{
                OutlinedButton(onClick={open=true},modifier=Modifier.heightIn(min=48.dp).semantics{contentDescription=label+": "+selected}){
                    Text(selected,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Icon(Icons.Default.ArrowDropDown,null)
                }
                DropdownMenu(expanded=open,onDismissRequest={open=false}){
                    options.forEach{option->DropdownMenuItem(text={Text(option)},onClick={open=false;onSelect(option)},trailingIcon={if(option==selected)Icon(Icons.Default.Check,null)})}
                }
            }
        }
        if(stack)Column(verticalArrangement=Arrangement.spacedBy(4.dp)){Text(label,style=MaterialTheme.typography.bodyMedium);chooser()}
        else Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
            Box(Modifier.widthIn(max=availableWidth*0.58f)){chooser()}
        }
    }
}
'''+s[j:]
s=s.replace('Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){content()}','Column(Modifier.fillMaxWidth().padding(CardPadding019()),verticalArrangement=Arrangement.spacedBy(8.dp)){content()}')
p.write_text(s)
# Make dependent controls retain saved values while unavailable.
p=root/'ExtraPrefs.kt';s=p.read_text()
s=s.replace('var value by remember(k){mutableStateOf(ExtraPrefs.bool(c,k,d))}','val revision by SettingsUX027.revision.collectAsState()\n    val value=remember(k,revision){ExtraPrefs.bool(c,k,d)}')
s=s.replace('Switch(value,{value=it;ExtraPrefs.put(c,k,it);SettingsUX027.changed(c,label)}','Switch(value,{ExtraPrefs.put(c,k,it);SettingsUX027.changed(c,label)}')
p.write_text(s)
p=root/'PlayerScheduleAlerts.kt';s=p.read_text()
a='    ExtraNumber("Start hour (local time, 0–23)","schedule_start",0,0,23)'
b='    TextButton(onClick={Transfers.start(c)})'
assert a in s and b in s
i=s.index(a);j=s.index(b,i)
section=s[i:j]
battery='    ExtraNumber("Minimum battery percentage (0 disabled)","schedule_battery",0,0,100)\n'
assert battery in section
section=section.replace(battery,'')
s=s[:i]+'''    val uxRevision by SettingsUX027.revision.collectAsState()
    val scheduled=remember(uxRevision){ExtraPrefs.bool(c,"schedule_window",false)}
    if(scheduled){
'''+section+'''    }else Text("Enable recurring window to configure hours and days. Saved values are retained.",style=MaterialTheme.typography.bodySmall)
'''+battery+s[j:]
p.write_text(s)
p=root/'WidgetNotification024.kt';s=p.read_text()
a='    ExtraToggle("Show retry action on failure","notify_retry",true)'
assert a in s
s=s.replace(a,'''    val rev by SettingsUX027.revision.collectAsState()
    if(remember(rev){ExtraPrefs.bool(c,"notify_failed",true)})ExtraToggle("Show retry action on failure","notify_retry",true)
    else Text("Retry notification action requires failure alerts.",style=MaterialTheme.typography.bodySmall)''')
p.write_text(s)
p=root/'SettingsUX026.kt';s=p.read_text()
a='        Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){'
assert a in s
s=s.replace(a,a+'\n            val help=PolishRules028.help(key)\n            if(help.isNotBlank())Text(help,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(bottom=8.dp))',1)
p.write_text(s)
p=root/'AdvancedDownloadEditor.kt';s=p.read_text()
s=s.replace('if(checking){Text("Checking file metadata",modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite});LinearProgressIndicator(Modifier.fillMaxWidth())}','if(checking)Feedback028("Checking file metadata","Reading file type and size.",loading=true)')
s=s.replace('if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)','if(message.isNotBlank())Feedback028("Download options",message)')
s=s.replace('Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal=18.dp))','Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal=12.dp))')
p.write_text(s)
p=root/'MainActivity.kt';s=p.read_text()
s=s.replace('No matching settings. Try speed, browser, storage or theme.','No matching settings. Try speed, browser, storage or theme.')
s=s.replace('Column{Text("No matching settings. Try speed, browser, storage or theme.",style=MaterialTheme.typography.bodyMedium);TextButton','Column{Feedback028("No matching settings","Try speed, browser, storage or theme.");TextButton')
s=s.replace('notice?.let { message -> AlertDialog(onDismissRequest = { notice = null }, title = { Text("DDownloader") }, text = { Text(message) }, confirmButton = { TextButton(onClick = { notice = null }) { Text("Close") } }) }','notice?.let { message -> AlertDialog(onDismissRequest = { notice = null }, shape=CardShape019(), title = { Text("DDownloader") }, text = { Text(message) }, confirmButton = { TextButton(onClick = { notice = null },modifier=Modifier.heightIn(min=48.dp)) { Text("Close") } }) }')
p.write_text(s)
p=root/'AdvancedStyle019.kt';s=p.read_text()
s=s.replace('    return when(style.status){','    val raw=when(style.status){',1)
a='}\ninternal fun styleFont019'
assert a in s
s=s.replace(a,'    return Contrast028(raw,scheme.surfaceContainer)\n}\ninternal fun styleFont019',1)
p.write_text(s)
p=root/'CompactPremium.kt';s=p.read_text().replace('val fg=if(mono)MaterialTheme.colorScheme.onSurfaceVariant else Color.White','val fg=Contrast028(if(mono)MaterialTheme.colorScheme.onSurfaceVariant else Color.White,bg)')
p.write_text(s)
# Keep status feedback accessible without additional animation.
p=root/'Bulk022.kt';s=p.read_text()
s=s.replace('if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)','if(message.isNotBlank())Feedback028("Bulk action result",message)')
a='confirm?.let{ids->AlertDialog(onDismissRequest={confirm=null},title={Text("Cancel selected downloads?")},text={Text("Cancel "+ids.size+" eligible transfers. Completed files are excluded.")},confirmButton={TextButton(onClick={confirm=null;perform(ids,"cancel")}){Text("Cancel downloads")}},dismissButton={TextButton(onClick={confirm=null}){Text("Keep downloads")}})}'
assert a in s
s=s.replace(a,'confirm?.let{ids->Confirm028("Cancel selected downloads?","Cancel "+ids.size+" eligible transfers. Completed files are excluded.","Cancel downloads",{confirm=null},{confirm=null;perform(ids,"cancel")},true)}')
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 51' in s;p.write_text(s.replace('versionCode = 51','versionCode = 52').replace('versionName = "0.9.27"','versionName = "0.9.28"'))
test=p.parent/'src/test/java/com/ddownloader/app/Polish028Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Polish028Test{
 @Test fun responsive(){
  assertTrue(PolishRules028.stacked(320,1f))
  assertTrue(PolishRules028.stacked(600,1.5f))
  assertFalse(PolishRules028.stacked(600,1f))
 }
 @Test fun contrast(){assertEquals(21.0,PolishRules028.contrast(0.0,1.0),0.001);assertEquals(1.0,PolishRules028.contrast(0.3,0.3),0.001)}
}
''')
