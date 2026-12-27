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
    var input by remember{mutableStateOf(formats.sorted().joinToString(", "))}
    val parsed=PolishSprintRules.parse(input)
    Text("Automatic browser handoff",style=MaterialTheme.typography.titleMedium)
    Text("Choose which direct file extensions the app accepts automatically. Manual shares and pasted links stay available.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedTextField(input,{input=it},label={Text("File extensions")},modifier=Modifier.fillMaxWidth(),isError=parsed==null,supportingText={Text("Separate extensions with commas, e.g. pdf, zip, exe. Clear all to disable automatic handoff.")})
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Button(enabled=parsed!=null&&parsed!=formats,onClick={parsed?.let{CaptureFormatsSprint.save(c,it);formats=it;input=it.sorted().joinToString(", ")}}){Text("Save")}
        TextButton(onClick={CaptureFormatsSprint.save(c,PolishSprintRules.defaults);formats=PolishSprintRules.defaults;input=formats.sorted().joinToString(", ")}){Text("Restore defaults")}
    }
    Text("${formats.size} active formats",style=MaterialTheme.typography.labelMedium)
    Text("Firefox: enable direct-file handoff and configure formats in the DDownloader extension. Other browsers: use Share or Open with DDownloader when available. Android cannot intercept every browser's private downloads.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
