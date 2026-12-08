from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
a='    val tasks by Transfers.tasks.collectAsState()'
assert a in s
s=s.replace(a,a+'\n    var fileType by rememberSaveable{mutableStateOf("Everything")}\n    var sidebarSettings by rememberSaveable{mutableStateOf(false)}',1)
i=s.index('            ModalDrawerSheet(');j=s.index('        }) {',i)
s=s[:i]+'''            ModalDrawerSheet(modifier=Modifier.widthIn(max=320.dp),drawerContainerColor=MaterialTheme.colorScheme.surface){
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())){
                    DrawerBrand()
                    PremiumDrawerRow("Settings",Icons.Default.Settings,Color.Gray,sidebarSettings){sidebarSettings=!sidebarSettings}
                    if(sidebarSettings){
                        SettingsScreen(settings,onTheme={v->scope.launch{context.preferences.edit{it[themeKey]=v}}},onWifi={v->scope.launch{context.preferences.edit{it[wifiKey]=v}}},onConnections={v->scope.launch{context.preferences.edit{it[connectionsKey]=v}}},restore={b->context.preferences.edit{it[themeKey]=b.theme;it[wifiKey]=b.wifi;it[connectionsKey]=b.connections};AdvancedPrefs.put(context,"concurrent",b.concurrent);AdvancedPrefs.put(context,"global",b.global);PrivacyPrefs.set(context,b.tracker)})
                    }else{
                        ClassicGroup("TYPES"){
                            ClassicRules.types.forEach{type->
                                PremiumDrawerRow(type,classicIcon(type),Color.Gray,page==Page.Downloads&&downloadTab!=6&&fileType==type,tasks.count{ClassicRules.matches(it.name,type)}){fileType=type;downloadTab=0;page=Page.Downloads;scope.launch{drawer.close()}}
                            }
                            PremiumDrawerRow("Torrents",Icons.Default.Hub,Color.Gray,page==Page.Downloads&&downloadTab==6){downloadTab=6;page=Page.Downloads;scope.launch{drawer.close()}}
                        }
                        ClassicGroup("DOWNLOAD"){
                            PremiumDrawerRow("Batch download",Icons.Default.PlaylistAdd,Color.Gray,false){urls="";addMode="Batch";scope.launch{drawer.close()}}
                            PremiumDrawerRow("Scheduler",Icons.Default.Schedule,Color.Gray,false){fileType="Everything";downloadTab=7;page=Page.Downloads;scope.launch{drawer.close()}}
                            PremiumDrawerRow("Browser",Icons.Default.Language,Color.Gray,page==Page.Browser){page=Page.Browser;scope.launch{drawer.close()}}
                            PremiumDrawerRow("Files",Icons.Default.Folder,Color.Gray,page==Page.Files){page=Page.Files;scope.launch{drawer.close()}}
                            PremiumDrawerRow("Statistics",Icons.Default.BarChart,Color.Gray,page==Page.Statistics){page=Page.Statistics;scope.launch{drawer.close()}}
                            PremiumDrawerRow("Transfer dashboard",Icons.Default.Speed,Color.Gray,page==Page.Home){page=Page.Home;scope.launch{drawer.close()}}
                        }
                    }
                }
            }
'''+s[j:]
# Reuse the complete existing settings invocation rather than assuming its signature.
import re
i=s.index('                    if(sidebarSettings){')
j=s.index('                    }else{',i)
m=re.search(r'Page\.Settings\s*->\s*\{\s*(SettingsScreen\([\s\S]*?)\n\s*\}',s[s.index('Scaffold(topBar'):])
# Extract balanced call from existing page branch.
start=s.index('SettingsScreen(',s.index('Page.Settings ->',s.index('Scaffold(topBar')))
depth=0;end=None
for token in re.finditer(r'"(?:\\.|[^"\\])*"|[()]',s[start:]):
 if token.group()=='(':depth+=1
 elif token.group()==')':
  depth-=1
  if depth==0:end=start+token.end();break
assert end
s=s[:i]+'                    if(sidebarSettings){\n                        '+s[start:end]+'\n'+s[j:]
# Keep the full settings page available through the overflow menu.
a='DownloadsScreen(tasks,settings.wifi,downloadTab,query,Modifier.widthIn(max=900.dp).fillMaxSize())'
assert a in s
s=s.replace(a,'DownloadsScreen(tasks.filter{ClassicRules.matches(it.name,fileType)},settings.wifi,downloadTab,query,Modifier.widthIn(max=900.dp).fillMaxSize())',1)
a='        }) },'
# top app bar colors, only replace the closing of the toolbar action lambda.
start=s.index('Scaffold(topBar = { TopAppBar(')
end=s.index('}, bottomBar=',start)
part=s[start:end]
# find final TopAppBar closing before end
k=part.rfind('})')
assert k>=0
part=part[:k]+'}, colors=TopAppBarDefaults.topAppBarColors(containerColor=ClassicPurple,titleContentColor=Color.White,navigationIconContentColor=Color.White,actionIconContentColor=Color.White))'+part[k+2:]
s=s[:start]+part+s[end:]
i=s.index('@Composable private fun DownloadsScreen(');j=s.index('@Composable private fun SettingsScreen(',i)
part=s[i:j]
# replace whole download list with fixed tabs and compact rows; keep detailed actions.
sig=part[:part.index('{')+1]
part=sig+'''
    var order by rememberSaveable{mutableStateOf("Default")}
    var sorting by remember{mutableStateOf(false)}
    var selection by remember(selected,query){mutableStateOf(emptySet<String>())}
    var selecting by remember{mutableStateOf(false)}
    val states=listOf("All","Active","Paused","Queued","Completed","Failed","Torrents","Scheduler")
    val labels=listOf("All","Active","Paused","Queued","Finished","Error","Torrents","Scheduler")
    val matches=tasks.filter{t->(selected==0||selected==7&&ClassicRules.scheduled(t)||selected in 1..5&&t.state==states[selected])&&t.name.contains(query,true)}
    val filtered=when(order){"Name"->matches.sortedBy{it.name.lowercase()};"Size"->matches.sortedByDescending{it.total};"Progress"->matches.sortedByDescending{VisualRules.fraction(it.bytes,it.total)};else->matches}
    androidx.activity.compose.BackHandler(enabled=selection.isNotEmpty()||selecting){selection=emptySet();selecting=false}
    Column(modifier){
        ScrollableTabRow(selectedTabIndex=selected.coerceIn(0,7),edgePadding=0.dp,containerColor=ClassicPurple,contentColor=Color.White){
            labels.forEachIndexed{index,label->
                val count=when(index){0->tasks.size;6->null;7->tasks.count{ClassicRules.scheduled(it)};else->tasks.count{it.state==states[index]}}
                Tab(selected=selected==index,onClick={onSelect(index)},text={Text(label+(count?.let{" ($it)"}?:""),maxLines=1,style=MaterialTheme.typography.labelMedium)})
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
            Box{IconButton(onClick={sorting=true}){Icon(Icons.Default.Sort,"Sort downloads")};DropdownMenu(expanded=sorting,onDismissRequest={sorting=false}){listOf("Default","Name","Size","Progress").forEach{v->DropdownMenuItem(text={Text(v)},onClick={order=v;sorting=false})}}}
            Text(VisualRules.bytes(tasks.filter{it.state=="Active"}.sumOf{it.speed})+"/s",Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
            TextButton(onClick={selecting=!selecting;if(!selecting)selection=emptySet()}){Text(if(selecting)"Done" else "Select")}
        }
        if(selected!=6&&(selecting||selection.isNotEmpty()))BulkTransferBar022(tasks,filtered,selection,{selection=it})
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(bottom=88.dp)){
            if(selected==6)item{TorrentPanel(wifiOnly)}
            else if(filtered.isEmpty())item{EmptyModule(Icons.Default.Download,"No downloads","Use + to add a download or change filters.")}
            else items(filtered,key={it.id}){t->
                Row(verticalAlignment=Alignment.CenterVertically){
                    if(selecting)Checkbox(t.id in selection,{selection=if(t.id in selection)selection-t.id else selection+t.id})
                    Box(Modifier.weight(1f)){ClassicRow(t,t.id in selection,{selection=if(t.id in selection)selection-t.id else selection+t.id}){TransferCard(t)}}
                }
            }
        }
    }
}
'''
s=s[:i]+part+s[j:]
# New installs default to reference light theme; existing preferences preserved.
s=s.replace('theme: String = "Dark"','theme: String = "Light"').replace('it[themeKey] ?: "Dark"','it[themeKey] ?: "Light"')
p.write_text(s)
p=root/'PremiumDrawer.kt';s=p.read_text().replace('ColorTile(icon,color,32)','Icon(icon,null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(24.dp))').replace('RoundedCornerShape(12.dp)','RoundedCornerShape(4.dp)').replace('vertical=14.dp','vertical=8.dp').replace('Modifier.size(48.dp)','Modifier.size(36.dp)');p.write_text(s)
p=root/'CompactPremium.kt';s=p.read_text().replace('val mono=LocalStyle019.current.monochrome','val mono=true');p.write_text(s)
p=root/'AppearanceOptions.kt';s=p.read_text().replace('Color(0xFF83CAFF) else Color(0xFF1765D6)','Color(0xFFD0BCFF) else Color(0xFF56339D)').replace('Color(0xFFE2EDFA)','Color(0xFFE8DEF8)').replace('Color(0xFFEDF3FA)','Color(0xFFF3F0F6)').replace('Color(0xFFF0F5FC)','Color(0xFFF5F3F6)');p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 55' in s;p.write_text(s.replace('versionCode = 55','versionCode = 56').replace('versionName = "0.9.29.2"','versionName = "0.9.30"'))
