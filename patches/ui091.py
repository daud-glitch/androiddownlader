from pathlib import Path
root = next(Path('source').rglob('MainActivity.kt')).parent
p = root / 'MainActivity.kt'
s = p.read_text()
def change(old,new):
    global s
    assert old in s, old[:100]
    s = s.replace(old,new,1)
change('mutableStateOf(Page.Home)', 'mutableStateOf(Page.Downloads)')
change('val haptic = LocalHapticFeedback.current', '''val haptic = LocalHapticFeedback.current
    val drawer = rememberDrawerState(DrawerValue.Closed)
    var menu by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }''')
start=s.index('        Scaffold(topBar')
end=s.index('            if (page == Page.Browser)',start)
s=s[:start]+'''        ModalNavigationDrawer(drawerState = drawer, gesturesEnabled = page != Page.Browser, drawerContent = {
            ModalDrawerSheet { Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                Text("DDownloader", Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall)
                Text("Download manager", Modifier.padding(horizontal=16.dp))
                HorizontalDivider()
                listOf("All downloads", "Active", "Paused", "Queued", "Completed", "Failed", "Torrents").forEachIndexed { index, title ->
                    NavigationDrawerItem(label={Text(title)}, selected=page==Page.Downloads && downloadTab==index, onClick={page=Page.Downloads;downloadTab=index;scope.launch{drawer.close()}}, icon={Icon(Icons.Default.Download,null)})
                }
                HorizontalDivider()
                listOf(Page.Browser,Page.Files,Page.Settings,Page.Home).forEach { item ->
                    NavigationDrawerItem(label={Text(if(item==Page.Home)"Transfer dashboard" else item.title)},selected=page==item,onClick={page=item;scope.launch{drawer.close()}},icon={Icon(item.icon,null)})
                }
                NavigationDrawerItem(label={Text("Batch downloads")},selected=false,onClick={urls="";addMode="Batch";scope.launch{drawer.close()}},icon={Icon(Icons.Default.PlaylistAdd,null)})
            } }
        }) {
        Scaffold(topBar = { TopAppBar(title = {
            if(searching && page==Page.Downloads) TextField(query,{query=it},placeholder={Text("Search downloads")},singleLine=true,modifier=Modifier.fillMaxWidth())
            else Text(if(page==Page.Downloads || page==Page.Home) "DDownloader" else page.title)
        }, navigationIcon={IconButton(onClick={scope.launch{drawer.open()}}){Icon(Icons.Default.Menu,"Open navigation")}}, actions = {
            if(page==Page.Downloads) IconButton(onClick={searching=!searching;if(!searching)query=""}){Icon(Icons.Default.Search,"Search downloads")}
            IconButton(onClick={page=Page.Browser}){Icon(Icons.Default.Language,"Browser")}
            Box { IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"More options")}
            DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                DropdownMenuItem(text={Text("Add URL")},onClick={menu=false;urls="";addMode="Add URL"})
                DropdownMenuItem(text={Text("Batch downloads")},onClick={menu=false;urls="";addMode="Batch"})
                DropdownMenuItem(text={Text("Start queue")},onClick={menu=false;Transfers.start(context)})
                DropdownMenuItem(text={Text("Settings")},onClick={menu=false;page=Page.Settings})
                DropdownMenuItem(text={Text("About")},onClick={menu=false;notice="DDownloader 0.9.1 — Download manager"})
            }}
        }) }, floatingActionButton={if(page==Page.Downloads) FloatingActionButton(onClick={urls="";addMode="Add URL"}){Icon(Icons.Default.Add,"Add download")}}) { padding ->
'''+s[end:]
change('DownloadsScreen(tasks, settings.wifi, downloadTab)', 'DownloadsScreen(tasks, settings.wifi, downloadTab, query)')
change('        addMode?.let', '        }\n        addMode?.let')
change('selected:Int, onSelect:(Int)->Unit)', 'selected:Int, query:String, onSelect:(Int)->Unit)')
change('    UnifiedTransfers(tasks)\n    OutlinedButton(onClick={Transfers.start(c)}){Text("Start queue")}', '''    Text("HTTP speed: "+VisualRules.bytes(tasks.filter{it.state=="Active"}.sumOf{it.speed})+"/s",style=MaterialTheme.typography.titleMedium)
    Text(tasks.count{it.state=="Active"}.toString()+" active / "+tasks.count{it.state=="Queued"}+" queued / "+tasks.count{it.state=="Completed"}+" completed",style=MaterialTheme.typography.bodySmall)
    var overview by remember { mutableStateOf(false) }
    TextButton(onClick={overview=!overview}){Text(if(overview)"Hide engine overview" else "All engine statistics")}
    if(overview) UnifiedTransfers(tasks)''')
change('val filtered = tasks.filter { selected == 0 || it.state == tabs[selected] }', '''var order by rememberSaveable { mutableStateOf("Default") }
    var sorting by remember { mutableStateOf(false) }
    Box { TextButton(onClick={sorting=true}){Text("Sort: "+order)}
        DropdownMenu(expanded=sorting,onDismissRequest={sorting=false}) {
            listOf("Default","Name","Size","Progress").forEach { option -> DropdownMenuItem(text={Text(option)},onClick={order=option;sorting=false}) }
        }
    }
    val matches = tasks.filter { (selected == 0 || it.state == tabs[selected]) && it.name.contains(query,true) }
    val filtered = when(order) { "Name" -> matches.sortedBy{it.name.lowercase()}; "Size" -> matches.sortedByDescending{it.total}; "Progress" -> matches.sortedByDescending{VisualRules.fraction(it.bytes,it.total)}; else -> matches }''')
change('"Add a URL from Home."', '"Use + to add a download or change filters."')
p.write_text(s)
p = next(Path('source').rglob('app/build.gradle.kts'))
s = p.read_text().replace('versionCode = 11','versionCode = 12').replace('versionName = "0.9.0-rc1"','versionName = "0.9.1"')
p.write_text(s)
