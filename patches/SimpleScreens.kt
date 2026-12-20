package com.ddownloader.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.net.URI

@Composable internal fun CleanGroup(content:@Composable ColumnScope.()->Unit){
    Surface(shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(horizontal=14.dp,vertical=5.dp),content=content)
    }
}
@Composable internal fun OptionLine(icon:ImageVector,label:String,detail:String="",click:()->Unit){
    Row(Modifier.fillMaxWidth().clickable(onClick=click).heightIn(min=55.dp).padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(icon,null,Modifier.size(22.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)){
            Text(label,style=MaterialTheme.typography.bodyLarge,fontWeight=FontWeight.Medium)
            if(detail.isNotBlank())Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Default.ChevronRight,null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable internal fun RevealOptions(label:String,content:@Composable ColumnScope.()->Unit){
    var open by rememberSaveable(label){mutableStateOf(false)}
    CleanGroup{
        Row(Modifier.fillMaxWidth().clickable{open=!open}.heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically){
            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
            Icon(if(open)Icons.Default.ExpandLess else Icons.Default.ExpandMore,if(open)"Collapse" else "Expand")
        }
        if(open)Column(Modifier.fillMaxWidth().padding(bottom=10.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}
@Composable internal fun SimpleSettings(settings:Settings,onWifi:(Boolean)->Unit,all:List<Triple<String,String,String>>,open:(String)->Unit){
    val context=LocalContext.current
    var ads by remember{mutableStateOf(ExtraPrefs.bool(context,"browser_ads",true))}
    var search by rememberSaveable{mutableStateOf("")}
    var more by rememberSaveable{mutableStateOf(false)}
    val main=listOf("Downloads","Browser","Storage","Appearance","Notifications","About")
    val names=mapOf("Browser" to "Browser & media","Downloads" to "Downloads","Storage" to "Files & storage","About" to "Updates & about","Notifications" to "Notifications","Privacy and backup" to "Privacy","Media & Conversion" to "Audio & video","Advanced" to "Diagnostics")
    val matches=all.filter{(name,desc,tags)->settingsMatch(search,name,desc,tags,names[name].orEmpty(),ProfileRules027.synonyms(name),
        when(name){"Browser"->"ads ad blocker protection player bar video audio download";"About"->"check updates";else->""})}
    androidx.activity.compose.BackHandler(enabled=search.isNotBlank()||more){if(search.isNotBlank())search="" else more=false}
    OutlinedTextField(search,{search=it},placeholder={Text("Search settings")},leadingIcon={Icon(Icons.Default.Search,null)},
        trailingIcon={if(search.isNotBlank())IconButton(onClick={search=""}){Icon(Icons.Default.Close,"Clear search")}},
        modifier=Modifier.fillMaxWidth(),singleLine=true,shape=RoundedCornerShape(18.dp))
    if(search.isBlank())CleanGroup{
        Row(Modifier.heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically){
            Icon(Icons.Default.Wifi,null,Modifier.size(22.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Wi-Fi only for downloads",Modifier.weight(1f).padding(horizontal=14.dp))
            Switch(settings.wifi,onWifi)
        }
        HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.45f))
        Row(Modifier.heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically){
            Icon(Icons.Default.Shield,null,Modifier.size(22.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Block browser ads",Modifier.weight(1f).padding(horizontal=14.dp))
            Switch(ads,{ads=it;ExtraPrefs.put(context,"browser_ads",it)})
        }
    }
    val rows=if(search.isBlank())main else matches.map{it.first}
    if(rows.isEmpty())Text("No matching settings")
    else CleanGroup{
        rows.forEachIndexed{i,name->
            if(i>0)HorizontalDivider(Modifier.padding(start=36.dp),color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.45f))
            OptionLine(SettingsMenu031.icon(name),names[name]?:name,""){open(name)}
        }
    }
    if(search.isBlank()){
        TextButton(onClick={more=!more},modifier=Modifier.fillMaxWidth()){
            Text(if(more)"Fewer settings" else "More settings")
            Icon(if(more)Icons.Default.ExpandLess else Icons.Default.ExpandMore,null)
        }
        if(more)CleanGroup{all.filter{it.first !in main}.forEach{(n,_,_)->OptionLine(SettingsMenu031.icon(n),names[n]?:n){open(n)}}}
    }
}
@Composable internal fun CompactMediaSettings(){
    val c=LocalContext.current
    var quality by remember{mutableIntStateOf(MediaDefaults.quality(c))}
    var bitrate by remember{mutableIntStateOf(MediaDefaults.bitrate(c))}
    val options=listOf("Original order","360p","480p","720p","1080p","1440p","2160p")
    SettingChoice("Preferred HLS quality",if(quality==0)options.first() else quality.toString()+"p",options){
        quality=it.removeSuffix("p").toIntOrNull()?:0;ExtraPrefs.put(c,"quality",quality)
    }
    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.45f))
    SettingChoice("MP3 bitrate",bitrate.toString()+" kbps",MediaDefaults.bitrates.map{it.toString()+" kbps"}){
        bitrate=it.substringBefore(" ").toInt();ExtraPrefs.put(c,"mp3_bitrate",bitrate)
    }
}
@Composable internal fun EmptyQueue(onAdd:()->Unit,onBrowse:()->Unit){
    Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=if(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp>620)112.dp else 32.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)){
        Box(Modifier.size(76.dp).background(MaterialTheme.colorScheme.primaryContainer,RoundedCornerShape(24.dp)),contentAlignment=Alignment.Center){
            Icon(Icons.Default.Download,null,Modifier.size(38.dp),tint=MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text("Start a download",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
        Button(onClick=onAdd,modifier=Modifier.widthIn(min=190.dp).heightIn(min=48.dp)){
            Icon(Icons.Default.Link,null);Spacer(Modifier.width(8.dp));Text("Add link")
        }
        TextButton(onClick=onBrowse){Icon(Icons.Default.Language,null);Spacer(Modifier.width(8.dp));Text("Browse for media")}
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun SourceSheet(page:String,urls:List<String>,busy:Boolean,manual:Boolean,onRefresh:()->Unit,onClose:()->Unit,onSelect:(String)->Unit){
    val c=LocalContext.current
    val sorted=remember(urls){urls.sortedBy{url->when(MediaSource110.kind(url)){
        "Video"->if(ExtraPrefs.bool(c,"audio_first",false))1 else 0
        "Audio"->if(ExtraPrefs.bool(c,"audio_first",false))0 else 1
        "Stream"->2
        else->3
    }}}
    val groups=sorted.mapNotNull(MediaSource110::kind).distinct()
    var filter by remember(urls){mutableStateOf("All")}
    ModalBottomSheet(onDismissRequest=onClose,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        Column(Modifier.fillMaxWidth().padding(horizontal=20.dp).navigationBarsPadding().padding(bottom=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            if(MediaSource110.youtube(page))Column(Modifier.verticalScroll(rememberScrollState())){YoutubeOptions110(page)}
            else{
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(if(manual)"Page downloads" else "Download options",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    if(manual)IconButton(onClick=onRefresh,enabled=!busy){Icon(Icons.Default.Refresh,"Scan again")}
                    IconButton(onClick=onClose){Icon(Icons.Default.Close,"Close")}
                }
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                else if(urls.isEmpty())Text("No supported file links found. Try the website’s download button.")
                else{
                    if(groups.size>1)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        (listOf("All")+groups).forEach{group->FilterChip(selected=filter==group,onClick={filter=group},label={Text(group)})}
                    }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max=390.dp)){
                        items(sorted.filter{filter=="All"||MediaSource110.kind(it)==filter},key={it}){url->
                            val u=URI(url)
                            val kind=MediaSource110.kind(url)
                            val format=MediaSource110.extension(url).takeIf{it.matches(Regex("[a-z0-9]{1,8}"))}?.uppercase()
                            val title=when(format){"M3U8"->"HLS · Check quality";"MPD"->"DASH · Save offline";else->listOfNotNull(kind,format).joinToString(" · ")}
                            OptionLine(when(kind){"Audio"->Icons.Default.Headphones;"File"->Icons.Default.InsertDriveFile;else->Icons.Default.Movie},title,
                                u.path.orEmpty().substringAfterLast('/').take(70)+" · "+u.host){onSelect(url)}
                            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.4f))
                        }
                    }
                }
            }
        }
    }
}
