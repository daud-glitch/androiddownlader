package com.ddownloader.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal object CaptureFormatsSprint {
    private fun preferences(c:Context)=c.getSharedPreferences("capture_formats",Context.MODE_PRIVATE)
    fun selected(c:Context):Set<String> = preferences(c).getString("extensions",null)?.let(PolishSprintRules::parse)?:PolishSprintRules.defaults
    fun save(c:Context,formats:Set<String>) { preferences(c).edit().putString("extensions",formats.sorted().joinToString(", ")).apply() }
}
@Composable internal fun CaptureFormatsPanel(){
    val c=LocalContext.current
    var formats by remember{mutableStateOf(CaptureFormatsSprint.selected(c))}
    var editing by remember{mutableStateOf(false)}
    var input by remember{mutableStateOf("")}
    Text(if(formats.isEmpty())"Automatic handoff off" else "${formats.size} active file formats",style=MaterialTheme.typography.titleMedium)
    if(formats.isNotEmpty())Text(formats.sorted().take(8).joinToString(", ")+(if(formats.size>8)" · +${formats.size-8} more" else ""),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedButton(onClick={input=formats.sorted().joinToString(", ");editing=true},modifier=Modifier.fillMaxWidth()){Text("Edit file formats")}
    Text("Applies to automatic direct-link handoff. Manual shares and pasted links stay available.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    if(editing){
        val parsed=PolishSprintRules.parse(input)
        AlertDialog(onDismissRequest={editing=false},title={Text("Automatic file formats")},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedTextField(input,{input=it},label={Text("Extensions")},modifier=Modifier.fillMaxWidth(),isError=parsed==null,maxLines=5,supportingText={Text("Separate extensions with commas, e.g. pdf, zip, exe.")})
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    TextButton(onClick={input=""}){Text("Clear all")}
                    TextButton(onClick={input=PolishSprintRules.defaults.sorted().joinToString(", ")}){Text("Defaults")}
                }
                Text(if(parsed==null)"Use up to 64 simple extensions." else if(parsed.isEmpty())"Automatic handoff will be disabled." else "${parsed.size} selected",style=MaterialTheme.typography.bodySmall)
                Text("Use matching formats in the Firefox extension settings.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },confirmButton={TextButton(enabled=parsed!=null,onClick={parsed?.let{CaptureFormatsSprint.save(c,it);formats=it;editing=false}}){Text("Save")}},dismissButton={TextButton(onClick={editing=false}){Text("Cancel")}})
    }
}
