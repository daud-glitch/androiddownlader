from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
a=s.index('            ModalDrawerSheet { Column')
b=s.index('        }) {',a)
s=s[:a]+'''            ModalDrawerSheet(modifier=Modifier.widthIn(max=320.dp)) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal=12.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
                    DrawerBrand()
                    HorizontalDivider()
                    if(nav.drawerFilters){
                        Text("DOWNLOADS",Modifier.padding(horizontal=10.dp,vertical=8.dp),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf("All downloads","Active","Paused","Queued","Completed","Failed","Torrents").forEachIndexed{index,title->
                            DrawerFilterRow(index,title,tasks,page==Page.Downloads&&downloadTab==index){page=Page.Downloads;downloadTab=index;query="";searching=false;scope.launch{drawer.close()}}
                        }
                        HorizontalDivider(Modifier.padding(vertical=6.dp))
                    }else{
                        PremiumDrawerRow("Downloads",Icons.Default.Download,categoryColor(1),page==Page.Downloads){page=Page.Downloads;downloadTab=0;scope.launch{drawer.close()}}
                    }
                    Text("TOOLS",Modifier.padding(horizontal=10.dp,vertical=8.dp),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(Page.Browser,Page.Files,Page.Settings,Page.Home).forEachIndexed{index,item->
                        PremiumDrawerRow(if(item==Page.Home)"Transfer dashboard" else item.title,item.icon,categoryColor(listOf(3,6,0,8)[index]),page==item){page=item;scope.launch{drawer.close()}}
                    }
                    if(nav.drawerBatch)PremiumDrawerRow("Batch downloads",Icons.Default.PlaylistAdd,categoryColor(4),false){urls="";addMode="Batch";scope.launch{drawer.close()}}
                }
            }
'''+s[b:]
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 36' in s;p.write_text(s.replace('versionCode = 36','versionCode = 37').replace('versionName = "0.9.15.3"','versionName = "0.9.15.4"'))
