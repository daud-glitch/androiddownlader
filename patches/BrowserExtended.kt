package com.ddownloader.app
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.*
import java.net.URI
import org.json.JSONArray

@Composable internal fun BrowserExtendedPanel(){
    val c=LocalContext.current
    ExtraToggle("Address bar at bottom","browser_bottom",false)
    ExtraToggle("Show navigation toolbar","browser_toolbar",true)
    ExtraToggle("Restore tabs on restart","browser_restore",true)
    ExtraToggle("Save browsing history","browser_history",true)
    ExtraToggle("Enable JavaScript","browser_js",true)
    ExtraToggle("Accept first-party cookies","browser_cookies",true)
    var message by remember{mutableStateOf("")}
    var confirm by remember{mutableStateOf(false)}
    TextButton(onClick={confirm=true}){Text("Clear browser cookies")}
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Clear cookies?")},text={Text("You may be signed out of websites.")},confirmButton={TextButton(onClick={confirm=false;CookieManager.getInstance().removeAllCookies{CookieManager.getInstance().flush();message="Cookies cleared"}}){Text("Clear")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
    if(message.isNotBlank())Text(message)
    Text("Changes to JavaScript and cookies apply when browser tabs are created. Third-party cookies, unsafe content and sensitive website permissions remain blocked.",style=MaterialTheme.typography.bodySmall)
}
@Composable internal fun BookmarkTransferPanel(state:BrowserState){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var status by remember{mutableStateOf("")}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        if(uri!=null){val snapshot=JSONArray(state.bookmarks.toList()).toString();scope.launch{status=withContext(Dispatchers.IO){runCatching{c.contentResolver.openOutputStream(uri,"w")?.use{it.write(snapshot.toByteArray(Charsets.UTF_8))}?:error("No output");"Bookmarks exported"}.getOrElse{"Export failed"}}}}
    }
    val import=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)scope.launch{
            val r=withContext(Dispatchers.IO){runCatching{
                val bytes=c.contentResolver.openInputStream(uri)?.use{input->val out=java.io.ByteArrayOutputStream();val b=ByteArray(4096);while(true){val n=input.read(b);if(n<0)break;require(out.size()+n<=262144);out.write(b,0,n)};out.toByteArray()}?:error("No input")
                val arr=JSONArray(bytes.toString(Charsets.UTF_8));require(arr.length()<=1000)
                (0 until arr.length()).mapNotNull{i->runCatching{val u=URI(arr.getString(i));if(u.scheme in listOf("http","https")&&!u.host.isNullOrBlank()&&u.userInfo==null)u.toString() else null}.getOrNull()}
            }}
            r.onSuccess{state.importBookmarks(it);status="Imported "+it.size+" valid bookmarks"}.onFailure{status="Invalid bookmark file"}
        }
    }
    Row{TextButton(onClick={export.launch("DDownloader-bookmarks.json")}){Text("Export")};TextButton(onClick={import.launch(arrayOf("application/json","text/plain"))}){Text("Import")}}
    if(status.isNotBlank())Text(status)
}
@Composable internal fun MediaExtendedPanel(){
    val c=LocalContext.current
    ExtraNumber("Offline parallel downloads (restart required)","offline_parallel",2,1,3)
    ExtraToggle("Show audio resources first","audio_first",false)
    Text("Local media tools support compatible unprotected files. Offline DASH is not a standalone export format.",style=MaterialTheme.typography.bodySmall)
}
