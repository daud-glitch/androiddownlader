package com.ddownloader.app
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow

internal data class DownloadProfile027(val name:String,val connections:Int,val concurrent:Int,val retries:Int,val retryDelay:Int)
internal object ProfileRules027{
    val profiles=listOf(DownloadProfile027("Battery Saver",2,1,2,10),DownloadProfile027("Standard",8,3,3,5),DownloadProfile027("High Speed",16,5,5,2))
    fun match(connections:Int,concurrent:Int,retries:Int,delay:Int)=profiles.firstOrNull{it.connections==connections&&it.concurrent==concurrent&&it.retries==retries&&it.retryDelay==delay}?.name?:"Custom"
    val basic=setOf("General","Downloads","Network","Browser","Storage","Notifications","Appearance","About")
    fun visible(name:String,advanced:Boolean,search:String)=advanced||search.isNotBlank()||name in basic
    fun synonyms(name:String)=when(name){
        "Downloads"->"download profile battery saver standard high speed parallel threads simultaneous speed limit retry timeout"
        "Network"->"internet cellular metered data budget wifi wi-fi"
        "Appearance"->"font text colors colours dark mode interface icons gestures performance lite"
        "Storage"->"space disk folder destination thumbnails duplicate files"
        "Scheduler"->"timer automatic schedule charging battery start later"
        "Privacy and backup","Backup & Restore"->"privacy backup restore export import preferences"
        "Notifications"->"alerts widgets sounds notification"
        else->""
    }
}
internal object SettingsUX027{
    val revision=MutableStateFlow(0)
    fun advanced(c:Context)=ExtraPrefs.bool(c,"settings_advanced",false)
    fun setAdvanced(c:Context,value:Boolean){ExtraPrefs.put(c,"settings_advanced",value);revision.value++}
    fun changed(c:Context,label:String){
        val p=c.getSharedPreferences("settings_ux_recent",Context.MODE_PRIVATE)
        val existing=p.getString("recent","").orEmpty().split("\n").filter{it.isNotBlank()&&it!=label}
        p.edit().putString("recent",(listOf(label)+existing).take(8).joinToString("\n")).apply()
        revision.value++
    }
    fun recent(c:Context)=c.getSharedPreferences("settings_ux_recent",Context.MODE_PRIVATE).getString("recent","").orEmpty().split("\n").filter{it.isNotBlank()}
}
@Composable internal fun DownloadProfiles027(settings:Settings,onConnections:(Int)->Unit){
    val c=LocalContext.current
    val rev by SettingsUX027.revision.collectAsState()
    val active=remember(rev,settings.connections){ProfileRules027.match(settings.connections,AdvancedPrefs.concurrent(c),ExtraPrefs.int(c,"retries",3,1,10),ExtraPrefs.int(c,"retry_delay",1,1,60))}
    var pending by remember{mutableStateOf<DownloadProfile027?>(null)}
    Card(Modifier.fillMaxWidth(),shape=CardShape019()){
        Column(Modifier.padding(CardPadding019()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Download profile",style=MaterialTheme.typography.titleMedium)
            Text("Current: "+active,style=MaterialTheme.typography.bodyMedium)
            SettingChoice("Choose profile",active,ProfileRules027.profiles.map{it.name}){name->pending=ProfileRules027.profiles.first{it.name==name}}
            Text("Presets adjust connections, concurrent jobs and retry behavior. Network restrictions and speed limits remain unchanged.",style=MaterialTheme.typography.bodySmall)
        }
    }
    pending?.let{p->AlertDialog(onDismissRequest={pending=null},title={Text("Apply "+p.name+"?")},text={Text("Connections: "+p.connections+"\nConcurrent downloads: "+p.concurrent+"\nRetry attempts: "+p.retries+"\nRetry interval: "+p.retryDelay+" seconds\n\nExisting transfer connection counts remain unchanged. Queue and retry settings can affect ongoing work.")},confirmButton={TextButton(onClick={
        onConnections(p.connections)
        AdvancedPrefs.put(c,"concurrent",p.concurrent)
        ExtraPrefs.put(c,"retries",p.retries)
        ExtraPrefs.put(c,"retry_delay",p.retryDelay)
        SettingsUX027.changed(c,"Download profile: "+p.name)
        pending=null
    }){Text("Apply profile")}},dismissButton={TextButton(onClick={pending=null}){Text("Cancel")}})}
}
@Composable internal fun SettingsMode027(advanced:Boolean,onChange:(Boolean)->Unit){
    val c=LocalContext.current
    val rev by SettingsUX027.revision.collectAsState()
    val recent=remember(rev){SettingsUX027.recent(c)}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        FilterChip(selected=!advanced,onClick={onChange(false)},label={Text("Basic")})
        FilterChip(selected=advanced,onClick={onChange(true)},label={Text("Advanced")})
    }
    Text(if(advanced)"All settings categories" else "Everyday settings. Search also finds advanced categories.",style=MaterialTheme.typography.bodySmall)
    var show by remember{mutableStateOf(false)}
    if(recent.isNotEmpty()){
        TextButton(onClick={show=!show}){Text(if(show)"Hide recently changed" else "Recently changed settings")}
        if(show)recent.forEach{Text(it,style=MaterialTheme.typography.bodySmall)}
    }
}
