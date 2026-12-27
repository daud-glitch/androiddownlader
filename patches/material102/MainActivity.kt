package com.ddownloader.app

import android.os.Bundle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.Context
import android.os.StatFs
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale

private val Context.preferences by preferencesDataStore("ddownloader_settings")
private val themeKey = stringPreferencesKey("theme")
private val wifiKey = booleanPreferencesKey("wifi_only")
private val connectionsKey = intPreferencesKey("connections")
data class Settings(val theme: String = "Dark", val wifi: Boolean = true, val connections: Int = 8)
private enum class Page(val title: String, val icon: ImageVector) {
    Home("Home", Icons.Default.Home), Browser("Browser", Icons.Default.Language), Downloads("Downloads", Icons.Default.Download), Files("Files", Icons.Default.Folder), Connect("Connect", Icons.Default.Devices), Settings("Settings", Icons.Default.Settings), Statistics("Statistics",Icons.Default.BarChart)
}
class MainActivity : ComponentActivity() {
    override fun onTrimMemory(level:Int){super.onTrimMemory(level);Performance023.trim(this,level)}
    override fun onResume(){super.onResume();Performance023.foreground(this)}

    override fun onNewIntent(intent:android.content.Intent){super.onNewIntent(intent);setIntent(intent);WidgetLaunch024.consume(intent)}
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        Transfers.init(this)
        DurableQueue.enqueueAll(this)
        if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),41)
        enableEdgeToEdge()
        WidgetLaunch024.consume(intent)
        setContent {
            LaunchedEffect(Unit){ if(packageName=="tech.ddowloader.www") OfficialUpdates.schedule(this@MainActivity) }
            var showStartup by remember { mutableStateOf(savedInstanceState==null) }
            if(showStartup){
                StartupScreen032()
                LaunchedEffect(Unit){
                    withFrameNanos{}
                    kotlinx.coroutines.delay(1500L)
                    showStartup=false
                }
            }else DDownloader()
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun DDownloader() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stream = remember(context) { context.preferences.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map { Settings(it[themeKey] ?: "Dark", it[wifiKey] ?: true, it[connectionsKey] ?: 8) } }
    val settings by stream.collectAsState(initial = Settings())
    var page by rememberSaveable { mutableStateOf(Page.Downloads) }
    var settingsOrigin by rememberSaveable { mutableStateOf(Page.Downloads) }
    var settingsSection by rememberSaveable { mutableStateOf("") }
    var settingsQuery by rememberSaveable { mutableStateOf("") }
    var settingsParent by rememberSaveable { mutableStateOf("") }
    var fileTool by rememberSaveable { mutableStateOf("") }
    fun openSettings(){settingsOrigin=page;settingsSection="";settingsQuery="";settingsParent="";page=Page.Settings}
    fun backSettings(){
        if(settingsSection.isNotBlank()){settingsSection=settingsParent;settingsParent=""}
        else if(settingsQuery.isNotBlank())settingsQuery=""
        else page=settingsOrigin
    }
    var downloadTab by rememberSaveable { mutableIntStateOf(0) }
    val tasks by Transfers.tasks.collectAsState()
    var fileType by rememberSaveable{mutableStateOf("Everything")}

    var addMode by rememberSaveable { mutableStateOf<String?>(null) }
    var urls by rememberSaveable { mutableStateOf("") }
    val widgetRequest by WidgetLaunch024.requests.collectAsState()
    LaunchedEffect(widgetRequest){if(widgetRequest>0){page=Page.Downloads;urls="";addMode="Add URL";WidgetLaunch024.requests.value=0}}
    var scheduleMinutes by rememberSaveable { mutableStateOf("0") }
    var chargingOnly by rememberSaveable { mutableStateOf(false) }
    var taskLimit by rememberSaveable { mutableStateOf("0") }
    var expectedHash by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    val dark = settings.theme == "Dark" || settings.theme == "AMOLED" || (settings.theme == "System" && isSystemInDarkTheme())
    val uiVersion by UiPrefs.version.collectAsState()
    val dynamic = remember(uiVersion){ExtraPrefs.bool(context,"ui_dynamic_color",false)}
    val colors = remember(context,dark,settings.theme,dynamic) { materialColors102(context,dark,settings.theme=="AMOLED",dynamic) }
    var offlineUrl by rememberSaveable { mutableStateOf("") }
    fun navigateBack(){
        when{
            page==Page.Settings->backSettings()
            page==Page.Files&&fileTool.isNotBlank()->{fileTool="";offlineUrl=""}
            else->page=Page.Downloads
        }
    }
    val haptic = LocalHapticFeedback.current
    val appearance by AppearancePrefs.state.collectAsState()
    LaunchedEffect(Unit){AppearancePrefs.load(context)}
    val awake by ExtraPrefs.awake.collectAsState()
    DisposableEffect(awake) {
        val w=(context as? android.app.Activity)?.window
        if(awake) w?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else w?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { w?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LaunchedEffect(Unit){ExtraPrefs.awake.value=ExtraPrefs.bool(context,"awake",false)}

    val drawer = rememberDrawerState(DrawerValue.Closed)
    var menu by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    val browserHolder=remember(context){lazy(LazyThreadSafetyMode.NONE){BrowserState(context)}}
    DisposableEffect(browserHolder){onDispose{if(browserHolder.isInitialized())browserHolder.value.close()}}

    MaterialTheme(colorScheme = colors, shapes = premiumShapes) {
        CustomizedAppearance(appearance) {
        val nav=remember(uiVersion){UiPrefs.read(context)}
        val destinations=listOf(Page.Downloads,Page.Browser,Page.Files,Page.Connect)
        val primary=destinations.filter{it!=Page.Browser||nav.bottomBrowser}.filter{it!=Page.Files||nav.bottomFiles}
        val shown=if(primary.size<3)destinations else primary
        if(context.packageName=="tech.ddowloader.www") OfficialUpdateStartupHost()
        androidx.activity.compose.BackHandler(enabled=page!=Page.Downloads&&!drawer.isOpen){navigateBack()}
        ModalNavigationDrawer(drawerState=drawer,gesturesEnabled=page!=Page.Browser&&page!=Page.Settings&&!(page==Page.Files&&fileTool.isNotBlank())&&nav.drawerGestures,drawerContent={
            ModalDrawerSheet(modifier=Modifier.widthIn(max=320.dp),drawerContainerColor=MaterialTheme.colorScheme.surface){
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    DrawerBrand()
                    if(!nav.bottomNav){
                        destinations.forEach{item->NavigationDrawerItem(label={Text(item.title)},selected=page==item,icon={Icon(item.icon,null)},onClick={page=item;scope.launch{drawer.close()}})}
                    }else if(shown.size!=destinations.size){
                        destinations.filter{it !in shown}.forEach{item->NavigationDrawerItem(label={Text(item.title)},selected=page==item,icon={Icon(item.icon,null)},onClick={page=item;scope.launch{drawer.close()}})}
                    }
                    HorizontalDivider(Modifier.padding(vertical=8.dp))
                    val secondary=listOf(Page.Home,Page.Statistics,Page.Settings)
                    secondary.forEach{item->NavigationDrawerItem(label={Text(if(item==Page.Home)"Dashboard" else item.title)},selected=page==item,icon={Icon(item.icon,null)},onClick={if(item==Page.Settings)openSettings() else page=item;scope.launch{drawer.close()}})}
                    if(nav.drawerFilters){
                        NavigationDrawerItem(label={Text("Torrents")},selected=page==Page.Downloads&&downloadTab==6,icon={Icon(Icons.Default.Hub,null)},onClick={fileType="Everything";downloadTab=6;page=Page.Downloads;scope.launch{drawer.close()}})
                        NavigationDrawerItem(label={Text("Scheduler")},selected=page==Page.Downloads&&downloadTab==7,icon={Icon(Icons.Default.Schedule,null)},onClick={fileType="Everything";downloadTab=7;page=Page.Downloads;scope.launch{drawer.close()}})
                    }
                    if(nav.drawerBatch)NavigationDrawerItem(label={Text("Batch downloads")},selected=false,icon={Icon(Icons.Default.PlaylistAdd,null)},onClick={urls="";addMode="Batch";scope.launch{drawer.close()}})
                }
            }
        }){
            BoxWithConstraints(Modifier.fillMaxSize()){
                val wide=maxWidth>=840.dp
                Row(Modifier.fillMaxSize()){
                    if(wide&&nav.bottomNav&&page!=Page.Settings&&!(page==Page.Files&&fileTool.isNotBlank()))NavigationRail(containerColor=MaterialTheme.colorScheme.surface){
                        Spacer(Modifier.height(12.dp))
                        shown.forEach{item->NavigationRailItem(selected=page==item,onClick={page=item},icon={Icon(item.icon,null)},label={Text(item.title)})}
                    }
                    Scaffold(modifier=Modifier.weight(1f),containerColor=MaterialTheme.colorScheme.background,topBar={
                        if(page!=Page.Browser||!nav.bottomNav)TopAppBar(title={
                            if(searching&&page==Page.Downloads) TextField(query,{query=it},placeholder={Text("Search downloads")},singleLine=true,modifier=Modifier.fillMaxWidth())
                            else Text(if(page==Page.Downloads)"DDownloader" else if(page==Page.Home)"Dashboard" else if(page==Page.Settings)SettingsRoutes102.title(settingsSection) else if(page==Page.Files&&fileTool.isNotBlank())fileTool else page.title,style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        },navigationIcon={
                            val canMenu=page in destinations&&!(page==Page.Files&&fileTool.isNotBlank())
                            IconButton(onClick={if(canMenu)scope.launch{drawer.open()} else navigateBack()}){
                                Icon(if(canMenu)Icons.Default.Menu else Icons.Default.ArrowBack,if(canMenu)"Open menu" else "Back")
                            }
                        },actions={
                            if(page==Page.Downloads&&nav.searchAction)IconButton(onClick={searching=!searching;if(!searching)query=""}){Icon(if(searching)Icons.Default.Close else Icons.Default.Search,if(searching)"Close search" else "Search downloads")}
                            if(page==Page.Downloads&&nav.browserAction&&(!nav.bottomNav||Page.Browser !in shown))IconButton(onClick={page=Page.Browser}){Icon(Icons.Default.Language,"Browser")}
                            if(page!=Page.Settings&&!(page==Page.Files&&fileTool.isNotBlank()))IconButton(onClick={openSettings()}){Icon(Icons.Default.Settings,"Settings")}
                            if(page==Page.Downloads)Box{
                                IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"Download options")}
                                DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                                    DropdownMenuItem(text={Text("Add URL")},onClick={menu=false;urls="";addMode="Add URL"})
                                    DropdownMenuItem(text={Text("Batch downloads")},onClick={menu=false;urls="";addMode="Batch"})
                                    DropdownMenuItem(text={Text("Start queue")},onClick={menu=false;Transfers.start(context)})
                                    DropdownMenuItem(text={Text("Statistics")},onClick={menu=false;page=Page.Statistics})
                                }
                            }
                        },colors=TopAppBarDefaults.topAppBarColors(containerColor=MaterialTheme.colorScheme.surface))
                    },bottomBar={
                        if(!wide&&nav.bottomNav&&page!=Page.Settings&&!(page==Page.Files&&fileTool.isNotBlank()))NavigationBar(containerColor=MaterialTheme.colorScheme.surface){
                            shown.forEach{item->NavigationBarItem(selected=page==item,onClick={page=item},icon={Icon(item.icon,null)},label={Text(item.title,maxLines=1,softWrap=false,style=MaterialTheme.typography.labelSmall)})}
                        }
                    },floatingActionButton={
                        if(page==Page.Downloads&&nav.addFab)ExtendedFloatingActionButton(onClick={urls="";addMode="Add URL"},icon={Icon(Icons.Default.Add,null)},text={Text("New download")})
                    }){padding->
                        val body=Modifier.fillMaxSize().padding(padding)
                        when(page){
                            Page.Browser -> BrowserScreen(browserHolder.value,body,onDownload={url->if(runCatching{java.net.URI(url).path.endsWith(".mpd",true)||java.net.URI(url).path.endsWith(".m3u8",true)}.getOrDefault(false)){offlineUrl=url;fileTool="Offline media";page=Page.Files}else{urls=url;addMode="Browser download"}})
                            Page.Downloads -> Box(body,contentAlignment=Alignment.TopCenter){
                                DownloadsScreen(tasks,settings.wifi,downloadTab,query,fileType,{fileType=it},Modifier.widthIn(max=900.dp).fillMaxSize()){downloadTab=it}
                            }
                            Page.Connect -> RemoteConnect031(onClose={page=Page.Downloads},modifier=body,embedded=true)
                            else -> Box(body,contentAlignment=Alignment.TopCenter){val scroll=key(page,settingsSection,fileTool){rememberScrollState()};Column(Modifier.widthIn(max=900.dp).fillMaxSize().verticalScroll(scroll).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                                when(page){
                                    Page.Home -> HomeScreen(tasks,onPage={page=it},onTorrent={downloadTab=6;page=Page.Downloads},onNotice={notice=it},onAdd={addMode=it;urls=""})
                                    Page.Statistics -> StatisticsPanel025()
                                    Page.Files -> when(fileTool){
                                        "Browse device folder"->AuthorizedFolderPanel()
                                        "Media conversion"->MediaPanel()
                                        "Offline media"->OfflineMediaPanel(offlineUrl)
                                        else->FileLibraryPanel(tasks,onTool={fileTool=it;if(it!="Offline media")offlineUrl=""})
                                    }
                                    Page.Settings -> key(settingsSection){SettingsScreen102(settings,settingsSection,settingsQuery,{settingsQuery=it},{id->settingsParent=if(settingsSection=="advanced")"advanced" else "";settingsSection=id},onTheme={value->scope.launch{context.preferences.edit{it[themeKey]=value}}},onWifi={value->scope.launch{context.preferences.edit{it[wifiKey]=value}}},onConnections={value->scope.launch{context.preferences.edit{it[connectionsKey]=value}}},restore={b->context.preferences.edit{it[themeKey]=b.theme;it[wifiKey]=b.wifi;it[connectionsKey]=b.connections};AdvancedPrefs.put(context,"concurrent",b.concurrent);AdvancedPrefs.put(context,"global",b.global);PrivacyPrefs.set(context,b.tracker)})}
                                    else -> Unit
                                }
                            }}
                        }
                    }
                }
            }
        }
        addMode?.let { mode ->
            AdvancedDownloadEditor({url->addMode=null;page=Page.Browser;val b=browserHolder.value;b.active?.let{b.navigate(it,url)}},mode, urls, settings, onDismiss={addMode=null}, onSubmit={entries, name, options, delay, charging, limit, hash, paused, priority, destination ->
                val errors=mutableListOf<String>()
                entries.forEach { u ->
                    runCatching { Transfers.add(u,options,System.currentTimeMillis()+delay*60000,charging,limit,hash,name,paused,priority,destination) }.onFailure { errors.add(it.message ?: "Invalid download") }
                }
                addMode=null; downloadTab=0; page=Page.Downloads
                if(errors.isNotEmpty()) notice=errors.joinToString("\n")
            })
        }
        notice?.let { message -> AlertDialog(onDismissRequest = { notice = null }, shape=CardShape019(), title = { Text("DDownloader") }, text = { Text(message) }, confirmButton = { TextButton(onClick = { notice = null },modifier=Modifier.heightIn(min=48.dp)) { Text("Close") } }) }
    }
        }
}
@Composable private fun HomeScreen(tasks: List<Transfer>, onPage: (Page) -> Unit, onTorrent: () -> Unit, onNotice: (String) -> Unit, onAdd: (String) -> Unit) {
    val context = LocalContext.current
    var storage by remember { mutableStateOf(StatFs(context.filesDir.path)) }
    LaunchedEffect(tasks.any{it.state=="Active"}) { while(true) { storage=StatFs(context.filesDir.path); kotlinx.coroutines.delay(if(tasks.any{it.state=="Active"})5000L else 30000L) } }
    PremiumSpeed(tasks)
    StorageVisual(storage.availableBytes,storage.totalBytes)
    Text("Quick actions", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionTile("Add URL", Icons.Default.AddLink, Modifier.weight(1f)) { onAdd("Add URL") }
        ActionTile("Browser", Icons.Default.Language, Modifier.weight(1f)) { onPage(Page.Browser) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionTile("Torrent", Icons.Default.Hub, Modifier.weight(1f), onTorrent)
        ActionTile("Batch", Icons.Default.PlaylistAdd, Modifier.weight(1f)) { onAdd("Batch") }
    }
    Text("Downloads", style = MaterialTheme.typography.titleMedium)
    if(tasks.none { it.state == "Active" }) EmptyModule(Icons.Default.DownloadDone, "No active transfers", "Add a URL to begin.") else tasks.filter { it.state == "Active" }.forEach { TransferCard(it) }
    OutlinedButton(onClick = { onPage(Page.Downloads) }, modifier = Modifier.fillMaxWidth()) { Text("Open downloads") }
}
@Composable private fun ActionTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = modifier) { Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) { Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment=Alignment.Center){Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)}; Text(label,style=MaterialTheme.typography.labelLarge) } }
}
@Composable private fun EmptyModule(icon: ImageVector, title: String, message: String) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) { Icon(icon, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary); Text(title, style = MaterialTheme.typography.titleMedium); Text(message, style = MaterialTheme.typography.bodyMedium) } }
}
@Composable private fun DownloadsScreen(tasks:List<Transfer>,wifiOnly:Boolean,selected:Int,query:String,fileType:String,onType:(String)->Unit,modifier:Modifier=Modifier,onSelect:(Int)->Unit){
    var order by rememberSaveable{mutableStateOf("Default")}
    var sorting by remember{mutableStateOf(false)}
    var more by remember{mutableStateOf(false)}
    var typeMenu by remember{mutableStateOf(false)}
    var selection by remember(selected,query,fileType){mutableStateOf(emptySet<String>())}
    var selecting by remember{mutableStateOf(false)}
    val labels=listOf("All","Active","Paused","Queued","Completed","Failed","Torrents","Scheduler")
    val matches=tasks.filter{t->(selected==0||selected==7&&ClassicRules.scheduled(t)||selected in 1..5&&t.state==labels[selected])&&t.name.contains(query,true)&&ClassicRules.matches(t.name,fileType)}
    val filtered=when(order){"Name"->matches.sortedBy{it.name.lowercase()};"Size"->matches.sortedByDescending{it.total};"Progress"->matches.sortedByDescending{VisualRules.fraction(it.bytes,it.total)};else->matches}
    androidx.activity.compose.BackHandler(enabled=selection.isNotEmpty()||selecting){selection=emptySet();selecting=false}
    Column(modifier){
        // Keep the full status set available, without eight cramped top tabs.
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
            listOf(0,1,4).forEach{i->FilterChip(selected=selected==i,onClick={onSelect(i)},label={Text(labels[i])})}
            Box{
                FilterChip(selected=selected !in listOf(0,1,4),onClick={more=true},label={Text(if(selected in listOf(0,1,4))"More" else labels[selected.coerceIn(0,7)])},trailingIcon={Icon(Icons.Default.ArrowDropDown,null)})
                DropdownMenu(expanded=more,onDismissRequest={more=false}){listOf(2,3,5,6,7).forEach{i->DropdownMenuItem(text={Text(labels[i])},onClick={more=false;onSelect(i)})}}
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
            Box{
                TextButton(onClick={typeMenu=true}){Icon(Icons.Default.FilterList,null);Spacer(Modifier.width(4.dp));Text(fileType)}
                DropdownMenu(expanded=typeMenu,onDismissRequest={typeMenu=false}){ClassicRules.types.forEach{type->DropdownMenuItem(text={Text(type)},onClick={onType(type);typeMenu=false})}}
            }
            Spacer(Modifier.weight(1f))
            Box{
                IconButton(onClick={sorting=true}){Icon(Icons.Default.Sort,"Sort downloads")}
                DropdownMenu(expanded=sorting,onDismissRequest={sorting=false}){listOf("Default","Name","Size","Progress").forEach{v->DropdownMenuItem(text={Text(v)},onClick={order=v;sorting=false})}}
            }
            TextButton(onClick={selecting=!selecting;if(!selecting)selection=emptySet()}){Text(if(selecting)"Done" else "Select")}
        }
        if(selected!=6&&(selecting||selection.isNotEmpty()))BulkTransferBar022(tasks,filtered,selection,{selection=it})
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(start=16.dp,end=16.dp,top=8.dp,bottom=96.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            if(selected!=6)item{DownloadOverview102(tasks)}
            if(selected==6)item{TorrentPanel(wifiOnly)}
            else if(filtered.isEmpty())item{EmptyModule(Icons.Default.Download,"No downloads","Add a download or change the filters.")}
            else items(filtered,key={it.id}){t->
                Row(verticalAlignment=Alignment.CenterVertically){
                    if(selecting)Checkbox(t.id in selection,{selection=if(t.id in selection)selection-t.id else selection+t.id})
                    Box(Modifier.weight(1f)){DownloadRow102(t,t.id in selection,{selecting=true;selection=if(t.id in selection)selection-t.id else selection+t.id}){TransferCard(t)}}
                }
            }
        }
    }
}
@Composable private fun TransferCard(t: Transfer) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth(),shape=CardShape019()) { Column(Modifier.padding(CardPadding019()), verticalArrangement = Arrangement.spacedBy(if(AppearancePrefs.state.collectAsState().value.compact)4.dp else 8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){FileTypeIcon(t.name);Column(Modifier.weight(1f)){Text(t.name, style = MaterialTheme.typography.titleMedium,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis);Text(t.state,style=MaterialTheme.typography.labelMedium,color=StatusColor019(t.state))};TransferDetails(t)}
        Text("${VisualRules.bytes(t.bytes)} / ${VisualRules.bytes(t.total)}",style=MaterialTheme.typography.bodySmall)
        if(t.total > 0) LinearProgressIndicator(progress = { (t.bytes.toDouble()/t.total).toFloat().coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth()) else if(t.state == "Active") LinearProgressIndicator(Modifier.fillMaxWidth())
        if(t.state == "Active") Text("${t.speed / 1024} KiB/s • ETA ${if(t.speed > 0 && t.total >= t.bytes) ((t.total-t.bytes)/t.speed).toString()+" s" else "—"}")
        if(t.state=="Queued" && t.notBefore>System.currentTimeMillis()) Text("Scheduled: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(t.notBefore))}");  if(t.error.isNotBlank()) Text(t.error, color = MaterialTheme.colorScheme.error)

        if(t.state in listOf("Queued","Paused","Failed")){
            Row{listOf("Low","Normal","High").forEachIndexed{i,label->FilterChip(selected=t.priority==i,onClick={Transfers.update(t.id){it.copy(priority=i)}},label={Text(label)},modifier=Modifier.padding(end=4.dp))}}
        }
        if(t.state=="Failed") ReplaceFailedLink(t)
        if(t.state=="Completed"){
            if(t.exportUri.isNotBlank())Text("Automatically saved to selected folder")
            if(t.exportError.isNotBlank())Text("Automatic save failed: "+t.exportError+" — local file retained",color=MaterialTheme.colorScheme.error)
            CompletedActions(t)
        }
        Row { if(t.state in listOf("Active","Queued")) TextButton(onClick = { Transfers.start(context,"pause",t.id) }) { Text("Pause") }; if(t.state in listOf("Paused","Failed","Cancelled")) TextButton(onClick = { Transfers.start(context,"resume",t.id) }) { Text("Resume / retry") }; if(t.state !in listOf("Completed","Cancelled")) TextButton(onClick = { Transfers.start(context,"cancel",t.id) }) { Text("Cancel") } }
    } }
}
@Composable private fun CompletedFiles(tasks: List<Transfer>) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<Transfer?>(null) }
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val task = selected
        if(uri != null && task != null) scope.launch { message = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri)?.use { out -> java.io.File(Transfers.directory(task.id),"completed.bin").inputStream().use { it.copyTo(out) } } ?: error("Cannot open destination"); "Exported ${task.name}" }.getOrElse { it.message ?: "Export failed" } } }
    }
    if(message.isNotEmpty()) Text(message)
    if(tasks.none { it.state == "Completed" }) EmptyModule(Icons.Default.Folder,"No downloaded files","Completed files appear here.")
    tasks.filter { it.state == "Completed" }.forEach { t -> Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Text(t.name,Modifier.weight(1f)); TextButton(onClick = { selected=t; picker.launch(t.name) }) { Text("Export") } } } }
}
