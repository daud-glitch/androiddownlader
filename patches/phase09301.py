from pathlib import Path
import re
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
# Settings belongs to a dedicated page, not a second copy of the entire module in a narrow drawer.
i=s.index('                    PremiumDrawerRow("Settings"')
j=s.index('                        ClassicGroup("TYPES")',i)
s=s[:i]+'''                    PremiumDrawerRow("Settings",Icons.Default.Settings,Color.Gray,page==Page.Settings){page=Page.Settings;scope.launch{drawer.close()}}
                    run{
'''+s[j:]
s=s.replace('    var sidebarSettings by rememberSaveable{mutableStateOf(false)}\n','',1)
i=s.index('@Composable private fun SettingsScreen(');j=s.index('@Composable private fun TransferCard',i)
part=s[i:j]
# Preserve existing settings implementations. Replace only the menu wrapper.
a=part.index('    val uxRevision by SettingsUX027.revision.collectAsState()')
b=part.index('                when(name){',a)
# Extract balanced when expression without touching its bodies.
start=b+len('                ')
depth=0;end=None
for token in re.finditer(r'"(?:\\.|[^"\\])*"|[{}]',part[start:]):
 if token.group()=='{':depth+=1
 elif token.group()=='}':
  depth-=1
  if depth==0:end=start+token.end();break
assert end is not None
body=part[start:end]
# Split navigation from appearance, and performance from navigation, without changing stored keys.
nav='key(UiPrefs.version.collectAsState().value){UiOptionsPanel()}'
assert nav in body and 'GestureSettings022()' in body and 'PerformancePanel023()' in body
body=body.replace(nav,'',1).replace('GestureSettings022()','',1).replace('PerformancePanel023()','',1)
body=body[:-1]+'''    "Navigation" -> {
        key(UiPrefs.version.collectAsState().value){UiOptionsPanel()}
        GestureSettings022()
    }
    "Performance" -> PerformancePanel023()
}'''
part=part[:a]+'''    val uxRevision by SettingsUX027.revision.collectAsState()
    val allCategories=categories+listOf(
        Triple("Navigation","Sidebar, toolbar and gestures","menu toolbar bottom navigation gestures shortcuts"),
        Triple("Performance","Memory and resource usage","lite balanced enhanced RAM cache speed")
    )
    val groups=listOf(
        "APPLICATION" to listOf("General","Appearance","Navigation"),
        "DOWNLOADS" to listOf("Downloads","Network","Scheduler","Torrents"),
        "BROWSER & FILES" to listOf("Browser","Storage","Media & Conversion","Media Player"),
        "SYSTEM" to listOf("Notifications","Performance","Privacy and backup","Backup & Restore","Advanced","About")
    )
    androidx.activity.compose.BackHandler(enabled=section.isNotEmpty()||search.isNotBlank()){
        if(section.isNotEmpty())section="" else search=""
    }
    if(section.isBlank()){
        OutlinedTextField(search,{search=it},placeholder={Text("Search settings")},leadingIcon={Icon(Icons.Default.Search,null)},trailingIcon={if(search.isNotBlank())IconButton(onClick={search=""}){Icon(Icons.Default.Close,"Clear search")}},singleLine=true,modifier=Modifier.fillMaxWidth())
        var found=false
        groups.forEach{(heading,names)->
            val visible=names.mapNotNull{n->allCategories.firstOrNull{it.first==n}}.filter{settingsMatch(search,it.first,it.second,it.third,ProfileRules027.synonyms(it.first))}
            if(visible.isNotEmpty()){
                found=true
                Text(heading,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=12.dp,bottom=4.dp))
                visible.forEach{(name,description,_)->
                    Surface(onClick={section=name},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),color=MaterialTheme.colorScheme.surface){
                        Row(Modifier.padding(horizontal=8.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            Icon(SettingsMenu031.icon(name),null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(24.dp))
                            Column(Modifier.weight(1f)){
                                Text(SettingsMenu031.label(name),style=MaterialTheme.typography.bodyLarge)
                                Text(description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.ChevronRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
        if(!found)Feedback028("No matching settings","Try a different search term.")
    }else{
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick={section=""}){Icon(Icons.Default.ArrowBack,"All settings")}
            Text(SettingsMenu031.label(section),style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
        }
        HorizontalDivider()
        key(section){
            val name=section
            '''+body+'''
        }
    }
}
'''
s=s[:i]+part+s[j:]
p.write_text(s)
# Reduce repeated headings and excess card nesting in the download profile control.
p=root/'SettingsUX027.kt';s=p.read_text()
a=s.index('    Card(Modifier.fillMaxWidth(),shape=CardShape019()){')
b=s.index('    pending?.let',a)
s=s[:a]+'''    SettingChoice("Download profile",active,ProfileRules027.profiles.map{it.name}){name->pending=ProfileRules027.profiles.first{it.name==name}}
    HorizontalDivider()
'''+s[b:];p.write_text(s)
# Flat preset rows with a value and arrow; retain existing selection dialog and validation.
p=root/'SettingsUX026.kt';s=p.read_text()
s=s.replace('shape=CardShape019(),color=MaterialTheme.colorScheme.surfaceVariant','shape=androidx.compose.foundation.shape.RoundedCornerShape(0.dp),color=MaterialTheme.colorScheme.surface',1)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 56' in s;p.write_text(s.replace('versionCode = 56','versionCode = 57').replace('versionName = "0.9.30"','versionName = "0.9.30.1"'))
