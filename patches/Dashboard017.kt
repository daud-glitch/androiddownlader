package com.ddownloader.app

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

internal object DashboardPrefs {
    val revision=MutableStateFlow(0)
    fun mode(c:Context)=listOf("Compact","Detailed","Grid")[ExtraPrefs.int(c,"dashboard_layout",if(AppearancePrefs.state.value.compact)0 else 1,0,2)]
    fun setMode(c:Context,mode:String){
        ExtraPrefs.put(c,"dashboard_layout",listOf("Compact","Detailed","Grid").indexOf(mode).coerceIn(0,2))
        AppearancePrefs.save(c,AppearancePrefs.state.value.copy(compact=mode!="Detailed"))
        revision.value++
    }
    fun graph(c:Context)=ExtraPrefs.bool(c,"dashboard_graph",true)
    fun setGraph(c:Context,value:Boolean){ExtraPrefs.put(c,"dashboard_graph",value);revision.value++}
}
internal object DashboardRules {
    fun columns(mode:String,width:Int)=if(mode=="Grid"&&width>=600)3 else if(mode=="Grid"&&width>=360 || width>=840)2 else 1
    fun eta(total:Long,bytes:Long,speed:Long):Long?=if(total>0&&bytes in 0 until total&&speed>0) (total-bytes)/speed+if((total-bytes)%speed==0L)0 else 1 else null
    fun duration(seconds:Long):String=when {
        seconds>=3600 -> (seconds/3600).toString()+"h "+((seconds%3600)/60)+"m"
        seconds>=60 -> (seconds/60).toString()+"m "+(seconds%60)+"s"
        else -> seconds.toString()+"s"
    }
}
@Composable internal fun DashboardHeader(tasks:List<Transfer>,selected:Int,onSelect:(Int)->Unit,graph:Boolean){
    val speed=tasks.sumOf{if(it.state=="Active")it.speed.coerceAtLeast(0) else 0}
    val active=tasks.any{it.state=="Active"}
    val latest by rememberUpdatedState(speed)
    var samples by remember{mutableStateOf(emptyList<Long>())}
    LaunchedEffect(active,graph){
        if(!active||!graph){samples=emptyList();return@LaunchedEffect}
        while(true){samples=(samples+latest).takeLast(24);delay(1000)}
    }
    val primary=MaterialTheme.colorScheme.primary
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("HTTP download speed",style=MaterialTheme.typography.labelMedium)
                    Text(VisualRules.bytes(speed)+"/s",style=MaterialTheme.typography.headlineSmall,color=primary)
                }
                ColorTile(Icons.Default.Speed,Color(0xFF2563EB),40)
            }
            if(graph&&active&&samples.size>1){
                val peak=samples.maxOrNull()?.coerceAtLeast(1L)?:1L
                Canvas(Modifier.fillMaxWidth().height(34.dp)){
                    val line=Path()
                    samples.forEachIndexed{i,v->
                        val x=size.width*i/(samples.size-1)
                        val y=size.height*(1f-(v.toDouble()/peak).toFloat().coerceIn(0f,1f))*.9f
                        if(i==0)line.moveTo(x,y) else line.lineTo(x,y)
                    }
                    drawPath(line,primary,style=Stroke(2.dp.toPx()))
                }
            }
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth()){
                listOf(Triple("Active",1,Color(0xFF2563EB)),Triple("Queued",3,Color(0xFFB45309)),Triple("Paused",2,Color(0xFFC2410C)),Triple("Done",4,Color(0xFF059669))).forEach{(label,index,color)->
                    val state=if(index==4)"Completed" else label
                    Surface(onClick={onSelect(if(selected==index)0 else index)},shape=RoundedCornerShape(8.dp),color=if(selected==index)MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,modifier=Modifier.weight(1f)){
                        Column(Modifier.padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally){
                            Text(tasks.count{it.state==state}.toString(),style=MaterialTheme.typography.titleMedium,color=color)
                            Text(label,style=MaterialTheme.typography.labelSmall,maxLines=1)
                        }
                    }
                }
            }
        }
    }
}
@Composable internal fun DashboardLayoutControls(mode:String,graph:Boolean,onMode:(String)->Unit,onGraph:(Boolean)->Unit){
    var menu by remember{mutableStateOf(false)}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text("Downloads",style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
        Box{
            TextButton(onClick={menu=true}){Icon(Icons.Default.ViewList,null);Spacer(Modifier.width(4.dp));Text(mode)}
            DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                listOf("Compact","Detailed","Grid").forEach{option->DropdownMenuItem(text={Text(option)},onClick={menu=false;onMode(option)},trailingIcon={if(option==mode)Icon(Icons.Default.Check,null)})}
                HorizontalDivider()
                DropdownMenuItem(text={Text(if(graph)"Hide speed chart" else "Show speed chart")},onClick={menu=false;onGraph(!graph)})
            }
        }
    }
}
@Composable internal fun AdaptiveTransferTile(t:Transfer,mode:String,full:@Composable ()->Unit){
    if(mode=="Detailed"){full();return}
    var expanded by remember(t.id){mutableStateOf(false)}
    val c=LocalContext.current
    val progress=if(t.state=="Completed")1f else VisualRules.fraction(t.bytes,t.total)
    val tint=when(t.state){"Completed"->Color(0xFF059669);"Failed"->MaterialTheme.colorScheme.error;"Paused"->Color(0xFFB45309);else->MaterialTheme.colorScheme.primary}
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainer)){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            if(mode=="Grid"){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){FileTypeIcon(t.name);IconButton(onClick={expanded=!expanded}){Icon(Icons.Default.MoreVert,"File actions")}}
                Text(t.name,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            }else{
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    FileTypeIcon(t.name)
                    Column(Modifier.weight(1f)){
                        Text(t.name,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Text(t.state,style=MaterialTheme.typography.labelSmall,color=tint)
                    }
                    IconButton(onClick={expanded=!expanded}){Icon(Icons.Default.MoreVert,"File actions")}
                }
            }
            if(mode=="Grid")Text(t.state,style=MaterialTheme.typography.labelSmall,color=tint)
            if(t.total>0||t.state=="Completed")LinearProgressIndicator(progress={progress.coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(4.dp),color=tint)
            Text(if(t.total>0)VisualRules.bytes(t.bytes)+" / "+VisualRules.bytes(t.total) else VisualRules.bytes(t.bytes),style=MaterialTheme.typography.bodySmall,maxLines=2)
            if(t.state=="Active"){
                val eta=DashboardRules.eta(t.total,t.bytes,t.speed)
                Text(VisualRules.bytes(t.speed)+"/s"+(eta?.let{" · "+DashboardRules.duration(it)+" left"}?:""),style=MaterialTheme.typography.labelSmall)
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                when(t.state){
                    "Active","Queued"->IconButton(onClick={Transfers.start(c,"pause",t.id)}){Icon(Icons.Default.Pause,"Pause")}
                    "Paused","Failed","Cancelled"->IconButton(onClick={Transfers.start(c,"resume",t.id)}){Icon(Icons.Default.PlayArrow,"Resume or retry")}
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Less" else "Actions")}
            }
        }
    }
    if(expanded)full()
}
