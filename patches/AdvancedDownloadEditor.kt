package com.ddownloader.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.net.URI

@Composable
internal fun AdvancedDownloadEditor(mode:String, initial:String, defaults:Settings, onDismiss:()->Unit,
    onSubmit:(List<String>,String,Settings,Long,Boolean,Int,String,Boolean)->Unit) {
    val batch=mode=="Batch"
    var urls by rememberSaveable(mode,initial){mutableStateOf(initial)}
    var name by rememberSaveable(mode,initial){mutableStateOf("")}
    var connections by rememberSaveable(mode){mutableIntStateOf(defaults.connections.coerceIn(1,32))}
    var wifi by rememberSaveable(mode){mutableStateOf(defaults.wifi)}
    var charging by rememberSaveable(mode){mutableStateOf(false)}
    var delay by rememberSaveable(mode){mutableStateOf("0")}
    var limit by rememberSaveable(mode){mutableStateOf("0")}
    var hash by rememberSaveable(mode){mutableStateOf("")}
    val entries=urls.lineSequence().map{it.trim()}.filter{it.isNotEmpty()}.distinct().toList()
    val valid=entries.isNotEmpty() && (batch || entries.size==1) && entries.size<=100 && entries.all{u->runCatching{val uri=URI(u);uri.scheme in listOf("http","https") && !uri.host.isNullOrBlank() && uri.userInfo==null}.getOrDefault(false)} &&
        (delay.toLongOrNull()?.let{it in 0L..10080L}==true) && (limit.toIntOrNull()?.let{it in 0..100000}==true) &&
        (batch || (name.length<=120 && name.trim() !in listOf(".","..") && name.none{it=='/' || it=='\\' || it.isISOControl()} && (hash.isBlank() || hash.trim().matches(Regex("[a-fA-F0-9]{64}")))))
    fun submit(paused:Boolean){if(valid)onSubmit(entries,if(batch)"" else name,defaults.copy(connections=connections,wifi=wifi),delay.toLong(),charging,limit.toInt(),if(batch)"" else hash.trim(),paused)}
    AlertDialog(onDismissRequest=onDismiss,title={Text(if(batch)"Batch downloads" else "Download editor")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedTextField(urls,{urls=it},label={Text(if(batch)"URLs — one per line" else "Download URL")},minLines=if(batch)4 else 1,modifier=Modifier.fillMaxWidth())
            if(batch)Text(entries.size.toString()+" unique links (maximum 100)",style=MaterialTheme.typography.bodySmall)
            if(!batch)OutlinedTextField(name,{name=it},label={Text("Filename (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
            Text("Storage: app download folder; export after completion",style=MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            Text("Connections: "+connections)
            Slider(connections.toFloat(),{connections=it.toInt()},valueRange=1f..32f,steps=30)
            Row(verticalAlignment=Alignment.CenterVertically){Text("Wi-Fi only",Modifier.weight(1f));Switch(wifi,{wifi=it})}
            Row(verticalAlignment=Alignment.CenterVertically){Text("Charging only",Modifier.weight(1f));Switch(charging,{charging=it})}
            OutlinedTextField(delay,{delay=it},label={Text("Start delay (minutes, 0–10080)")},singleLine=true)
            OutlinedTextField(limit,{limit=it},label={Text("Speed limit KiB/s (0 = unlimited)")},singleLine=true)
            if(!batch)OutlinedTextField(hash,{hash=it},label={Text("Expected SHA-256 (optional)")})
            if(!valid)Text("Enter valid HTTP(S) links and settings.",color=MaterialTheme.colorScheme.error)
            TextButton(enabled=valid,onClick={submit(true)}){Text("Save paused for later")}
        }
    },confirmButton={TextButton(enabled=valid,onClick={submit(false)}){Text("Start / schedule")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})
}
