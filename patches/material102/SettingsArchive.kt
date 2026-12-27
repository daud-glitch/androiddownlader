package com.ddownloader.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.StatFs
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import org.json.JSONArray
import java.net.URI

internal object SettingsArchive {
    val categories=linkedMapOf(
        "General" to "awake performance_mode settings_advanced",
        "Appearance" to "style_radius style_density style_mono style_font style_status style_one_hand style_preset dashboard_layout dashboard_graph",
        "Navigation" to "ui_drawer_gestures ui_drawer_filters ui_drawer_batch ui_search ui_browser ui_bottom ui_bottom_browser ui_bottom_files ui_fab ui_animation gesture_swipe gesture_hold gesture_haptic",
        "Downloads & Network" to "retries connect read default_task_limit default_charging retry_delay default_priority unmetered_http metered_budget",
        "Browser" to "zoom images browser_bottom browser_toolbar browser_restore browser_history browser_js browser_cookies toolbar_back toolbar_forward toolbar_reload toolbar_home toolbar_bookmark toolbar_download",
        "Media & Player" to "offline_parallel audio_first mp3_bitrate quality subtitle_size subtitle_yellow player_speed player_resume player_shuffle player_repeat player_fit player_external",
        "Torrents" to "torrent_down torrent_up torrent_ratio torrent_jobs torrent_peers torrent_seed_minutes torrent_dht torrent_lsd torrent_sequential",
        "Storage" to "file_grid file_descending category_folders storage_reserve library_thumbnails",
        "Notifications" to "notify_complete notify_failed notify_group notify_speed notify_torrent_complete notify_torrent_failed notify_pause_action notify_eta notify_retry",
        "Scheduler" to "schedule_window schedule_start schedule_stop schedule_battery schedule_days"
    )
    private val boolKeys=("ui_animation settings_advanced notify_eta notify_retry gesture_swipe gesture_hold gesture_haptic library_thumbnails style_mono style_one_hand dashboard_graph ui_drawer_gestures ui_drawer_filters ui_drawer_batch ui_search ui_browser ui_bottom ui_bottom_browser ui_bottom_files ui_fab awake default_charging unmetered_http images browser_bottom browser_toolbar browser_restore browser_history browser_js browser_cookies toolbar_back toolbar_forward toolbar_reload toolbar_home toolbar_bookmark toolbar_download audio_first subtitle_yellow player_resume player_shuffle player_repeat player_fit player_external torrent_dht torrent_lsd torrent_sequential file_grid file_descending category_folders notify_complete notify_failed notify_group notify_speed notify_torrent_complete notify_torrent_failed notify_pause_action schedule_window").split(" ").toSet()
    private val intKeys=categories.values.flatMap{it.split(" ")}.toSet()-boolKeys
    private fun validExtra(k:String,v:Any):Boolean{
        if(k=="performance_mode")return v is Int&&v in 0..3
        if(k.startsWith("style_")||k=="dashboard_layout")return StyleRules019.valid(k,v)
        return if(k in boolKeys) v is Boolean else if(k in intKeys||k.startsWith("site_zoom_")&&k.length<=270) v is Int&&v in 0..100000 else false
    }
    private fun prefs(c:Context,name:String)=c.getSharedPreferences(name,Context.MODE_PRIVATE)
    fun snapshot(c:Context,s:Settings,bookmarks:Boolean,history:Boolean):JSONObject{
        val extra=JSONObject()
        prefs(c,"extra_settings").all.forEach{(k,v)->if(v!=null&&validExtra(k,v))extra.put(k,v)}
        val a=AppearancePrefs.state.value
        val j=JSONObject().put("schema",2).put("theme",s.theme).put("wifi",s.wifi).put("connections",s.connections)
            .put("concurrent",AdvancedPrefs.concurrent(c)).put("global",AdvancedPrefs.global(c)).put("tracker",PrivacyPrefs.enabled(c))
            .put("extra",extra).put("appearance",JSONObject().put("accent",a.accent).put("scale",a.scale).put("compact",a.compact))
            .put("browser",JSONObject().put("home",BrowserOptions.home(c)).put("engine",BrowserOptions.engine(c)))
        if(bookmarks){
            val arr=JSONArray(prefs(c,"browser").getString("bookmarks","[]"))
            j.put("bookmarks",arr)
        }
        if(history){
            val arr=JSONArray()
            Transfers.tasks.value.take(10000).forEach{t->arr.put(JSONObject().put("name",t.name).put("state",t.state).put("bytes",t.bytes).put("total",t.total))}
            j.put("downloadHistory",arr)
        }
        return j
    }
    fun validate(j:JSONObject):BackupSettings{
        require(j.getInt("schema") in 1..2){"Unsupported backup version"}
        val b=BackupSettings(j.getString("theme"),j.getBoolean("wifi"),j.getInt("connections"),j.getInt("concurrent"),j.getInt("global"),j.getBoolean("tracker")).validate()
        if(j.getInt("schema")==2){
            val extra=j.getJSONObject("extra");require(extra.length()<=2000)
            extra.keys().forEach{k->require(validExtra(k,extra.get(k))){"Invalid setting: "+k}}
            val a=j.getJSONObject("appearance");require((a.getString("accent") in listOf("Default","Blue","Teal","Purple","Orange")||a.getString("accent").matches(Regex("#[0-9A-Fa-f]{6}"))));require(a.getInt("scale") in 90..120);a.getBoolean("compact")
            val browser=j.getJSONObject("browser");require(BrowserOptions.validHome(browser.getString("home")));require(browser.getString("engine") in listOf("Google","Bing","DuckDuckGo"))
            j.optJSONArray("bookmarks")?.let{arr->require(arr.length()<=1000);for(i in 0 until arr.length()){val u=URI(arr.getString(i));require(u.scheme in listOf("http","https")&&!u.host.isNullOrBlank()&&u.userInfo==null)}}
            j.optJSONArray("downloadHistory")?.let{arr->require(arr.length()<=10000);for(i in 0 until arr.length()){val row=arr.getJSONObject(i);require(row.getString("name").length<=180);row.getString("state");row.getLong("bytes");row.getLong("total")}}
        }
        return b
    }
    fun applyExtras(c:Context,j:JSONObject){
        if(j.getInt("schema")!=2)return
        val e=j.getJSONObject("extra");val editor=prefs(c,"extra_settings").edit()
        prefs(c,"extra_settings").all.forEach{(k,v)->if(v!=null&&validExtra(k,v))editor.remove(k)}
        e.keys().forEach{k->when(val v=e.get(k)){is Boolean->editor.putBoolean(k,v);is Int->editor.putInt(k,v)}}
        check(editor.commit()){"Cannot save preferences"}
        SettingsUX027.revision.value++
        ExtraPrefs.awake.value=ExtraPrefs.bool(c,"awake",false)
        DashboardPrefs.revision.value++;UiPrefs.version.value++;Performance023.foreground(c);Performance023.revision.value++
        val a=j.getJSONObject("appearance");AppearancePrefs.save(c,AppearanceOptions(a.getString("accent"),a.getInt("scale"),a.getBoolean("compact")))
        val b=j.getJSONObject("browser");BrowserOptions.saveHome(c,b.getString("home"));BrowserOptions.saveEngine(c,b.getString("engine"))
        j.optJSONArray("bookmarks")?.let{prefs(c,"browser").edit().putString("bookmarks",it.toString()).apply()}
        j.optJSONArray("downloadHistory")?.let{prefs(c,"archive_history").edit().putString("rows",it.toString()).apply()}
    }
    fun reset(c:Context,category:String){
        val p=prefs(c,"extra_settings");val e=p.edit()
        categories[category]?.split(" ")?.forEach{e.remove(it)}
        if(category=="Browser"){p.all.keys.filter{it.startsWith("site_zoom_")}.forEach{e.remove(it)};prefs(c,"browser_options").edit().clear().apply()}
        e.apply();ExtraPrefs.awake.value=ExtraPrefs.bool(c,"awake",false)
        if(category=="Appearance")StylePrefs019.reset(c)
        if(category=="Navigation"){UiPrefs.version.value++}
    }
    fun diagnostics(c:Context):String{
        val m=Debug.MemoryInfo();Debug.getMemoryInfo(m)
        val fs=StatFs(c.filesDir.path)
        val counts=Transfers.tasks.value.groupingBy{it.state}.eachCount()
        return JSONObject().put("version",c.packageManager.getPackageInfo(c.packageName,0).versionName).put("package",c.packageName)
            .put("androidApi",Build.VERSION.SDK_INT).put("abis",JSONArray(Build.SUPPORTED_ABIS.toList())).put("processPssKiB",m.totalPss)
            .put("freeStorageMiB",fs.availableBytes/1048576).put("transferCounts",JSONObject(counts)).toString(2)
    }
}
@Composable internal fun ComprehensiveBackupPanel(settings:Settings,restore:suspend (BackupSettings)->Unit){
    val c=LocalContext.current;val scope=rememberCoroutineScope()
    var msg by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
    var bookmarks by remember{mutableStateOf(false)};var history by remember{mutableStateOf(false)}
    var pending by remember{mutableStateOf<JSONObject?>(null)};var reset by remember{mutableStateOf<String?>(null)}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){u->
        if(u!=null){busy=true;scope.launch{try{val data=SettingsArchive.snapshot(c,settings,bookmarks,history).toString(2);withContext(Dispatchers.IO){c.contentResolver.openOutputStream(u,"w")?.use{it.write(data.toByteArray())}?:error("No output")};msg="Backup exported"}catch(e:CancellationException){throw e}catch(e:Exception){msg=e.message.orEmpty()}finally{busy=false}}}
    }
    val import=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->
        if(u!=null){busy=true;scope.launch{try{pending=withContext(Dispatchers.IO){val bytes=c.contentResolver.openInputStream(u)?.use{input->val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=4*1024*1024){"Backup too large"};out.write(buf,0,n)};out.toByteArray()}?:error("No input");JSONObject(bytes.toString(Charsets.UTF_8)).also{SettingsArchive.validate(it)}}}catch(e:CancellationException){throw e}catch(e:Exception){msg=e.message?:"Invalid backup"}finally{busy=false}}}
    }
    Text("Settings backup and restore",style=MaterialTheme.typography.titleMedium)
    Row{Checkbox(bookmarks,{bookmarks=it});Text("Include bookmarks (may contain private URLs)",Modifier.padding(top=12.dp))}
    Row{Checkbox(history,{history=it});Text("Include download history summary",Modifier.padding(top=12.dp))}
    Text("Plain JSON backup. No cookies, passwords, download source URLs, file contents or folder grants. Keep optional bookmark backups private.",style=MaterialTheme.typography.bodySmall)
    Row{TextButton(enabled=!busy,onClick={export.launch("DDownloader-backup.json")}){Text("Export backup")};TextButton(enabled=!busy,onClick={import.launch(arrayOf("application/json","text/plain"))}){Text("Restore backup")}}
    pending?.let{j->AlertDialog(onDismissRequest={pending=null},title={Text("Restore saved preferences?")},text={Text("Existing preferences and included bookmark lists will be replaced. Download history is restored as an archive, not as runnable tasks. Restart the app after restoring.")},confirmButton={TextButton(onClick={pending=null;busy=true;scope.launch{try{restore(SettingsArchive.validate(j));SettingsArchive.applyExtras(c,j);msg="Restored. Restart the app to reload all controls."}catch(e:CancellationException){throw e}catch(e:Exception){msg=e.message?:"Restore failed"}finally{busy=false}}}){Text("Restore")}},dismissButton={TextButton(onClick={pending=null}){Text("Cancel")}})}
    var archived by remember{mutableStateOf(false)}
    TextButton(onClick={archived=!archived}){Text(if(archived)"Hide archived history" else "View restored history")}
    if(archived){val arr=runCatching{JSONArray(c.getSharedPreferences("archive_history",0).getString("rows","[]"))}.getOrDefault(JSONArray());Text(arr.length().toString()+" archived entries");for(i in 0 until minOf(arr.length(),100)){val row=arr.getJSONObject(i);Text(row.optString("name")+" · "+row.optString("state")+" · "+row.optLong("bytes")/1024+" KiB")}}
    var resetMenu by remember{mutableStateOf(false)}
    Box{
        OutlinedButton(enabled=!busy,onClick={resetMenu=true},modifier=Modifier.fillMaxWidth()){Text("Reset a settings category")}
        DropdownMenu(expanded=resetMenu,onDismissRequest={resetMenu=false}){
            (SettingsArchive.categories.keys+listOf("Appearance","Core settings")).forEach{category->DropdownMenuItem(text={Text(category)},onClick={resetMenu=false;reset=category})}
        }
    }
    reset?.let{category->AlertDialog(onDismissRequest={reset=null},title={Text("Reset "+category+"?")},text={Text("Only preferences in this category will be reset. Files and tasks are preserved.")},confirmButton={TextButton(onClick={reset=null;scope.launch{if(category=="Core settings")restore(BackupSettings("Dark",true,8,2,0,true))else SettingsArchive.reset(c,category);msg="Reset completed. Restart the app to reload."}}){Text("Reset")}},dismissButton={TextButton(onClick={reset=null}){Text("Cancel")}})}
    var factory by remember{mutableStateOf(false)}
    TextButton(onClick={factory=true}){Text("Factory reset via Android settings",color=MaterialTheme.colorScheme.error)}
    if(factory)AlertDialog(onDismissRequest={factory=false},title={Text("Open Android storage settings?")},text={Text("Clearing application storage there deletes all local tasks, files, preferences and browser data. Export anything important first. Nothing is erased by opening settings.")},confirmButton={TextButton(onClick={factory=false;c.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+c.packageName)))}){Text("Open settings")}},dismissButton={TextButton(onClick={factory=false}){Text("Cancel")}})
    if(busy)LinearProgressIndicator()
    if(msg.isNotBlank())Text(msg)
}
@Composable internal fun PrivacyDetailsPanel(){
    val c=LocalContext.current;var tracker by remember{mutableStateOf(PrivacyPrefs.enabled(c))}
    var confirm by remember{mutableStateOf(false)};var message by remember{mutableStateOf("")}
    Row{Text("Block known third-party trackers",Modifier.weight(1f));Switch(tracker,{tracker=it;PrivacyPrefs.set(c,it)})}
    TextButton(onClick={confirm=true}){Text("Clear main browser cookies and website storage")}
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Clear website data?")},text={Text("Websites may sign you out. Downloaded files and bookmarks are preserved.")},confirmButton={TextButton(onClick={confirm=false;WebStorage.getInstance().deleteAllData();CookieManager.getInstance().removeAllCookies{CookieManager.getInstance().flush();message="Website storage and cookies cleared"}}){Text("Clear")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
    Text("Privacy policy",style=MaterialTheme.typography.titleMedium)
    Text("DDownloader stores transfer information, preferences and browser data locally. Downloads connect to the servers you select; torrent peers may see your IP address. Android and website providers have their own policies. This build has no advertising or analytics SDK. Backups are user-controlled and not encrypted. Secure connection validation remains enabled.")
    if(message.isNotBlank())Text(message)
}
@Composable internal fun DiagnosticsExportPanel(){
    val c=LocalContext.current;val scope=rememberCoroutineScope();var report by remember{mutableStateOf("")};var msg by remember{mutableStateOf("")}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){u->if(u!=null)scope.launch{msg=withContext(Dispatchers.IO){runCatching{c.contentResolver.openOutputStream(u,"w")?.use{it.write(report.toByteArray())}?:error("No output");"Diagnostics exported"}.getOrElse{"Export failed"}}}}
    TextButton(onClick={report=SettingsArchive.diagnostics(c)}){Text("Collect diagnostics")}
    if(report.isNotBlank()){Text(report,style=MaterialTheme.typography.bodySmall);TextButton(onClick={export.launch("DDownloader-diagnostics.json")}){Text("Export diagnostics")}}
    Text("Diagnostics exclude download URLs, filenames, account data, cookies and device identifiers.",style=MaterialTheme.typography.bodySmall)
    if(msg.isNotBlank())Text(msg)
}
@Composable internal fun AboutDetailsPanel(){
    val c=LocalContext.current
    fun open(url:String){runCatching{c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}}
    androidx.compose.foundation.Image(painter=androidx.compose.ui.res.painterResource(R.drawable.dd_brand_original),contentDescription="DDownloader logo",modifier=Modifier.size(96.dp))
    Text("DDownloader",style=MaterialTheme.typography.headlineSmall);Text("by Muhammad Daud")
    Text("Version "+c.packageManager.getPackageInfo(c.packageName,0).versionName);Text("Package: "+c.packageName)
    if(c.packageName=="tech.ddowloader.www") OfficialUpdatePanel() else Text("Development build · public updater disabled",style=MaterialTheme.typography.bodySmall)
    Text("Open-source components",style=MaterialTheme.typography.titleMedium)
    listOf("AndroidX / Media3 — Apache 2.0" to "https://github.com/androidx/media/blob/release/LICENSE","Kotlin coroutines — Apache 2.0" to "https://github.com/Kotlin/kotlinx.coroutines/blob/master/LICENSE.txt","libtorrent4j — MIT" to "https://github.com/aldenml/libtorrent4j/blob/master/LICENSE","LAME — LGPL" to "https://lame.sourceforge.io/license.txt").forEach{(label,url)->TextButton(onClick={open(url)}){Text(label)}}
    Text("Component notices are an overview; redistribution requires the complete applicable license and source notices.")
}
