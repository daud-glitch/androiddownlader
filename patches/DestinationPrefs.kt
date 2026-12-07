package com.ddownloader.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.net.URL
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext

internal object DestinationPrefs {
    private fun prefs(c:Context)=c.getSharedPreferences("destination_prefs",Context.MODE_PRIVATE)
    fun get(c:Context)=prefs(c).getString("tree","").orEmpty()
    fun set(c:Context,uri:Uri){
        c.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        prefs(c).edit().putString("tree",uri.toString()).apply()
    }
    fun clear(c:Context){prefs(c).edit().remove("tree").apply()}
    suspend fun export(c:Context,t:Transfer):String {
        if(t.destination.isBlank())return ""
        val tree=Uri.parse(t.destination)
        val parent=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
        val resolver=c.contentResolver
        val doc=DocumentsContract.createDocument(resolver,parent,"application/octet-stream",t.name)?:error("Destination provider could not create file")
        try {
            val job=currentCoroutineContext()
            resolver.openOutputStream(doc,"w")?.use{out->
                File(Transfers.directory(t.id),"completed.bin").inputStream().use{input->
                    val buf=ByteArray(65536)
                    while(true){job.ensureActive();val n=input.read(buf);if(n<0)break;out.write(buf,0,n)}
                }
            }?:error("Cannot open destination")
            return doc.toString()
        }catch(e:Throwable){runCatching{DocumentsContract.deleteDocument(resolver,doc)};throw e}
    }
}
internal object ResumeIdentity {
    fun sameResource(a:String,b:String):Boolean = runCatching {
        val x=URL(a);val y=URL(b)
        x.protocol=="https" && y.protocol=="https" && x.host.equals(y.host,true) &&
            x.effectivePort()==y.effectivePort() && x.path==y.path && y.userInfo==null &&
            !x.path.endsWith(".m3u8",true)
    }.getOrDefault(false)
    private fun URL.effectivePort()=if(port<0)defaultPort else port
    fun strongValidator(tag:String)=tag.length>=2 && tag.first()=='"' && tag.last()=='"' && !tag.startsWith("W/")
}
@Composable internal fun DestinationPanel(){
    val c=LocalContext.current
    var selected by remember{mutableStateOf(DestinationPrefs.get(c))}
    var message by remember{mutableStateOf("")}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
        if(uri!=null)runCatching{DestinationPrefs.set(c,uri)}.onSuccess{selected=uri.toString();message="Folder saved for future downloads."}.onFailure{message="Unable to retain folder access."}
    }
    Text("Automatic destination",style=MaterialTheme.typography.titleMedium)
    Text(if(selected.isBlank())"App-managed storage" else "Selected folder: "+runCatching{DocumentsContract.getTreeDocumentId(Uri.parse(selected))}.getOrDefault("User-selected folder"))
    TextButton(onClick={picker.launch(null)}){Text("Choose default folder")}
    TextButton(enabled=selected.isNotBlank(),onClick={DestinationPrefs.clear(c);selected="";message="Future downloads use app storage."}){Text("Use app storage")}
    Text("Downloads are staged and verified privately, then automatically copied to the selected folder. The verified local copy is retained.",style=MaterialTheme.typography.bodySmall)
    if(message.isNotBlank())Text(message)
}
