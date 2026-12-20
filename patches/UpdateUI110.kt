package com.ddownloader.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File

internal object UpdateNotice102 {
    val pending=MutableStateFlow<OfficialRelease?>(null)
    val requested=MutableStateFlow(false)
    fun request(){requested.value=true}
}
@Composable internal fun OfficialUpdateBanner102(){
    val offer by UpdateNotice102.pending.collectAsState()
    offer?.let{item->
        Surface(color=MaterialTheme.colorScheme.secondaryContainer){
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("Update available",style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("DDownloader "+item.name,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSecondaryContainer)
                }
                TextButton(onClick={UpdateNotice102.request()}){Text("View update")}
            }
        }
    }
}
@Composable internal fun OfficialUpdateStartupHost(){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    val prefs=remember(c){c.getSharedPreferences("official_updates",Context.MODE_PRIVATE)}
    val offer by UpdateNotice102.pending.collectAsState()
    val requested by UpdateNotice102.requested.collectAsState()
    var auto by remember{mutableStateOf(prefs.getBoolean("automatic",true))}
    var visible by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var progress by remember{mutableIntStateOf(-1)}
    var status by remember{mutableStateOf("")}
    var ready by remember{mutableStateOf<File?>(null)}
    var activeOffer by remember{mutableStateOf<OfficialRelease?>(null)}
    DisposableEffect(prefs){
        fun refresh(){
            auto=prefs.getBoolean("automatic",true)
            UpdateNotice102.pending.value=OfficialUpdates.pending(c)
        }
        val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,key->
            if(key==null||key=="automatic"||key.startsWith("pending_"))refresh()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        refresh()
        onDispose{prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    LaunchedEffect(offer?.code,auto,requested,busy){
        if(!busy){
            val item=offer
            if(item==null){visible=false;activeOffer=null;ready=null}
            else {
                if(activeOffer?.code!=item.code){ready=null;progress=-1;status=""}
                activeOffer=item
                if(requested||auto&&!OfficialUpdates.isSnoozed(c,item)){
                    visible=true
                    if(requested)UpdateNotice102.requested.value=false
                }
            }
        }
    }
    if(visible)activeOffer?.let{item->
        fun later(){if(!busy){OfficialUpdates.snooze(c,item);visible=false}}
        AlertDialog(onDismissRequest={later()},title={Text("Update available")},text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("DDownloader "+item.name+" • "+String.format(java.util.Locale.US,"%.1f MB",item.size/1048576.0))
                Text(if(ready==null)"Official update available. Review changes and download when ready." else "Update verified. Install to finish.")
                if(item.notes.isNotBlank())Text(item.notes,style=MaterialTheme.typography.bodySmall)
                if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall)
                if(progress>=0){LinearProgressIndicator(progress={(progress/100f).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth());Text("Downloaded "+progress+"%")}
            }
        },confirmButton={
            Button(enabled=!busy,onClick={
                val file=ready
                if(file!=null){
                    runCatching{OfficialUpdates.install(c,file)}.onFailure{status="Installation could not open. Check your Android installation settings."}
                }else{
                    busy=true;progress=0;status="Downloading and verifying update…"
                    scope.launch{
                        try{ready=OfficialUpdates.download(c,item){progress=it};status="Signature and checksum verified."}
                        catch(e:kotlinx.coroutines.CancellationException){throw e}
                        catch(_:Exception){status="Update download or verification failed. Try again.";progress=-1}
                        finally{busy=false}
                    }
                }
            }){Text(if(ready==null)"Download update" else "Install")}
        },dismissButton={TextButton(enabled=!busy,onClick={later()}){Text("Later")}})
    }
}
@Composable internal fun OfficialUpdatePanel(){
    val c=LocalContext.current
    val prefs=remember(c){c.getSharedPreferences("official_updates",Context.MODE_PRIVATE)}
    val scope=rememberCoroutineScope()
    val offer by UpdateNotice102.pending.collectAsState()
    var auto by remember{mutableStateOf(prefs.getBoolean("automatic",true))}
    var busy by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text("Automatic update notifications",Modifier.weight(1f))
        Switch(auto,{auto=it;prefs.edit().putBoolean("automatic",it).apply();OfficialUpdates.schedule(c)})
    }
    Text("Available updates appear on your main screen, even if system notifications are disabled.",style=MaterialTheme.typography.bodySmall)
    Button(enabled=!busy,onClick={
        busy=true;status="Checking for updates…"
        scope.launch{
            try{
                val item=OfficialUpdates.check(c)
                status=if(item==null)"You have the latest version." else "Update available"
                if(item!=null)UpdateNotice102.request()
            }catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(_:Exception){status="Could not verify the official update. Try again later."}
            finally{busy=false}
        }
    }){Text("Check for updates")}
    if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall)
    offer?.let{item->TextButton(onClick={UpdateNotice102.request()}){Text("View DDownloader "+item.name+" update")}}
}
