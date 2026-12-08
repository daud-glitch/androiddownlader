package com.ddownloader.app
import androidx.compose.foundation.Image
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable internal fun DrawerBrand(){
    val c=LocalContext.current
    val version=remember{runCatching{c.packageManager.getPackageInfo(c.packageName,0).versionName}.getOrNull().orEmpty()}
    Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        val logo=remember{c.applicationInfo.icon}
        Image(painterResource(logo),contentDescription="DDownloader logo",modifier=Modifier.size(48.dp))
        Column(Modifier.weight(1f)){
            Text("DDownloader",style=MaterialTheme.typography.titleLarge,maxLines=1)
            Text("by Muhammad Daud",style=MaterialTheme.typography.bodySmall)
            Text("v"+version,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable internal fun PremiumDrawerRow(title:String,icon:ImageVector,color:Color,selected:Boolean,count:Int?=null,onClick:()->Unit){
    Surface(onClick=onClick,shape=RoundedCornerShape(12.dp),color=if(selected)MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){
        Row(Modifier.padding(horizontal=10.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            ColorTile(icon,color,32)
            Text(title,modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium,color=if(selected)MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface)
            if(count!=null)Text(count.toString(),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable internal fun DrawerFilterRow(index:Int,title:String,tasks:List<Transfer>,selected:Boolean,onClick:()->Unit){
    val icons=listOf(Icons.Default.Download,Icons.Default.PlayArrow,Icons.Default.Pause,Icons.Default.Schedule,Icons.Default.CheckCircle,Icons.Default.Error,Icons.Default.Hub)
    val colors=listOf(0xFF2563EB,0xFF059669,0xFFB45309,0xFF6366F1,0xFF0D9488,0xFFDC2626,0xFF9333EA)
    val count=if(index==6)null else if(index==0)tasks.size else tasks.count{it.state==title}
    PremiumDrawerRow(title,icons[index],Color(colors[index]),selected,count,onClick)
}
