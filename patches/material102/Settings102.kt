package com.ddownloader.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal data class SettingDestination102(val id:String,val title:String,val summary:String,val icon:ImageVector,val terms:String)
internal object SettingsRoutes102 {
    val everyday=listOf(
        SettingDestination102("downloads","Downloads & network","Download profile, Wi-Fi, speed limit",Icons.Default.Download,"internet connection cellular mobile data battery standard high speed bandwidth limit queue"),
        SettingDestination102("appearance","Appearance","Theme, color, text size",Icons.Default.Palette,"light dark system amoled dynamic wallpaper accent font compact grid"),
        SettingDestination102("browser","Browser","Homepage, search engine, page display",Icons.Default.Language,"Google Bing DuckDuckGo images zoom"),
        SettingDestination102("storage","Files & storage","Save folder, file view, free space",Icons.Default.Folder,"destination disk library thumbnails sorting folder export"),
        SettingDestination102("notifications","Notifications","Download alerts and Android permissions",Icons.Default.Notifications,"alerts sound vibration widgets"),
        SettingDestination102("privacy","Privacy & backup","Tracker protection, backups and restore",Icons.Default.Security,"cookies history clear storage reset settings import export"),
        SettingDestination102("advanced","Advanced settings","Technical controls and personalization",Icons.Default.Tune,"tuning advanced"),
        SettingDestination102("about","About DDownloader","Version and app information",Icons.Default.Info,"developer license package update version")
    )
    val advanced=listOf(
        SettingDestination102("download-tuning","Download tuning","Connections, retry, timeout, charging",Icons.Default.Speed,"HTTP parallel threads retries interval timeout priority concurrent speed limit"),
        SettingDestination102("network-budget","Data usage","Metered data budget and active network",Icons.Default.Wifi,"unmetered HTTP mobile cellular budget network"),
        SettingDestination102("scheduler","Scheduler","Download times and battery conditions",Icons.Default.Schedule,"charging schedule recurring days battery"),
        SettingDestination102("torrent","Torrents","Peer limits and seeding",Icons.Default.Hub,"torrent ratio upload download DHT local peer discovery"),
        SettingDestination102("browser-advanced","Browser controls","JavaScript, cookies, toolbar and history",Icons.Default.Language,"privacy history javascript cookies toolbar page resources"),
        SettingDestination102("media","Media conversion","Video quality, audio bitrate",Icons.Default.Movie,"MP3 HLS DASH bitrate conversion offline"),
        SettingDestination102("player","Player preferences","Playback, subtitles and playlist",Icons.Default.PlayArrow,"player audio video shuffle repeat fit external subtitles speed"),
        SettingDestination102("style","Advanced appearance","Custom color, fonts, corner styles",Icons.Default.Palette,"hex color preset custom style theme text"),
        SettingDestination102("navigation","Navigation & gestures","Toolbar, navigation and shortcuts",Icons.Default.Menu,"sidebar menu bottom bar gestures"),
        SettingDestination102("performance","Performance","Resource profile and keep screen awake",Icons.Default.Speed,"memory RAM lite balanced enhanced awake cache"),
        SettingDestination102("diagnostics","Diagnostics","Device information and diagnostic export",Icons.Default.Build,"memory device android logs support")
    )
    fun title(id:String)=(everyday+advanced).firstOrNull{it.id==id}?.title?:"Settings"
    fun search(query:String):List<SettingDestination102>{
        val words=query.trim().lowercase().split(Regex("\\s+")).filter{it.isNotEmpty()}
        return (everyday+advanced).filter { row->words.all{it in ("${row.title} ${row.summary} ${row.terms}").lowercase()} }
    }
}
@Composable private fun SettingsLink102(item:SettingDestination102,onClick:()->Unit){
    Surface(onClick=onClick,modifier=Modifier.fillMaxWidth().heightIn(min=68.dp),color=MaterialTheme.colorScheme.surface){
        Row(Modifier.padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
            Surface(color=MaterialTheme.colorScheme.secondaryContainer,shape=RoundedCornerShape(12.dp)){
                Icon(item.icon,null,Modifier.padding(10.dp).size(22.dp),tint=MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(item.title,style=MaterialTheme.typography.bodyLarge)
                Text(item.summary,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable private fun SettingsGroup102(title:String,content:@Composable ColumnScope.()->Unit){
    Text(title,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(start=4.dp,top=6.dp))
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}
@Composable private fun SettingsLinks102(items:List<SettingDestination102>,onOpen:(String)->Unit){
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        items.forEachIndexed{i,row->
            if(i>0)HorizontalDivider(Modifier.padding(start=72.dp),color=MaterialTheme.colorScheme.outlineVariant)
            SettingsLink102(row){onOpen(row.id)}
        }
    }
}
@Composable internal fun SettingsScreen102(settings:Settings,section:String,query:String,onQuery:(String)->Unit,onOpen:(String)->Unit,onTheme:(String)->Unit,onWifi:(Boolean)->Unit,onConnections:(Int)->Unit,restore:suspend(BackupSettings)->Unit){
    val c=LocalContext.current
    val revision by SettingsUX027.revision.collectAsState()
    if(section.isBlank()){
        OutlinedTextField(query,onQuery,placeholder={Text("Search settings")},leadingIcon={Icon(Icons.Default.Search,null)},trailingIcon={if(query.isNotBlank())IconButton(onClick={onQuery("")}){Icon(Icons.Default.Close,"Clear search")}},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp))
        if(query.isBlank()){
            SettingsLinks102(SettingsRoutes102.everyday.take(6),onOpen)
            SettingsLinks102(SettingsRoutes102.everyday.drop(6),onOpen)
        }else{
            val found=SettingsRoutes102.search(query)
            if(found.isEmpty())Text("No matching settings",modifier=Modifier.padding(16.dp),color=MaterialTheme.colorScheme.onSurfaceVariant)
            else SettingsLinks102(found,onOpen)
        }
        return
    }
    if(section=="advanced"){
        SettingsLinks102(SettingsRoutes102.advanced,onOpen);return
    }
    when(section){
        "downloads"->{
            SettingsGroup102("Network"){
                Row(Modifier.fillMaxWidth().heightIn(min=52.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){Text("Wi-Fi only");Text("New downloads wait for Wi-Fi",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                    Switch(settings.wifi,onWifi)
                }
                ExtraToggle("Download only while charging by default","default_charging",false)
            }
            DownloadProfiles027(settings,onConnections)
            SettingsGroup102("Speed and queue"){
                val count=remember(revision){AdvancedPrefs.concurrent(c)}
                PresetNumber026("Simultaneous downloads","concurrent",count,2,1,5){AdvancedPrefs.put(c,"concurrent",it);SettingsUX027.changed(c,"Simultaneous downloads")}
                val cap=remember(revision){AdvancedPrefs.global(c)}
                PresetNumber026("Global speed limit","global",cap,0,0,100000){AdvancedPrefs.put(c,"global",it);SettingsUX027.changed(c,"Global speed limit")}
                ExtraNumber("Default per-file speed limit","default_task_limit",0,0,100000)
            }
        }
        "appearance"->{
            SettingsGroup102("Display"){
                SettingChoice("Theme",settings.theme,listOf("System","Light","Dark","AMOLED"),onTheme)
                AppearanceOptionsPanel()
            }
        }
        "browser"->{
            SettingsGroup102("Start page and search"){BrowserOptionsPanel()}
            SettingsGroup102("Website display"){ExtraNumber("Page text size (%)","zoom",100,75,200);ExtraToggle("Load website images","images",true)}
        }
        "storage"->{
            SettingsGroup102("Default download location"){DestinationPanel()}
            SettingsGroup102("File list"){
                ExtraToggle("Use grid view","file_grid",false)
                ExtraToggle("Show image and video thumbnails","library_thumbnails",true)
                ExtraToggle("Reverse file order","file_descending",false)
                ExtraToggle("Organize exported files into category folders","category_folders",false)
                ExtraNumber("Keep free space (MiB)","storage_reserve",128,0,32768)
            }
            SettingsGroup102("Storage maintenance"){StorageToolsPanel()}
        }
        "notifications"->SettingsGroup102("Download alerts"){
            NotificationOptionsPanel()
            TextButton(onClick={runCatching{c.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,c.packageName))}}){Text("Android notification settings")}
        }
        "privacy"->{
            SettingsGroup102("Privacy"){PrivacyDetailsPanel()}
            SettingsGroup102("Backup and restore"){ComprehensiveBackupPanel(settings,restore)}
        }
        "about"->SettingsGroup102("App information"){AboutDetailsPanel()}
        "download-tuning"->{
            SettingsGroup102("Connections and recovery"){
                PresetNumber026("Connections per download","connections",settings.connections,8,1,32){onConnections(it);SettingsUX027.changed(c,"Connections per download")}
                ExtraNumber("Retry attempts","retries",3,1,10)
                ExtraNumber("Retry interval (seconds)","retry_delay",1,1,60)
                ExtraNumber("Connection timeout (seconds)","connect",15,5,120)
                ExtraNumber("Read timeout (seconds)","read",15,5,120)
                ExtraNumber("Default priority (0 low, 1 normal, 2 high)","default_priority",1,0,2)
                TextButton(onClick={Transfers.start(c)}){Text("Start queue")}
                Text("Connection settings apply to new connections.",style=MaterialTheme.typography.bodySmall)
            }
        }
        "network-budget"->SettingsGroup102("Mobile data"){
            ExtraToggle("Require unmetered network","unmetered_http",false)
            ExtraNumber("Daily metered limit (MiB; 0 unlimited)","metered_budget",0,0,100000)
            var network by remember{mutableStateOf("")}
            TextButton(onClick={network=DownloadInspection.network(c)+" · Metered HTTP today: "+(HttpBudget.used(c)/1048576)+" MiB"}){Text("Check active network")}
            if(network.isNotBlank())Text(network)
        }
        "scheduler"->SettingsGroup102("Schedule"){SchedulerOptionsPanel()}
        "torrent"->SettingsGroup102("Torrent defaults"){
            ExtraNumber("Download speed limit","torrent_down",0,0,100000)
            ExtraNumber("Upload speed limit","torrent_up",128,1,100000)
            ExtraNumber("Seeding ratio (0 stops at completion)","torrent_ratio",0,0,10)
            ExtraNumber("Simultaneous torrent jobs","torrent_jobs",3,1,3)
            ExtraNumber("Peer connection limit","torrent_peers",50,5,200)
            ExtraNumber("Seeding time limit (minutes; 0 unlimited)","torrent_seed_minutes",0,0,10080)
            ExtraToggle("Enable DHT discovery","torrent_dht",true)
            ExtraToggle("Enable local peer discovery","torrent_lsd",false)
            ExtraToggle("Prefer sequential pieces","torrent_sequential",false)
            Text("Defaults apply to newly added torrents. Share only files you have permission to distribute.",style=MaterialTheme.typography.bodySmall)
        }
        "browser-advanced"->{SettingsGroup102("Browser behavior"){BrowserExtendedPanel()};SettingsGroup102("Toolbar buttons"){ToolbarSettingsPanel()}}
        "media"->{SettingsGroup102("Media downloads"){MediaExtendedPanel()};SettingsGroup102("Format and quality"){MediaQualityPanel()}}
        "player"->SettingsGroup102("Playback"){PlayerOptionsPanel()}
        "style"->{SettingsGroup102("Custom accent"){CustomAccent102()};SettingsGroup102("Style preferences"){AdvancedStylePanel019(onTheme)}}
        "navigation"->{SettingsGroup102("Navigation"){key(UiPrefs.version.collectAsState().value){UiOptionsPanel()}};SettingsGroup102("Gestures"){GestureSettings022()}}
        "performance"->{SettingsGroup102("Power"){ExtraToggle("Keep screen awake","awake",false)};SettingsGroup102("Performance profile"){PerformancePanel023()}}
        "diagnostics"->SettingsGroup102("Device"){
            Text("Android API: "+android.os.Build.VERSION.SDK_INT)
            val am=c.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            var memory by remember{mutableStateOf("")}
            TextButton(onClick={val info=android.app.ActivityManager.MemoryInfo();am.getMemoryInfo(info);memory="Available device memory: "+(info.availMem/1048576)+" MiB / "+(info.totalMem/1048576)+" MiB"}){Text("Read memory snapshot")}
            if(memory.isNotBlank())Text(memory)
            DiagnosticsExportPanel()
        }
    }
}
