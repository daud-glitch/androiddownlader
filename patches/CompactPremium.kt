package com.ddownloader.app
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun categoryColor(index:Int)=listOf(0xFF64748B,0xFF2563EB,0xFF0891B2,0xFF7C3AED,0xFFDB2777,0xFF059669,0xFFB45309,0xFFEA580C,0xFF0D9488,0xFF6366F1,0xFFDC2626,0xFF0F766E,0xFF475569,0xFF9333EA,0xFF0284C7).let{Color(it[index%it.size])}
@Composable internal fun SettingTileIcon(index:Int){
    val icons=listOf(Icons.Default.Settings,Icons.Default.Download,Icons.Default.Language,Icons.Default.Language,Icons.Default.Movie,Icons.Default.Hub,Icons.Default.Storage,Icons.Default.Notifications,Icons.Default.Schedule,Icons.Default.Palette,Icons.Default.PlayArrow,Icons.Default.Security,Icons.Default.FolderZip,Icons.Default.Info,Icons.Default.Info)
    ColorTile(icons[index%icons.size],categoryColor(index),36)
}
@Composable internal fun ColorTile(icon:ImageVector,color:Color,size:Int=40){
    Box(Modifier.size(size.dp).background(color,RoundedCornerShape(10.dp)),contentAlignment=Alignment.Center){Icon(icon,null,tint=Color.White,modifier=Modifier.size(21.dp))}
}
@Composable internal fun CompactTransferSummary(tasks:List<Transfer>){
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){ColorTile(Icons.Default.Speed,Color(0xFF2563EB),36);Spacer(Modifier.width(10.dp));Column{Text("HTTP speed",style=MaterialTheme.typography.labelMedium);Text(VisualRules.bytes(tasks.filter{it.state=="Active"}.sumOf{it.speed})+"/s",style=MaterialTheme.typography.titleLarge)}}
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                listOf("Active" to Color(0xFF059669),"Queued" to Color(0xFFD97706),"Completed" to Color(0xFF2563EB)).forEach{(label,color)->
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){Text(tasks.count{it.state==label}.toString(),style=MaterialTheme.typography.titleMedium,color=color);Text(label,style=MaterialTheme.typography.labelSmall,maxLines=1)}
                }
            }
        }
    }
}
