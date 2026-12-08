package com.ddownloader.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

internal object PresetRules026 {
    fun options(key:String,min:Int,max:Int,default:Int,current:Int):List<Int>{
        val base=when(key){
            "retries"->listOf(0,1,2,3,5,10)
            "connect","read"->listOf(5,10,15,30,60,120)
            "retry_delay"->listOf(1,2,5,10,15,30,60)
            "default_task_limit","torrent_down","torrent_up","global"->listOf(0,64,128,256,512,1024,2048,5120,10240)
            "metered_budget","storage_reserve"->listOf(0,128,256,512,1024,2048,5120,10240)
            "zoom"->listOf(75,90,100,110,125,150,200)
            "mp3_bitrate"->listOf(64,96,128,160,192,256,320)
            "subtitle_size"->listOf(12,14,16,18,20,24,28,32)
            "torrent_peers"->listOf(5,10,20,50,100,150,200)
            "torrent_seed_minutes","delay"->listOf(0,5,15,30,60,120,360,720,1440)
            "schedule_start","schedule_stop"->(0..23).toList()
            "schedule_battery"->listOf(0,10,20,30,40,50,60,70,80,90,100)
            "connections"->listOf(1,2,4,8,12,16,24,32)
            else->if(max.toLong()-min<=12)(min..max).toList() else listOf(min,default,max)
        }
        return (base+listOf(default,current)).filter{it in min..max}.distinct().sorted()
    }
    fun display(key:String,v:Int):String=when(key){
        "default_priority"->listOf("Low","Normal","High")[v.coerceIn(0,2)]
        "schedule_start","schedule_stop"->v.toString().padStart(2,'0')+":00"
        "delay"->if(v==0)"Now" else "$v min"
        "retry_delay","connect","read"->"$v sec"
        "schedule_battery"->if(v==0)"Disabled" else "$v%"
        "zoom"->"$v%"
        "mp3_bitrate"->"$v kbps"
        "metered_budget","storage_reserve"->if(v==0)"Disabled" else "$v MiB"
        "default_task_limit","torrent_down","torrent_up","global"->if(v==0)"Unlimited" else "$v KiB/s"
        "torrent_seed_minutes"->if(v==0)"Unlimited" else "$v min"
        else->v.toString()
    }
}
@Composable internal fun PresetNumber026(label:String,key:String,value:Int,default:Int,min:Int,max:Int,onChange:(Int)->Unit){
    var open by remember{mutableStateOf(false)}
    var custom by remember{mutableStateOf(false)}
    var draft by remember{mutableStateOf("")}
    val choices=remember(key,value,default,min,max){PresetRules026.options(key,min,max,default,value)}
    Surface(onClick={open=true;custom=false},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=CardShape019(),color=MaterialTheme.colorScheme.surfaceVariant){
        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
            Text(PresetRules026.display(key,value)+"  ›",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelLarge)
        }
    }
    if(open)AlertDialog(onDismissRequest={open=false},title={Text(label)},text={
        Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){
            if(custom){
                OutlinedTextField(draft,{draft=it},label={Text("Custom value ($min–$max)")},singleLine=true,isError=draft.toIntOrNull()?.let{it !in min..max}?:true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            }else{
                choices.forEach{v->
                    Surface(onClick={onChange(v);open=false},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).semantics{selected=v==value}){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            RadioButton(selected=v==value,onClick=null)
                            Spacer(Modifier.width(12.dp))
                            Text(PresetRules026.display(key,v)+(if(v==default)" · Default" else ""))
                        }
                    }
                }
                TextButton(onClick={draft=value.toString();custom=true}){Text("Custom value")}
            }
        }
    },confirmButton={if(custom)TextButton(enabled=draft.toIntOrNull()?.let{it in min..max}==true,onClick={onChange(draft.toInt());open=false}){Text("Apply")}},dismissButton={TextButton(onClick={open=false}){Text("Cancel")}})
}
@Composable internal fun SettingsIntro026(){
    Text("Settings",style=MaterialTheme.typography.headlineSmall)
    Text("Choose a category. Changes to switches and presets save automatically; custom values remain available.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
