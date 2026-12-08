package com.ddownloader.app
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal object ClassicRules {
    val types=listOf("Everything","Compressed","Documents","Music","Videos","Subtitles","Photos","Programs","Others")
    fun type(name:String):String=when(name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)){
        "srt","ass","ssa","vtt","sub"->"Subtitles"
        "exe","msi","apk","apks","xapk","deb","rpm","dmg"->"Programs"
        "iso","img"->"Others"
        else->when(LibraryRules.category(name)){
            "Archives"->"Compressed";"Documents"->"Documents";"Audio"->"Music";"Video"->"Videos";"Images"->"Photos";"Apps"->"Programs";else->"Others"
        }
    }
    fun matches(name:String,type:String)=type=="Everything"||type(name)==type
    fun scheduled(t:Transfer)=t.state=="Queued"&&t.notBefore>System.currentTimeMillis()
}
internal val ClassicPurple=Color(0xFF56339D)
@Composable internal fun ClassicGroup(title:String,content:@Composable ()->Unit){
    var expanded by remember{mutableStateOf(true)}
    HorizontalDivider()
    Surface(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){
        Row(Modifier.padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
            Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(if(expanded)Icons.Default.ExpandLess else Icons.Default.ExpandMore,if(expanded)"Collapse "+title else "Expand "+title)
        }
    }
    if(expanded)content()
}
internal fun classicIcon(type:String):ImageVector=when(type){
    "Everything"->Icons.Default.Apps
    "Compressed"->Icons.Default.FolderZip
    "Documents"->Icons.Default.Description
    "Music"->Icons.Default.MusicNote
    "Videos"->Icons.Default.Movie
    "Subtitles"->Icons.Default.Subtitles
    "Photos"->Icons.Default.Image
    "Programs"->Icons.Default.PhoneAndroid
    else->Icons.Default.InsertDriveFile
}
@Composable internal fun ClassicRow(t:Transfer,selected:Boolean,select:()->Unit,full:@Composable ()->Unit){
    val c=LocalContext.current
    var expanded by remember(t.id){mutableStateOf(false)}
    val fraction=if(t.state=="Completed")1f else VisualRules.fraction(t.bytes,t.total).coerceIn(0f,1f)
    val status=when(t.state){"Failed"->MaterialTheme.colorScheme.error;"Completed"->Color(0xFF388E3C);else->MaterialTheme.colorScheme.onSurfaceVariant}
    Column{
        Surface(color=if(selected)MaterialTheme.colorScheme.secondaryContainer else if(t.state=="Failed")MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface){
            GestureRegion022(true,select,{right->if(right&&BulkRules022.eligible(t.state,"pause"))Transfers.start(c,"pause",t.id) else if(right&&BulkRules022.eligible(t.state,"resume"))Transfers.start(c,"resume",t.id)else expanded=!expanded}){
                Row(Modifier.fillMaxWidth().padding(start=12.dp,end=2.dp,top=8.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Icon(classicIcon(ClassicRules.type(t.name)),null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(28.dp))
                    Column(Modifier.weight(1f)){
                        Text(t.name,style=MaterialTheme.typography.bodyLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text((if(t.total>0||t.state=="Completed")"${(fraction*100).toInt()}% · " else "")+VisualRules.bytes(if(t.total>0)t.total else t.bytes)+" · "+t.state,style=MaterialTheme.typography.bodySmall,color=Contrast028(status,if(t.state=="Failed")MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface))
                        if(t.state=="Active"){
                            Text(VisualRules.bytes(t.speed)+"/s"+(DashboardRules.eta(t.total,t.bytes,t.speed)?.let{" · "+DashboardRules.duration(it)+" left"}?:""),style=MaterialTheme.typography.labelSmall)
                            if(t.total>0)LinearProgressIndicator(progress={fraction},modifier=Modifier.fillMaxWidth().height(3.dp))
                        }
                    }
                    IconButton(onClick={expanded=!expanded}){Icon(Icons.Default.MoreVert,"File actions")}
                }
            }
        }
        HorizontalDivider()
        if(expanded){TextButton(onClick=select){Text(if(selected)"Deselect" else "Select")};full()}
    }
}
