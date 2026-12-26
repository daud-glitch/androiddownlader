package com.ddownloader.app

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// Single product palette; preserve system/dark/AMOLED preferences and use dynamic colors only on request.
internal fun materialColors102(context:Context,dark:Boolean,amoled:Boolean,dynamic:Boolean):ColorScheme {
    if(dynamic && !amoled && Build.VERSION.SDK_INT>=31)
        return if(dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    return if(dark) darkColorScheme(
        primary=Color(0xFF9DC9FF),onPrimary=Color(0xFF003258),primaryContainer=Color(0xFF194B79),onPrimaryContainer=Color(0xFFD4E7FF),
        secondary=Color(0xFFB5C9E5),onSecondary=Color(0xFF24394F),secondaryContainer=Color(0xFF253B56),onSecondaryContainer=Color(0xFFD7E6FF),
        background=if(amoled)Color.Black else Color(0xFF0B1421),onBackground=Color(0xFFE2E9F5),
        surface=if(amoled)Color(0xFF101010) else Color(0xFF111D2D),onSurface=Color(0xFFE2E9F5),
        surfaceVariant=Color(0xFF253347),onSurfaceVariant=Color(0xFFC0CCDD),outline=Color(0xFF8798AD),
        outlineVariant=Color(0xFF344358),surfaceContainer=Color(0xFF172638),surfaceContainerHigh=Color(0xFF203147))
    else lightColorScheme(
        primary=Color(0xFF125EB8),onPrimary=Color.White,primaryContainer=Color(0xFFD7E8FF),onPrimaryContainer=Color(0xFF07366F),
        secondary=Color(0xFF4B6281),onSecondary=Color.White,secondaryContainer=Color(0xFFDDE9FA),onSecondaryContainer=Color(0xFF253A57),
        background=Color(0xFFF3F6FB),onBackground=Color(0xFF101E32),surface=Color(0xFFFFFFFF),onSurface=Color(0xFF101E32),
        surfaceVariant=Color(0xFFE9EFF7),onSurfaceVariant=Color(0xFF465970),outline=Color(0xFF75879E),
        outlineVariant=Color(0xFFD4DEEC),surfaceContainer=Color(0xFFEBF1FA),surfaceContainerHigh=Color(0xFFE2EBF7))
}

@Composable internal fun DownloadOverview102(tasks:List<Transfer>){
    val active=tasks.count{it.state=="Active"}
    val queued=tasks.count{it.state=="Queued"}
    val scheme=MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=scheme.primaryContainer)){
        Row(Modifier.padding(18.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
            Column(Modifier.weight(1f)){
                Text("Download speed",style=MaterialTheme.typography.labelMedium,color=scheme.onPrimaryContainer)
                Text(VisualRules.bytes(tasks.filter{it.state=="Active"}.sumOf{it.speed})+"/s",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.SemiBold,color=scheme.onPrimaryContainer,maxLines=1)
                Text("$active active  ·  $queued queued",style=MaterialTheme.typography.bodySmall,color=scheme.onPrimaryContainer)
            }
            Surface(shape=RoundedCornerShape(14.dp),color=scheme.surface.copy(alpha=.65f)){
                Box(Modifier.size(56.dp),contentAlignment=Alignment.Center){Icon(Icons.Default.Speed,null,Modifier.size(30.dp),tint=scheme.primary)}
            }
        }
    }
}

@Composable internal fun DownloadRow102(t:Transfer,selected:Boolean,onSelect:()->Unit,details:@Composable ()->Unit){
    val context=LocalContext.current
    val colors=MaterialTheme.colorScheme
    var expanded by remember(t.id){mutableStateOf(false)}
    val fraction=if(t.state=="Completed")1f else VisualRules.fraction(t.bytes,t.total)
    val status=StatusColor019(t.state)
    Card(Modifier.fillMaxWidth(),shape=CardShape019(),colors=CardDefaults.cardColors(containerColor=if(selected)colors.secondaryContainer else colors.surface)){
        GestureRegion022(true,onSelect,{right->
            if(right&&BulkRules022.eligible(t.state,"pause"))Transfers.start(context,"pause",t.id)
            else if(right&&BulkRules022.eligible(t.state,"resume"))Transfers.start(context,"resume",t.id)
            else expanded=!expanded
        }){
            Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Box(Modifier.size(44.dp).background(colors.surfaceVariant,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){
                        Icon(classicIcon(ClassicRules.type(t.name)),null,tint=colors.primary)
                    }
                    Column(Modifier.weight(1f)){
                        Text(t.name,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            Text(t.state,style=MaterialTheme.typography.labelMedium,color=status)
                            Text(VisualRules.bytes(if(t.total>0)t.total else t.bytes),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant,maxLines=1)
                        }
                    }
                    if(BulkRules022.eligible(t.state,"pause")||BulkRules022.eligible(t.state,"resume")){
                        val pause=BulkRules022.eligible(t.state,"pause")
                        IconButton(onClick={Transfers.start(context,if(pause)"pause" else "resume",t.id)}){
                            Icon(if(pause)Icons.Default.Pause else Icons.Default.PlayArrow,if(pause)"Pause download" else "Resume download",tint=colors.primary)
                        }
                    }else if(t.state=="Completed")Icon(Icons.Default.CheckCircle,"Completed",tint=status)
                    IconButton(onClick={expanded=!expanded}){Icon(if(expanded)Icons.Default.ExpandLess else Icons.Default.MoreVert,if(expanded)"Hide details" else "Download details and actions")}
                }
                if(t.state!="Completed"){
                    if(t.total>0)LinearProgressIndicator(progress={fraction},modifier=Modifier.fillMaxWidth().height(5.dp),color=status)
                    else if(t.state=="Active")LinearProgressIndicator(Modifier.fillMaxWidth().height(5.dp))
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(if(t.total>0)"${VisualRules.bytes(t.bytes)} / ${VisualRules.bytes(t.total)}" else VisualRules.bytes(t.bytes),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant,modifier=Modifier.weight(1f))
                        if(t.total>0)Text("${(fraction*100).toInt()}%",style=MaterialTheme.typography.labelMedium,color=colors.onSurfaceVariant)
                    }
                    if(t.state=="Active")Text(VisualRules.bytes(t.speed)+"/s"+(DashboardRules.eta(t.total,t.bytes,t.speed)?.let{"  ·  "+DashboardRules.duration(it)+" left"}?:""),style=MaterialTheme.typography.labelMedium,color=colors.primary)
                    if(t.state=="Failed"&&t.error.isNotBlank())Text(t.error,style=MaterialTheme.typography.bodySmall,color=colors.error,maxLines=2,overflow=TextOverflow.Ellipsis)
                }
            }
        }
        if(expanded){
            HorizontalDivider(color=colors.outlineVariant)
            Column(Modifier.padding(8.dp)){details()}
        }
    }
}
