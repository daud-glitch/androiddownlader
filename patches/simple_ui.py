"""Apply the native browser and settings redesign after phase110."""
import shutil
from pathlib import Path
root=next(Path("source").rglob("MainActivity.kt")).parent
for fname in ["PlayerBar.kt","SimpleScreens.kt"]:
    shutil.copyfile(Path("patches")/fname,root/fname)
def change(a,b):
    global s
    assert s.count(a)==1,(p,a[:80],s.count(a))
    s=s.replace(a,b)
def between(a,b,replacement):
    global s
    i=s.index(a); j=s.index(b,i)
    s=s[:i]+replacement+s[j:]
p=root/"Browser.kt"
s=p.read_text()
change('    var view: WebView? = null','''    var view: WebView? = null
    val blocked=java.util.concurrent.atomic.AtomicInteger()
    @Volatile var site=BrowserAds.normalize(Uri.parse(initial).host)
    var generation by mutableIntStateOf(0)''')
between('            if(!request.isForMainFrame','        override fun shouldOverrideUrlLoading','''            return BrowserAds.intercept(context,tab.site,request,tab.blocked)
        }
        override fun doUpdateVisitedHistory(view:WebView,url:String,isReload:Boolean){
            webUrl(url)?.let{tab.url=it;tab.site=BrowserAds.normalize(Uri.parse(it).host)}
        }
''')
change('tab.error = ""; webUrl(url)','tab.generation++;tab.blocked.set(0);tab.site=BrowserAds.normalize(Uri.parse(url).host);tab.error = ""; webUrl(url)')
change('    var filter by remember(tab.id,tab.url) { mutableStateOf("All") }','''    var shield by remember(tab.id,tab.url){mutableStateOf(false)}
    var playerChoices by remember(tab.id,tab.url){mutableStateOf<PlayingMedia?>(null)}
    var qualityJob by remember(tab.id,tab.url){mutableStateOf<kotlinx.coroutines.Job?>(null)}
    DisposableEffect(tab.id,tab.url){onDispose{qualityJob?.cancel()}}''')
change('    val scanMedia:()->Unit = {','''    val scanMedia:()->Unit = {
        playerChoices=null''')
start=s.index('        smartOpen=false\n        if(MediaSource110.extension(url)')
end=s.index('    if(qualityBusy)',start)
select=s[start:end]
select=select.replace('        smartOpen=false','        smartOpen=false;playerChoices=null').replace('            mediaScope.launch{','            qualityJob=mediaScope.launch{')
between('    if(smartOpen)MediaPicker110','    if(siteOptions)', '''    if(shield)ShieldPanel(tab){shield=false}
    if(smartOpen||playerChoices!=null)SourceSheet(tab.url,playerChoices?.urls?:smartResults,
        smartOpen&&smartBusy,playerChoices==null,scanMedia,{smartOpen=false;playerChoices=null},selectMedia)
    if(qualityBusy)AlertDialog(onDismissRequest={qualityJob?.cancel();qualityBusy=false},
        title={Text("Checking quality")},text={LinearProgressIndicator(Modifier.fillMaxWidth())},
        confirmButton={TextButton(onClick={qualityJob?.cancel();qualityBusy=false}){Text("Cancel")}})
''')
change('    LaunchedEffect(tab.url) { address = tab.url }','    val selectMedia:(String)->Unit={url->\n'+select+'    LaunchedEffect(tab.url) { address = tab.url }')
change('leadingIcon={IconButton(onClick={siteInfo=true}){Icon(Icons.Default.Info,"Website information")}}','leadingIcon={IconButton(onClick={shield=true}){Icon(Icons.Default.Shield,"Browser protection",tint=MaterialTheme.colorScheme.primary)}}')
change('            TextButton(onClick={panel="Tabs"}) { Text("${state.tabs.size}") }','''            IconButton(onClick={panel="Tabs"}) {
                Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(7.dp),color=MaterialTheme.colorScheme.secondaryContainer){
                    Text(state.tabs.size.toString(),Modifier.padding(horizontal=9.dp,vertical=4.dp),style=MaterialTheme.typography.labelLarge)
                }
            }''')
between('            if(!focusMode)ExtendedFloatingActionButton','        if(bottom&&!focusMode&&suggestions','''            if(!focusMode&&!smartOpen&&playerChoices==null&&!qualityBusy&&variants==null&&!shield)
                PlaybackBar(tab,selectMedia){playerChoices=it}
        }
''')
change('IconButton(onClick={state.pendingDownload=tab.url}){Icon(Icons.Default.Download,"Download URL",tint=MaterialTheme.colorScheme.onSurface)}','IconButton(onClick=scanMedia){Icon(Icons.Default.Download,"Find video and files",tint=MaterialTheme.colorScheme.primary)}')
change('    var detectedCount by remember(tab.id,tab.url){mutableStateOf<Int?>(null)}\n','')
change('smartResults=links;detectedCount=links.size;smartBusy=false','smartResults=links;smartBusy=false')
change('val origin=tab.url\n        val view=tab.view','val origin=tab.url\n        val view=tab.view')
p.write_text(s)
p=root/"MediaPicker110.kt"
s=p.read_text()
s=s[:s.index('@Composable internal fun MediaPicker110(')]
change('Text("YouTube video",style=MaterialTheme.typography.titleMedium)','Text("Save with YouTube",style=MaterialTheme.typography.titleLarge)')
change('Text("Use YouTube’s official offline option where available, or export your own uploads through YouTube Studio."','Text("Open this video in YouTube and tap Download if available. Use Studio for your own uploads."')
p.write_text(s)
p=root/"IsolatedBrowserActivity.kt"
s=p.read_text()
change('web.webViewClient=object:WebViewClient(){override fun shouldOverrideUrlLoading','''web.webViewClient=object:WebViewClient(){
            @Volatile private var site=""
            private val blocked=java.util.concurrent.atomic.AtomicInteger()
            override fun onPageStarted(view:WebView,url:String,favicon:android.graphics.Bitmap?){site=BrowserAds.normalize(android.net.Uri.parse(url).host)}
            override fun shouldInterceptRequest(view:WebView,request:WebResourceRequest)=BrowserAds.intercept(this@IsolatedBrowserActivity,site,request,blocked)
            override fun shouldOverrideUrlLoading''')
p.write_text(s)
p=root/"MainActivity.kt"
s=p.read_text()
change('import androidx.compose.foundation.background','import androidx.compose.foundation.background\nimport androidx.compose.foundation.horizontalScroll')
change('var drawerExpanded by rememberSaveable{mutableStateOf(false)}','''var drawerExpanded by rememberSaveable{mutableStateOf(false)}
    var settingsSection by rememberSaveable{mutableStateOf("")}''')
change('Scaffold(topBar = { Column { TopAppBar(title = {','''Scaffold(containerColor=MaterialTheme.colorScheme.background,topBar = { Column {
            if(page==Page.Browser&&nav.bottomNav)Spacer(Modifier.statusBarsPadding())
            else TopAppBar(title = {''')
change('else Text(if(page==Page.Downloads || page==Page.Home) "DDownloader" else page.title,style=MaterialTheme.typography.titleMedium','''else Text(when{
                page==Page.Settings&&settingsSection.isNotEmpty()->SettingsMenu031.label(settingsSection)
                page==Page.Downloads||page==Page.Home->"DDownloader"
                else->page.title
            },style=MaterialTheme.typography.titleLarge''')
change('navigationIcon={IconButton(onClick={scope.launch{drawer.open()}}){Icon(Icons.Default.Menu,"Open navigation")}}','''navigationIcon={
            if(page==Page.Settings&&settingsSection.isNotBlank())IconButton(onClick={settingsSection=""}){Icon(Icons.Default.ArrowBack,"All settings")}
            else IconButton(onClick={scope.launch{drawer.open()}}){Icon(Icons.Default.Menu,"Open navigation")}
        }''')
change('if(nav.browserAction) IconButton','if(nav.browserAction&&(!nav.bottomNav||!nav.bottomBrowser)&&page!=Page.Browser) IconButton')
change('            Box { IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"More options")}','            if(page!=Page.Settings)Box { IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"More options")}')
change('if(nav.bottomNav) NavigationBar {','if(nav.bottomNav) NavigationBar(containerColor=MaterialTheme.colorScheme.surface,tonalElevation=0.dp) {')
change('onClick={page=item},icon=', 'onClick={if(page==item&&item==Page.Settings)settingsSection="";page=item},icon=')
change('if(page==Page.Downloads && nav.addFab)', 'if(page==Page.Downloads && nav.addFab && (tasks.isNotEmpty()||downloadTab!=0||query.isNotBlank()||fileType!="Everything"))')
change('onClearType={fileType="Everything"},focusedId=','onAdd={urls="";addMode="Add URL"},onBrowse={page=Page.Browser},onClearType={fileType="Everything"},focusedId=')
change('fileType:String,onClearType:()->Unit,','fileType:String,onAdd:()->Unit,onBrowse:()->Unit,onClearType:()->Unit,')
change('else Box(Modifier.fillMaxSize().padding(padding),contentAlignment=Alignment.TopCenter){ Column(Modifier.widthIn(max=900.dp).fillMaxSize().verticalScroll(rememberScrollState())','''else Box(Modifier.fillMaxSize().padding(padding),contentAlignment=Alignment.TopCenter){
                val scroll=key(page,settingsSection){rememberScrollState()}
                Column(Modifier.widthIn(max=900.dp).fillMaxSize().verticalScroll(scroll)''')
change('Page.Settings -> { SettingsScreen(settings, onTheme','Page.Settings -> { SettingsScreen(settings,settingsSection,{settingsSection=it},onTheme')
change('private fun SettingsScreen(settings: Settings, onTheme','private fun SettingsScreen(settings: Settings, section:String, open:(String)->Unit, onTheme')
between('    var search by rememberSaveable { mutableStateOf("") }','    val categories=listOf(', '')
between('    val groups=listOf(\n        "APPLICATION"','        key(section){','''    val saved=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    androidx.activity.compose.BackHandler(enabled=section.isNotBlank()){open("")}
    if(section.isBlank()){
        saved.SaveableStateProvider("settingsHome"){SimpleSettings(settings,onWifi,allCategories,open)}
    }else{
''')
change('                AppearanceOptionsPanel()\n                AdvancedStylePanel019(onTheme)','''                RevealOptions("Colors and text"){AppearanceOptionsPanel()}
                RevealOptions("Layout and style"){AdvancedStylePanel019(onTheme)}''')
change('                DownloadProfiles027(settings,onConnections)','''                CleanGroup{DownloadProfiles027(settings,onConnections)}
                CleanGroup{
                    OptionLine(Icons.Default.Wifi,"Network & mobile data"){open("Network")}
                    OptionLine(Icons.Default.Schedule,"Schedule"){open("Scheduler")}
                }
                RevealOptions("Save location"){DestinationPanel()}
                RevealOptions("Connections and speed"){''')
change('                ExtraNumber("Retry attempts per segment"','''                }
                RevealOptions("Retries and defaults"){
                ExtraNumber("Retry attempts per segment"''')
between('                Text("Duplicate filenames are automatically numbered.")','            "Network" -> {','''                }
            }
''')
between('                ExtraNumber("Page text zoom (%)"','            "Torrents" -> {','''                CleanGroup{
                    ExtraToggle("Block browser ads","browser_ads",true)
                    ExtraToggle("Show media bar during playback","player_bar",true)
                    ExtraToggle("Load website images","images",true)
                }
                CleanGroup{CompactMediaSettings()}
                RevealOptions("Search and homepage"){BrowserOptionsPanel()}
                RevealOptions("Tabs, cookies and JavaScript"){BrowserExtendedPanel()}
                RevealOptions("Text and toolbar"){
                    ExtraNumber("Page text zoom (%)","zoom",100,75,200)
                    ToolbarSettingsPanel()
                }
            }
''')
change('                MediaQualityPanel()','                CompactMediaSettings()')
change('                StorageToolsPanel()','                RevealOptions("Storage tools"){StorageToolsPanel()}')
between('        Surface(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp)','        if(actionError.isNotBlank())Feedback028','''        if(active.isNotEmpty())Surface(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp),
            shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.primaryContainer){
            Row(Modifier.padding(horizontal=16.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(Icons.Default.Speed,null)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)){
                    Text(VisualRules.bytes(active.sumOf{it.speed.coerceAtLeast(0)})+"/s",style=MaterialTheme.typography.titleLarge)
                    Text(active.size.toString()+" active · "+(if(!conditions.online)"Offline" else if(conditions.wifi)"Wi-Fi" else if(conditions.metered)"Metered network" else "Connected"),style=MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick={confirmAll=true}){Icon(Icons.Default.Pause,"Pause active downloads")}
            }
        }
        val firstRun=tasks.isEmpty()&&selected==0&&query.isBlank()&&fileType=="Everything"
        if(!firstRun)Row(Modifier.fillMaxWidth().padding(start=12.dp,end=4.dp),verticalAlignment=Alignment.CenterVertically){
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                listOf(0,1,4,2,3,5,6,7).forEach{i->
                    FilterChip(selected=selected==i,onClick={onSelect(i)},shape=RoundedCornerShape(18.dp),
                        label={Text(states[i],maxLines=1)})
                }
            }
            Box{
                IconButton(onClick={sorting=true}){Icon(Icons.Default.MoreVert,"Queue options")}
                DropdownMenu(expanded=sorting,onDismissRequest={sorting=false}){
                    if(selected!=6)DropdownMenuItem(text={Text(if(selecting)"Done selecting" else "Select downloads")},onClick={sorting=false;selecting=!selecting;if(!selecting)selection=emptySet()})
                    listOf("Default","Name","Size","Progress").forEach{v->
                        DropdownMenuItem(text={Text("Sort by "+v.lowercase())},trailingIcon={if(order==v)Icon(Icons.Default.Check,null)},onClick={order=v;sorting=false})
                    }
                }
            }
        }
        if(fileType!="Everything")TextButton(onClick=onClearType){Text(fileType);Icon(Icons.Default.Close,"Clear file type filter")}
''')
change('            if(selected==6)item{TorrentPanel(wifiOnly)}','''            if(firstRun)item{EmptyQueue(onAdd,onBrowse)}
            else if(selected==6)item{TorrentPanel(wifiOnly)}''')
change('            else items(filtered,key={it.id}){t->\n                Row(verticalAlignment=Alignment.CenterVertically){','''            else items(filtered,key={it.id}){t->
                Row(Modifier.padding(horizontal=12.dp,vertical=4.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface),verticalAlignment=Alignment.CenterVertically){''')
p.write_text(s)
p=root/"Classic030.kt"
s=p.read_text()
change('    var expanded by remember{mutableStateOf(true)}','    var expanded by remember{mutableStateOf(title=="Go to")}')
change('    HorizontalDivider()\n    if(wait)','    if(wait)')
p.write_text(s)
p=root/"MediaDefaults.kt"
s=p.read_text()
change('"Download URL" to "download"','"Find media" to "download"')
p.write_text(s)
print("Applied simplified screens, playback controls and ad filtering")
test=next(Path("source").rglob("SmartRules102Test.kt"))
shutil.copyfile("tests/BrowserUiTest.kt",test.with_name("BrowserUiTest.kt"))
# Keep duplicate, web page, storage and validation warnings in the full editor.
p=root/"AdvancedDownloadEditor.kt"
s=p.read_text()
change('    val shape=RoundedCornerShape(12.dp)','''    var showFull by rememberSaveable(mode,initial){mutableStateOf(false)}
    val mediaKind=remember(initial){MediaSource110.kind(initial)}
    val info=metadata
    if(mode=="Browser download"&&!showFull&&mediaKind in listOf("Video","Audio")&&
        !lowSpace&&duplicateCount==0&&valid&&info?.page!=true&&info?.error.isNullOrBlank()){
        ModalBottomSheet(onDismissRequest=onDismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
            Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=12.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Icon(if(mediaKind=="Audio")Icons.Default.Headphones else Icons.Default.Movie,null,
                        Modifier.size(28.dp),tint=MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)){
                        Text(name.ifBlank{Uri.parse(initial).lastPathSegment.orEmpty().ifBlank{"Download"}},maxLines=2,
                            overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,style=MaterialTheme.typography.titleMedium)
                        Text(listOfNotNull(MediaSource110.extension(initial).uppercase(),info?.size?.takeIf{it>=0}?.let{VisualRules.bytes(it)},
                            Uri.parse(initial).host).joinToString(" · "),style=MaterialTheme.typography.bodySmall,maxLines=2)
                    }
                    IconButton(onClick=onDismiss){Icon(Icons.Default.Close,"Close")}
                }
                if(info==null||checking)LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Save to "+if(destination.isBlank())"app storage" else runCatching{DocumentsContract.getTreeDocumentId(Uri.parse(destination))}.getOrDefault("selected folder"),
                    style=MaterialTheme.typography.bodyMedium,maxLines=2)
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("Wi-Fi only",Modifier.weight(1f))
                    Switch(wifi,{wifi=it},modifier=Modifier.semantics{contentDescription="Wi-Fi only"})
                }
                if(charging)Text("Starts while charging",style=MaterialTheme.typography.bodySmall)
                Button(onClick={submit(false)},enabled=canDownload&&free>=0,modifier=Modifier.fillMaxWidth().heightIn(min=50.dp)){
                    Icon(Icons.Default.Download,null);Spacer(Modifier.width(8.dp))
                    Text(if(mediaKind=="Audio")"Download audio" else "Download video")
                }
                TextButton(onClick={showFull=true},modifier=Modifier.fillMaxWidth()){Text("Edit download options")}
            }
        }
        return
    }
    val shape=RoundedCornerShape(12.dp)''')
p.write_text(s)
# Match the native launch window to the Compose gradient. Keep the existing timer.
for theme in (root.parents[3]/"res").glob("values*/*.xml"):
    text=theme.read_text()
    if "windowSplashScreenBackground" in text:
        theme.write_text(text.replace("#0A101B","#07152E"))
p=root/"MainActivity.kt"
s=p.read_text()
change('        enableEdgeToEdge()','''        enableEdgeToEdge(statusBarStyle=androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle=androidx.activity.SystemBarStyle.dark(android.graphics.Color.rgb(7,21,46)))''')
change('    val colors = remember(dark,settings.theme)', '''    val windowView = androidx.compose.ui.platform.LocalView.current
    SideEffect{
        (context as? android.app.Activity)?.window?.let{window->
            val systemBars=androidx.core.view.WindowCompat.getInsetsController(window,windowView)
            systemBars.isAppearanceLightStatusBars=!dark
            systemBars.isAppearanceLightNavigationBars=!dark
        }
    }
    val colors = remember(dark,settings.theme)''')
change('if(page==Page.Browser&&nav.bottomNav)Spacer(Modifier.statusBarsPadding())','if(page==Page.Browser&&nav.bottomNav)Spacer(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding())')
p.write_text(s)
p=root/"PremiumSettings.kt"
s=p.read_text()
change('val stack=PolishRules028.stacked(availableWidth.value.toInt(),androidx.compose.ui.platform.LocalDensity.current.fontScale)','val stack=availableWidth<288.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale>=1.25f')
change('OutlinedButton(onClick={open=true},modifier=Modifier.heightIn(min=48.dp).semantics','TextButton(onClick={open=true},contentPadding=PaddingValues(horizontal=6.dp),modifier=Modifier.heightIn(min=48.dp).semantics')
p.write_text(s)
