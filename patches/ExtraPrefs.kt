package com.ddownloader.app
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow

internal object ExtraPrefs {
    val awake=MutableStateFlow(false)
    private fun prefs(c:Context)=c.getSharedPreferences("extra_settings",Context.MODE_PRIVATE)
    fun int(c:Context,k:String,d:Int,min:Int,max:Int)=prefs(c).getInt(k,d).coerceIn(min,max)
    fun bool(c:Context,k:String,d:Boolean)=prefs(c).getBoolean(k,d)
    fun put(c:Context,k:String,v:Int){prefs(c).edit().putInt(k,v).apply()}
    fun put(c:Context,k:String,v:Boolean){
        prefs(c).edit().putBoolean(k,v).apply()
        if(k=="awake")awake.value=v
        if(k.startsWith("ui_"))UiPrefs.version.value++
    }
}
@Composable internal fun ExtraNumber(label:String,k:String,d:Int,min:Int,max:Int){
    val c=LocalContext.current
    var text by remember(k){mutableStateOf(ExtraPrefs.int(c,k,d,min,max).toString())}
    val valid=text.toIntOrNull()?.let{it in min..max}==true
    OutlinedTextField(text,{text=it},label={Text(label)},singleLine=true,isError=!valid,modifier=Modifier.fillMaxWidth())
    TextButton(enabled=valid,onClick={ExtraPrefs.put(c,k,text.toInt())}){Text("Save "+label)}
    if(!valid)Text("Allowed range: "+min+"–"+max,style=MaterialTheme.typography.bodySmall)
}
@Composable internal fun ExtraToggle(label:String,k:String,d:Boolean){
    val c=LocalContext.current
    var value by remember(k){mutableStateOf(ExtraPrefs.bool(c,k,d))}
    Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f));Switch(value,{value=it;ExtraPrefs.put(c,k,it)})}
}
