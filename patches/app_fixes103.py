"""Final Android-only overlay; run after existing 1.0.2 app patch chain."""
from pathlib import Path
import shutil,re
root=next(Path("source").rglob("MainActivity.kt")).parent
patches=Path(__file__).resolve().parent
def edit(name,fn):
    p=root/name;s=p.read_text();t=fn(s);assert t!=s,name;p.write_text(t)
def sub(s,a,b):
    assert a in s,a[:130]
    return s.replace(a,b,1)
def between(s,start,end,body):
    i=s.index(start);j=s.index(end,i);return s[:i]+body+s[j:]
shutil.copy2(patches/"AppFixes103.kt",root/"AppFixes103.kt")
shutil.copy2(patches/"OfficialUpdates103.kt",root/"OfficialUpdates.kt")

def main(s):
    s=sub(s,'Transfers.init(this)','Transfers.init(this)\n        DownloadHistory103.init(this)')
    s=sub(s,'if(page==Page.Downloads&&nav.addFab)ExtendedFloatingActionButton(onClick={urls="";addMode="Add URL"},icon={Icon(Icons.Default.Add,null)},text={Text("New download")})','// New download action is reserved below the list; it cannot obscure row actions.')
    s=sub(s,'DownloadsScreen(tasks,settings.wifi,downloadTab,query,fileType,{fileType=it},Modifier.widthIn(max=900.dp).fillMaxSize()){downloadTab=it}','DownloadsScreen(tasks,settings.wifi,downloadTab,query,fileType,{fileType=it},Modifier.widthIn(max=900.dp).fillMaxSize(),onAdd=if(nav.addFab) ({urls="";addMode="Add URL"}) else null){downloadTab=it}')
    s=sub(s,'modifier:Modifier=Modifier,onSelect:(Int)->Unit){','modifier:Modifier=Modifier,onAdd:(()->Unit)?=null,onSelect:(Int)->Unit){')
    s=sub(s,'val matches=tasks.filter{t->','val removed by DownloadHistory103.hidden.collectAsState()\n    val listTasks=tasks.filter{AppRules103.visible(it.id,removed)}\n    val matches=listTasks.filter{t->')
    s=sub(s,'DownloadOverview102(tasks)','DownloadOverview102(listTasks)')
    s=sub(s,'if(tasks.isEmpty())"No downloads yet"','if(listTasks.isEmpty())"No downloads yet"')
    s=sub(s,'if(tasks.isEmpty())"Tap New download or share a file link from your browser."','if(listTasks.isEmpty())"Tap New download or share a file link from your browser."')
    s=sub(s,'bottom=96.dp','bottom=16.dp')
    s=sub(s,'DownloadRow102(t,t.id in selection,{selecting=true;selection=if(t.id in selection)selection-t.id else selection+t.id}){TransferCard(t)}','DownloadRow102(t,t.id in selection,{selecting=true;selection=if(t.id in selection)selection-t.id else selection+t.id},selectionMode=selecting){TransferCard(t,true)}')
    s=sub(s,'''        }
    }
}
@Composable private fun TransferCard(t: Transfer) {''','''        }
        if(onAdd!=null&&!selecting&&selected!=6){
            Surface(color=MaterialTheme.colorScheme.surface,shadowElevation=2.dp){
                Button(onClick=onAdd,modifier=Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp).heightIn(min=48.dp)){
                    Icon(Icons.Default.Add,null);Spacer(Modifier.width(8.dp));Text("New download")
                }
            }
        }
    }
}
@Composable private fun TransferCard(t: Transfer,detailsOnly:Boolean=false) {''')
    # Expanded content should not repeat the same card/file name and progress.
    s=sub(s,'        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){FileTypeIcon(t.name);','        if(!detailsOnly){\n        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){FileTypeIcon(t.name);')
    s=sub(s,'        if(t.state == "Active") Text("${t.speed / 1024}', '        } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Download actions",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall);TransferDetails(t)}\n        if(t.state == "Active") Text("${t.speed / 1024}')
    # Avoid ellipsis in settings headings on compact phones; no fixed one-line title.
    s=sub(s,'style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)','style=if(page==Page.Settings||page==Page.Downloads)MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,maxLines=if(page==Page.Settings)2 else 1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)')
    return s
edit("MainActivity.kt",main)
def row(s):
    s=sub(s,'onSelect:()->Unit,details:@Composable ()->Unit','onSelect:()->Unit,selectionMode:Boolean=false,details:@Composable ()->Unit')
    s=sub(s,'var expanded by remember(t.id){mutableStateOf(false)}','var expanded by remember(t.id){mutableStateOf(false)}\n    var menu by remember(t.id){mutableStateOf(false)}\n    var removing by remember(t.id){mutableStateOf(false)}')
    s=sub(s,'Text(t.state,style=MaterialTheme.typography.labelMedium,color=status)','Text(t.state,style=MaterialTheme.typography.labelMedium,color=status,maxLines=1,softWrap=false,overflow=TextOverflow.Ellipsis)')
    s=sub(s,'if(BulkRules022.eligible(t.state,"pause")||BulkRules022.eligible(t.state,"resume")){','if(!selectionMode&&(BulkRules022.eligible(t.state,"pause")||BulkRules022.eligible(t.state,"resume"))){')
    s=sub(s,'else if(t.state=="Completed")Icon(Icons.Default.CheckCircle,"Completed",tint=status)','else if(!selectionMode&&t.state=="Completed")Icon(Icons.Default.CheckCircle,"Completed",tint=status)')
    s=sub(s,'IconButton(onClick={expanded=!expanded}){Icon(if(expanded)Icons.Default.ExpandLess else Icons.Default.MoreVert,if(expanded)"Hide details" else "Download details and actions")}','''Box{
                        IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"Download actions")}
                        DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                            DropdownMenuItem(text={Text(if(expanded)"Hide actions" else "Details and actions")},leadingIcon={Icon(Icons.Default.Info,null)},onClick={menu=false;expanded=!expanded})
                            DropdownMenuItem(text={Text("Remove from list",color=colors.error)},leadingIcon={Icon(Icons.Default.DeleteOutline,null,tint=colors.error)},onClick={menu=false;removing=true})
                        }
                    }''')
    s=sub(s,'    if(expanded){','    if(expanded){') if False else s
    s=s.rstrip()
    assert s.endswith('}')
    s=s[:-1]+'    if(removing)RemoveDownloads103(listOf(t),onDismiss={removing=false})\n}\n'
    return s
edit("Material102.kt",row)
def bulk(s):
    s=sub(s,'var menu by remember{mutableStateOf(false)}','var menu by remember{mutableStateOf(false)}\n    var removeTargets by remember{mutableStateOf<List<Transfer>?>(null)}')
    # Fit 5 controls on narrow devices: remove is prominent, retry available from overflow.
    retry='IconButton(enabled=!busy&&targets.any{it.state=="Failed"},onClick={perform(targets.map{it.id},"retry")}){Icon(Icons.Default.Refresh,"Retry failed selected")}'
    s=sub(s,retry,'IconButton(enabled=!busy,onClick={removeTargets=targets.toList()}){Icon(Icons.Default.DeleteOutline,"Remove selected from list",tint=MaterialTheme.colorScheme.error)}')
    s=sub(s,'Icon(Icons.Default.MoreVert,"Batch priority")','Icon(Icons.Default.MoreVert,"More selected actions")')
    s=sub(s,'listOf("Low","Normal","High").forEachIndexed','DropdownMenuItem(text={Text("Retry failed")},enabled=targets.any{it.state=="Failed"},onClick={menu=false;perform(targets.map{it.id},"retry")})\n                            listOf("Low","Normal","High").forEachIndexed')
    s=sub(s,'    confirm?.let{ids->','    removeTargets?.let{items->RemoveDownloads103(items,onDismiss={removeTargets=null},onRemoved={onChange(emptySet())})}\n    confirm?.let{ids->')
    return s
edit("Bulk022.kt",bulk)
def extra(s):
    i=s.index('    Row(',s.index('@Composable internal fun ExtraToggle'))
    # Replace only toggle body; other functions and preferences remain unchanged.
    j=s.index('\n    }\n}',i)
    return s[:i]+'''    SettingToggle103(label,k,value,{ExtraPrefs.put(c,k,it);SettingsUX027.changed(c,label)})'''+s[j+6:]
edit("ExtraPrefs.kt",extra)
def number(s):
    return between(s,'    Surface(onClick={open=true;custom=false}','    if(open)AlertDialog','    SettingValue103(label,key,PresetRules026.display(key,value),{open=true;custom=false})\n')
edit("SettingsUX026.kt",number)
def choices(s):
    start=s.index('    BoxWithConstraints(',s.index('@Composable internal fun SettingChoice'))
    end=s.index('\n}\n@Composable internal fun SettingsSlider',start)
    s=s[:start]+'''    Box(Modifier.fillMaxWidth()){
        SettingValue103(label,label,selected,{open=true},dropdown=true)
        DropdownMenu(expanded=open,onDismissRequest={open=false}){
            options.forEach{option->DropdownMenuItem(text={Text(option)},onClick={open=false;onSelect(option)},trailingIcon={if(option==selected)Icon(Icons.Default.Check,null)})}
        }
    }'''+s[end:]
    s=sub(s,'Row(verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium);Text(draft.toString(),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleMedium)}\n        Text(description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)','''Row(Modifier.padding(horizontal=8.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            SettingIcon103(label)
            Column(Modifier.weight(1f)){Text(label,style=MaterialTheme.typography.bodyMedium);Text(description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
            Text(draft.toString(),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleMedium)
        }''')
    return s
edit("PremiumSettings.kt",choices)
def settings(s):
    s=sub(s,'Column(Modifier.padding(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)','Column(Modifier.padding(horizontal=8.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(4.dp),content=content)')
    s=sub(s,'Text(title,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(start=4.dp,top=6.dp))','Text(title,style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(start=12.dp,top=6.dp))')
    s=between(s,'                Row(Modifier.fillMaxWidth().heightIn(min=52.dp)','                ExtraToggle("Download only while charging','                SettingToggle103("Wi-Fi only","wifi",settings.wifi,onWifi,"New downloads wait for Wi-Fi")\n')
    s=sub(s,'ExtraNumber("Seeding ratio (0 stops at completion)","torrent_ratio",0,0,10)','ExtraNumber("Seeding ratio","torrent_ratio",0,0,10)')
    s=sub(s,'ExtraNumber("Seeding time limit (minutes; 0 unlimited)","torrent_seed_minutes",0,0,10080)','ExtraNumber("Seeding time limit","torrent_seed_minutes",0,0,10080)')
    return s
edit("Settings102.kt",settings)
def appearance(s):
    return sub(s,'Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("Show active speed chart",Modifier.weight(1f));Switch(remember(dashboardRevision){DashboardPrefs.graph(c)},{DashboardPrefs.setGraph(c,it)})}','SettingToggle103("Show active speed chart","chart",remember(dashboardRevision){DashboardPrefs.graph(c)},{DashboardPrefs.setGraph(c,it)})')
edit("AppearanceOptions.kt",appearance)
# Retain public applicationId and signing identity. Only the version advances.
build=next(Path("source").rglob("app/build.gradle.kts"))
code=build.read_text();assert 'versionCode = 70' in code and 'versionName = "1.0.2"' in code
code=code.replace('versionCode = 70','versionCode = 71',1).replace('versionName = "1.0.2"','versionName = "1.0.3"',1)
if 'applicationIdSuffix' not in code:
    code=sub(code,'buildTypes { getByName("release")','buildTypes { getByName("debug") { applicationIdSuffix = ".qa103" }; getByName("release")')
build.write_text(code)
test=build.parent/"src/test/java/com/ddownloader/app/AppRules103Test.kt"
test.parent.mkdir(parents=True,exist_ok=True)
shutil.copy2(patches/"AppRules103Test.kt",test)
print("Applied Android 1.0.3 app fixes.")
