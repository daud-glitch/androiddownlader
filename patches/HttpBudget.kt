package com.ddownloader.app
import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.*
import java.io.File
import java.time.LocalDate

internal object HttpBudget {
    private fun prefs(c:Context)=c.getSharedPreferences("http_metered_usage",Context.MODE_PRIVATE)
    @Synchronized fun used(c:Context):Long {
        val p=prefs(c)
        val today=LocalDate.now().toString()
        if(p.getString("date","")!=today){p.edit().putString("date",today).putLong("bytes",0).apply();return 0}
        return p.getLong("bytes",0)
    }
    @Synchronized fun allowed(c:Context,metered:Boolean):Boolean {
        val max=ExtraPrefs.int(c,"metered_budget",0,0,100000).toLong()*1048576
        return !metered||max==0L||used(c)<max
    }
    @Synchronized fun record(c:Context,n:Int){
        val cm=c.getSystemService(ConnectivityManager::class.java)
        if(!cm.isActiveNetworkMetered)return
        val current=used(c)
        prefs(c).edit().putLong("bytes",current+n).apply()
    }
}
@Composable internal fun ReplaceFailedLink(t:Transfer){
    var open by remember(t.id){mutableStateOf(false)}
    var link by remember(t.id){mutableStateOf("")}
    var error by remember(t.id){mutableStateOf("")}
    TextButton(onClick={open=true;link=t.url;error=""}){Text("Replace expired link")}
    if(open)AlertDialog(onDismissRequest={open=false},title={Text("Replace download URL")},text={
        Column {Text("Existing partial data will be discarded to prevent mixing different files. The new link will be saved paused.")
        OutlinedTextField(link,{link=it},label={Text("New HTTP(S) URL")})
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)}
    },confirmButton={TextButton(onClick={runCatching{Transfers.replaceUrl(t.id,link)}.onSuccess{open=false}.onFailure{error=it.message.orEmpty()}}){Text("Replace and restart later")}},dismissButton={TextButton(onClick={open=false}){Text("Cancel")}})
}
@Composable internal fun ExportCompletedTransfer(t:Transfer){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var message by remember(t.id){mutableStateOf("")}
    var busy by remember(t.id){mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        if(uri!=null){busy=true;scope.launch{
            message=withContext(Dispatchers.IO){runCatching{
                c.contentResolver.openOutputStream(uri,"w")?.use{out->File(Transfers.directory(t.id),"completed.bin").inputStream().use{it.copyTo(out)}}?:error("Cannot write destination")
                "Exported successfully"
            }.getOrElse{"Export failed: "+it.message}}
            busy=false
        }}
    }
    TextButton(enabled=!busy,onClick={picker.launch(t.name)}){Text("Save to selected folder")}
    if(message.isNotBlank())Text(message)
}
