package com.ddownloader.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable internal fun PolishIconSprint2(icon:ImageVector,key:String,tile:Boolean=false) {
    val surface=MaterialTheme.colorScheme.surface
    val tint=Color(PolishPaletteSprint2.color(key,surface.luminance()<.35f))
    if(tile)Surface(color=tint.copy(alpha=.12f),shape=RoundedCornerShape(12.dp)){
        Box(Modifier.size(42.dp),contentAlignment=Alignment.Center){Icon(icon,null,Modifier.size(22.dp),tint=tint)}
    } else Icon(icon,null,Modifier.size(24.dp),tint=tint)
}

@Composable internal fun AboutSprint2(){
    val c=LocalContext.current
    val version=remember(c){runCatching{c.packageManager.getPackageInfo(c.packageName,0).versionName}.getOrNull().orEmpty()}
    var notices by rememberSaveable{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    fun open(url:String){runCatching{c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}.onFailure{status="No browser available to open this link."}}
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)){
        Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
            Image(painter=painterResource(R.drawable.dd_brand_original),contentDescription=null,modifier=Modifier.size(84.dp))
            Text("DDownloader",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onPrimaryContainer)
            Text("Download, Manage & Connect",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onPrimaryContainer,textAlign=TextAlign.Center)
            Surface(shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface){
                Text("Version "+version,Modifier.padding(horizontal=14.dp,vertical=6.dp),style=MaterialTheme.typography.labelLarge)
            }
            Text("Developed by Muhammad Daud",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                PolishIconSprint2(Icons.Default.Language,"browser",true)
                Column(Modifier.weight(1f)){Text("Official website",style=MaterialTheme.typography.titleMedium);Text("ddownloader.tech",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                TextButton(onClick={open("https://www.ddownloader.tech/")}){Text("Visit")}
            }
            HorizontalDivider()
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                PolishIconSprint2(Icons.Default.Update,"downloads",true)
                Text("App updates",style=MaterialTheme.typography.titleMedium)
            }
            if(c.packageName=="tech.ddowloader.www")OfficialUpdatePanel()
            else Text("This is a test build. Public updates are not enabled.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Open-source components",style=MaterialTheme.typography.titleMedium)
            Text("Third-party libraries and their license notices.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick={notices=!notices}){Text(if(notices)"Hide licenses" else "View licenses");Icon(if(notices)Icons.Default.ExpandLess else Icons.Default.ExpandMore,null)}
            if(notices){
                listOf("AndroidX / Media3 — Apache 2.0" to "https://github.com/androidx/media/blob/release/LICENSE","Kotlin coroutines — Apache 2.0" to "https://github.com/Kotlin/kotlinx.coroutines/blob/master/LICENSE.txt","libtorrent4j — MIT" to "https://github.com/aldenml/libtorrent4j/blob/master/LICENSE","LAME — LGPL" to "https://lame.sourceforge.io/license.txt").forEach{(label,url)->TextButton(onClick={open(url)}){Text(label)}}
                Text("Component notices are an overview; redistribution requires the complete applicable license and source notices.",style=MaterialTheme.typography.bodySmall)
            }
        }
    }
    if(status.isNotBlank())Text(status,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
}

@Composable internal fun BrowserHandoffHelpSprint2(){
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Download from other browsers",style=MaterialTheme.typography.titleMedium)
        Text("1. Open a file link in your browser.\n2. Use Share and choose DDownloader.\n3. Confirm the file in the app.",style=MaterialTheme.typography.bodyMedium)
        Text("For supported Firefox Android versions, enable DDownloader's direct-file handoff in the extension. Keep its file formats in sync with Downloads settings.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
